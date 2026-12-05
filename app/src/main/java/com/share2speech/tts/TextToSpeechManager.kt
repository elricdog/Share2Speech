package com.share2speech.tts

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.share2speech.util.SpeechLanguage
import com.share2speech.util.SpeechTextSplitter
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * Gestió robusta del motor natiu [TextToSpeech].
 *
 * Decisions de disseny (veure també AI_PROJECT_CONTEXT.md):
 *
 *  1. **Context d'aplicació.** El motor es crea amb `context.applicationContext` per no
 *     retenir l'`Activity` (fuita de memòria) i per poder sobreviure a reconstruccions
 *     curtes si en el futur es decideix pujar el cicle de vida a un servei.
 *
 *  2. **Callback només al fil principal.** Tant la inicialització com el progrés de la
 *     locució es reenvien sempre amb [Handler] al `Looper` principal, de manera que la UI
 *     es pot actualitzar sense comprovacions de fil. Això evita bloquejar el fil principal
 *     perquè mai no s'hi fa cap treball intensiu: només s'hi apliquen estats ja resolts.
 *
 *  3. **`alive` com a guardià del cicle de vida.** Tots els callbacks del framework
 *     (`OnInitListener`, `UtteranceProgressListener`) consulten [alive]. Quan
 *     [shutdown] es crida des de `onDestroy()`, qualsevol callback posterior del motor
 *     queda ignorat i no toca views destruïdes.
 *
 *  4. **Cua `QUEUE_FLUSH`.** Cada nova locució descarta la cua anterior, de manera que
 *     compartir text repetidament no acumula lectures pendents.
 *
 *  5. **Text pendent.** Si l'usuari (o una intenció ACTION_SEND) demana llegir abans que
 *     el motor estigui llest, el text es desa a [pendingText] i es dispara automàticament
 *     dins del callback d'inicialització: la lectura comença tan aviat com el motor està
 *     preparat, sense interacció addicional.
 *
 *  6. **Avaluació de memòria.** Es registra un [ComponentCallbacks2] amb el context
 *     d'aplicació per aturar la locució quan el sistema té pressió de memòria.
 *
 *  7. **Idioma elegible.** [applyPreferredLanguage] permet que l'usuari imposi un idioma
 *     (català, castellà, anglès) per sobre de la cadena de prioritats. La tria es fa
 *     efectiva immediatament si el motor ja està llest i, si no, a la inicialització. La
 *     responsabilitat de desar-la (SharedPreferences) és de la UI: el gestor no toca
 *     disc, cosa que el manté provable sense context d'Android.
 */
