package com.share2speech.util

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Proves unitàries de la interpretació d'intencions rebudes per «Comparteix».
 *
 * S'executen amb `./gradlew :app:testDebugUnitTest` (JUnit 4 pla, sense Robolectric):
 * es prova [SharedTextExtractor.extractFrom], el nucli pur de decisió. A
 * app/build.gradle.kts tenim `unitTests.returnDefaultValues = true`, de manera que
 * referenciar la constant `Intent.ACTION_SEND` no llança en un JVM de test.
 */
class SharedTextExtractorTest {

    private val send = Intent.ACTION_SEND

    @Test
    fun extreuElTextDUnaIntencioSendValida() {
        assertEquals("Bon dia", SharedTextExtractor.extractFrom(send, "  Bon dia  ", null))
    }

    @Test
    fun retornaNullQuanElTextEsBuitONomesEspais() {
        assertNull(SharedTextExtractor.extractFrom(send, "   ", null))
        assertNull(SharedTextExtractor.extractFrom(send, null, null))
        assertNull(SharedTextExtractor.extractFrom(send, "", ""))
    }

    @Test
    fun retornaNullPerAUnaAccioQueNoEsSend() {
        assertNull(SharedTextExtractor.extractFrom(Intent.ACTION_VIEW, "hola", null))
        assertNull(SharedTextExtractor.extractFrom(null, "hola", null))
    }

    @Test
    fun usaExtraTitleQuanExtraTextEsUnContentUri() {
        assertEquals(
            "Missatge rebut",
            SharedTextExtractor.extractFrom(send, "content://sms/42", "Missatge rebut")
        )
    }

    @Test
    fun retornaNullQuanNomeshiHaUnUriSensTitol() {
        assertNull(SharedTextExtractor.extractFrom(send, "content://sms/42", null))
        assertNull(SharedTextExtractor.extractFrom(send, "FILE:///sdcard/nota.txt", null))
    }

    @Test
    fun retallaTextosExcessivamentLlargs() {
        val long = "a".repeat(SharedTextExtractor.MAX_TEXT_LENGTH + 500)
        val result = SharedTextExtractor.extractFrom(send, long, null)
        assertEquals(SharedTextExtractor.MAX_TEXT_LENGTH, result?.length)
    }

    @Test
    fun preservaUnTextQueComencaAmbUnaUrlWeb() {
        // "https://" no és un fitxer intern: s'ha de llegir normalment.
        val url = "https://example.com/article"
        assertEquals(url, SharedTextExtractor.extractFrom(send, url, null))
    }
}
