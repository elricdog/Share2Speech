package com.share2speech.util

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class PcmToolsTest {

    // PCM 16-bit little-endian (format estàndard de WAV i de MediaCodec).

    private fun bytes(vararg values: Short): ByteArray {
        val out = ByteArray(values.size * 2)
        values.forEachIndexed { i, v ->
            out[i * 2] = (v.toInt() and 0xFF).toByte()
            out[i * 2 + 1] = ((v.toInt() ushr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun read(data: ByteArray, index: Int): Short {
        val lo = data[index * 2].toInt() and 0xFF
        val hi = (data[index * 2 + 1].toInt() and 0xFF) shl 8
        return (lo or hi).toShort()
    }

    @Test
    fun `readShortLE llegeix little-endian`() {
        // 10000 = 0x2710 -> bytes 10 27
        val data = byteArrayOf(0x10, 0x27)
        assertEquals(10000.toShort(), PcmTools.readShortLE(data, 0))
    }

    @Test
    fun `toMono16k deja intacte un mono ja a 16k`() {
        val input = bytes(100, -100, 32767, -32768)
        assertArrayEquals(input, PcmTools.toMono16k(input, 16_000, 1))
    }

    @Test
    fun `toMono16k mescla dos canals intercalats`() {
        // 2 frames estèreo: (1000, 2000) i (3000, 4000) -> mono (1500, 3500)
        val input = bytes(1000, 2000, 3000, 4000)
        val mono = PcmTools.toMono16k(input, 16_000, 2)
        assertEquals(4, mono.size)
        assertEquals(1500.toShort(), read(mono, 0))
        assertEquals(3500.toShort(), read(mono, 1))
    }

    @Test
    fun `toMono16k remixtrega estere a 48k a mono 16k`() {
        // 6 frames estèreo a 48 kHz -> 2 frames mono a 16 kHz (remostreig lineal).
        val frames = 6
        val input = ByteArray(frames * 2 * 2)
        var p = 0
        for (f in 0 until frames) {
            val v = (f * 1000).toShort()
            input[p++] = (v.toInt() and 0xFF).toByte()
            input[p++] = ((v.toInt() ushr 8) and 0xFF).toByte()
            input[p++] = (v.toInt() and 0xFF).toByte()
            input[p++] = ((v.toInt() ushr 8) and 0xFF).toByte()
        }
        val out = PcmTools.toMono16k(input, 48_000, 2)
        // 6 frames d'entrada / 3 = 2 frames de sortida.
        assertEquals(4, out.size)
        assertEquals(0.toShort(), read(out, 0))     // frame 0 de l'entrada
        assertEquals(3000.toShort(), read(out, 1))  // frame 3 de l'entrada (interpolació)
    }

    @Test
    fun `resampleLinear no fa res si la freqüència ja és la correcta`() {
        val input = bytes(1, 2, 3)
        assertArrayEquals(input, PcmTools.resampleLinear(input, 16_000))
    }

    @Test
    fun `rmsLevel retorna zero per silence i proper a u per pic maxim`() {
        assertEquals(0.0, PcmTools.rmsLevel(ByteArray(64)), 1e-9)
        // Pic quasi-màxim: 32767 = 0xFF 0x7F en little-endian.
        val fullScale = ByteArray(64) { i ->
            if (i % 2 == 0) 0xFF.toByte() else 0x7F
        }
        val level = PcmTools.rmsLevel(fullScale)
        assertEquals(0.99, level, 0.02)
    }

    @Test
    fun `entrades buides o invalides no peten`() {
        assertEquals(0, PcmTools.toMono16k(ByteArray(0), 16_000, 1).size)
        assertEquals(0, PcmTools.toMono16k(bytes(1), 0, 1).size)
        assertEquals(0, PcmTools.toMono16k(bytes(1), 16_000, 0).size)
        assertEquals(0.0, PcmTools.rmsLevel(ByteArray(0)), 0.0)
    }
}