package com.share2speech.util

/**
 * Unió de fragments de transcripció.
 *
 * Objecte **pur** perquè la regla «dues frases separades s'acumulen, no es substitueixen»
 * sigui testejable a la JVM (veure `TranscriptJoinerTest`). El dictat emet fragments
 * tancats (un per pausa); la transcripció acumulada los va sumant amb un espai.
 */
object TranscriptJoiner {

    /**
     * Uneix [fragment] al text ja confirmat [confirmed]. Qualsevol dels dos pot ser buit:
     * en cas de fragment buit es torna l'altre tal qual (sense espais sobirans).
     */
    fun join(confirmed: String, fragment: String): String {
        val head = confirmed.trim()
        val tail = fragment.trim()
        return when {
            head.isEmpty() -> tail
            tail.isEmpty() -> head
            else -> "$head $tail"
        }
    }
}