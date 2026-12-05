package com.share2speech.stt

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.share2speech.R
import java.io.File

/**
 * Descàrrega del model de reconeixement de veu (Vosk, català, ~42 MB, Apache 2.0)
 * amb el **DownloadManager del sistema**.
 *
 * Decisió de disseny (AI_PROJECT_CONTEXT.md §9.1): el DownloadManager executa la descàrrega
 * en el procés del sistema, de manera que l'app **no declara el permís INTERNET** i es
 * manté l'invariant «cap connexió de xarxa des del procés de l'app». El model només es
 * baixa una vegada i després tot el reconeixement és local.
 *
 * El polling de progrés usa un [Handler] al fil principal amb cancel·lació explícita a
 * [stop] (invariant del projecte: cap postDelayed sense cancel·lació).
 */
class VoskModelDownloader(private val context: Context) {

    /** Callbacks del cicle de vida de la descàrrega (sempre al fil principal). */
    interface Callback {
        fun onProgress(percent: Int)
        fun onDone(modelDir: File)
        fun onError(messageRes: Int)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var downloadId = -1L
    private var callback: Callback? = null
    private var pollRunnable: Runnable? = null
    private var receiver: BroadcastReceiver? = null

    /** Cert que el model ja hi és (descomprimit i amb les carpetes `am/` i `conf/`). */
    fun isModelReady(): Boolean = ModelUnzipper.isUnpacked(modelDir())

    fun modelDir(): File = File(context.filesDir, MODEL_DIR_NAME)

    /**
     * Camí del model per passar a `org.vosk.Model`: el directori si ja és l'arrel, o el
     * subdirectori interior si l'empaquetament el conté (p. ex. `vosk-model-small-ca-0.4/`).
     */
    fun findModelRoot(): File? {
        val dir = modelDir()
        if (ModelUnzipper.isUnpacked(dir)) return dir
        val candidates = dir.listFiles()?.filter { it.isDirectory } ?: return null
        for (c in candidates) {
            if (ModelUnzipper.isUnpacked(c)) return c
            val inner = c.listFiles()?.filter { it.isDirectory } ?: continue
            for (i in inner) {
                if (ModelUnzipper.isUnpacked(i)) return i
            }
        }
        return null
    }

    /**
     * Inicia la descàrrega si cal. Si el model ja és llest, invoca [Callback.onDone] de
     * seguida. Els callbacks sempre arriben al fil principal.
     */
    fun start(cb: Callback) {
        callback = cb
        if (isModelReady()) {
            mainHandler.post { cb.onDone(modelDir()) }
            return
        }
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm == null) {
            mainHandler.post { cb.onError(R.string.msg_stt_download_unavailable) }
            return
        }

        // Si hi ha una descàrrega anterior del mateix model en marxa, es reprèn.
        val existing = findExistingDownload(dm)
        if (existing != null) {
            downloadId = existing
            Log.i(TAG, "Reprèn la descàrrega del model (id=$existing)")
        } else {
            val request = DownloadManager.Request(Uri.parse(MODEL_URL))
                .setTitle(context.getString(R.string.app_name))
                .setDescription(context.getString(R.string.stt_model_description))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationInExternalFilesDir(context, null, "$MODEL_ZIP_NAME.zip")
                .setAllowedOverMetered(true)
            downloadId = dm.enqueue(request)
            Log.i(TAG, "Descàrrega del model enfilada (id=$downloadId)")
        }

        registerCompletionReceiver(dm)
        startPolling(dm)
    }

