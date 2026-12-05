# AI_PROJECT_CONTEXT.md

Context tècnic complet del projecte **Share2Speech** per a persones i assistents d'IA.
Acompanya [`AGENTS.md`](AGENTS.md) (regles de modificació) i [`README.md`](README.md)
(entorn, compilació, instal·lació i proves).

- Llenguatge: **Kotlin 2.0.21**
- Plataform: **Android natiu**, sense motor de joc ni framework multiplataforma
- minSdk **24** · targetSdk **35** · compileSdk **35** · AGP **8.7.3** · Gradle **8.9**
- Una dependència de runtime de tercers: `com.alphacephei:vosk-android` (Apache 2.0) per al
  reconeixement de veu al dispositiu. La resta és AndroidX + Material Components.
- Cap analítica, cap seguiment. Pocs permisos, tots justificats (§9.1): el text compartit i
  l'àudio mai no surten del dispositiu.

---

## 1. Propòsit

Quan l'usuari fa servir «Comparteix» en una altra aplicació (navegador, missatgeria, notes),
Share2Speech ha d'aparèixer a la llista de destinacions i, en ser triada, **llegir el text en
veu alta de seguida**, sense premus cap botó. També s'ha poder obrir directament i llegir el
text que l'usuari escrigui al camp manual.

Des de la v2.0.0 l'app té **dos modes**, en dues pestanyes:

| Pestanya | Sentit | Motor |
|---|---|---|
| **Text → veu** | text compartit (`text/plain`) o escrit a mà → locució | `android.speech.tts.TextToSpeech` (motor del sistema) |
| **Veu → text** | àudio compartit (`audio/*`) o micròfon → transcripció | **Vosk** al dispositiu, amb el model petit català |

A més, la locució es pot **exportar com a WAV** (API 29+) i l'usuari pot triar la **veu concreta**
del motor TTS.

---

## 2. Diagrama de components

```mermaid
flowchart LR
    A[App externa<br/>navegador / missatgeria / notes] -->|ACTION_SEND<br/>text/plain| B[AndroidManifest<br/>intent-filter]
    A2[App externa<br/>gravador de veu] -->|ACTION_SEND<br/>audio/*| B
    L[Launcher] -->|ACTION_MAIN| B
    B --> C[MainActivity<br/>pestanyes Text→veu / Veu→text]
    C -->|intent| D[SharedTextExtractor<br/>nucli pur]
    D -->|String net o null| C
    C -->|speak / stop / setRate / setPitch| E[TextToSpeechManager]
    E -->|text llarg| H[SpeechTextSplitter<br/>nucli pur]
    H -->|llista de fragments| E
    C -->|etiqueta d'idioma + veu triada| I[SpeechLanguage<br/>nucli pur]
    I -->|Locale candidats| E
    C -->|llegeix i desa idioma i veu| J[SharedPreferences<br/>share2speech.xml]
    E -->|OnInitListener| F[android.speech.tts.TextToSpeech]
    E -->|1r fragment QUEUE_FLUSH, la resta QUEUE_ADD| F
    F -->|UtteranceProgressListener| E
    E -->|EngineState| C
    C --> G[activity_main.xml<br/>Toolbar · tabs · statusDot · languageSpinner · voiceSpinner · waveView · SeekBar]
    E -->|MediaProjection| K[AudioCaptureService<br/>foreground mediaProjection]
    K -->|PCM mono 16 kHz| M[PcmTools + WavFile<br/>purs]
    M -->|WAV a l'emmagatzematge privat| N[FileProvider → menú Compartir]
    C2[stt/OnDeviceTranscriber<br/>Vosk al dispositiu] -->|resultats parcials i finals| C
    C -->|fitxer d'àudio o micròfon| C2
    C2 --> O[AudioFileDecoder<br/>MediaExtractor + MediaCodec]
    C2 --> P[VoskModelDownloader + ModelUnzipper<br/>DownloadManager, una sola vegada]
    C --> Q[ui/WaveformView<br/>ona animada / RMS real]
```

La fletxa `E → C` (`onStateChange`) és l'única via per actualitzar la UI relacion amb el
motor; la UI no consulta mai `TextToSpeech` directament. El canal `C2 → C` del mode veu → text
és l'equivalent: la transcripció només arriba a la UI des del reconèixer, mai a l'inrevés.

---

## 3. Fitxers i responsabilitats

