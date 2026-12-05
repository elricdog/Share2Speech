package com.share2speech

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.content.res.Resources
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.slider.Slider
import com.google.android.material.tabs.TabLayout
import com.share2speech.stt.OnDeviceTranscriber
import com.share2speech.stt.VoskModelDownloader
import com.share2speech.tts.AudioCaptureService
import com.share2speech.tts.TextToSpeechManager
import com.share2speech.ui.WaveformView
import com.share2speech.util.SharedTextExtractor
import com.share2speech.util.SpeechLanguage
import com.share2speech.util.TranscriptJoiner
import java.io.File
import java.util.Locale

/**
 * Pantalla única de Share2Speech amb dues pestanyes (v2.0.0):
 *
 *  1. **Text → veu**: rep text per «Comparteix» (ACTION_SEND + text/plain) i el llegeix
 *     en veu alta amb el motor natiu. Incorpora onada de visualització, selector d'idioma,
 *     selector de veu i exportació de la locució com a WAV.
 *  2. **Veu → text**: transcriu àudio al dispositiu amb Vosk (model petit de català).
 *     Rep àudio per «Comparteix» (ACTION_SEND amb mimetype d'àudio), permet dictar amb
 *     el micròfon o triar un fitxer.
 *
 * Decisions de cicle de vida (documentades a AI_PROJECT_CONTEXT.md):
 *  - `android:configChanges` al manifest evita la reconstrucció per rotació, així el
 *    motor TextToSpeech no es reinicialitza ni es produeix una lectura duplicada.
 *  - `android:launchMode="singleTask"` fa que una nova compartició arribi per
 *    [onNewIntent] en lloc d'apilar una còpia de l'activitat.
 *  - La deduplicació d'intents (text + finestra temporal) cobreix el cas de reenviament
 *    de la mateixa intenció quan el sistema recrea l'activitat.
 *  - La locució s'atura a [onStop]: no reproduïm àudio en segon pla.
 *  - L'idioma i la veu de lectura es desen a [SharedPreferences] i es tornen a aplicar a
 *    cada arrencada; la opció «Automàtic» recupera la cadena de prioritats.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var ttsManager: TextToSpeechManager
    private lateinit var transcriber: OnDeviceTranscriber
    private val prefs: SharedPreferences by lazy {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    // ---- Pestanya text → veu ----
    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var waveView: WaveformView
    private lateinit var languageSpinner: Spinner
    private lateinit var voiceSpinner: Spinner
    private lateinit var sharedText: TextView
    private lateinit var manualInput: EditText
    private lateinit var speakButton: MaterialButton
    private lateinit var stopButton: MaterialButton
    private lateinit var exportAudioButton: MaterialButton
    private lateinit var rateLabel: TextView
    private lateinit var rateSeek: Slider
    private lateinit var pitchLabel: TextView
    private lateinit var pitchSeek: Slider

    // ---- Pestanya veu → text ----
    private lateinit var sttModelStatus: TextView
    private lateinit var sttModelProgress: LinearProgressIndicator
    private lateinit var sttDownloadButton: MaterialButton
    private lateinit var sttWaveView: WaveformView
    private lateinit var sttListeningHint: TextView
    private lateinit var sttMicButton: MaterialButton
    private lateinit var sttPickFileButton: MaterialButton
    private lateinit var sttTranscript: TextView
    private lateinit var sttCopyButton: MaterialButton
    private lateinit var sttShareButton: MaterialButton
    private lateinit var sttReadButton: MaterialButton
    private lateinit var sttClearButton: MaterialButton

    private var lastSharedText: String? = null
    private var lastSpokenText: String? = null
    private var lastSpokenAtMs: Long = 0L
    private var restoringInstanceState = false

    /** Text transcrit actual (buit si encara no n'hi ha). */
    private var transcript = ""

    /** true mentre la captura d'àudio (exportació) està en marxa. */
    private var capturing = false

    // ------------------------------------------------------------------
    // Registradors d'resultats d'activitat
    // ------------------------------------------------------------------

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startDictation()
        else toast(getString(R.string.msg_stt_mic_unavailable))
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Si es denega, la captura continua; només no es veu la notificació. */
        launchMediaProjection()
    }

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK || result.data == null) {
            toast(getString(R.string.msg_export_failed))
            return@registerForActivityResult
        }
        val fileName = "share2speech-" + System.currentTimeMillis() + ".wav"
        capturing = true
        AudioCaptureService.startCapture(this, result.resultCode, result.data!!, fileName)
        // La locució comença quan la captura ja està en marxa.
        val text = currentTextToRead()
        if (text != null && ttsManager.speak(text)) {
            toast(getString(R.string.msg_export_started))
        } else {
            capturing = false
            AudioCaptureService.stopCapture(this)
            toast(getString(R.string.msg_speak_failed))
        }
    }

    private val audioPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) transcribeUri(uri)
    }

    /** Receptor del resultat de la captura d'àudio (emis per AudioCaptureService). */
    private val captureResultReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            capturing = false
            val success = intent.getBooleanExtra(AudioCaptureService.EXTRA_RESULT_SUCCESS, false)
            val path = intent.getStringExtra(AudioCaptureService.EXTRA_RESULT_PATH)
            if (success && path != null) {
                offerCapturedAudio(File(path))
            } else {
                toast(getString(R.string.msg_export_failed))
            }
        }
    }

    // ------------------------------------------------------------------
    // Creació
    // ------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()
        configureAppBarTitle()
        restoringInstanceState = savedInstanceState != null

        statusText.setText(R.string.status_engine_initializing)
        tintStatusDot(R.color.status_pending)

        ttsManager = TextToSpeechManager(
            context = this,
            localeResolver = ::deviceLocale,
            onStateChange = ::renderEngineState,
            initialPreferredTag = preferredLanguageTag(),
            initialPreferredVoiceName = preferredVoiceName()
        )
        ttsManager.addSpeakingListener { speaking ->
            waveView.setAnimating(speaking)
            if (!speaking && capturing) {
                // La locució ha acabat: tanquem la captura i oferim el fitxer.
                capturing = false
                AudioCaptureService.stopCapture(this)
            }
        }

        transcriber = OnDeviceTranscriber(this)

        configureTabs()
        configureVoiceControls()
        configureLanguageSelector()
        configureVoiceSelector()
        configureSttPane()
        configureDonateButton()

        speakButton.setOnClickListener { onSpeakClicked() }
        stopButton.setOnClickListener {
            ttsManager.stop()
            renderEngineState(ttsManager.currentLocale?.let { TextToSpeechManager.EngineState.Ready(it) }
                ?: TextToSpeechManager.EngineState.Initializing)
        }
        exportAudioButton.setOnClickListener { onExportAudioClicked() }

        ttsManager.initialize()

        @Suppress("UnspecifiedRegisterReceiverFlag")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                captureResultReceiver,
                IntentFilter(AudioCaptureService.ACTION_RESULT),
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            registerReceiver(captureResultReceiver, IntentFilter(AudioCaptureService.ACTION_RESULT))
        }

        // IMPORTANT: la intenció es gestiona DESPRÉS de crear el gestor perquè el text
        // pugui quedar en cua i disparar-se sol quan el motor estigui llest.
        handleIncomingIntent(intent, autoSpeak = !restoringInstanceState)
    }

    private fun bindViews() {
        statusDot = findViewById(R.id.statusDot)
        statusText = findViewById(R.id.statusText)
        waveView = findViewById(R.id.waveView)
        languageSpinner = findViewById(R.id.languageSpinner)
        voiceSpinner = findViewById(R.id.voiceSpinner)
        sharedText = findViewById(R.id.sharedText)
        manualInput = findViewById(R.id.manualInput)
        speakButton = findViewById(R.id.speakButton)
        stopButton = findViewById(R.id.stopButton)
        exportAudioButton = findViewById(R.id.exportAudioButton)
        rateLabel = findViewById(R.id.rateLabel)
        rateSeek = findViewById(R.id.rateSeek)
        pitchLabel = findViewById(R.id.pitchLabel)
        pitchSeek = findViewById(R.id.pitchSeek)
        sharedText.setText(R.string.shared_text_empty)

        sttModelStatus = findViewById(R.id.sttModelStatus)
        sttModelProgress = findViewById(R.id.sttModelProgress)
        sttDownloadButton = findViewById(R.id.sttDownloadButton)
        sttWaveView = findViewById(R.id.sttWaveView)
        sttListeningHint = findViewById(R.id.sttListeningHint)
        sttMicButton = findViewById(R.id.sttMicButton)
        sttPickFileButton = findViewById(R.id.sttPickFileButton)
        sttTranscript = findViewById(R.id.sttTranscript)
        sttCopyButton = findViewById(R.id.sttCopyButton)
        sttShareButton = findViewById(R.id.sttShareButton)
        sttReadButton = findViewById(R.id.sttReadButton)
        sttClearButton = findViewById(R.id.sttClearButton)
    }

    // ------------------------------------------------------------------
    // Pestanyes
    // ------------------------------------------------------------------

    private fun configureTabs() {
        val tabs = findViewById<TabLayout>(R.id.tabs)
        tabs.addTab(tabs.newTab().setText(R.string.tab_text_to_speech))
        tabs.addTab(tabs.newTab().setText(R.string.tab_speech_to_text))
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                showPane(tab.position == TAB_STT)
            }

            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun showPane(stt: Boolean) {
        findViewById<View>(R.id.ttsPane).visibility = if (stt) View.GONE else View.VISIBLE
        findViewById<View>(R.id.sttPane).visibility = if (stt) View.VISIBLE else View.GONE
    }

    /**
     * El títol de la barra porta la versió real del paquet (la que es fa servir en
     * desenvolupament és la mateixa que la de producció, amb sufix «-debug»).
     */
    private fun configureAppBarTitle() {
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (t: Throwable) {
            Log.w(TAG, "No s'ha pogut llegir la versió del paquet", t)
            null
        }
        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.appBar)
        toolbar.title = if (version.isNullOrBlank()) {
            getString(R.string.app_name)
        } else {
            getString(R.string.app_name) + "  " + version
        }
    }

    /** El peu obre el PayPal del repositori (mateix enllaç que README i FUNDING.yml). */
    private fun configureDonateButton() {
        findViewById<View>(R.id.donateButton).setOnClickListener {
            val uri = Uri.parse(getString(R.string.url_donate))
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (t: ActivityNotFoundException) {
                toast(getString(R.string.msg_donate_unavailable))
            }
        }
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

        val audioUri = intent.getParcelableExtraCompat(Intent.EXTRA_STREAM)
        if (audioUri != null && intent.type?.startsWith("audio/") == true) {
            // Mode veu → text: transcrivim l'àudio compartit.
            selectTabStt()
            toast(getString(R.string.msg_stt_shared_audio))
            transcribeUri(audioUri)
            return
        }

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

    private fun selectTabStt() {
        val tabs = findViewById<TabLayout>(R.id.tabs)
        if (tabs.tabCount > TAB_STT) tabs.getTabAt(TAB_STT)?.select()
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
        rateSeek.value = ttsManager.currentSpeechRate()
        pitchSeek.value = ttsManager.currentSpeechPitch()
        updateRateLabel()
        updatePitchLabel()

        rateSeek.addOnChangeListener { _, value, _ ->
            ttsManager.setSpeechRate(value)
            updateRateLabel()
        }
        pitchSeek.addOnChangeListener { _, value, _ ->
            ttsManager.setSpeechPitch(value)
            updatePitchLabel()
        }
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
                populateVoiceSpinner()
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

    private fun preferredVoiceName(): String? =
        prefs.getString(PREF_KEY_VOICE_NAME, null)?.takeIf { it.isNotBlank() }

    /**
     * Omple inicialment el selector de veus. Les veus només existeixen quan el motor és
     * llest, així que la primera ompliment real es fa a [renderEngineState] (estat Ready);
     * aquí només preparem l'etiqueta per defecte.
     */
    private fun configureVoiceSelector() {
        val labels = listOf(getString(R.string.voice_default))
        voiceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    /**
     * Omple el selector de veus amb les veus del motor (més la opció «predeterminada»).
     * Es crida en arrencar, després de cada canvi d'idioma i quan el motor passa a llest.
     */
    private fun populateVoiceSpinner() {
        val voices = ttsManager.availableVoices()
        val labels = mutableListOf(getString(R.string.voice_default))
        val names = mutableListOf<String?>(null)
        voices.forEach { voice ->
            if (voice.name.isNotBlank()) {
                labels += "${voice.locale.toLanguageTag()} · ${voice.name}"
                names += voice.name
            }
        }
        voiceSpinner.onItemSelectedListener = null
        voiceSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val saved = preferredVoiceName()
        val index = if (saved == null) 0 else (names.indexOf(saved).coerceAtLeast(0))
        voiceSpinner.setSelection(index)
        voiceSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val name = names.getOrElse(position) { null }
                if (name == ttsManager.preferredVoiceName) return
                prefs.edit().putString(PREF_KEY_VOICE_NAME, name).apply()
                ttsManager.applyPreferredVoice(name)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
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
    // Exportació d'àudio (MediaProjection + playback capture)
    // ------------------------------------------------------------------

    private fun onExportAudioClicked() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            toast(getString(R.string.msg_export_unsupported))
            return
        }
        val text = currentTextToRead()
        if (text.isNullOrEmpty()) {
            toast(getString(R.string.msg_text_empty))
            return
        }
        if (!ttsManager.isReady) {
            toast(getString(R.string.msg_speak_failed))
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        launchMediaProjection()
    }

    private fun launchMediaProjection() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        try {
            projectionLauncher.launch(manager.createScreenCaptureIntent())
        } catch (t: Throwable) {
            Log.e(TAG, "No s'ha pogut llançar el diàleg de MediaProjection", t)
            toast(getString(R.string.msg_export_failed))
        }
    }

    /** Text que s'ha de llegir ara: el del camp editable o, si és buit, l'últim compartit. */
    private fun currentTextToRead(): String? {
        val typed = manualInput.text?.toString()?.trim()
        return if (!typed.isNullOrEmpty()) typed else lastSharedText
    }

    /** Un cop la captura ha acabat: oferim compartir el WAV. */
    private fun offerCapturedAudio(file: File) {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, file.toContentUri())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(share, getString(R.string.msg_export_share_title)))
            toast(getString(R.string.msg_export_done))
        } catch (t: ActivityNotFoundException) {
            toast(getString(R.string.msg_export_failed))
        }
    }

    private fun File.toContentUri(): Uri =
        FileProvider.getUriForFile(
            this@MainActivity,
            "$packageName.fileprovider",
            this
        )

    // ------------------------------------------------------------------
    // Pestanya veu → text
    // ------------------------------------------------------------------

    private fun configureSttPane() {
        renderModelStatus()
        sttDownloadButton.setOnClickListener { startModelDownload() }
        sttMicButton.setOnClickListener { onMicButtonClicked() }
        sttPickFileButton.setOnClickListener {
            try {
                audioPickerLauncher.launch(arrayOf("audio/*"))
            } catch (t: ActivityNotFoundException) {
                toast(getString(R.string.msg_stt_audio_unreadable))
            }
        }
        sttCopyButton.setOnClickListener { copyTranscript() }
        sttShareButton.setOnClickListener { shareTranscript() }
        sttReadButton.setOnClickListener { readTranscript() }
        sttClearButton.setOnClickListener { clearTranscript() }
    }

    private fun renderModelStatus() {
        when {
            transcriber.isModelReady -> {
                sttModelStatus.setText(R.string.stt_status_ready)
                sttDownloadButton.visibility = View.GONE
                sttModelProgress.visibility = View.GONE
                sttMicButton.isEnabled = true
                sttPickFileButton.isEnabled = true
            }
            else -> {
                sttModelStatus.setText(R.string.stt_status_missing)
                sttDownloadButton.visibility = View.VISIBLE
                sttModelProgress.visibility = View.GONE
                sttMicButton.isEnabled = false
                sttPickFileButton.isEnabled = false
            }
        }
    }

    private fun startModelDownload() {
        sttModelStatus.text = getString(R.string.stt_status_downloading, 0)
        sttDownloadButton.isEnabled = false
        sttModelProgress.visibility = View.VISIBLE
        sttModelProgress.isIndeterminate = false
        transcriber.modelDownloader.start(object : VoskModelDownloader.Callback {
            override fun onProgress(percent: Int) {
                sttModelProgress.progress = percent
                sttModelStatus.text = getString(R.string.stt_status_downloading, percent)
            }

            override fun onDone(modelDir: File) {
                sttDownloadButton.isEnabled = true
                renderModelStatus()
            }

            override fun onError(messageRes: Int) {
                sttDownloadButton.isEnabled = true
                sttModelProgress.visibility = View.GONE
                sttModelStatus.setText(messageRes)
                toast(getString(messageRes))
            }
        })
    }

    private fun onMicButtonClicked() {
        if (transcriber.isListening) {
            stopDictation()
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        startDictation()
    }

    private fun startDictation() {
        transcriber.ensureModelReady(
            listener = sttListener,
            onReady = {
                sttMicButton.setText(R.string.action_stt_mic_stop)
                sttListeningHint.visibility = View.VISIBLE
                sttListeningHint.setText(R.string.stt_listening)
                sttWaveView.setAnimating(true)
                transcriber.startMicListening(sttListener)
            }
        )
    }

    private fun stopDictation() {
        transcriber.stopMicListening()
        sttMicButton.setText(R.string.action_stt_mic_start)
        sttListeningHint.visibility = View.GONE
        sttWaveView.setAnimating(false)
    }

    private fun transcribeUri(uri: Uri) {
        transcriber.ensureModelReady(
            listener = sttListener,
            onReady = {
                // La transcripció d'un fitxer és un document sencer: substitueix el text
                // anterior en lloc d'acumular-s'hi (el dictat sí que s'acumula).
                transcript = ""
                transcriber.transcribeFile(sttListener, uri)
            }
        )
    }

    /** Callbacks del reconeixement (sempre al fil principal). */
    private val sttListener = object : OnDeviceTranscriber.Listener {
        override fun onPartial(text: String) {
            // L'hipòtesi parcial és una previsualització: el text ja confirmat es manté
            // com a prefix perquè les frases separades no es perdin entre si.
            sttTranscript.text = TranscriptJoiner.join(transcript, text)
        }

        override fun onFinal(text: String) {
            // Cada fragment tancat s'acumula: dir dues frases separades dóna les dues.
            transcript = TranscriptJoiner.join(transcript, text)
            sttTranscript.text = transcript
        }

        override fun onError(messageRes: Int) {
            toast(getString(messageRes))
        }

        override fun onLevel(level: Double) {
            sttWaveView.setLevel(level.toFloat())
        }

        override fun onListeningStopped() {
            // Fi de conversa (aturada manual o silenci): la UI torna a l'estat de repòs.
            stopDictation()
        }
    }


    private fun clearTranscript() {
        transcript = ""
        sttTranscript.setText(R.string.stt_transcript_empty)
    }

    private fun copyTranscript() {
        if (transcript.isBlank()) {
            toast(getString(R.string.msg_text_empty))
            return
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Share2Speech", transcript))
        toast(getString(R.string.msg_stt_copied))
    }

    private fun shareTranscript() {
        if (transcript.isBlank()) {
            toast(getString(R.string.msg_text_empty))
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, transcript)
        }
        try {
            startActivity(Intent.createChooser(send, getString(R.string.action_stt_share)))
        } catch (t: ActivityNotFoundException) {
            toast(getString(R.string.msg_export_failed))
        }
    }

    private fun readTranscript() {
        if (transcript.isBlank()) {
            toast(getString(R.string.msg_text_empty))
            return
        }
        // Passem el text a la pestanya de lectura i el llegim.
        manualInput.setText(transcript)
        findViewById<TabLayout>(R.id.tabs).getTabAt(0)?.select()
        if (!ttsManager.speak(transcript)) {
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
                populateVoiceSpinner()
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
        if (transcriber.isListening) stopDictation()
    }

    override fun onDestroy() {
        // Allibera motor i model: són els únics punts on es tanquen els recursos.
        try {
            unregisterReceiver(captureResultReceiver)
        } catch (t: Throwable) {
            Log.w(TAG, "El receptor de captura ja no estava registrat", t)
        }
        if (::ttsManager.isInitialized) ttsManager.shutdown()
        if (::transcriber.isInitialized) transcriber.shutdown()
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

    @Suppress("DEPRECATION")
    private fun Intent.getParcelableExtraCompat(name: String): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(name, Uri::class.java)
        } else {
            getParcelableExtra(name) as Uri?
        }

    companion object {
        private const val TAG = "MainActivity"

        /** Preferències de l'usuari (idioma i veu de lectura). */
        private const val PREFS_NAME = "share2speech"
        private const val PREF_KEY_LANGUAGE_TAG = "language_tag"
        private const val PREF_KEY_VOICE_NAME = "voice_name"

        /** Finestrina per detectar la mateixa intenció reenviada pel sistema. */
        private const val DUPLICATE_WINDOW_MS = 3_000L

        private const val PREVIEW_LIMIT = 3_000

        private const val TAB_STT = 1
    }
}
