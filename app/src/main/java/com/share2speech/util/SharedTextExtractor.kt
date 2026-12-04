package com.share2speech.util

import android.content.Intent

/**
 * Extreu el text llegible d'una intenció [Intent.ACTION_SEND] rebuda per l'opció
 * «Comparteix» d'una altra aplicació.
 *
 * Regles (veure AI_PROJECT_CONTEXT.md):
 *  - Només es processen intencions `ACTION_SEND`; qualsevol altra acció retorna `null`.
 *  - Es prioritza `Intent.EXTRA_TEXT`. Alguns emissors (missatgeria, lectors de codis)
 *    posen un `Uri` a `EXTRA_TEXT`: en aquest cas es fa servir `EXTRA_TITLE` com a text
 *    i, si tampoc n'hi ha, es considera una intenció no vàlida. **No** obrim mai el `Uri`
 *    ni en demanem permisos: evitem llegir en veu alta una ruta interna del dispositiu.
 *  - Es retorna `null` per a text nul, buit o format només per espais.
 *
 * La lògica de decisió viu a [extractFrom], una funció pura de `String?` que es pot
 * testejar amb JUnit pla sense Robolectric ni el framework instrumentat.
 */
object SharedTextExtractor {

    /** Longitud màxima que es passa al motor: evita saturar la cua amb documents enormes. */
    const val MAX_TEXT_LENGTH = 20_000

    /** Versió per a [Intent]: llegeix els extres de forma segura i delega la decisió. */
    fun extract(intent: Intent?): String? {
        if (intent == null) return null
        return extractFrom(
            action = intent.action,
            textExtra = readStringExtra(intent, Intent.EXTRA_TEXT),
            titleExtra = readStringExtra(intent, Intent.EXTRA_TITLE)
        )
    }

    /**
     * Nucli pur, sense dependència d'Android (testejable a JVM).
     *
     * @param action [Intent.action] rebuda.
     * @param textExtra valor de `EXTRA_TEXT` (pot ser un `Uri` convertit a text).
     * @param titleExtra valor de `EXTRA_TITLE`.
     */
    fun extractFrom(action: String?, textExtra: String?, titleExtra: String?): String? {
        if (action != Intent.ACTION_SEND) return null

        val candidate = when {
            textExtra.isNullOrBlank() -> titleExtra
            looksLikeFileUri(textExtra) -> titleExtra
            else -> textExtra
        }

        // Un Uri sense títol no és text llegible: ho tractem com a contingut invàlid.
        val cleaned = candidate?.trim()?.takeIf { it.isNotEmpty() && !looksLikeFileUri(it) }
            ?: return null

        return if (cleaned.length > MAX_TEXT_LENGTH) {
            cleaned.substring(0, MAX_TEXT_LENGTH)
        } else {
            cleaned
        }
    }

    /**
     * [Intent.getStringExtra] llança [ClassCastException] si l'extra és present però no és
     * un `String` (p. ex. un `Uri` o un `Spannable`); ho aïllem perquè una intenció
     * malformada no pugui fer caure l'aplicació.
     */
    private fun readStringExtra(intent: Intent, name: String): String? = try {
        intent.getStringExtra(name) ?: intent.getCharSequenceExtra(name)?.toString()
    } catch (t: Throwable) {
        null
    }

    private fun looksLikeFileUri(value: String): Boolean {
        val v = value.trim().lowercase()
        return v.startsWith("content://") ||
            v.startsWith("file://") ||
            v.startsWith("android.resource://")
    }
}