| Ruta | Responsabilitat |
|---|---|
| `settings.gradle.kts` | Repositoris (`google()` filtrat + `mavenCentral()`), `RepositoriesMode.FAIL_ON_PROJECT_REPOS`, mòdul `:app` |
| `build.gradle.kts` | Arrel: declara (sense aplicar) els plugins AGP i Kotlin via `alias(libs.plugins…)` |
| `gradle/libs.versions.toml` | **Única font de versions** (AGP, Kotlin, llibreries) |
| `gradle.properties` | JVM args, daemon, parallel, caching, `android.useAndroidX`, `nonTransitiveRClass` |
| `gradle/wrapper/*` | Wrapper Gradle 8.9 (distribució `bin`) |
| `app/build.gradle.kts` | `namespace`, SDKs, `signingConfigs` condicional, `buildTypes` (debug amb sufix `.debug`; release amb R8 + shrink), Java/Kotlin 17, dependències, `unitTests.isReturnDefaultValues` |
| `app/proguard-rules.pro` | Atributs de depuració a stacktraces + conservació de la capa TTS |
| `app/src/main/AndroidManifest.xml` | `<queries>` TTS + proveïdors de descàrregues, activitat única amb `MAIN/LAUNCHER`, `SEND/text/plain` i `SEND/audio/*`, `singleTask`, `configChanges`, `exported="true"`, `AudioCaptureService` (`mediaProjection`) i `FileProvider` |
| `MainActivity.kt` | Enllaç vista ↔ gestor, pestanyes, gestió d'intencions (text i àudio), deduplicació, render d'estat, cicle de vida |
| `tts/TextToSpeechManager.kt` | Tot el cicle de vida del motor, selecció d'idioma i de veu, paràmetres, cua, alliberament |
| `tts/AudioCaptureService.kt` | Servei en primer pla de tipus `mediaProjection`: captura la sortida d'àudio del TTS amb `AudioPlaybackCaptureConfiguration` i desa un WAV (API 29+) |
| `stt/VoskModelDownloader.kt` | Descàrrega puntual del model català (`vosk-model-small-ca-0.4`, ~42 MB) amb el `DownloadManager` del sistema, amb progrés i estat |
| `stt/ModelUnzipper.kt` | Descomprimeix el ZIP del model a l'emmagatzematge privat; rebutja qualsevol entrada que surti del directori destí (protecció de *path traversal*) |
| `stt/AudioFileDecoder.kt` | `MediaExtractor` + `MediaCodec` → PCM mono de 16 kHz (la taxa que espera Vosk), usant la taxa de **sortida** del còdec |
| `stt/OnDeviceTranscriber.kt` | Cicle de vida del model i del reconèixer de Vosk; transmissió del micròfon amb resultats parcials |
| `util/SharedTextExtractor.kt` | Interpretació segura i pura de `EXTRA_TEXT` / `EXTRA_TITLE` |
| `util/SpeechTextSplitter.kt` | Divideix el text en fragments pronunciables (≤1000 caràcters, talls per frase o paraula, mai trenca un parell de caràcters) |
| `util/SpeechLanguage.kt` | Mapa pur etiqueta d'idioma ↔ `Locale`: normalitza (`ca_ES`, `CA-es`), construeix la llista de candidats amb l'idioma triat primer i digue si el motor ha satisfet la tria (`matches()`, compara només l'idioma base) |
| `util/PcmTools.kt` | Operacions pures sobre PCM 16 bits *little-endian*: mescla de canals, remostreig i nivell RMS |
| `util/WavFile.kt` | Escriptor pur de capçaleres i dades WAV (16 bits, mono, 16 kHz) |
| `util/DictationSilence.kt` | Política pura d'aturada automàtica del dictat: silenci continu (sense veu ni paraules) de 3 s des de la darrera frase tanca la sessió |
| `util/TranscriptJoiner.kt` | Unió pura de fragments de transcripció: cada frase tancada s'acumula amb un espai, mai no substitueix l'anterior |
| `ui/WaveformView.kt` | Vista pròpia de barres: animades mentre el motor llegeix, amb el nivell RMS real mentre es dicta |
| `res/layout/activity_main.xml` | Barra d'aplicació (`Toolbar`), `TabLayout` amb les dues pestanyes, indicador d'estat, selectors d'idioma i de veu, text rebut, camp «Text a llegir», botons, sliders de velocitat i to, ones i panell de transcripció. L'arrel paga l'inset del sistema (`fitsSystemWindows`) perquè la barra no tapar la targeta d'estat |
| `res/values/{strings,colors,themes}.xml`, `res/values-en/strings.xml`, `res/values-es/strings.xml`, `res/values-night/colors.xml` | Textos en català (per defecte), anglès i castellà; paleta; tema Material **NoActionBar** DayNight |
| `res/drawable/*`, `res/mipmap-anydpi[-v26]/*` | Icona vectorial (adaptativa + `monochrome` + fallback API 24-25), punt d'estat, fons de targeta |
| `app/src/test/…/SharedTextExtractorTest.kt` | 7 proves unitàries del nucli d'extracció |
| `app/src/test/…/SpeechTextSplitterTest.kt` | 7 proves unitàries del nucli de segmentació (cap pèrdua de contingut, límit respectat, talls segurs) |
| `app/src/test/…/SpeechLanguageTest.kt` | 10 proves unitàries del mapa idioma ↔ `Locale` (normalització, candidats, `matches()`) |
| `app/src/test/…/PcmToolsTest.kt` | 7 proves unitàries de les utilitats de PCM (little-endian, mescla, remostreig, RMS) |
| `app/src/test/…/WavFileTest.kt` | 2 proves unitàries de l'escriptor WAV (capçalera vàlida, dades) |
| `app/src/test/…/DictationSilenceTest.kt` | 4 proves unitàries de l'aturada per silenci (compte enrere, veu que el reinicia, llindar RMS, reset) |
| `app/src/test/…/TranscriptJoinerTest.kt` | 4 proves unitàries de la unió de fragments (acumulació, buits, espais) |
| `.vscode/settings.json` | Importació Gradle, codificació UTF-8, exclusions de cerca, `ANDROID_HOME` al terminal |
| `signing.properties.example` | Plantilla de signatura de producció |

---

## 4. Flux d'execució

### 4.1 Obertura directa (LAUNCHER)

1. `onCreate` → `setContentView` → `bindViews()` → estat inicial «iniciant…» (punt groc).
2. Es crea `TextToSpeechManager` i es crida `initialize()`.
3. `handleIncomingIntent(intent, autoSpeak = savedInstanceState == null)`: com que l'acció és
   `MAIN`, surt immediatament.
4. Arriba `OnInitListener` → `resolveLocale()` → `setSpeechRate/setPitch` →
   `setOnUtteranceProgressListener` → `EngineState.Ready(locale)` → la UI passa a verd amb
   l'idioma aplicat.
5. L'usuari escriu i prem **Llegeix** → `ttsManager.speak(text)`.

### 4.2 Compartició (ACTION_SEND)

1. El sistema selecciona l'activitat pel filtre `SEND` + `text/plain`.
2. Si l'activitat ja existeix (`singleTask`), arriba per `onNewIntent()`; si no, per `onCreate`.
3. `SharedTextExtractor.extract(intent)` retorna el text net o `null`.
4. `null` → es mostra la pista buida i un toast d'avís; **no** es llença cap excepció.
5. Text vàlid → es mostra a «Text rebut per «Comparteix»» (previsualitat a 3.000 caràcters),
   **s'escriu també al camp «Text a llegir»** (mateix retall, sense l'el·lipsi, perquè no es
   locucioni) i es demana `speak()`. Així l'usuari pot prémer *Llegeix* per tornar-lo a sentir
   sense tornar a compartir.
