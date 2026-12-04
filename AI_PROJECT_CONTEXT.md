# AI_PROJECT_CONTEXT.md

Context tècnic complet del projecte **Share2Speech** per a persones i assistents d'IA.
Acompanya [`AGENTS.md`](AGENTS.md) (regles de modificació) i [`README.md`](README.md)
(entorn, compilació, instal·lació i proves).

- Llenguatge: **Kotlin 2.0.21**
- Plataform: **Android natiu**, sense motor de joc ni framework multiplataforma
- minSdk **24** · targetSdk **35** · compileSdk **35** · AGP **8.7.3** · Gradle **8.9**
- Cap dependència de tercers a runtime fora d'AndroidX + Material Components (temes/vistes)
- Cap xarxa, cap analítica, cap permís

---

## 1. Propòsit

Quan l'usuari fa servir «Comparteix» en una altra aplicació (navegador, missatgeria, notes),
Share2Speech ha d'aparèixer a la llista de destinacions i, en ser triada, **llegir el text en
veu alta de seguida**, sense premus cap botó. També s'ha poder obrir directament i llegir el
text que l'usuari escrigui al camp manual.

---

## 2. Diagrama de components

```mermaid
flowchart LR
    A[App externa<br/>navegador / missatgeria / notes] -->|ACTION_SEND<br/>text/plain| B[AndroidManifest<br/>intent-filter]
    L[Launcher] -->|ACTION_MAIN| B
    B --> C[MainActivity]
    C -->|intent| D[SharedTextExtractor<br/>nucli pur]
    D -->|String net o null| C
    C -->|speak / stop / setRate / setPitch| E[TextToSpeechManager]
    E -->|text llarg| H[SpeechTextSplitter<br/>nucli pur]
    H -->|llista de fragments| E
    C -->|etiqueta d'idioma| I[SpeechLanguage<br/>nucli pur]
    I -->|Locale candidats| E
    C -->|llegeix i desa l'etiqueta| J[SharedPreferences<br/>share2speech.xml]
    E -->|OnInitListener| F[android.speech.tts.TextToSpeech]
    E -->|1r fragment QUEUE_FLUSH, la resta QUEUE_ADD| F
    F -->|UtteranceProgressListener| E
    E -->|EngineState| C
    C --> G[activity_main.xml<br/>Toolbar · statusDot · languageSpinner · sharedText · manualInput · SeekBar]
```

