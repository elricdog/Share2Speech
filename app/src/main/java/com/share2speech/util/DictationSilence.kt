package com.share2speech.util

/**
 * Política de aturada automàtica de la dictació per silenci.
 *
 * Objecte **pur** (cap API d'Android) perquè sigui testejable a la JVM (veure
 * `DictationSilenceTest`). La dictació del micròfon acaba sola quan, després del darrer
 * senyal de veu, passa més silenci del que és raonable per a un final de frase: així
 * l'app no deixa el micròfon obert indefinidament després d'una conversa.
 *
 * Hi ha dos senyals de «activitat de veu»:
 *  - el reconeixement ha produit paraules (hypothesis no buida), i
 *  - el nivell RMS del bloc superà [SILENCE_LEVEL] (veus molt fluixes que el model
 *    encara no transcriu però que no són silenci).
 */
class DictationSilence(
    private val clock: () -> Long,
    private val autoStopMs: Long = AUTO_STOP_MS
) {

    private var lastSpeechMs: Long = clock()

    /**
     * Registra un bloc de veu. [level] és el RMS 0..1 del bloc i [hasWords] indica si el
     * reconeixement té hipòtesi (parcial o final) no buida.
     *
     * @return `true` si des d'ara la dictació s'ha d'aturar (silenci prolongat).
     */
    fun onFrame(level: Double, hasWords: Boolean): Boolean {
        val now = clock()
        if (hasWords || level >= SILENCE_LEVEL) lastSpeechMs = now
        return now - lastSpeechMs >= autoStopMs
    }

    /** Reinicia la referència de temps (nova sessió de dictació). */
    fun reset() {
        lastSpeechMs = clock()
    }

    companion object {
        /** RMS per sobre del qual considerem que hi ha veu (no silenci de fons). */
        const val SILENCE_LEVEL = 0.012

        /** Silenci continu (sense veu) que atura la dictació: 3 segons. */
        const val AUTO_STOP_MS = 3_000L
    }
}