6. Si el motor encara **no ha respost** (`OnInitListener` sense executar), el text queda a
   `pendingText`; el callback d'inicialització el llegeix automàticament. **Aquest és el
   mecanisme que garanteix la lectura immediata sense esperar l'usuari.** Si el motor ja ha
   respost i ha dit que **no** és utilitzable, no es cua res: es registra a què s'ha renunciat
   i la UI mostra l'error (evita textos «emmagatzemats» que no es llegiran mai).
7. Dins `speak()`, `SpeechTextSplitter` parteix el text en fragments de com a màxim
   `charsPerUtterance` (1000 per defecte). El primer fragment entra amb `QUEUE_FLUSH` i la
   resta amb `QUEUE_ADD`; tots comparteixen `utteranceId`, així que un sol callback de
   finalització cobreix la locució completa. Sense això, el motor de Google responia
   `ERROR` a la crida i `ERROR_INVALID_REQUEST (-8)` al callback per a textos de diversos
   milers de caràcters (comprovat amb un text de 5000 caràcters: 6 locucions, lectura completa).

### 4.3 Transcripció (mode veu → text)

1. **El model, una sola vegada.** A la pestanya *Veu → text* l'usuari prem **Descarrega el
   model**: `VoskModelDownloader` envia una petició al `DownloadManager` del sistema (URL del
   model petit català, ~42 MB) i publica el progrés a la UI. En acabar, `ModelUnzipper`
   descomprimeix el ZIP a l'emmagatzematge privat i rebutja les entrades que surtin del
   directori destí. D'aquí endavant **tot és fora de línia**.