class TextToSpeechManager(
    context: Context,
    /**
     * Resol per on s'ha d'inicialitzar el motor. S'injecta (en lloc de llegir el
     * `Configuration` d'una `Activity`) perquè el gestor no depengui de la UI.
     */
    private val localeResolver: () -> Locale = { Locale.getDefault() },
    private val onStateChange: (EngineState) -> Unit = {},
    /** Etiqueta d'idioma desada per l'usuari ([SpeechLanguage.AUTO_TAG] = decideix l'app). */
    initialPreferredTag: String = SpeechLanguage.AUTO_TAG,
    /** Nom de veu desat per l'usuari (`null` = veu predeterminada del motor). */
    initialPreferredVoiceName: String? = null
) {

    /** Estat observable del motor, reflectit a la UI. */
    sealed class EngineState {
        object Initializing : EngineState()
        /** @param appliedLocale idioma realment aplicat pel motor. */
        data class Ready(val appliedLocale: Locale) : EngineState()
        /** Motor present però sense dades d'idioma: cal descarregar-les des dels ajustos. */
        data class MissingData(val tried: List<Locale>) : EngineState()
        object NotInstalled : EngineState()
        data class InitError(val code: Int) : EngineState()
        object Shutdown : EngineState()
    }

    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Observadors de la locució (per a la visualització d'onada i per aturar la captura
     * d'àudio quan acaba). S'invocen sempre al fil principal.
     */
    private val speakingListeners = mutableListOf<(Boolean) -> Unit>()

    /** Afegeix un observador de «està parlant». Es pot cridar abans d'inicialitzar. */
    fun addSpeakingListener(listener: (Boolean) -> Unit) {
        speakingListeners += listener
    }

    private fun publishSpeaking(speaking: Boolean) {
        if (!alive) return
        mainHandler.post {
            if (!alive) return@post
            speakingListeners.forEach {
                try {
                    it(speaking)
                } catch (t: Throwable) {
                    Log.w(TAG, "Un observador de locució ha fallat", t)
                }
            }
        }
    }

    private var tts: TextToSpeech? = null
    private var initialized = false
    private var shutdownCalled = false

    /** El motor pot estar llest però sense dades d'idioma descarregades. */
    private var engineUsable = false
    private var pendingText: String? = null
    private var appliedLocale: Locale? = null
    private var engineDetectedFlag: Boolean? = null

    private var speechRate: Float = DEFAULT_RATE
    private var speechPitch: Float = DEFAULT_PITCH

    /**
     * Caràcters màxims per locució. El límit real depèn del motor i no és consultable amb
     * l'SDK públic; per sobre, `speak()` falla amb `ERROR_INVALID_REQUEST`.
     */
    private val charsPerUtterance: Int = SpeechTextSplitter.DEFAULT_LIMIT

    private val utteranceIdGenerator = AtomicLong(0)

    /** Callbacks del framework: només s'apliquen si l'objecte segueix viu. */
    private val alive: Boolean get() = !shutdownCalled

    /**
     * Idiomes candidats, en ordre de prioritat: l'idioma triat per l'usuari (si n'hi ha) →
     * català → castellà → anglès → idioma del dispositiu → anglès genèric. Els duplicats es
     * descarten mantenint l'ordre.
     */
    private var candidateLocales: List<Locale> = buildCandidateLocales(initialPreferredTag)

    /** Etiqueta d'idioma en vigor ([SpeechLanguage.AUTO_TAG] si l'usuari no n'ha triat cap). */
    var preferredTag: String = initialPreferredTag
        private set

    /**
     * Nom de la veu triada per l'usuari (`null` = veu predeterminada del motor). Es
     * re-aplica després de cada canvi d'idioma i en la inicialització.
     */
    var preferredVoiceName: String? = initialPreferredVoiceName
        private set

    private fun buildCandidateLocales(tag: String): List<Locale> =
        SpeechLanguage.candidates(tag, localeResolver())

    /** S'emet només si el motor pot parlar (inicialitzat i amb dades d'idioma). */
    val isReady: Boolean get() = alive && initialized && engineUsable

    /**
     * `null` mentre el sistema no hagi respost a la inicialització; `false` només quan el
     * framework ha confirmat que no hi ha cap motor operatiu.
     */
    val engineDetected: Boolean? get() = engineDetectedFlag

    val currentLocale: Locale? get() = appliedLocale

    private val lowMemoryCallbacks = object : ComponentCallbacks2 {
        override fun onConfigurationChanged(newConfig: Configuration) = Unit
        override fun onLowMemory() = stop()
        override fun onTrimMemory(level: Int) {
            // Tots els nivells de TRIM_MEMORY_* de ComponentCallbacks2 estan deprecats a
            // l'API 35, així que no els comparem: qualsevol pressió de memòria (o el fet
            // de passar a segon pla) atura la locució, coherent amb MainActivity.onStop().
            Log.d(TAG, "onTrimMemory($level): s'atura la locució")
            stop()
        }
    }

    // ------------------------------------------------------------------
    // Cicle de vida
    // ------------------------------------------------------------------

    /**
     * Inicia la inicialització asíncrona del motor. És idempotent: cridar-la dues vegades
     * no crea dos motors.
     */
    fun initialize() {
        if (shutdownCalled || tts != null) return
        appContext.registerComponentCallbacks(lowMemoryCallbacks)
        try {
            // El primer candidat s'usa per crear el motor; la cadena de fallback es
            // resol dins del callback, on ja podem consultar isLanguageAvailable().
            tts = TextToSpeech(appContext, initListener, candidateLocales.first().language)
            publishState(EngineState.Initializing)
        } catch (t: Throwable) {
            // Sense <queries TTS_SERVICE>, sense espai d'emmagatzematge o amb el servei
            // deshabilitat per política, el constructor pot llançar.
            Log.e(TAG, "No s'ha pogut crear la instància de TextToSpeech", t)
            engineUsable = false
            engineDetectedFlag = false
            publishState(EngineState.NotInstalled)
        }
    }

    /**
     * Allibera tots els recursos. Després d'aquesta crida l'objecte no es pot reutilitzar
     * (cal crear-ne un de nou), igual que un `MediaPlayer` després de `release()`.
     */
    fun shutdown() {
        if (shutdownCalled) return
        shutdownCalled = true
        pendingText = null
        try {
            appContext.unregisterComponentCallbacks(lowMemoryCallbacks)
        } catch (t: Throwable) {
            Log.w(TAG, "No s'ha pogut desregistrar el callback de memòria", t)
        }
        val engine = tts
        tts = null
        initialized = false
        engineUsable = false
        mainHandler.removeCallbacksAndMessages(null)
        try {
            engine?.stop()
            engine?.shutdown()
        } catch (t: Throwable) {
            Log.w(TAG, "Error en alliberar TextToSpeech", t)
        }
        // S'emet directament (publishState ja no és vàlid perquè l'objecte és "mort").
        mainHandler.post { onStateChange(EngineState.Shutdown) }
    }

    // ------------------------------------------------------------------
    // Inicialització
    // ------------------------------------------------------------------

    private val initListener = TextToSpeech.OnInitListener { status ->
        if (!alive) return@OnInitListener // Activity destruïda durant l'arrencada
        mainHandler.post {
            if (!alive) return@post
            if (status != TextToSpeech.SUCCESS) {
                Log.e(TAG, "TextToSpeech.OnInitListener => ERROR ($status)")
                engineUsable = false
                engineDetectedFlag = status != TextToSpeech.ERROR_SERVICE
                pendingText = null
                publishState(
                    // ERROR_SERVICE = cap motor accessible (o invisible per package
                    // visibility); ERROR_NOT_INSTALLED_YET = motor sense dades.
                    if (status == TextToSpeech.ERROR_SERVICE) {
                        EngineState.NotInstalled
                    } else {
                        EngineState.InitError(status)
                    }
                )
                return@post
            }

            applyLocaleResult(resolveLocale(), drainPendingText = true)
        }
    }

    /**
     * Converteix el resultat de [resolveLocale] en estat observable.
     *
     * @param drainPendingText `true` només des del callback d'inicialització: és el punt on
     * una locució en cua (p. ex. un text compartit que ha arribat abans que el motor) ha de
     * començar sola.
     * @return l'idioma operatiu, o `null` si el motor no pot parlar.
     */
    private fun applyLocaleResult(result: LocaleResult, drainPendingText: Boolean): Locale? {
        val locale = result.locale
        if (locale == null) {
            engineUsable = false
            engineDetectedFlag = true
            // Res a llegir més tard: sense idioma no hi ha locució possible.
            pendingText = null
            Log.e(TAG, "Cap idioma acceptable (status=${result.status}) per a $candidateLocales")
            publishState(EngineState.MissingData(candidateLocales))
            return null
        }

        if (result.status == TextToSpeech.LANG_MISSING_DATA) {
            // Idioma triat però sense paquets de veu: cal descarregar-los.
            engineUsable = false
            engineDetectedFlag = true
            appliedLocale = locale
            pendingText = null
            requestVoiceDataDownload(locale)
            publishState(EngineState.MissingData(listOf(locale)))
            return null
        }

        initialized = true
        engineUsable = true
        engineDetectedFlag = true
        appliedLocale = locale
        applySpeechParams()
        if (!preferredVoiceName.isNullOrBlank()) applyVoiceByName(preferredVoiceName)
        installProgressListener()
        publishState(EngineState.Ready(locale))
        if (drainPendingText) {
            // La lectura comença tan aviat com el motor està preparat.
            pendingText?.let { text ->
                pendingText = null
                speak(text)
            }
        }
        return locale
    }

    /**
     * Canvia l'idioma preferit (el selector de la UI) i el torna a aplicar de seguida si el
     * motor ja era operatiu. Si encara s'està inicialitzant, la tria queda desada i la
     * inicialització en curs ja la farà servir: [pendingText] no es toca, així es conserva
     * la lectura automàtica del text compartit.
     *
     * @return l'idioma realment aplicat. Si és `null` o no correspon a [tag] (veure
     * [SpeechLanguage.matches]), el motor ha caigut al següent candidat disponible.
     */
    fun applyPreferredLanguage(tag: String): Locale? {
        preferredTag = tag
        candidateLocales = buildCandidateLocales(tag)

        if (tts == null) return null
        if (engineDetectedFlag == null) {
            Log.d(TAG, "Idioma preferit $tag aplicat quan acabi la inicialització")
            return null
        }
        // Una locució en curs no pot canviar de veu a mitja frase: primer s'atura.
        stop()
        val result = applyLocaleResult(resolveLocale(), drainPendingText = false)
        // La veu triada per l'usuari es torna a aplicar després del canvi d'idioma: si
        // existeix per al nou idioma, s'aplica; si no, queda la predeterminada.
        if (result != null && !preferredVoiceName.isNullOrBlank()) {
            applyVoiceByName(preferredVoiceName)
        }
        return result
    }

    /**
     * Desa la tria de veu de l'usuari i l'aplica de seguida.
     *
     * @return `true` si la veu s'ha aplicat o el motor encara inicialitza (la tria
     * s'aplicarà a la inicialització); `false` si el motor no pot parlar.
     */
    fun applyPreferredVoice(name: String?): Boolean {
        preferredVoiceName = name?.takeIf { it.isNotBlank() }
        if (tts == null) return true // s'aplicarà a la inicialització
        if (engineDetectedFlag == null) return true
        if (!engineUsable) return false
        stop()
        return if (preferredVoiceName == null) applyDefaultVoice()
        else applyVoiceByName(preferredVoiceName)
    }

    /**
     * Recorre [candidateLocales] i retorna el primer idioma acceptat pel motor.
     *
     * Cal anar més enllà de `isLanguageAvailable()` perquè alguns motors responen
     * `LANG_AVAILABLE` per a `ca-ES` però només ofereixen veus `es-ES`; per això es
     * compara també l'idioma base (`language`) de les veus reals disponibles
     * ([TextToSpeech.getAvailableLanguages]), i s'accepta un fallback del mateix idioma
     * amb un altre país (p. ex. `ca` amb qualsevol regió).
     */
    private fun resolveLocale(): LocaleResult {
        val engine = tts ?: return LocaleResult(null, TextToSpeech.ERROR)
        val available: Set<Locale> = try {
            engine.availableLanguages ?: emptySet()
        } catch (t: Throwable) {
            Log.w(TAG, "getAvailableLanguages() no disponible", t)
            emptySet()
        }

        for (candidate in candidateLocales) {
            val status = try {
                engine.isLanguageAvailable(candidate)
            } catch (t: Throwable) {
                Log.w(TAG, "isLanguageAvailable($candidate) ha fallat", t)
                TextToSpeech.LANG_NOT_SUPPORTED
            }

            val accepted = when (status) {
                TextToSpeech.LANG_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_AVAILABLE,
                TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> true

                TextToSpeech.LANG_MISSING_DATA -> true // es notificarà i es descarregarà

                else -> {
                    // El motor no accepta el candidat exacte, però sí una veu del mateix
                    // idioma base: fem servir aquesta veu (exigència "idioma segons la
                    // configuració disponible del dispositiu").
                    val fallback = available.firstOrNull {
                        it.language.equals(candidate.language, ignoreCase = true)
                    }
                    if (fallback != null) {
                        val applied = trySetLocale(fallback)
                        applied >= TextToSpeech.LANG_AVAILABLE
                    } else {
                        false
                    }
                }
            }

            if (accepted) {
                val applied = trySetLocale(candidate)
                if (applied >= TextToSpeech.LANG_AVAILABLE ||
                    applied == TextToSpeech.LANG_MISSING_DATA
                ) {
                    return LocaleResult(candidate, applied)
                }
            }
        }
        return LocaleResult(null, TextToSpeech.LANG_NOT_SUPPORTED)
    }

    private fun trySetLocale(locale: Locale): Int = try {
        tts?.setLanguage(locale) ?: TextToSpeech.ERROR
    } catch (t: Throwable) {
        Log.w(TAG, "setLanguage($locale) ha fallat", t)
        TextToSpeech.ERROR
    }

    private fun requestVoiceDataDownload(locale: Locale) {
        try {
            appContext.startActivity(
                android.content.Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (t: Throwable) {
            // Alguns motors no gestionen aquesta acció: ho registrem però no fem fallar l'app.
            Log.w(TAG, "ACTION_INSTALL_TTS_DATA no atès per a $locale", t)
        }
    }

    private fun installProgressListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                publishSpeaking(true)
            }

            override fun onDone(utteranceId: String?) {
                publishSpeaking(false)
                if (alive) mainHandler.post { if (alive) onStateChange(currentUiState()) }
            }

            @Deprecated("Implementat per compatibilitat amb motors antics")
            override fun onError(utteranceId: String?) {
                publishSpeaking(false)
                if (alive) mainHandler.post { if (alive) onStateChange(currentUiState()) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.e(TAG, "Error de síntesi ($errorCode) en $utteranceId")
                publishSpeaking(false)
                if (alive) mainHandler.post { if (alive) onStateChange(currentUiState()) }
            }
        })
    }

    // ------------------------------------------------------------------
    // Paràmetres de veu
    // ------------------------------------------------------------------

    /** Velocitat de lectura (1.0 = normal). Rang recomanat: 0.5 – 2.0. */
    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(MIN_RATE, MAX_RATE)
        if (isReady) applySpeechParams()
    }

    /** To de la veu (1.0 = normal). Rang: 0.0 – 2.0. */
    fun setSpeechPitch(pitch: Float) {
        speechPitch = pitch.coerceIn(MIN_PITCH, MAX_PITCH)
        if (isReady) applySpeechParams()
    }

    fun currentSpeechRate(): Float = speechRate

    fun currentSpeechPitch(): Float = speechPitch

    private fun applySpeechParams() {
        try {
            tts?.setSpeechRate(speechRate)
            tts?.setPitch(speechPitch)
        } catch (t: Throwable) {
            Log.w(TAG, "No s'han pogut aplicar velocitat/to", t)
        }
    }

    // ------------------------------------------------------------------
    // Locució
    // ------------------------------------------------------------------

    /**
     * Demana al motor que llegeixi [text].
     *
     * - Si el text és nul o buit, no fa res i retorna `false`.
     * - Si el motor encara s'està inicialitzant, el text queda en cua i es llegirà
     *   automàticament quan estigui llest (retorna `true`).
     * - Utilitza [TextToSpeech.QUEUE_FLUSH] per descartar qualsevol locució anterior; si el
     *   text sobrepassa [charsPerUtterance], la primera part fa `QUEUE_FLUSH` i la resta
     *   s'encadenen amb [TextToSpeech.QUEUE_ADD] (manté l'ordre i no acumula peticions
     *   antigues).
     *
     * @return `true` si la petició s'ha acceptat (immmediatament o en cua).
     */
    fun speak(text: String?): Boolean {
        val clean = text?.trim()
        if (clean.isNullOrEmpty()) return false

        if (!alive) return false

        val engine = tts ?: run {
            Log.w(TAG, "speak() abans de initialize()")
            return false
        }

        if (!isReady) {
            // Cas normal: la compartició arriba abans que el framework hagi respost a la
            // inicialització (engineDetectedFlag == null). El text S'ENCOLA perquè es llegeixi
            // tot just el motor quedi llest: és la invariant de lectura automàtica.
            if (engineDetectedFlag == null) {
                pendingText = clean
                Log.d(TAG, "Motor en inicialització: ${clean.length} caràcters en cua")
                return true
            }
            // El motor ja s'ha identificat i no pot parlar (absent o sense dades d'idioma):
            // encolar no serviria de res i amagaria l'avís a l'usuari.
            Log.w(TAG, "Motor no operatiu: ${clean.length} caràcters descartats")
            return false
        }

        return try {
            engine.stop() // redundant amb QUEUE_FLUSH, però garanteix silenci immediat
            val params = Bundle().apply {
                // El motor gestiona l'ús de l'àudio; no demanem AudioFocus perquè la
                // síntesi es degrada correctament quan hi ha música en curs.
                putInt(
                    TextToSpeech.Engine.KEY_PARAM_STREAM,
                    android.media.AudioManager.STREAM_MUSIC
                )
            }
            val utteranceId = "s2s-${utteranceIdGenerator.incrementAndGet()}"

            // Els motors rebutgen entrades per sobre del seu límit (ERROR_INVALID_REQUEST),
            // així que un text llarg es divideix en locucions encadenades.
            val parts = SpeechTextSplitter.split(clean, charsPerUtterance)
            var accepted = true
            parts.forEachIndexed { index, part ->
                val mode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val result = engine.speak(part, mode, params, utteranceId)
                if (result != TextToSpeech.SUCCESS) {
                    Log.e(TAG, "speak() part ${index + 1}/${parts.size} => $result")
                    if (index == 0) accepted = false
                }
            }
            if (parts.size > 1) {
                Log.d(TAG, "Text de ${clean.length} caràcters dividit en ${parts.size} locucions")
            }
            accepted
        } catch (t: Throwable) {
            Log.e(TAG, "Excepció en parlar", t)
            false
        }
    }

    /**
     * Veu instal·lada al dispositiu per al motor actual.
     *
     * @param name identificador de la veu (per guardar la tria a SharedPreferences).
     * @param locale idioma de la veu.
     * @param isDefault la veu és la predeterminada del motor per a aquest idioma.
     */
    data class VoiceOption(val name: String, val locale: Locale, val isDefault: Boolean)

    /**
     * Llista de veus disponibles del motor, ordenades per idioma i després per nom.
     * Retorna una llista buida si el motor encara no està llest.
     */
    fun availableVoices(): List<VoiceOption> {
        val engine = tts ?: return emptyList()
        if (!engineUsable) return emptyList()
        return try {
            val defaultVoice = engine.voices?.firstOrNull { it.isNetworkConnectionRequired().not() }
            engine.voices
                ?.map { voice ->
                    VoiceOption(
                        name = voice.name ?: "",
                        locale = voice.locale ?: appliedLocale ?: Locale.getDefault(),
                        isDefault = defaultVoice != null && voice.name == defaultVoice.name
                    )
                }
                ?.sortedWith(compareBy({ it.locale.toLanguageTag() }, { it.name }))
                ?: emptyList()
        } catch (t: Throwable) {
            Log.w(TAG, "getVoices() no disponible", t)
            emptyList()
        }
    }

    /**
     * Aplica una veu concreta (la tria de l'usuari). Si [name] és buit o la veu no
     * existeix, torna a la veu predeterminada del motor.
     *
     * @return `true` si la veu s'ha aplicat (o hi ha una de predeterminada).
     */
    fun applyVoiceByName(name: String?): Boolean {
        val engine = tts ?: return false
        if (!engineUsable) return false
        if (name.isNullOrBlank()) return applyDefaultVoice()
        return try {
            val voice = engine.voices?.firstOrNull { it.name == name }
            if (voice == null) {
                Log.w(TAG, "La veu '$name' ja no existeix: es torna a la predeterminada")
                applyDefaultVoice()
            } else {
                engine.setVoice(voice) == TextToSpeech.SUCCESS
            }
        } catch (t: Throwable) {
            Log.w(TAG, "setVoice($name) ha fallat", t)
            false
        }
    }

    private fun applyDefaultVoice(): Boolean {
        val engine = tts ?: return false
        return try {
            // El motor no exposa «quina és la veu predeterminada»; triem la primera veu
            // sense dependència de xarxa, que és la que el motor usa per defecte.
            engine.voices
                ?.firstOrNull { !it.isNetworkConnectionRequired }
                ?.let { engine.setVoice(it) == TextToSpeech.SUCCESS }
                ?: false
        } catch (t: Throwable) {
            Log.w(TAG, "applyDefaultVoice() ha fallat", t)
            false
        }
    }

    /** Atura la locució actual i buida la cua. */
    fun stop() {
        pendingText = null
        try {
            tts?.stop()
        } catch (t: Throwable) {
            Log.w(TAG, "Error en aturar", t)
        }
        publishSpeaking(false)
    }

    val isSpeaking: Boolean
        get() = try {
            tts?.isSpeaking == true
        } catch (t: Throwable) {
            false
        }

    // ------------------------------------------------------------------
    // Utilitats
    // ------------------------------------------------------------------

    private fun currentUiState(): EngineState =
        appliedLocale?.let { EngineState.Ready(it) } ?: EngineState.Initializing

    private fun publishState(state: EngineState) {
        if (!alive) return
        mainHandler.post { if (alive) onStateChange(state) }
    }

    private data class LocaleResult(val locale: Locale?, val status: Int)

    companion object {
        private const val TAG = "TtsManager"

        const val DEFAULT_RATE = 1.0f
        const val DEFAULT_PITCH = 1.0f

        const val MIN_RATE = 0.5f
        const val MAX_RATE = 2.0f
        const val MIN_PITCH = 0.0f
        const val MAX_PITCH = 2.0f
    }
}
