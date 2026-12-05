package com.share2speech.stt

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.os.Handler
import android.util.Log
import com.share2speech.R
import com.share2speech.util.DictationSilence
import com.share2speech.util.PcmTools
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * Motor de reconeixement de veu **100% al dispositiu** (Vosk, model petit de català).
 *
 * Dos ingressos, una sola sortida de text:
 *  1. **Micròfon**: [startMicListening] enregistra amb [AudioRecord] i alimenta el
 *     [Recognizer] frame a frame (resultats parcials i finals).
 *  2. **Fitxer d'àudio**: [transcribeFile] decodifica amb [AudioFileDecoder] i transcriu.
 *
 * El model es carrega una sola vegada (carrega intensiva: ~1-2 s) i es reutilitza. Tots
 * els treballs intensius van a un [Executors] d'un sol fil; els callbacks de resultats
 * s'emetin amb [Handler] al fil principal perquè la UI no hagi de comprovar fils.
 *
 * Cap àudio surt del dispositiu: el reconeixement és local (invariant del projecte).
 */
class OnDeviceTranscriber(private val context: Context) {

    /** Resultats del reconeixement; sempre al fil principal. */
    interface Listener {
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onError(messageRes: Int)
        fun onLevel(level: Double)

        /**
         * La dictació ha acabat (l'usuari ha aturat o hi ha hagut silenci prou llarg
         * després de la darrera frase). S'invoca un cop per sessió d'escolta.
         */
        fun onListeningStopped()
    }

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "s2s-stt").apply { isDaemon = true }
    }
    private val mainHandler = Handler(android.os.Looper.getMainLooper())

    private var model: Model? = null
    private var loadFailed = false
    private var micTask: Future<*>? = null
    private var micRecorder: AudioRecord? = null
    @Volatile
    private var micRunning = false

    private val downloader = VoskModelDownloader(context)

    val modelDownloader: VoskModelDownloader get() = downloader

    val isModelReady: Boolean get() = downloader.isModelReady()

    // ------------------------------------------------------------------
    // Model
    // ------------------------------------------------------------------

    /**
     * Carrega el model si cal. [onReady] s'invoca al fil principal quan el motor ja pot
     * transcriure; [onError] si el model no hi és (cal descarregar-lo primer) o si la
     * càrrega falla.
     */
    fun ensureModelReady(listener: Listener, onReady: () -> Unit) {
        if (model != null) {
            onReady()
            return
        }
        if (loadFailed) {
            mainHandler.post { listener.onError(R.string.msg_stt_model_corrupt) }
            return
        }
        val root = downloader.findModelRoot()
        if (root == null) {
            mainHandler.post { listener.onError(R.string.msg_stt_model_missing) }
            return
        }
        executor.execute {
            try {
                val m = Model(root.absolutePath)
                model = m
                mainHandler.post(onReady)
            } catch (t: Throwable) {
                Log.e(TAG, "Error carregant el model Vosk", t)
                loadFailed = true
                mainHandler.post { listener.onError(R.string.msg_stt_model_corrupt) }
            }
        }
    }

    /** Allibera el model carregat (per exemple quan es canvia la configuració). */
    fun releaseModel() {
        executor.execute {
            try {
                model?.close()
            } catch (t: Throwable) {
                Log.w(TAG, "Model.close() ha fallat", t)
            }
            model = null
            loadFailed = false
        }
    }

    // ------------------------------------------------------------------
    // Micròfon
    // ------------------------------------------------------------------

    val isListening: Boolean get() = micRunning

    /**
     * Comença a escoltar el micròfon. Requereix el permís RECORD_AUDIO (ja verificat per
     * la UI). Les funcions de [Listener] s'invocen al fil principal.
     */
    fun startMicListening(listener: Listener) {
        if (micRunning) return
        val m = model ?: run {
            mainHandler.post { listener.onError(R.string.msg_stt_model_missing) }
            return
        }
        val minBuffer = AudioRecord.getMinBufferSize(
            PcmTools.TARGET_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            mainHandler.post { listener.onError(R.string.msg_stt_mic_unavailable) }
            return
        }
        val record = try {
            // El permís RECORD_AUDIO ja l'ha verificat la UI abans d'arribar aquí.
            @SuppressLint("MissingPermission")
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                PcmTools.TARGET_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuffer * 2
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Error creant AudioRecord", t)
            mainHandler.post { listener.onError(R.string.msg_stt_mic_unavailable) }
            return
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            mainHandler.post { listener.onError(R.string.msg_stt_mic_unavailable) }
            return
        }
        micRecorder = record
        micRunning = true

        micTask = executor.submit {
            var recognizer: Recognizer? = null
            try {
                record.startRecording()
                recognizer = Recognizer(m, PcmTools.TARGET_SAMPLE_RATE.toFloat())
                val chunkBytes = PcmTools.chunkSize(PcmTools.TARGET_SAMPLE_RATE)
                val buffer = ByteArray(chunkBytes)
                val silence = DictationSilence(System::currentTimeMillis)
                while (micRunning) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read <= 0) continue
                    val level = PcmTools.rmsLevel(buffer.copyOf(read))
                    mainHandler.post { listener.onLevel(level) }
                    var hasWords = false
                    val isFinal = recognizer.acceptWaveForm(buffer, read)
                    if (isFinal) {
                        val text = textOf(recognizer.getFinalResult())
                        if (text.isNotEmpty()) {
                            hasWords = true
                            mainHandler.post { listener.onFinal(text) }
                        }
                    } else {
                        val partial = textOf(recognizer.getPartialResult())
                        if (partial.isNotEmpty()) {
                            hasWords = true
                            mainHandler.post { listener.onPartial(partial) }
                        }
                    }
                    // Final de conversa: silenci prou llarg després de la darrera frase.
                    // Buidem el fragment pendent i aturem el micròfon sens treure la mà.
                    if (silence.onFrame(level, hasWords)) {
                        micRunning = false
                        val tail = textOf(recognizer.getFinalResult())
                        if (tail.isNotEmpty()) mainHandler.post { listener.onFinal(tail) }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Error en l'escolta del micròfon", t)
                mainHandler.post { listener.onError(R.string.msg_stt_recognition_failed) }
            } finally {
                try {
                    recognizer?.close()
                } catch (t: Throwable) {
                    Log.w(TAG, "Recognizer.close() ha fallat", t)
                }
                try {
                    if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) record.stop()
                } catch (t: Throwable) {
                    Log.w(TAG, "AudioRecord.stop() ha fallat", t)
                }
                record.release()
                micRunning = false
                mainHandler.post { listener.onLevel(0.0) }
                mainHandler.post { listener.onListeningStopped() }
            }
        }
    }

    /** Atura l'escolta del micròfon (idempotent). */
    fun stopMicListening() {
        micRunning = false
        // La task acaba sola en sortir del bucle; no s'interromp a la meitat per no
        // deixar l'AudioRecord a mitja lectura.
        micTask = null
    }

    // ------------------------------------------------------------------
    // Fitxers
    // ------------------------------------------------------------------

    /**
     * Transcriu un fitxer d'àudio (ja decodificat a mono 16 kHz per [AudioFileDecoder]).
     * El resultat arriba per [Listener.onFinal] al fil principal.
     */
    fun transcribePcm(listener: Listener, pcm: ByteArray, sampleRate: Int) {
        val m = model ?: run {
            mainHandler.post { listener.onError(R.string.msg_stt_model_missing) }
            return
        }
        executor.execute {
            var recognizer: Recognizer? = null
            try {
                recognizer = Recognizer(m, sampleRate.toFloat())
                val text = feedAndCollect(recognizer, pcm, sampleRate)
                mainHandler.post {
                    if (text.isEmpty()) listener.onError(R.string.msg_stt_no_speech)
                    else listener.onFinal(text)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Error transcrivint el PCM", t)
                mainHandler.post { listener.onError(R.string.msg_stt_recognition_failed) }
            } finally {
                try {
                    recognizer?.close()
                } catch (t: Throwable) {
                    Log.w(TAG, "Recognizer.close() ha fallat", t)
                }
            }
        }
    }

    /** Decodifica [uri] i el transcriu. Tota la feina és en un fil de treball. */
    fun transcribeFile(listener: Listener, uri: Uri) {
        val m = model ?: run {
            mainHandler.post { listener.onError(R.string.msg_stt_model_missing) }
            return
        }
        executor.execute {
            val decoded = AudioFileDecoder.decode(context, uri)
            if (decoded == null) {
                mainHandler.post { listener.onError(R.string.msg_stt_audio_unreadable) }
                return@execute
            }
            var recognizer: Recognizer? = null
            try {
                recognizer = Recognizer(m, decoded.sampleRate.toFloat())
                val text = feedAndCollect(recognizer, decoded.pcm, decoded.sampleRate)
                Log.i(TAG, "Transcripció del fitxer: '${text.take(80)}'")
                mainHandler.post {
                    if (text.isEmpty()) listener.onError(R.string.msg_stt_no_speech)
                    else listener.onFinal(text)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Error transcrivint el fitxer", t)
                mainHandler.post { listener.onError(R.string.msg_stt_recognition_failed) }
            } finally {
                try {
                    recognizer?.close()
                } catch (t: Throwable) {
                    Log.w(TAG, "Recognizer.close() ha fallat", t)
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Cicle de vida
    // ------------------------------------------------------------------

    /** Allibera el model i atura tota feina pendent. Únic punt de tancament. */
    fun shutdown() {
        stopMicListening()
        downloader.stop()
        // S'atura l'acceptació de feina nova i s'espera que la task en curs acabi abans
        // de tancar el model (evita usar-lo després de close()).
        executor.shutdown()
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                Log.w(TAG, "Queda feina STT pendent en tancar")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "No s'ha pogut esperar el tancament de l'executor", t)
        }
        try {
            model?.close()
        } catch (t: Throwable) {
            Log.w(TAG, "Model.close() ha fallat", t)
        }
        model = null
    }

    /**
     * Alimenta el [Recognizer] amb [pcm] (mono 16 kHz) en trossos petits i acumula tots
     * els fragments tancats. Vosk només emet text en fragments: si s'alimenta un bloc
     * gegant, el decodeig pot quedar-se curt; trossos de 0,5 s són el patró recomanat.
     */
    private fun feedAndCollect(recognizer: Recognizer, pcm: ByteArray, sampleRate: Int): String {
        val chunk = PcmTools.chunkSize(sampleRate)
        val parts = StringBuilder()
        var offset = 0
        while (offset < pcm.size) {
            val len = minOf(chunk, pcm.size - offset)
            if (recognizer.acceptWaveForm(pcm.copyOfRange(offset, offset + len), len)) {
                val part = textOf(recognizer.result())
                if (part.isNotEmpty()) {
                    if (parts.isNotEmpty()) parts.append(' ')
                    parts.append(part)
                }
            }
            offset += len
        }
        val last = textOf(recognizer.getFinalResult())
        if (last.isNotEmpty()) {
            if (parts.isNotEmpty()) parts.append(' ')
            parts.append(last)
        }
        return parts.toString().trim()
    }

    /** Extreu el camp `text` del JSON que produeix Vosk. */
    private fun textOf(json: String?): String {
        if (json.isNullOrBlank()) return ""
        return try {
            JSONObject(json).optString("text", "").trim()
        } catch (t: Throwable) {
            json.trim()
        }
    }

    /** Resultat d'un fragment tancat (`Recognizer.result()`). */
    private fun Recognizer.result(): String = getFinalResult()

    companion object {
        private const val TAG = "OnDeviceTranscriber"
    }
}