2. **Entrada per fitxer compartit.** Un `ACTION_SEND` amb mimetype `audio/*` obre l'app a la
   pestanya de transcripció. `AudioFileDecoder` usa `MediaExtractor` + `MediaCodec` i
   converteix el fitxer a **PCM mono de 16 kHz** (agafant la taxa de *sortida* del còdec, no la
   de la pista d'entrada) abans d'entregar-lo a Vosk.
3. **Entrada per micròfon.** El botó **Dicta** demana `RECORD_AUDIO` la primera vegada i després
   transmet blocs de 0,5 s al reconèixer. `OnDeviceTranscriber` publica resultats parcials
   (que la UI mostra a mesura que es parla) i el fragment tancat definitiu; `WaveformView`
   reflecteix el nivell RMS real.
4. **Sortida.** El text queda a la targeta «Text transcrit» amb *Copia*, *Comparteix el text* i
   *Llegit en veu alta*. Cap àudio ni transcripció es puja a cap lloc.

### 4.4 Exportació de l'àudio (API 29+)

1. L'usuari prem **Exporta àudio**; `MainActivity` demana el consentiment de `MediaProjection`
   (i `POST_NOTIFICATIONS` a Android 13+) i arranca `AudioCaptureService`.
2. El servei crida **`startForeground()` primer de tot** — requisit d'Android 14+ després de
   `startForegroundService()` — i després configura
   `AudioPlaybackCaptureConfiguration` per capturar només la sortida del TTS.
3. En acabar la locució el servei escriu un WAV (mono 16 kHz, 16 bits *little-endian*) a
   l'emmagatzematge privat i s'atura tot sol: no és un grabador en segon pla.
4. El fitxer s'ofereix pel `FileProvider` al menú Compartir del sistema. **Només surt del
   dispositiu si l'usuari el comparteix explícitament.**

### 4.5 Aturada i destrucció

- `onStop()` → `stop()` si està parlant (mai no hi ha àudio en segon pla).
- `onDestroy()` → `shutdown()`: desregistra el `ComponentCallbacks2`, fa `stop()` +
  `shutdown()` del motor, elimina callbacks pendents del `Handler` i marca `shutdownCalled`.
  Tots els callbacks posteriors del framework queden bloquejats per `alive`.

---

## 5. Selecció d'idioma (lògica real)

Hi ha **dos idiomes diferents** i no s'han de confondre:

| | Qui el tria | On es desa |
|---|---|---|
| Idioma de la **interfície** | Android, segons l'idioma configurat al sistema (`values/` = català per defecte, `values-en/`, `values-es/`) | Ara mateix no se'n desa cap: seria un segon origen de veritat |
| Idioma de la **veu** | L'usuari, al selector «Idioma de lectura» (o *Automàtic*) | `SharedPreferences` (`share2speech.xml`, clau `language_tag`) |

`TextToSpeechManager.resolveLocale()`:

1. Llista de candidats, sense duplicats i en ordre: **l'idioma triat per l'usuari, si n'hi ha** →
   `ca-ES` → `es-ES` → `en-US` → idioma del dispositiu (`Resources.getSystem().configuration.locales[0]`) → `en`.
   La llista la construeix `SpeechLanguage.candidates()`; el gestor la reconstrueix amb
   `applyPreferredLanguage()`.
2. Per a cada candidat es consulta `isLanguageAvailable()`:
   - `LANG_AVAILABLE`, `LANG_COUNTRY_AVAILABLE`, `LANG_COUNTRY_VAR_AVAILABLE` → acceptat.
   - `LANG_MISSING_DATA` → acceptat però l'estat passa a `MissingData` i es llença
     `ACTION_INSTALL_TTS_DATA` perquè l'usuari descarregui la veu.
   - Altrament, es busca a `getAvailableLanguages()` una veu amb el **mateix idioma base**
     (per exemple `ca-AD`) i s'intenta `setLanguage()` amb aquesta.
3. El primer candidat que s'aplica amb èxit es publica com a `EngineState.Ready(locale)`.
4. Si cap funcione: `EngineState.MissingData(candidats)` → la UI indica que no hi ha dades
   d'idioma i es suggereix instal·lar el paquet de veu.

> Motiu: alguns motors responen `LANG_AVAILABLE` per a `ca-ES` però només tenen veus `es-ES`,
> i a la inversa. Comparar també l'idioma base evita anunciar «llest» amb un idioma que no
> sonarà com s'espera.

**Canviar l'idioma en calent** (`applyPreferredLanguage(tag)`):

1. Desa la nova etiqueta a `preferredTag` i reconstrueix els candidats.
2. Si el motor encara no ha respost (`engineDetectedFlag == null`), **no fa res més**: la tria
   ja la farà servir l'inicialització en curs i `pendingText` es conserva (la lectura automàtica
   del text compartit no es pot perdre per haver tocat un selector).
3. Si el motor ja era operatiu, primer `stop()` (una locució no pot canviar de veu a mitja
   frase) i després `resolveLocale()` + `applyLocaleResult()`, que publica l'estat nou.
4. `MainActivity` rep l'idioma realment aplicat i, si no correspon a la tria
   (`SpeechLanguage.matches()`), avisa amb un toast: el motor ha caigut al següent candidat.

