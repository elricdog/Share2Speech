package com.share2speech.stt

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import com.share2speech.util.PcmTools
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer

/**
 * Decodifica un fitxer d'àudio (el que arribi per «Comparteix» amb mimetype d'àudio, o un
 * fitxer escollit amb el selector de l'app) a PCM mono 16 kHz, el format que exigeix Vosk.
 *
 * S'executa en un fil de treball: la decodificació amb [MediaCodec] és intensiva i no pot
 * bloquejar el fil principal (invariant del projecte).
 */
object AudioFileDecoder {

    private const val TAG = "AudioFileDecoder"
    private const val TIMEOUT_US = 5_000L

    class Decoded(val pcm: ByteArray, val sampleRate: Int)

    /**
     * @return el PCM mono 16 kHz, o `null` si el fitxer no es pot decodificar.
     */
    fun decode(context: Context, uri: Uri): Decoded? {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        try {
            // El content:// d'una app externa pot no ser llegible directament per
            // MediaExtractor; es copia primer a la carpeta privada de l'app.
            val source = stageToCache(context, uri) ?: return null
            extractor = MediaExtractor()
            extractor.setDataSource(source.path)

            val trackIndex = findAudioTrack(extractor)
            if (trackIndex < 0) {
                Log.w(TAG, "El fitxer no té pista d'àudio")
                return null
            }
            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sourceRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                0
            }
            val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                1
            }
            if (sourceRate <= 0) {
                Log.w(TAG, "La pista no declara freqüència de mostreig")
                return null
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val out = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIndex >= 0) {
                        val buffer = codec.getInputBuffer(inIndex) ?: break
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    // Sense sortida disponible: si l'entrada ja s'ha acabat, un cicle més.
                    continue
                }
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) continue
                if (outIndex >= 0) {
                    val buffer = codec.getOutputBuffer(outIndex)
                    if (buffer != null && info.size > 0) {
                        val chunk = ByteArray(info.size)
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        buffer.get(chunk)
                        out.write(chunk)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }

            val raw = out.toByteArray()
            if (raw.isEmpty()) {
                Log.w(TAG, "La decodificació no ha produït dades")
                return null
            }
            // El codec de sortida pot haver remostrejat: la freqüència real és la del
            // format de sortida, no la de la pista d'entrada.
            val outFormat = codec.outputFormat
            val decodedRate = if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                sourceRate
            }
            val decodedChannels = if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                channels
            }
            val mono = PcmTools.toMono16k(raw, decodedRate, decodedChannels)
            Log.i(TAG, "Decodificat ${raw.size} bytes @ ${decodedRate}Hz/$decodedChannels ch (pista: ${sourceRate}Hz/$channels) -> ${mono.size} bytes mono 16k")
            return Decoded(mono, PcmTools.TARGET_SAMPLE_RATE)
        } catch (t: Throwable) {
            Log.e(TAG, "Error decodificant $uri", t)
            return null
        } finally {
            try {
                codec?.stop()
            } catch (t: Throwable) {
                Log.w(TAG, "codec.stop() ha fallat", t)
            }
            codec?.release()
            extractor?.release()
        }
    }

    private fun findAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME)
            if (mime != null && mime.startsWith("audio/")) return i
        }
        return -1
    }

    /** Copia [uri] a la carpeta cache de l'app i en retorna el fitxer local. */
    private fun stageToCache(context: Context, uri: Uri): File? {
        return try {
            val ext = context.contentResolver.getType(uri)?.substringAfter('/', "bin") ?: "bin"
            val dest = File(context.cacheDir, "stt-input-$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            } ?: return null
            if (dest.length() > 0) dest else null
        } catch (t: Throwable) {
            Log.e(TAG, "No s'ha pogut copiar l'àudio d'entrada", t)
            null
        }
    }
}