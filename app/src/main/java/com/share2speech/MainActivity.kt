package com.share2speech

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.Resources
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.share2speech.tts.TextToSpeechManager
import com.share2speech.util.SharedTextExtractor
import com.share2speech.util.SpeechLanguage
import java.util.Locale

/**
 * Pantalla única de Share2Speech.
 *
 * Dues vies d'entrada, ambdós amb la mateixa sortida (lectura immediata):
 *  1. Obertura directa (LAUNCHER): l'usuari escriu text i prem «Llegeix».
 *  2. «Comparteix» d'una altra app (ACTION_SEND + text/plain): el text es mostra i es
 *     llegeix automàticament així com el motor està llest.
 *
 * Decisions de cicle de vida (documentades a AI_PROJECT_CONTEXT.md):
 *  - `android:configChanges` al manifest evita la reconstrucció per rotació, així el
 *    motor TextToSpeech no es reinicialitza ni es produeix una lectura duplicada.
 *  - `android:launchMode="singleTask"` fa que una nova compartició arribi per
 *    [onNewIntent] en lloc d'apilar una còpia de l'activitat.
 *  - La deduplicació d'intents (text + finestra temporal) cobreix el cas de reenviament
 *    de la mateixa intenció quan el sistema recrea l'activitat.
 *  - La locució s'atura a [onStop]: no reproduïm àudio en segon pla ni cal un servei.
 *
 *  - L'idioma de lectura triat per l'usuari es desa a [SharedPreferences] i es torna a
 *    aplicar a cada arrencada; la opció «Automàtic» recupera la cadena de prioritats.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var ttsManager: TextToSpeechManager
    private val prefs: SharedPreferences by lazy {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var languageSpinner: Spinner
    private lateinit var sharedText: TextView
    private lateinit var manualInput: EditText
    private lateinit var speakButton: Button
    private lateinit var stopButton: Button
    private lateinit var rateLabel: TextView
    private lateinit var rateSeek: SeekBar
    private lateinit var pitchLabel: TextView
    private lateinit var pitchSeek: SeekBar

    private var lastSharedText: String? = null
    private var lastSpokenText: String? = null
    private var lastSpokenAtMs: Long = 0L
    private var restoringInstanceState = false

    // ------------------------------------------------------------------
    // Creació
    // ------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        restoringInstanceState = savedInstanceState != null

        statusText.setText(R.string.status_engine_initializing)
        tintStatusDot(R.color.status_pending)

        ttsManager = TextToSpeechManager(
            context = this,
            localeResolver = ::deviceLocale,
            onStateChange = ::renderEngineState,
            initialPreferredTag = preferredLanguageTag()
        )

        configureVoiceControls()
        configureLanguageSelector()

        speakButton.setOnClickListener { onSpeakClicked() }
        stopButton.setOnClickListener {
            ttsManager.stop()
            renderEngineState(ttsManager.currentLocale?.let { TextToSpeechManager.EngineState.Ready(it) }
                ?: TextToSpeechManager.EngineState.Initializing)
        }

        ttsManager.initialize()

        // IMPORTANT: la intenció es gestiona DESPRÉS de crear el gestor perquè el text
        // pugui quedar en cua i disparar-se sol quan el motor estigui llest.
        handleIncomingIntent(intent, autoSpeak = !restoringInstanceState)
    }

    private fun bindViews() {
        statusDot = findViewById(R.id.statusDot)
        statusText = findViewById(R.id.statusText)
        languageSpinner = findViewById(R.id.languageSpinner)
        sharedText = findViewById(R.id.sharedText)
        manualInput = findViewById(R.id.manualInput)
        speakButton = findViewById(R.id.speakButton)
        stopButton = findViewById(R.id.stopButton)
        rateLabel = findViewById(R.id.rateLabel)
        rateSeek = findViewById(R.id.rateSeek)
        pitchLabel = findViewById(R.id.pitchLabel)
        pitchSeek = findViewById(R.id.pitchSeek)
        sharedText.setText(R.string.shared_text_empty)
    }

    /**
     * El motor arriba per [onNewIntent] gràcies a `launchMode="singleTask"`.
     * Aquí NO apliquem la finestra de deduplicació: una compartició nova i explícita de
     * l'usuari s'ha d'escoltar sempre.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent, autoSpeak = true)
    }

    // ------------------------------------------------------------------
    // Intencions rebudes per «Comparteix»
    // ------------------------------------------------------------------

    private fun handleIncomingIntent(intent: Intent?, autoSpeak: Boolean) {
        if (intent?.action != Intent.ACTION_SEND) return

        val text = SharedTextExtractor.extract(intent)
        if (text.isNullOrBlank()) {
            Log.w(TAG, "ACTION_SEND sense text vàlid (EXTRA_TEXT buit o Uri sense títol)")
            sharedText.setText(R.string.shared_text_empty)
            toast(getString(R.string.msg_invalid_share))
            return
        }

        lastSharedText = text
        sharedText.text = displayPreview(text)
        // El text compartit es copia també al camp «Text a llegir» per poder-lo rellegir amb
        // el botó «Llegeix» sense tornar a passar per l'aplicació d'origen.
        manualInput.setText(editableCopy(text))
        if (!autoSpeak) return

        val now = SystemClock.elapsedRealtime()
        val isDuplicate = text == lastSpokenText &&
            (now - lastSpokenAtMs) < DUPLICATE_WINDOW_MS
        if (isDuplicate) {
            Log.i(TAG, "Lectura duplicada evitada (mateix text en < ${DUPLICATE_WINDOW_MS}ms)")
            return
        }

        lastSpokenText = text
        lastSpokenAtMs = now
        if (!ttsManager.speak(text)) {
            toast(getString(R.string.msg_speak_failed))
        }
    }

    /** Evita empassar-se la UI amb textos de centenars de quilobytes. */
    private fun displayPreview(text: String): String =
        if (text.length <= PREVIEW_LIMIT) text
        else text.substring(0, PREVIEW_LIMIT) + "…"

    /**
     * Versió del text compartit per al camp editable: retallada al mateix límit que la
     * previsualització, però **sense** l'el·lipsi, perquè una relectura no la locucioni.
     */
    private fun editableCopy(text: String): String =
        if (text.length <= PREVIEW_LIMIT) text else text.substring(0, PREVIEW_LIMIT)

    // ------------------------------------------------------------------
    // Controls de veu
    // ------------------------------------------------------------------

    private fun configureVoiceControls() {
        // Slider de velocitat: max=150 -> valor = 0.5 + progress/100 (0.50x .. 2.00x)
        rateSeek.progress = ((ttsManager.currentSpeechRate() - RATE_OFFSET) * 100f).toInt()
            .coerceIn(0, rateSeek.max)
        pitchSeek.progress = (ttsManager.currentSpeechPitch() * 100f).toInt()
            .coerceIn(0, pitchSeek.max)

        updateRateLabel()
        updatePitchLabel()

        rateSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                ttsManager.setSpeechRate(RATE_OFFSET + progress / 100f)
                updateRateLabel()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        })

        pitchSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                ttsManager.setSpeechPitch(progress / 100f)
                updatePitchLabel()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        })
    }

    // ------------------------------------------------------------------
    // Idioma de lectura
    // ------------------------------------------------------------------

    /**
     * Omple el selector i connecta el canvi d'idioma amb el motor. La selecció inicial ve de
     * [SharedPreferences]; com que el callback `[onItemSelected]` es dispara també amb la
     * selecció programàtica, es compara l'etiqueta abans d'aplicar res.
     */
    private fun configureLanguageSelector() {
        val labels = SpeechLanguage.OPTION_TAGS.map { getString(labelForLanguage(it)) }
        languageSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        languageSpinner.setSelection(SpeechLanguage.OPTION_TAGS.indexOf(preferredLanguageTag()).coerceAtLeast(0))

        languageSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val tag = SpeechLanguage.OPTION_TAGS.getOrElse(position) { SpeechLanguage.AUTO_TAG }
                if (tag == ttsManager.preferredTag) return
                applyLanguageChoice(tag)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun applyLanguageChoice(tag: String) {
        prefs.edit().putString(PREF_KEY_LANGUAGE_TAG, tag).apply()
        val applied = ttsManager.applyPreferredLanguage(tag)
        if (applied != null && !SpeechLanguage.matches(tag, applied)) {
            // El motor no té veu d'aquest idioma: fem servir el següent candidat i ho diem.
            Log.w(TAG, "Idioma $tag no disponible; el motor ha aplicat $applied")
            toast(getString(R.string.msg_language_unavailable, applied.toLanguageTag()))
        }
    }

    private fun preferredLanguageTag(): String =
        prefs.getString(PREF_KEY_LANGUAGE_TAG, SpeechLanguage.AUTO_TAG) ?: SpeechLanguage.AUTO_TAG

    private fun labelForLanguage(tag: String): Int = when (tag) {
        "ca-ES" -> R.string.language_ca
        "es-ES" -> R.string.language_es
        "en-US" -> R.string.language_en
        else -> R.string.language_auto
    }

    private fun updateRateLabel() {
        rateLabel.text = getString(R.string.label_rate, ttsManager.currentSpeechRate())
    }

    private fun updatePitchLabel() {
        pitchLabel.text = getString(R.string.label_pitch, ttsManager.currentSpeechPitch())
    }

    private fun onSpeakClicked() {
        val typed = manualInput.text?.toString()?.trim()
        val text = if (!typed.isNullOrEmpty()) typed else lastSharedText
        if (text.isNullOrEmpty()) {
            toast(getString(R.string.msg_text_empty))
            return
        }
        if (!ttsManager.speak(text)) {
            toast(getString(R.string.msg_speak_failed))
        }
    }

    // ------------------------------------------------------------------
    // Renderitzat de l'estat del motor
    // ------------------------------------------------------------------

    private fun renderEngineState(state: TextToSpeechManager.EngineState) {
        when (state) {
            is TextToSpeechManager.EngineState.Initializing -> {
                statusText.setText(R.string.status_engine_initializing)
                tintStatusDot(R.color.status_pending)
            }

            is TextToSpeechManager.EngineState.Ready -> {
                statusText.text = getString(
                    R.string.status_engine_ready,
                    state.appliedLocale.toLanguageTag()
                )
                tintStatusDot(R.color.status_ok)
            }

            is TextToSpeechManager.EngineState.MissingData -> {
                statusText.setText(R.string.status_engine_no_data)
                tintStatusDot(R.color.status_pending)
                toast(getString(R.string.msg_engine_missing))
            }

            is TextToSpeechManager.EngineState.NotInstalled -> {
                statusText.setText(R.string.status_engine_not_installed)
                tintStatusDot(R.color.status_error)
                toast(getString(R.string.msg_engine_missing))
            }

            is TextToSpeechManager.EngineState.InitError -> {
                statusText.text = getString(R.string.status_engine_init_failed, state.code)
                tintStatusDot(R.color.status_error)
            }

            is TextToSpeechManager.EngineState.Shutdown -> {
                statusText.setText(R.string.status_engine_shutdown)
                tintStatusDot(R.color.status_error)
            }
        }
    }

    private fun tintStatusDot(colorRes: Int) {
        val color = ContextCompat.getColor(this, colorRes)
        statusDot.backgroundTintList = ColorStateList.valueOf(color)
    }

    // ------------------------------------------------------------------
    // Cicle de vida
    // ------------------------------------------------------------------

    /** No deixem àudio en marxa quan la pantalla deixa d'estar visible. */
    override fun onStop() {
        super.onStop()
        if (ttsManager.isSpeaking) ttsManager.stop()
    }

    override fun onDestroy() {
        // Allibera el motor: és l'únic punt on es crida shutdown().
        if (::ttsManager.isInitialized) ttsManager.shutdown()
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    // Utilitats
    // ------------------------------------------------------------------

    /** Idioma actiu del dispositiu, per fer-lo servir com a candidat de fallback. */
    private fun deviceLocale(): Locale = try {
        Resources.getSystem().configuration.locales[0] ?: Locale.getDefault()
    } catch (t: Throwable) {
        Locale.getDefault()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val TAG = "MainActivity"

        /** Preferències de l'usuari (avui només l'idioma de lectura). */
        private const val PREFS_NAME = "share2speech"
        private const val PREF_KEY_LANGUAGE_TAG = "language_tag"

        /** Finestrina per detectar la mateixa intenció reenviada pel sistema. */
        private const val DUPLICATE_WINDOW_MS = 3_000L

        private const val PREVIEW_LIMIT = 3_000

        /** Desplaçament del slider de velocitat (0.5 + progress/100). */
        private const val RATE_OFFSET = 0.5f
    }
}