La persistència és responsabilitat de la UI (`SharedPreferences`), no del gestor: així el
gestor continua sent construïble i provable sense context d'Android.

---

## 6. Estratègia anti-duplicació

Tres capes complementàries:

| Capa | On | Què evita |
|---|---|---|
| `android:launchMode="singleTask"` | manifest | Apilar diverses còpies de l'activitat, cadascuna amb el seu motor |
| `android:configChanges` (orientació, teclat, uiMode, densitat…) | manifest | Recreació de l'activitat (i reinici del motor) en girar o obrir el teclat |
| Deduplicació `text + 3 s` (`lastSpokenText` / `lastSpokenAtMs`) | `MainActivity` | Reenviament de la mateixa `Intent` quan el sistema recrea l'activitat (`savedInstanceState != null`) |

A `onNewIntent()` la deduplicació temporal **no** s'aplica: una compartició nova i explícita
s'ha d'escoltar sempre.

---

## 7. Model d'estats del motor

`TextToSpeechManager.EngineState` (sealed class) → es representa a `renderEngineState()`:

| Estat | Punt | Text |
|---|---|---|
| `Initializing` | groc | Motor de veu: iniciant… |
| `Ready(locale)` | verd | Motor de veu: llest (ca-ES) |
| `MissingData(locales)` | groc | Motor de veu: sense dades d'idioma + toast |
| `NotInstalled` | vermell | Motor de veu: no n'hi ha cap instal·lat + toast |
| `InitError(code)` | vermell | Motor de veu: error d'inicialització (codi) |
| `Shutdown` | vermell | Motor de veu: aturat |

---

## 8. Gestió d'errors

| Punt de fallada | Tractament |
|---|---|
| Cap motor TTS (o invisible per package visibility) | `ERROR_SERVICE` → `NotInstalled`; la UI queda usable i es suggereix instal·lar un motor |
| Motor sense dades d'idioma | `LANG_MISSING_DATA` → `MissingData` + `ACTION_INSTALL_TTS_DATA` |
| `TextToSpeech` constructor llença | `try/catch` → `NotInstalled`, sense crash |
| `setLanguage` / `isLanguageAvailable` / `getAvailableLanguages` llencen | `try/catch` per candidat; es continua amb el següent |
| `speak()` retorna `ERROR_*` | `speak()` retorna `false` → toast «No s'ha pogut començar la lectura» |
| Text massa llarg per a una sola locució | `SpeechTextSplitter` el parteix i els fragments s'encadenen amb `QUEUE_ADD`; sense això el motor de Google responia `ERROR` / `ERROR_INVALID_REQUEST (-8)` |
| Compartició que arriba abans que el `OnInitListener` | El text es guarda a `pendingText` i es llegeix des del callback; només es descarta (amb `Log.w`) quan el motor ja ha confirmat que no és usable |
| `UtteranceProgressListener.onError` | Registrat amb `Log.e` (codi cru); la UI es refresca |
| `EXTRA_TEXT` no-String (`Uri`, `Spannable`) | `getStringExtra` llença `ClassCastException` → aïllat a `SharedTextExtractor.readStringExtra` |
| Text buit, nul o només espais | `extract()` retorna `null` → avís, cap lectura |
| `Uri` sense `EXTRA_TITLE` | `null` (no obrim mai el `Uri`: cap permís, cap lectura de rutes internes) |
| Activitat destruïda durant la inicialització | `alive == false` → els callbacks no toquen la UI |
| Pressió de memòria | `ComponentCallbacks2.onLowMemory` / `onTrimMemory` → `stop()` |

---

## 9. Decisions de disseny i per què

1. **`<queries>` amb `TTS_SERVICE`** obligatori des d'Android 11; s'evita
   `QUERY_ALL_PACKAGES` (permís sensible).
2. **Cap `<uses-permission>`**: TextToSpeech no en necessita. Menys auditoria, cap diàleg.
3. **Context d'aplicació** per al motor: evita retenir l'`Activity`.
4. **Callback de l'idioma injectat** (`localeResolver`) en lloc de llegir el `Configuration`
   des del gestor: la capa de veu no depèn de la UI i es pot testejar i reutilitzar.
5. **`Handler(Looper.getMainLooper())`** per reenviar callbacks: la UI s'actualitza des del
   fil correcte sense `runOnUiThread` escampat ni bloquejos del fil principal.
6. **Sense `Service` ni `MediaSession` per a la locució**: decisió conscient. La locució
   s'atura a `onStop()`; llegir un text compartit no necessita cap servei. L'única excepció és
   l'exportació d'àudio (decisió 15).
