package com.share2speech.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Proves del mapa idioma ↔ [Locale]: l'usuari tria una etiqueta, el motor rep una llista de
 * candidats amb aquella prioritat, i la UI ha de saber si el motor l'ha pogut aplicar.
 */
class SpeechLanguageTest {

    @Test
    fun laTriaAutomaticaNoImposaCapIdioma() {
        assertNull(SpeechLanguage.localeForTag(SpeechLanguage.AUTO_TAG))
        assertNull(SpeechLanguage.localeForTag(null))
        assertNull(SpeechLanguage.localeForTag("   "))
        assertTrue(SpeechLanguage.isAuto("AUTO"))
    }

    @Test
    fun lesEtiquetesEsNormalitzenAbansDeCrearElLocale() {
        assertEquals(Locale("ca", "ES"), SpeechLanguage.localeForTag("ca-ES"))
        assertEquals(Locale("es", "ES"), SpeechLanguage.localeForTag("ES_es"))
        assertEquals(Locale("en"), SpeechLanguage.localeForTag("en"))
    }

    @Test
    fun unaEtiquetaBuidaOErroniaEsComAutomatica() {
        assertNull(SpeechLanguage.localeForTag("-"))
        assertNull(SpeechLanguage.localeForTag("--"))
    }

    @Test
    fun lesEtiquetesEsLlegeixenIReescrivin() {
        assertEquals("ca-ES", SpeechLanguage.tagForLocale(Locale("ca", "ES")))
        assertEquals("en", SpeechLanguage.tagForLocale(Locale("en")))
        assertEquals(SpeechLanguage.AUTO_TAG, SpeechLanguage.tagForLocale(null))
    }

    @Test
    fun totesLesOpcionsDelSelectorSonValides() {
        SpeechLanguage.OPTION_TAGS.forEach { tag ->
            if (SpeechLanguage.isAuto(tag)) {
                assertNull(tag, SpeechLanguage.localeForTag(tag))
            } else {
                assertTrue(tag, SpeechLanguage.localeForTag(tag)?.language?.isNotEmpty() == true)
            }
        }
    }

    @Test
    fun laTriaDeLUsuariManaSobreLaCadenaHistorica() {
        val candidates = SpeechLanguage.candidates("en-US", Locale("ca", "ES"))
        assertEquals(Locale("en", "US"), candidates.first())
        assertEquals(listOf("en-US", "ca-ES", "es-ES"), candidates.map { it.toLanguageTag() }.take(3))
    }

    @Test
    fun senseTriaQuedaLaCadenaDePrioritatsDeSempre() {
        val candidates = SpeechLanguage.candidates(SpeechLanguage.AUTO_TAG, Locale("de", "DE"))
        assertEquals(
            listOf("ca-ES", "es-ES", "en-US", "de-DE", "en"),
            candidates.map { it.toLanguageTag() }
        )
    }

    @Test
    fun elsCandidatsNoEsRepeteixen() {
        val candidates = SpeechLanguage.candidates("ca-ES", Locale("ca", "ES"))
        assertEquals(candidates.map { it.toLanguageTag() }.distinct(), candidates.map { it.toLanguageTag() })
        assertEquals(Locale("ca", "ES"), candidates.first())
    }

    @Test
    fun laTriaSeAcceptaAmbQualsevolPais() {
        assertTrue(SpeechLanguage.matches("ca-ES", Locale("ca", "FR")))
        assertFalse(SpeechLanguage.matches("ca-ES", Locale("es", "ES")))
        assertFalse(SpeechLanguage.matches("en-US", null))
    }

    @Test
    fun laTriaAutomaticaSempreEsConsideraComplerta() {
        assertTrue(SpeechLanguage.matches(SpeechLanguage.AUTO_TAG, null))
        assertTrue(SpeechLanguage.matches(SpeechLanguage.AUTO_TAG, Locale("ja", "JP")))
    }
}
