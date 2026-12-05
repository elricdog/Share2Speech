package com.share2speech.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptJoinerTest {

    @Test
    fun `dues frases separades s'acumulen amb un espai`() {
        assertEquals(
            "Bon dia. Com estàs?",
            TranscriptJoiner.join("Bon dia.", "Com estàs?")
        )
    }

    @Test
    fun `un fragment buit no afegeix espuris`() {
        assertEquals("Bon dia.", TranscriptJoiner.join("Bon dia.", ""))
        assertEquals("Bon dia.", TranscriptJoiner.join("Bon dia.", "   "))
        assertEquals("", TranscriptJoiner.join("", ""))
    }

    @Test
    fun `el primer fragment no deixa espai al davant`() {
        assertEquals("Bon dia.", TranscriptJoiner.join("", "Bon dia."))
    }

    @Test
    fun `s'acumulen més de dos fragments`() {
        var text = ""
        text = TranscriptJoiner.join(text, "Primer fragment.")
        text = TranscriptJoiner.join(text, "Segon fragment.")
        text = TranscriptJoiner.join(text, "Tercer fragment.")
        assertEquals("Primer fragment. Segon fragment. Tercer fragment.", text)
    }
}