package com.share2speech.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Proves del fragmentador de textos llargs: un text per sobre del límit del motor ha de
 * dividir-se sense perdre contingut, sense tallar emojis i mantenint l'ordre de lectura.
 */
class SpeechTextSplitterTest {

    @Test
    fun unTextCurtsEsRetornaSencer() {
        assertEquals(listOf("Bon dia a tothom"), SpeechTextSplitter.split("Bon dia a tothom", 1_000))
    }

    @Test
    fun capFragmentNoSupercaElLimit() {
        val text = "paraula ".repeat(2_000).trim()
        val parts = SpeechTextSplitter.split(text, 500)
        assertTrue(parts.size > 1)
        parts.forEach { assertTrue("fragment de ${it.length} caracters", it.length <= 500) }
    }

    @Test
    fun noEsPerdCapContingutAlFragmentar() {
        val text = (1..200).joinToString(". ") { "Frase numero $it amb contingut" }
        val parts = SpeechTextSplitter.split(text, 300)
        assertEquals(senseEspais(text), senseEspais(parts.joinToString("")))
        assertTrue(parts.first().startsWith("Frase numero 1"))
        assertTrue(parts.last().contains("Frase numero 200"))
    }

    @Test
    fun tallaAlFinalDeFraseQuanCauApropDelLimit() {
        val text = "Axo es una frase.".repeat(120)
        val parts = SpeechTextSplitter.split(text, 60)
        parts.dropLast(1).forEach { assertTrue("fi inesperat: '$it'", it.endsWith(".")) }
    }

    @Test
    fun noTallaUnCaracterComplementariPartitEnDos() {
        val emoji = "\uD83D\uDE00" // U+1F600: parell alt + baix
        val text = ("abcdnen " + emoji).repeat(200)
        SpeechTextSplitter.split(text, 50).forEach { part ->
            assertTrue("emoji trencat al final del fragment", !part.endsWith("\uD83D"))
        }
    }

    @Test
    fun senseEspaisNiPuntuacioTallaExactamentAlLimit() {
        val parts = SpeechTextSplitter.split("a".repeat(1_000), 400)
        assertEquals(3, parts.size)
        assertEquals(400, parts[0].length)
        assertEquals(400, parts[1].length)
        assertEquals(200, parts[2].length)
    }

    @Test
    fun unLimitAbsurdCauEnElLlindarPerDefecte() {
        val parts = SpeechTextSplitter.split("x".repeat(2_000), 2)
        assertTrue(parts.size > 1)
        parts.forEach { assertTrue(it.length <= SpeechTextSplitter.DEFAULT_LIMIT) }
    }

    private fun senseEspais(s: String): String = s.replace(" ", "")
}
