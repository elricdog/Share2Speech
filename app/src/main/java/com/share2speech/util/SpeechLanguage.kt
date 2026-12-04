package com.share2speech.util

import java.util.Locale

/**
 * Mapa entre l'etiqueta d'idioma que tria l'usuari i els [Locale] que s'ofereixen al motor.
 *
 * És un objecte **pur** (sense dependències d'Android) perquè es pugui provar a la JVM sense
 * emulador. La UI en llegeix i en desa l'etiqueta; el motor en rep el [Locale] resultant.
 *
 * Convencions:
 *  - [AUTO_TAG] significa «deixa que decideixi la cadena de prioritats» (ca → es → en →
 *    idioma del dispositiu → anglès), que és el comportament històric de l'app.
 *  - Les etiquetes tenen forma BCP‑47 (`ca-ES`). La lectura tolera guions baixos i majúscules
 *    perquè l'usuari pot haver-les escrit a mà o vingudes d'una versió anterior.
 */
object SpeechLanguage {

    /** L'usuari no imposa idioma: s'usa la cadena de prioritats de l'app. */
    const val AUTO_TAG: String = "auto"

    /** Etiquetes que es mostren al selector, en l'ordre d'aparició. */
    val OPTION_TAGS: List<String> = listOf(AUTO_TAG, "ca-ES", "es-ES", "en-US")

    /** Cadena de prioritats quan l'usuari no tria res (invariant de projecte). */
    val FALLBACK_CHAIN: List<Locale> = listOf(
        Locale("ca", "ES"),
        Locale("es", "ES"),
        Locale("en", "US"),
        Locale.ENGLISH
    )

    fun isAuto(tag: String?): Boolean =
        tag.isNullOrBlank() || tag.trim().equals(AUTO_TAG, ignoreCase = true)

    /** [Locale] per a una etiqueta desada; `null` quan la tria és automàtica o invàlida. */
    fun localeForTag(tag: String?): Locale? {
        if (isAuto(tag)) return null
        val parts = tag!!.trim()
            .replace('_', '-')
            .split('-')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> null
            parts.size == 1 -> Locale(parts[0].lowercase(Locale.ROOT))
            else -> Locale(parts[0].lowercase(Locale.ROOT), parts[1].uppercase(Locale.ROOT))
        }
    }

    /** Etiqueta canònica d'un [Locale] del motor (`auto` si no n'hi ha). */
    fun tagForLocale(locale: Locale?): String = when {
        locale == null -> AUTO_TAG
        locale.country.isNullOrEmpty() -> locale.language
        else -> locale.language + "-" + locale.country
    }

    /**
     * Candidats d'idioma per inicialitzar o reconfigurar el motor: l'idioma triat primer i
     * després la cadena de prioritats habitual, amb l'idioma del dispositiu abans de
     * l'anglès genèric. Els duplicats es descarten conservant el primer.
     */
    fun candidates(preferredTag: String?, deviceLocale: Locale): List<Locale> {
        val preferred = localeForTag(preferredTag)
        val chain = listOfNotNull(preferred) +
            FALLBACK_CHAIN.take(3) +
            listOf(deviceLocale) +
            FALLBACK_CHAIN.takeLast(1)
        return chain.filter { it.language.isNotEmpty() }.distinctBy { it.toLanguageTag() }
    }

    /**
     * Di si l'idioma [applied] satisfà la tria [preferredTag]. Només es compara l'idioma
     * base, no el país: `ca` amb qualsevol regió satisfà la tria `ca-ES` (alguns motors
     * només exposen la variant regional).
     */
    fun matches(preferredTag: String?, applied: Locale?): Boolean {
        if (isAuto(preferredTag)) return true
        if (applied == null) return false
        val wanted = localeForTag(preferredTag) ?: return true
        return wanted.language.equals(applied.language, ignoreCase = true)
    }
}