    /** Atura el polling i el receptor. Pot cridar-se més d'una vegada. */
    fun stop() {
        pollRunnable?.let { mainHandler.removeCallbacks(it) }
        pollRunnable = null
        receiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (t: Throwable) {
                Log.w(TAG, "El receptor ja no estava registrat", t)
            }
        }
        receiver = null
        callback = null
    }

    private fun findExistingDownload(dm: DownloadManager): Long? {
        val query = DownloadManager.Query().setFilterByStatus(
            DownloadManager.STATUS_RUNNING or
                DownloadManager.STATUS_PENDING or
                DownloadManager.STATUS_PAUSED
        )
        dm.query(query)?.use { cursor ->
            val idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
            while (cursor.moveToNext()) {
                val title = if (titleCol >= 0) cursor.getString(titleCol) else null
                // El títol el posa l'app; es compara per no confondre amb altres descàrregues.
                if (idCol >= 0 && title == context.getString(R.string.app_name)) {
                    return cursor.getLong(idCol)
                }
            }
        }
        return null
    }

    private fun registerCompletionReceiver(dm: DownloadManager) {
        val rx = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
                if (id != downloadId) return
                handleFinished(dm)
            }
        }
        receiver = rx
        @Suppress("UnspecifiedRegisterReceiverFlag")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(
                rx,
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            context.registerReceiver(rx, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        }
    }

    private fun startPolling(dm: DownloadManager) {
        val runnable = object : Runnable {
            override fun run() {
                val cb = callback ?: return
                when (val status = queryStatus(dm)) {
                    // La consulta pot fallar temporalment: es reintenta al cicle següent.
                    null -> Unit
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        handleFinished(dm)
                        return
                    }
                    DownloadManager.STATUS_FAILED, DownloadManager.STATUS_PAUSED -> {
                        mainHandler.post { cb.onError(R.string.msg_stt_download_failed) }
                        return
                    }
                    else -> {
                        val percent = queryPercent(dm)
                        if (percent != null) mainHandler.post { cb.onProgress(percent) }
                    }
                }
                pollRunnable = this
                mainHandler.postDelayed(this, POLL_INTERVAL_MS)
            }
        }
        pollRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun handleFinished(dm: DownloadManager) {
        pollRunnable?.let { mainHandler.removeCallbacks(it) }
        pollRunnable = null
        receiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (t: Throwable) {
                Log.w(TAG, "El receptor ja no estava registrat", t)
            }
        }
        receiver = null

        val cb = callback ?: return
        val localFile = queryLocalFile(dm)
        if (localFile == null || !localFile.exists()) {
            mainHandler.post { cb.onError(R.string.msg_stt_download_failed) }
            return
        }
        // El descompte és intensiu: es fa en un fil de treball i el resultat arriba al
        // fil principal (cap treball bloquejant a la UI, invariant del projecte).
        Thread {
            val result = ModelUnzipper.unpack(context, localFile, modelDir())
            mainHandler.post {
                when (result) {
                    is UnzipResult.Ok -> cb.onDone(result.dir)
                    is UnzipResult.Error -> cb.onError(result.messageRes)
                }
            }
        }.start()
    }

    private fun queryStatus(dm: DownloadManager): Int? {
        val query = DownloadManager.Query().setFilterById(downloadId)
        return dm.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val col = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            if (col < 0) null else cursor.getInt(col)
        }
    }

    private fun queryPercent(dm: DownloadManager): Int? {
        val query = DownloadManager.Query().setFilterById(downloadId)
        return dm.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val doneCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            if (doneCol < 0 || totalCol < 0) return@use null
            val done = cursor.getLong(doneCol)
            val total = cursor.getLong(totalCol)
            if (total <= 0) return@use null
            ((done.toDouble() / total) * 100).toInt().coerceIn(0, 100)
        }
    }

    /**
     * Fitxer local de la descàrrega. A Android 10+ la columna LOCAL_FILENAME de
     * DownloadManager està deprecada i llança SecurityException en llegir-la, de manera
     * que s'obre el contingut amb [ContentResolver] i es copia a la carpeta privada de
     * l'app (camí conegut i sense permisos addicionals).
     */
    private fun queryLocalFile(dm: DownloadManager): File? {
        val query = DownloadManager.Query().setFilterById(downloadId)
        val uri = dm.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val col = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            if (col < 0) return@use null
            val localUri = cursor.getString(col) ?: return@use null
            Log.i(TAG, "ZIP descarregat a: $localUri")
            Uri.parse(localUri)
        } ?: return null

        return try {
            val dest = File(context.cacheDir, "$MODEL_ZIP_NAME.zip")
            dest.parentFile?.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output, 16 * 1024) }
            } ?: return null
            Log.i(TAG, "ZIP copiat a ${dest.absolutePath} (${dest.length()} bytes)")
            if (dest.length() > 0) dest else null
        } catch (t: Throwable) {
            Log.e(TAG, "No s'ha pogut copiar el ZIP descarregat", t)
            null
        }
    }

    companion object {
        private const val TAG = "VoskModelDownloader"

        /** Model petit de català (42 MB, Apache 2.0): el millor suport local per al català. */
        const val MODEL_URL =
            "https://alphacephei.com/vosk/models/vosk-model-small-ca-0.4.zip"

        const val MODEL_DIR_NAME = "vosk-model-ca"
        private const val MODEL_ZIP_NAME = "vosk-model-small-ca-0.4"
        private const val POLL_INTERVAL_MS = 700L
    }
}