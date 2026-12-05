package com.share2speech.stt

import android.content.Context
import android.util.Log
import com.share2speech.R
import java.io.File
import java.util.zip.ZipInputStream

/** Resultat del descompte del model. */
sealed class UnzipResult {
    data class Ok(val dir: File) : UnzipResult()
    data class Error(val messageRes: Int) : UnzipResult()
}

/**
 * Descomprimeix el ZIP del model Vosk a [targetDir], de manera idempotent: si el model ja
 * hi és, no torna a descomprimir. S'executa en un fil de treball (mai al fil principal).
 */
object ModelUnzipper {

    private const val TAG = "ModelUnzipper"

    fun unpack(context: Context, zipFile: File, targetDir: File): UnzipResult {
        if (isUnpacked(targetDir)) {
            zipFile.delete()
            return UnzipResult.Ok(targetDir)
        }
        Log.i(TAG, "Descomprimint ${zipFile.absolutePath} (${zipFile.length()} bytes) a ${targetDir.absolutePath}")
        // Netegen intents anteriors incomplets.
        targetDir.deleteRecursively()
        targetDir.mkdirs()

        try {
            ZipInputStream(zipFile.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val out = safeResolve(targetDir, entry.name)
                    if (out == null) {
                        Log.w(TAG, "Entrada fora del directori ignorada: ${entry.name}")
                        zis.closeEntry()
                        entry = zis.nextEntry
                        continue
                    }
                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { os -> zis.copyTo(os, 16 * 1024) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error descompriment el model", t)
            targetDir.deleteRecursively()
            return UnzipResult.Error(R.string.msg_stt_model_corrupt)
        } finally {
            zipFile.delete()
        }

        // L'empaquetament pot contenir un directori arrel propi (p. ex.
        // vosk-model-small-ca-0.4/); es busca fins a dos nivells de fondateja.
        if (!isUnpacked(targetDir)) {
            val found = findModelRootDeep(targetDir)
            if (found == null) {
                val listing = targetDir.listFiles()?.joinToString { it.name } ?: "(buit)"
                Log.e(TAG, "El ZIP no contenia un model Vosk vàlid. Contingut: $listing")
                targetDir.deleteRecursively()
                return UnzipResult.Error(R.string.msg_stt_model_corrupt)
            }
            // Promou l'arrel trobada a la primera posició perquè VoskModelDownloader
            // la trobi sense recórrer subcarpetes.
            val staging = File(targetDir.parentFile, targetDir.name + "-new")
            staging.deleteRecursively()
            if (!found.renameTo(staging)) {
                Log.e(TAG, "No es pot moure l'arrel del model a ${staging.absolutePath}")
                targetDir.deleteRecursively()
                return UnzipResult.Error(R.string.msg_stt_model_corrupt)
            }
            targetDir.deleteRecursively()
            if (!staging.renameTo(targetDir)) {
                Log.e(TAG, "No es pot col·locar l'arrel del model a ${targetDir.absolutePath}")
                staging.deleteRecursively()
                return UnzipResult.Error(R.string.msg_stt_model_corrupt)
            }
        }
        return UnzipResult.Ok(targetDir)
    }

    /** Busca un directori que contingui `am/` i `conf/` fins a dos nivells de subcarpetes. */
    private fun findModelRootDeep(dir: File, depth: Int = 2): File? {
        if (isUnpacked(dir)) return dir
        if (depth <= 0) return null
        val children = dir.listFiles()?.filter { it.isDirectory } ?: return null
        for (c in children) {
            val found = findModelRootDeep(c, depth - 1)
            if (found != null) return found
        }
        return null
    }

    /** El model és vàlid quan existeix el subdirectori dels àfons (`am/`) i la configuració. */
    fun isUnpacked(dir: File): Boolean =
        File(dir, "am").isDirectory && File(dir, "conf").isDirectory

    /** Resolveix [name] dins de [base] sense permetre sortides (path traversal). */
    private fun safeResolve(base: File, name: String): File? {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.contains("..")) return null
        val out = File(base, normalized).canonicalFile
        val baseCanonical = base.canonicalFile
        return if (out == baseCanonical || out.path.startsWith(baseCanonical.path + File.separator)) out else null
    }
}