La fletxa `E → C` (`onStateChange`) és l'única via per actualitzar la UI relacion amb el
motor; la UI no consulta mai `TextToSpeech` directament.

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
| `app/src/main/AndroidManifest.xml` | `<queries>` TTS, activitat única amb `MAIN/LAUNCHER` i `SEND/text/plain`, `singleTask`, `configChanges`, `exported="true"` |
| `MainActivity.kt` | Enllaç vista ↔ gestor, gestió d'intencions, deduplicació, render d'estat, cicle de vida |
| `tts/TextToSpeechManager.kt` | Tot el cicle de vida del motor, selecció d'idioma, paràmetres de veu, cua, alliberament |
| `util/SharedTextExtractor.kt` | Interpretació segura i pura de `EXTRA_TEXT` / `EXTRA_TITLE` |
| `util/SpeechTextSplitter.kt` | Divideix el text en fragments pronunciables (≤1000 caràcters, talls per frase o paraula, mai trenca un parell de caràcters) |
| `util/SpeechLanguage.kt` | Mapa pur etiqueta d'idioma ↔ `Locale`: normalitza (`ca_ES`, `CA-es`), construeix la llista de candidats amb l'idioma triat primer i digue si el motor ha satisfet la tria (`matches()`, compara només l'idioma base) |
| `res/layout/activity_main.xml` | Barra d'aplicació (`Toolbar`), indicador d'estat, selector d'idioma, text rebut, camp «Text a llegir», botons, sliders de velocitat i to. L'arrel paga l'inset del sistema (`fitsSystemWindows`) perquè la barra no tapar la targeta d'estat |
| `res/values/{strings,colors,themes}.xml`, `res/values-en/strings.xml`, `res/values-es/strings.xml`, `res/values-night/colors.xml` | Textos en català (per defecte), anglès i castellà; paleta; tema Material **NoActionBar** DayNight |
| `res/drawable/*`, `res/mipmap-anydpi[-v26]/*` | Icona vectorial (adaptativa + `monochrome` + fallback API 24-25), punt d'estat, fons de targeta |
| `app/src/test/…/SharedTextExtractorTest.kt` | 7 proves unitàries del nucli d'extracció |
| `app/src/test/…/SpeechTextSplitterTest.kt` | 7 proves unitàries del nucli de segmentació (cap pèrdua de contingut, límit respectat, talls segurs) |
| `app/src/test/…/SpeechLanguageTest.kt` | 10 proves unitàries del mapa idioma ↔ `Locale` (normalització, candidats, `matches()`) |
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

### 4.3 Aturada i destrucció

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
6. **Sense `Service` ni `MediaSession`**: decisió conscient. La locució s'atura a `onStop()`;
   afegir un servei en primer pla exigiria notificació persistent i permisos addicionals.
   Per a llegir un text compartit, no compensa.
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

---

## 10. Contractes que s'han de mantenir

- `TextToSpeechManager` és **l'únic** lloc amb referències a `android.speech.tts.*`.
- `speak()` pot cridar-se **abans** que el motor hagi respost: encoła i retorna `true`.
- `speak()` amb text buit retorna `false` i no llença.
- Cap text vàlid pot perdre's: o es llegeix, o queda registrat el motiu pel qual no es pot.
- Després de `shutdown()` l'objecte no es pot reutilitzar; cal crear-ne un de nou.
- `SharedTextExtractor.extractFrom(action, text, title)`, `SpeechTextSplitter.split(text, limit)`
  i `SpeechLanguage` són **pures**: no poden tocar Android. Si s'amplien, s'han d'afegir proves als seus tests.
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

Estat conegut de la darrera verificació (v1.1.0, 4 de desembre de 2026, JDK 21, SDK 35):

| Ordre | Resultat |
|---|---|
| `:app:assembleDebug` | **BUILD SUCCESSFUL** → `app/build/outputs/apk/debug/app-debug.apk` (~5,7 MB) |
| `:app:testDebugUnitTest` | **24 proves, 0 fallades** (`SharedTextExtractorTest` 7 + `SpeechTextSplitterTest` 7 + `SpeechLanguageTest` 10) |
| `:app:lintDebug` | **BUILD SUCCESSFUL**, 0 errors (avisos informatius: `GradleDependency`, `OldTargetApi`, `Typos`…) |
| `:app:assembleRelease` | **BUILD SUCCESSFUL** → `app-release.apk` signat (~1,4 MB, R8 + shrink) |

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

Els 12 casos del pla manual segueixen sent la referència a la secció 9 del
[`README.ca.md`](README.ca.md).

---

## 12. Deutes coneguts i millores futures raonables

- Sense `MediaController`/`MediaSession`: no es pot controlar des de les notificacions del
  sistema. Caldria un `Service` en primer pla (i justificar notificació + permís).
- Sense persistència de velocitat/to: es perden en refredar el procés. Caldria
  `DataStore` (dependència nova) o `SharedPreferences`.
- No es llegeixen PDF ni HTML: només `text/plain`, per disseny.
- La tria de veu concreta (varias veus del mateix idioma) no s'exposa a la UI; es podria
  afegir un `Spinner` alimentat per `Voice` (API 21+).
- Les proves d'UI (`androidTest` amb Espresso) no existeixen: caldria un dispositiu o
  emulator per afegir-hi cobertura instrumentada.
