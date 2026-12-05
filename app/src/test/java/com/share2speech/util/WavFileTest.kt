package com.share2speech.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WavFileTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun readShortLE(data: ByteArray, offset: Int): Int {
        val lo = data[offset].toInt() and 0xFF
        val hi = (data[offset + 1].toInt() and 0xFF) shl 8
        return lo or hi
    }

    private fun readInt(data: ByteArray, offset: Int): Int =
        (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)

    @Test
    fun `escrivia un capcalera RIFF valid amb les mides reals`() {
        val file = tmp.newFile("sortida.wav")
        val pcm = ByteArray(1_000) { it.toByte() }
        WavFile.write(file, pcm, 48_000)

        val data = file.readBytes()
        // Capçalera de 44 bytes: RIFF+WAVE (12) + "fmt "+mida+16 (24) + "data"+mida (8).
        assertEquals(44 + pcm.size, data.size)
        assertEquals("RIFF", String(data, 0, 4, Charsets.US_ASCII))
        assertEquals(36 + pcm.size, readInt(data, 4))
        assertEquals("WAVE", String(data, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(data, 12, 4, Charsets.US_ASCII))
        assertEquals(16, readInt(data, 16))
        assertEquals(1, readShortLE(data, 20))   // PCM
        assertEquals(1, readShortLE(data, 22))   // mono
        assertEquals(48_000, readInt(data, 24))
        assertEquals(96_000, readInt(data, 28))
        assertEquals(2, readShortLE(data, 32))   // block align
        assertEquals(16, readShortLE(data, 34))  // bits per sample
        assertEquals("data", String(data, 36, 4, Charsets.US_ASCII))
        assertEquals(pcm.size, readInt(data, 40))
        // Les dades es copien tal qual al final.
        assertTrue(data.copyOfRange(44, data.size).contentEquals(pcm))
    }

    @Test
    fun `un fitxer de dades buides segueix sent un WAV valid`() {
        val file = tmp.newFile("buit.wav")
        WavFile.write(file, ByteArray(0), 16_000)
        val data = file.readBytes()
        assertEquals(44, data.size)
        assertEquals(36, readInt(data, 4))
        assertEquals(0, readInt(data, 40))
    }
}