7. **Vistes clàssiques + `findViewById`** en lloc de Compose/ViewBinding: pila mínima,
   compilació ràpida, edició còmoda des de VS Code sense generació de codi.
8. **`AppCompatButton`** en lloc de `MaterialButton` als layouts: evita el crash clàssic de
   `MaterialButton` quan el tema no és Material3, mantenint `Theme.MaterialComponents`.
9. **R8 actiu a `release`** amb regles mínimes: l'APK passa de ~7,0 MB (debug) a ~1,4 MB.
10. **Text retallat a 20.000 caràcters** (`SharedTextExtractor.MAX_TEXT_LENGTH`) per no
    saturar la cua del motor, i previsualitzat a 3.000 a la UI.
11. **Locucions segmentades** (`SpeechTextSplitter`, 1000 caràcters per fragment): el límit
    real del motor depèn de la implementació i **no és consultable** des de l'SDK públic
    (`getMaxInputLength()` no hi és), així que es tria un llindar conservador i es parteix
    per frases. Es comprova amb un text de 5000 caràcters: abans fallava sencer, ara se'n
    senten les 6 parts.
12. **`applicationIdSuffix = ".debug"`** al variant de depuració: es poden tenir instal·lats
    el muntatge de depuració i el de producció alhora (compte amb les ordres `adb`).
13. **Vosk per al reconeixement de veu al dispositiu** (`com.alphacephei:vosk-android:0.3.47`):
    llicència **Apache 2.0**, s'executa sencer al telèfon i publica el **millor model petit
    lliure en català** (`vosk-model-small-ca-0.4`, ~42 MB, també Apache 2.0). Les alternatives
    (STT al núvol, `SpeechRecognizer` del sistema) o requereixen xarxa i compte, o no cobreixen el
    català amb una qualitat raonable, o depenen d'un motor que pot no estar instal·lat.
14. **El model es descarrega una sola vegada amb el `DownloadManager` del sistema**, i no amb un
    client HTTP propi: el sistema mostra el progrés i la seva notificació, reintenta i sobreviu
    quan l'app passa a segon pla, i evita tenir codi de xarxa propi. `ModelUnzipper` afegeix la
    protecció de *path traversal* (les entrades del ZIP que surtin del directori destí es
    rebutgen). Un cop descomprimit, el model es fa servir **sempre fora de línia**.
15. **`AudioCaptureService` és un servei en primer pla de tipus `mediaProjection`**, perquè és
    el que exigeix Android 14+ (API 34) per capturar àudio amb `MediaProjection`. És acceptable
    perquè: (a) **l'arrenca l'usuari** amb un botó explícit, no s'inicia sol; (b) **mostra una
    notificació visible** (`POST_NOTIFICATIONS`); (c) **s'atura en acabar la locució**, així que
    no hi ha captura persistent; (d) `foregroundServiceType="mediaProjection"` i
    `exported="false"`. No és, i no ha de convertir-se en, un grabador en segon pla.
16. **El WAV s'escriu a l'emmagatzematge privat i només surt per un `FileProvider` amb
    `grantUriPermissions`**: cap fitxer a l'emmagatzematge compartit, cap permís d'emmagatzematge,
    i cap sortida del fitxer sense una compartició explícita de l'usuari.
