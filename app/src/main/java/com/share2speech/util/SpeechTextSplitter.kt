package com.share2speech.util

/**
 * Divideix un text llarg en parts que el motor TextToSpeech pugui acceptar.
 *
 * Motiu: els motors de síntesi tenen un límit d'entrada per locució i, si se'l sobrepassa,
 * `speak()` retorna [android.speech.tts.TextToSpeech.ERROR] i el callback informa
 * `ERROR_INVALID_REQUEST` (-8). El límit exacte depèn del motor i no és consultable amb
 * l'SDK públic, així que es parteix amb un llindar conservador i s'afegeixen les parts a la
 * cua amb `QUEUE_ADD` (la primera amb `QUEUE_FLUSH`), cosa que manté l'ordre i evita
 * acumular locucions de peticions anteriors.
 *
 * Funció pura: testeable a JVM sense Android.
 */
object SpeechTextSplitter {

    /** Caràcters per locució quan no es coneix el límit del motor. */
    const val DEFAULT_LIMIT = 1_000

    /** Marcadors de frase: es prioritzen per no tallar una oració al mig. */
    private const val SENTENCE_MARKS = ".!?:;\n"

    /**
     * @param text text net (ja sense espais sobrants).
     * @param limit caràcters màxims per fragment.
     * @return llista no buida de fragments, en l'ordre original de lectura.
     */
    fun split(text: String, limit: Int = DEFAULT_LIMIT): List<String> {
        val safeLimit = if (limit > 10) limit else DEFAULT_LIMIT
        if (text.length <= safeLimit) return listOf(text)

        val parts = ArrayList<String>()
        var remaining = text
        while (remaining.length > safeLimit) {
            val cut = cutPoint(remaining, safeLimit)
            val part = remaining.substring(0, cut).trim()
            if (part.isNotEmpty()) parts += part
            remaining = remaining.substring(cut).trimStart()
            if (remaining.isEmpty()) break
        }
        if (remaining.isNotEmpty()) parts += remaining
        return if (parts.isEmpty()) listOf(text) else parts
    }

    /** Índex de tall (no inclusiu) dins del límit, triant el millor punt natural. */
    private fun cutPoint(text: String, limit: Int): Int {
        var cut = limit
        // No partir mai un parell de caràcters complementaris (emojis, alfabetos no BMP).
        if (Character.isHighSurrogate(text[cut])) cut--

        val window = text.substring(0, cut)
        val sentenceEnd = window.lastIndexOfAny(SENTENCE_MARKS)
        // Si la frase acaba molt d'hora, aprofitem més espai tallant per paraula.
        if (sentenceEnd in (cut / 3)..(cut - 1)) return sentenceEnd + 1

        val wordEnd = window.lastIndexOf(' ')
        if (wordEnd in (cut / 3)..(cut - 1)) return wordEnd + 1

        return cut
    }

    private fun String.lastIndexOfAny(chars: String): Int {
        for (i in indices.reversed()) if (chars.indexOf(this[i]) >= 0) return i
        return -1
    }
}
