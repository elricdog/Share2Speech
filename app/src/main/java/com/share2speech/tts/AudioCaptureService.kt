package com.share2speech.tts

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ServiceCompat
import com.share2speech.R
import com.share2speech.util.WavFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Captura l'àudio que el motor TTS emet (MediaProjection + playback capture) el desa com
 * a WAV perquè l'usuari el pugui guardar o compartir amb altres aplicacions.
 *
 * Decisions documentades a AI_PROJECT_CONTEXT.md §9.1:
 *  - És un **foreground service** amb tipus `mediaProjection` (obligatori a Android 14+
 *    per usar MediaProjection). La notificació és visible mentre dura la captura i
 *    l'usuari pot aturar-la des de la mateixa app.
 *  - La captura només s'inicia després del consentiment explícit de MediaProjection
 *    (diàleg del sistema) i s'atura en acabar la locució o quan l'usuari prem «Atura».
 *  - L'àudio capturat no surt del dispositiu excepte si l'usuari el comparteix
 *    explícitament (invariant del projecte).
 */
class AudioCaptureService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "s2s-capture").apply { isDaemon = true }
    }

    private var projection: MediaProjection? = null
    private var recorder: AudioRecord? = null
    private val recording = AtomicBoolean(false)
    private val captured = ByteArrayOutputStream()
    private var outFile: File? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.capture_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { setDescription(getString(R.string.capture_channel_description)) }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> handleStop()
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        // A partir d'Android 14 el servei foreground s'ha d'arrencar ABANS de qualsevol
        // altra cosa (contracte de startForegroundService), si no, el sistema llança
        // ForegroundServiceDidNotStartInTimeException.
        startForegroundCompat()

        val action = intent?.action
        if (action == ACTION_STOP) {
            // Aturada sense captura prèvia: només tancar.
            stopSelf()
            return
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        @Suppress("DEPRECATION")
        val resultData = intent.getParcelableExtra<Intent>(EXTRA_PROJECTION_DATA)
        if (resultData == null) {
            Log.w(TAG, "ACTION_START sense dades de MediaProjection")
            stopSelf()
            return
        }
        val manager = getSystemService(MediaProjectionManager::class.java)
        val projection = try {
            manager.getMediaProjection(resultCode, resultData)
        } catch (t: Throwable) {
            Log.e(TAG, "Error creant la MediaProjection", t)
            null
        }
        if (projection == null) {
            Log.w(TAG, "MediaProjection nul·la")
            stopSelf()
            return
        }
        this.projection = projection

        val fileName = intent.getStringExtra(EXTRA_FILE_NAME) ?: defaultFileName()
        val dir = File(filesDir, CAPTURE_DIR)
        dir.mkdirs()
        val file = File(dir, fileName)
        outFile = file

        startCapture(projection, file)
    }

    private fun defaultFileName(): String =
        "share2speech-" + System.currentTimeMillis() + ".wav"

    private fun startForegroundCompat() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (t: Throwable) {
            // Si el tipus mediaProjection no és permès (p. ex. sense consentiment vigent),
            // almenys complim el contracte amb un servei foreground normal.
            Log.w(TAG, "startForeground amb tipus mediaProjection ha fallat", t)
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (t2: Throwable) {
                Log.e(TAG, "startForeground ha fallat del tot", t2)
            }
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(getString(R.string.capture_notification_title))
            .setContentText(getString(R.string.capture_notification_text))
            .setSmallIcon(R.drawable.ic_status_dot)
            .setOngoing(true)
            .build()
    }

    private fun startCapture(projection: MediaProjection, file: File) {
        executor.execute {
            try {
                // La captura de reproducció només existeix a API 29+; la UI ja no ofereix
                // l'exportació per sota d'Android 10, però es juga les cartes aquí.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    Log.w(TAG, "Captura de reproducció no disponible a API ${Build.VERSION.SDK_INT}")
                    publishResult(null, false)
                    return@execute
                }
                val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                    // El motor TTS emet amb aquests dos usos segons el model de telèfon.
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .build()

                val minBuffer = AudioRecord.getMinBufferSize(
                    CAPTURE_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) {
                    Log.w(TAG, "minBufferSize no disponible")
                    return@execute
                }
                val format = AudioFormat.Builder()
                    .setSampleRate(CAPTURE_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
                val record = try {
                    // La captura de reproducció NO requereix RECORD_AUDIO: l'àudio que
                    // captura és el que emet el propi dispositiu, no el micròfon.
                    @SuppressLint("MissingPermission")
                    AudioRecord.Builder()
                        .setAudioPlaybackCaptureConfig(config)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(minBuffer * 4)
                        .build()
                } catch (t: Throwable) {
                    Log.e(TAG, "Error creant l'AudioRecord de captura", t)
                    return@execute
                }
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    Log.w(TAG, "AudioRecord de captura no inicialitzat")
                    record.release()
                    return@execute
                }
                recorder = record
                recording.set(true)
                record.startRecording()

                val buffer = ByteArray(minBuffer * 2)
                while (recording.get()) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        synchronized(captured) { captured.write(buffer, 0, read) }
                    }
                }

                try {
                    if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop()
                } catch (t: Throwable) {
                    Log.w(TAG, "record.stop() ha fallat", t)
                }
                record.release()
                recorder = null

                val pcm: ByteArray
                synchronized(captured) {
                    pcm = captured.toByteArray()
                    captured.reset()
                }
                if (pcm.isEmpty()) {
                    Log.w(TAG, "La captura no ha produït dades")
                    publishResult(null, false)
                    return@execute
                }
                WavFile.write(file, pcm, CAPTURE_SAMPLE_RATE)
                Log.i(TAG, "Captura desada: ${file.absolutePath} (${pcm.size} bytes)")
                publishResult(file, true)
            } catch (t: Throwable) {
                Log.e(TAG, "Error en la captura d'àudio", t)
                publishResult(null, false)
            } finally {
                recording.set(false)
                finishProjection()
            }
        }
    }

    private fun publishResult(file: File?, success: Boolean) {
        val intent = Intent(ACTION_RESULT).setPackage(packageName)
            .putExtra(EXTRA_RESULT_SUCCESS, success)
            .putExtra(EXTRA_RESULT_PATH, file?.absolutePath)
        sendBroadcast(intent)
    }

    private fun finishProjection() {
        handler.post {
            try {
                projection?.stop()
            } catch (t: Throwable) {
                Log.w(TAG, "MediaProjection.stop() ha fallat", t)
            }
            projection = null
            stopSelf()
        }
    }

    private fun handleStop() {
        recording.set(false)
        // El fil de captura escriu el WAV i publica el resultat abans de parar-se sol.
    }

    override fun onDestroy() {
        recording.set(false)
        try {
            recorder?.let {
                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) it.stop()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "recorder.stop() ha fallat", t)
        }
        recorder?.release()
        recorder = null
        try {
            projection?.stop()
        } catch (t: Throwable) {
            Log.w(TAG, "projection.stop() ha fallat", t)
        }
        projection = null
        executor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AudioCaptureService"
        private const val CHANNEL_ID = "s2s_capture"
        private const val NOTIFICATION_ID = 42
        private const val CAPTURE_DIR = "captures"
        private const val CAPTURE_SAMPLE_RATE = 48_000

        const val ACTION_START = "com.share2speech.tts.ACTION_START_CAPTURE"
        const val ACTION_STOP = "com.share2speech.tts.ACTION_STOP_CAPTURE"
        const val ACTION_RESULT = "com.share2speech.tts.ACTION_CAPTURE_RESULT"
        const val EXTRA_PROJECTION_DATA = "projection_data"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_FILE_NAME = "file_name"
        const val EXTRA_RESULT_SUCCESS = "capture_success"
        const val EXTRA_RESULT_PATH = "capture_path"

        /**
         * Inicia la captura. [resultCode] i [data] són els del diàleg de
         * MediaProjection que ja ha acceptat l'usuari.
         */
        fun startCapture(context: Context, resultCode: Int, data: Intent, fileName: String) {
            val intent = Intent(context, AudioCaptureService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_PROJECTION_DATA, data)
                putExtra(EXTRA_FILE_NAME, fileName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        /** Demana l'aturada de la captura en curs (idempotent). */
        fun stopCapture(context: Context) {
            val intent = Intent(context, AudioCaptureService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}