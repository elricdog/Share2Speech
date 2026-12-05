package com.share2speech.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationSilenceTest {

    /** Rellege simulat: cada crida a [now] avança [stepMs] mil·lisegons. */
    private class FakeClock(var now: Long = 0L, val stepMs: Long = 100L) {
        fun read(): Long {
            val value = now
            now += stepMs
            return value
        }
    }

    @Test
    fun `el silenci inicial atura la dictació després del temps configurat`() {
        val clock = FakeClock()
        val silence = DictationSilence(clock::read, autoStopMs = 500L)
        // Frames de silenci de 100 ms: cal aturar només quan s'acumulen 500 ms.
        repeat(4) { assertFalse(silence.onFrame(level = 0.0, hasWords = false)) }
        assertTrue(silence.onFrame(level = 0.0, hasWords = false))
    }

    @Test
    fun `la veu reinicia el compte enrere`() {
        val clock = FakeClock()
        val silence = DictationSilence(clock::read, autoStopMs = 500L)
        repeat(3) { assertFalse(silence.onFrame(level = 0.05, hasWords = false)) }
        // Un frame amb paraules transcrivides torna a posar el compte a zero.
        assertFalse(silence.onFrame(level = 0.0, hasWords = true))
        repeat(4) { assertFalse(silence.onFrame(level = 0.0, hasWords = false)) }
        assertTrue(silence.onFrame(level = 0.0, hasWords = false))
    }

    @Test
    fun `un nivell per sobre del llindar compta com a veu`() {
        val clock = FakeClock()
        val silence = DictationSilence(clock::read, autoStopMs = 500L)
        // 400 ms de silenci: encara no atura.
        repeat(4) { assertFalse(silence.onFrame(level = 0.0, hasWords = false)) }
        // Un frame per sobre del llindar compta com a veu i reposiciona el compte:
        // sense ell, el següent frame de silenci hauria aturat.
        assertFalse(silence.onFrame(level = DictationSilence.SILENCE_LEVEL, hasWords = false))
        repeat(4) { assertFalse(silence.onFrame(level = 0.0, hasWords = false)) }
        assertTrue(silence.onFrame(level = 0.0, hasWords = false))
    }

    @Test
    fun `reset torna a començar el compte`() {
        val clock = FakeClock()
        val silence = DictationSilence(clock::read, autoStopMs = 500L)
        repeat(3) { assertFalse(silence.onFrame(level = 0.0, hasWords = false)) }
        silence.reset()
        assertFalse(silence.onFrame(level = 0.0, hasWords = false))
    }
}