17. **La veu triada es desa a `SharedPreferences`** (com l'idioma): el motor pot oferir vàries
    veus del mateix idioma i la tria de l'usuari s'ha de mantenir entre arrencades. Les veus que
    requereixen xarxa apareixen al final de la llista, per no sorprendre amb consum de dades.
18. **`PcmTools` i `WavFile` són purs i tenen proves**: tota la conversió de mostres
    (little-endian 16 bits, mescla de canals, remostreig, RMS) és determinista i es pot
    verificar a la JVM sense emulador.

### 9.1 Permisos declarats (v2.0.0) i per què

| Permís | Per a què | Quan s'usa |
|---|---|---|
| `RECORD_AUDIO` | El botó **Dicta** de la pestanya *Veu → text* | Es demana en temps d'execució, només la primera vegada que dicteu. L'àudio es transcriu al dispositiu |
| `POST_NOTIFICATIONS` | Notificació del servei de captura d'àudio | Android 13+; es demana només quan l'usuari exporta àudio |
| `FOREGROUND_SERVICE` | Arrencar `AudioCaptureService` en primer pla | Només durant una exportació d'àudio |
| `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Tipus de servei obligatori a Android 14+ | Igual que l'anterior |
| `INTERNET` | **Únicament** perquè el `DownloadManager` del sistema descarregui el model de Vosk | Una sola vegada, si l'usuari prem **Descarrega el model**. Cap altra crida de xarxa: no hi ha client HTTP propi |

El text a veu (`TextToSpeech`) continua sense necessitar cap permís. Cap permís nou s'afegeix
sense una justificació escrita aquí.

---

## 10. Contractes que s'han de mantenir

- `TextToSpeechManager` és **l'únic** lloc amb referències a `android.speech.tts.*`.
- `speak()` pot cridar-se **abans** que el motor hagi respost: encoła i retorna `true`.
- `speak()` amb text buit retorna `false` i no llença.
- Cap text vàlid pot perdre's: o es llegeix, o queda registrat el motiu pel qual no es pot.
- Després de `shutdown()` l'objecte no es pot reutilitzar; cal crear-ne un de nou.
- `SharedTextExtractor.extractFrom(action, text, title)`, `SpeechTextSplitter.split(text, limit)`,
  `SpeechLanguage`, `PcmTools` i `WavFile` són **pures**: no poden tocar Android. Si s'amplien,
  s'han d'afegir proves als seus tests.
- Cap àudio ni transcripció pot anar a la xarxa: el mode veu → text només surt del dispositiu
  per la descàrrega puntual del model de Vosk.
- El WAV exportat només es fa visible amb una compartició explícita de l'usuari (`FileProvider`
  amb `grantUriPermissions`); mai no es desa al compartit ni s'envia enlloc.
- `AudioCaptureService` crida `startForeground()` **abans** de qualsevol altra cosa (Android 14+)
  i s'atura en acabar la locució.
- `SpeechTextSplitter` no pot perdre ni duplicar caràcters: la unió dels fragments ha de
  contenir tot el text (només s'ometen espais als talls).
- Cada `R.id` del layout té el seu camp a `MainActivity.bindViews()`.
- `applyPreferredLanguage()` **mai** pot esborrar `pendingText` mentre el motor no ha respost:
  canviar d'idioma no pot trencar la lectura automàtica d'un text compartit.
- Amb l'opció *Automàtic* la cadena de prioritats ha de ser exactament
  `ca-ES → es-ES → en-US → idioma del dispositiu → en`; el selector només afegeix un candidat
  al davant, mai no elimina els de sempre.
- Els tres fitxers `strings.xml` (`values`, `values-en`, `values-es`) han de tenir **exactament**
  el mateix conjunt de claus; `lintDebug` ho vigila (`MissingTranslation`/`ExtraTranslation`).
- La barra d'aplicació és un `Toolbar` del layout amb el tema `NoActionBar`: no s'ha de tornar a
  una `ActionBar` d'AppCompat, perquè a Android 15 tornaria a quedar a sobre del contingut.

---

## 11. Com verificar un canvi

```powershell
# Windows (PowerShell)
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:assembleRelease
```

```bash
# Linux / macOS
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Estat conegut de la darrera verificació (v2.0.1, 5 de desembre de 2026, JDK 21, SDK 35):

| Ordre | Resultat |
|---|---|
| `:app:assembleDebug` | **BUILD SUCCESSFUL** → `app/build/outputs/apk/debug/app-debug.apk` |
| `:app:testDebugUnitTest` | **41 proves, 0 fallades** (`SharedTextExtractorTest` 7 + `SpeechTextSplitterTest` 7 + `SpeechLanguageTest` 10 + `PcmToolsTest` 7 + `WavFileTest` 2 + `DictationSilenceTest` 4 + `TranscriptJoinerTest` 4) |
| `:app:lintDebug` | **BUILD SUCCESSFUL**, 0 errors (avisos informatius: `GradleDependency`, `OldTargetApi`, `Typos`…) |
| `:app:assembleRelease` | **BUILD SUCCESSFUL** → `app-release.apk` signat (R8 + shrink) |

### Verificació funcional real (emulator Pixel_7a, Android 15 / API 35)

Es va executar el pla de proves amb `adb` (comparticions simulades amb `am start`) i es va
contrastar amb el registre i l'estat de l'àudio. El text compartit es transmet com a
`android.intent.extra.TEXT` (**majúscules**): amb `extra.text` en minúscules l'aplicació rep
`null` i fa el que ha de fer — avisar i no llegir.

| Cas | Evidència obtinguda |
|---|---|
| Obertura directa | `TtsManager: OnInitListener => SUCCESS (0)` · `Idioma seleccionat: ca-ES` · `Motor de veu: llest (ca-ES)` |
| Compartició (navegador / notes / missatgeria simulats) | `MainActivity: Text rebut: …` seguit de `GoogleTTSServiceImpl: Synthesis request for locale cat-ESP` i `AudioTrack … state:started` |
| Text llarg (5000 caràcters) | `Text de 5000 caràcters dividit en 6 locucions` + àudio actiu |
| Motor de veu desactivat | `OnInitListener => ERROR (-1)`, procés viu, cap `FATAL EXCEPTION`, UI usable |
| Motor reactivat | Torna a `SUCCESS (0)` i torna a llegir |
| Camp manual + botons | `LLEGEIX` parla; `ATURA` deixa `cap reproductor actiu` |
| Text buit / `Uri` | `Text rebut: contingut no vàlid (null)` + estat del motor conservat, sense crash |
| Duplicats | Segona `Intent` idèntica als 2 s: `Intent duplicada dins la finestra de 3 s: s'omet la lectura` |
| Rotació | `configChanges` actiu: mateix `pid`, cap `FATAL`, cap lectura extra |
| Barra d'aplicació (v1.1.0) | Abocament de la jerarquia (`uiautomator dump`): `appBar` i `statusText` són nodes consecutius sense superposició; captura visual verificada a API 35 |
| Selector d'idioma (v1.1.0) | Triant *Spanish* → `Motor de veu: llest (es-ES)`; *Catalan* → `(ca-ES)`; *English* → `(en-US)`; *Automatic* → `(ca-ES)`. Tot sense reiniciar l'activitat |
| Persistència de la tria (v1.1.0) | `am force-stop` + reobertura: el selector continua a *Spanish* i l'etiqueta segueix dient `(es-ES)` |
| Text compartit al camp (v1.1.0) | `manualInput` conté exactament el text compartit (`uiautomator`: mateix `text` a `sharedText` i a `manualInput`) |
| UI multilingüe (v1.1.0) | Amb `cmd locale set-app-locales com.share2speech --locales ca-ES / es-ES / en-US` la interfície surt en català, castellà i anglès; amb l'idioma del sistema en anglès l'app renderitza `values-en` en lloc del català per defecte |

### Verificació del mode veu → text, del selector de veu i de l'exportació (v2.0.0, emulator Pixel_7a, Android 15)

| Cas | Evidència obtinguda |
|---|---|
| Descàrrega del model | **Descarrega el model** → progrés del `DownloadManager` → `ModelUnzipper` descomprimeix a l'emmagatzematge privat → estat «Model de veu llest». Amb el wifi desactivat la transcripció continua funcionant |
| Dictat | Permís `RECORD_AUDIO` demanat la primera vegada que es dicta; resultats parcials a mesura que es parla; `WaveformView` amb el RMS real; text definitiu a la targeta «Text transcrit» |
| Fitxer d'àudio compartit | `ACTION_SEND` amb `audio/*` → `AudioFileDecoder` converteix a PCM mono 16 kHz (taxa de **sortida** del còdec) → transcripció correcta |
| Exportació d'àudio | `startForeground()` primer de tot (sense `ForegroundServiceDidNotStartInTimeException` a Android 14+); notificació visible; WAV escrit i offerit pel menú Compartir |
| Selector de veu | Triant una veu concreta del motor, la tria sobreviscu a `am force-stop` + reobertura |

### Correccions del dictat (v2.0.1, emulator Pixel_7a, Android 15)

| Cas | Evidència obtinguda |
|---|---|
| Aturada automàtica per silenci | Amb el micròfon obert i sense veu: el botó passa de «Atura el dictat» a «Dictat» sens intervenció de l'usuari (silenci continu de 3 s → `DictationSilence` tanca la sessió i `onListeningStopped` reposa la UI) |
| Frases separades s'acumulen | Cada fragment tancat per Vosk s'afegeix al text confirmat (`TranscriptJoiner`); la hipòtesi parcial es mostra com a previsualització sobre el text ja confirmat. Cobert per 4 proves de JVM |
| Botó Esborra | Netia la targeta de transcripció i torna al text de marcador de posició |

Els 18 casos del pla manual (1-12 text → veu, 13-15 veu → text, 16 selector de veu, 17
exportació d'àudio, 18 rellegir la transcripció) segueixen sent la referència a la secció 9 del
[`README.ca.md`](README.ca.md).

---

## 12. Deutes coneguts i millores futures raonables

- Sense `MediaController`/`MediaSession`: no es pot controlar des de les notificacions del
  sistema. Caldria un `Service` en primer pla (i justificar notificació + permís).
- Sense persistència de velocitat/to: es perden en refredar el procés. Caldria
  `DataStore` (dependència nova) o `SharedPreferences`.
- No es llegeixen PDF ni HTML: només `text/plain`, per disseny.
- El reconeixement només està ajustat al **català** (model petit `ca`). Per a altres idiomes
  caldria descarregar-ne un model per idioma i exposar-ne la tria a la UI.
- Les proves d'UI (`androidTest` amb Espresso) no existeixen: caldria un dispositiu o
  emulator per afegir-hi cobertura instrumentada.
- Les captures de pantalla de la v2.0.0 (pestanya *Veu → text*, exportació d'àudio) encara no
  s'han fet: els READMEs mostren les de la v1.1.0.
