package com.share2speech.util

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Operacions sobre PCM de 16 bits little-endian (el format de tots els WAV estàndard i el
 * que produeix [android.media.MediaCodec]).
 *
 * Objecte **pur**: no toca cap API d'Android, de manera que es pot provar a la JVM
 * (veure `PcmToolsTest`). El ús principal és preparar l'àudio decodificat d'un fitxer
 * compartit abans d'enviar-lo al motor Vosk, que només accepta 16 kHz mono.
 */
object PcmTools {

    /** Freqüència de mostreig que exigeix el model Vosk. */
    const val TARGET_SAMPLE_RATE = 16_000

    /**
     * Mescla canals intercalats a mono (mitjana de cada frame) i, si cal, remostrege a
     * [TARGET_SAMPLE_RATE] per interpolació lineal.
     *
     * @param interleaved PCM 16-bit big-endian amb [channelCount] canals intercalats.
     * @return PCM mono a 16 kHz, o l'entrada intacta si ja hi era.
     */
    fun toMono16k(interleaved: ByteArray, sampleRate: Int, channelCount: Int): ByteArray {
        if (interleaved.isEmpty() || sampleRate <= 0 || channelCount <= 0) return ByteArray(0)
        val mono = if (channelCount == 1) interleaved else mixToMono(interleaved, channelCount)
        return if (sampleRate == TARGET_SAMPLE_RATE) mono else resampleLinear(mono, sampleRate)
    }

    /** Mitjana de [channelCount] canals per frame. */
    fun mixToMono(interleaved: ByteArray, channelCount: Int): ByteArray {
        val frames = interleaved.size / (2 * channelCount)
        val out = ByteArray(frames * 2)
        var read = 0
        for (f in 0 until frames) {
            var sum = 0.0
            for (c in 0 until channelCount) {
                sum += readShortLE(interleaved, read)
                read += 2
            }
            val mixed = (sum / channelCount).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            writeShortLE(out, f * 2, mixed.toShort())
        }
        return out
    }

    /**
     * Remostreig per interpolació lineal de [fromRate] a [TARGET_SAMPLE_RATE].
     * Suficient per a veu: Vosk no exigeix qualitat d'àudio, només la freqüència correcta.
     */
    fun resampleLinear(pcm16: ByteArray, fromRate: Int): ByteArray {
        if (fromRate == TARGET_SAMPLE_RATE || pcm16.size < 2) return pcm16
        val inFrames = pcm16.size / 2
        val ratio = fromRate.toDouble() / TARGET_SAMPLE_RATE
        val outFrames = (inFrames / ratio).toInt()
        val out = ByteArray(outFrames * 2)
        for (i in 0 until outFrames) {
            val pos = i * ratio
            val idx = pos.toInt()
            val frac = pos - idx
            val a = readShortLE(pcm16, idx * 2).toInt()
            val b = if (idx + 1 < inFrames) readShortLE(pcm16, (idx + 1) * 2).toInt() else a
            val value = (a + (b - a) * frac).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            writeShortLE(out, i * 2, value.toShort())
        }
        return out
    }

    /**
     * Potència RMS d'un bloc PCM 16-bit, normalitzada a 0..1 (1 = pic màxim).
     * S'usa per dibuixar l'onada mentre es grava amb el micròfon.
     */
    fun rmsLevel(pcm16: ByteArray): Double {
        if (pcm16.size < 2) return 0.0
        val frames = pcm16.size / 2
        var sumSquares = 0.0
        for (i in 0 until frames) {
            val v = readShortLE(pcm16, i * 2).toInt() / 32768.0
            sumSquares += v * v
        }
        return kotlin.math.sqrt(sumSquares / frames).coerceIn(0.0, 1.0)
    }

    /**
     * Sample 16-bit little-endian: és el format de tots els WAV del món i el que produeix
     * [android.media.MediaCodec] (PCM s16le).
     */
    fun readShortLE(data: ByteArray, offset: Int): Short {
        val lo = data[offset].toInt() and 0xFF
        val hi = (data[offset + 1].toInt() and 0xFF) shl 8
        return (lo or hi).toShort()
    }

    private fun writeShortLE(data: ByteArray, offset: Int, value: Short) {
        data[offset] = (value.toInt() and 0xFF).toByte()
        data[offset + 1] = ((value.toInt() ushr 8) and 0xFF).toByte()
    }

    /**
     * Amplada d'un bloc de 0,5 s en bytes (16 kHz mono = 16.000 bytes). Vosk decodeja
     * millor àudio per trossos curts que no pas en un sol bloc gegant.
     */
    fun chunkSize(sampleRate: Int): Int = TARGET_SAMPLE_RATE / 2 * 2

    /** Normalitza un valor d'amplitud a 0..1 per a la UI (útil en tests i debug). */
    fun normalizeAmplitude(sample: Short): Double = abs(sample.toInt()) / 32768.0
}