<p align="center">
  <img src="docs/images/banner.png" alt="Share2Speech" width="860" />
</p>

<h1 align="center">Share2Speech</h1>

<p align="center">
  <a href="README.md"><b>English</b></a> · <b>Català</b><br/>
  📥 <a href="install.ca.md"><b>Guia d'instal·lació</b></a> — instal·leu l'APK en qualsevol Android 7.0+, sense botiga
</p>

<p align="center">
  <a href="https://github.com/elricdog/Share2Speech/releases"><img src="https://img.shields.io/github/v/release/elricdog/Share2Speech?label=versi%C3%B3&color=00695C" alt="Última versió"></a>
  <a href="https://github.com/elricdog/Share2Speech/releases"><img src="https://img.shields.io/github/downloads/elricdog/Share2Speech/total?label=descarregues&color=FF8F00" alt="Descàrregues"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/llic%C3%A8ncia-Apache%202.0-blue.svg" alt="Llicència"></a>
  <a href="https://github.com/elricdog/Share2Speech/actions/workflows/android.yml"><img src="https://img.shields.io/github/actions/workflow/status/elricdog/Share2Speech/android.yml?label=compilaci%C3%B3" alt="Compilació"></a>
  <img src="https://img.shields.io/badge/al%20dispositiu-TTS%20%C2%B7%20STT-00695C" alt="TTS i STT al dispositiu">
</p>

Aplicació nativa d'Android en **Kotlin** que apareix al menú **Comparteix** del sistema.
Comparteix-hi qualsevol text (`text/plain`) — des d'un navegador, un xat o una aplicació de notes
— i **el llegeix en veu alta de seguida**, amb el motor `TextToSpeech` del propi telèfon. Sense
cap clic, sense compte i sense núvol.

Funciona en **dues direccions**, totes dues al dispositiu: *Text → veu* (compartiu text i
escolteu-lo) i *Veu → text* (compartiu un fitxer d'àudio o dicteu, i en rebreu la transcripció).
També podeu exportar el que ha llegit el motor com a fitxer WAV i triar la veu concreta del motor.

* **Zero seguiment.** Sense client HTTP propi, analítica, Firebase ni publicitat. El
  text compartit i l'àudio mai no surten del dispositiu: l'única crida de xarxa és la descàrrega
  puntual del model de reconeixement de veu, feta pel `DownloadManager` del sistema.
* **Veu → text, 100% al dispositiu.** Una segona pestanya transcriu àudio en **català** amb
  [Vosk](https://alphacephei.com/vosk/) i el seu model petit català (~42 MB, es descarrega una
  sola vegada, Apache 2.0). L'àudio no es puja mai: la transcripció es fa al telèfon.
* **Exportació d'àudio.** A Android 10+ (API 29) el botó *Exporta àudio* enregistra el que ha
  llegit el motor i ofereix el WAV al menú Compartir del sistema — només surt del dispositiu si
  el compartiu vosaltres.
* **Pocs permisos, tots justificats.** El text a veu no en necessita cap; el micròfon, la
  notificació i la captura d'àudio només existeixen per al dictat i per a l'exportació, i
  `INTERNET` només per descarregar el model de Vosk. Cadascun està justificat al manifest.
* **Una dependència addicional**: `com.alphacephei:vosk-android` per al reconeixement al
  dispositiu. Sense Compose, sense Hilt, sense Room, sense corrutines — vistes clàssiques i un
  cicle de vida simple, a propòsit.
* **Lectura automàtica**, encara que la compartició arribi abans que el motor hagi acabat
  d'inicialitzar-se.
* **Català primer**: `ca-ES` → `es-ES` → `en-US` → idioma del dispositiu → anglès genèric.
* **L'idioma de la veu el trieu vosaltres**: *Automàtic*, català, castellà o anglès des de la
  pantalla principal. La tria es desa i es torna a aplicar a cada arrencada. La interfície, a
  més, segueix l'idioma del telèfon: **català, castellà o anglès**.
* **El text compartit es queda al camp**: el que compartiu també s'escriu al camp «Text a
  llegir», així que podeu prémer *Llegeix* tantes vegades com vulgueu (després d'Aturar, a
  una altra velocitat o en un altre idioma) sense tornar a l'aplicació d'origen.
* **Textos llargs**: fins a 20.000 caràcters, dividits en locucions encadenades.
* **Sense lectures duplicades** ni en girar el dispositiu.
* **Una ona que es mou**: el `WaveformView` propi s'anima mentre el motor parla i mostra el nivell
  RMS real del micròfon mentre dicteu.

El document complet d'instal·lació, compilació, proves i decisions tècniques és aquest fitxer.
La versió en anglès és al [README.md](README.md); la guia per a qui només vol instal·lar l'app és
a [install.ca.md](install.ca.md).

Si el projecte vos'estalvia llegir una pantalla enlloc, podeu donar-vos-hi suport — l'app té
un botó **«Donació per PayPal»** al peu de les dues pestanyes (des de la v2.0.2):

<p align="center">
  <a href="https://paypal.me/elricdog"><img src="https://img.shields.io/badge/PayPal-Donar-00457C?logo=paypal&logoColor=white" alt="Donar amb PayPal"></a>
  <a href="https://github.com/sponsors/elricdog"><img src="https://img.shields.io/badge/GitHub_Sponsors-Donar-ea4aaa?logo=githubsponsors&logoColor=white" alt="Donar a GitHub Sponsors"></a>
</p>

---

Aplicació Android nativa (Kotlin) que apareix com a destinació de l'opció **«Comparteix»**
d'altres aplicacions i llegeix el text rebut **en veu alta immediatament**, sense cap
interacció addicional, amb el motor natiu `android.speech.tts.TextToSpeech`.

- Paquet: `com.share2speech` (les muntatges de depuració: `com.share2speech.debug`)
- Idioma de la UI: **català (per defecte), castellà o anglès**, segons l'idioma configurat a Android
- Prioritat de veu: **ca-ES → es-ES → en-US → idioma del dispositiu**, amb un selector per forçar-ne una
- Dos modes: **text → veu** (lectura automàtica) i **veu → text** (transcripció local amb Vosk)
- Permisos mínims i justificats; el text compartit i l'àudio **mai no surten del dispositiu**
  (l'única xarxa és la descàrrega puntual del model de veu)

📥 Per instal·lar l'aplicació al telèfon, sense compilar: **[install.ca.md](install.ca.md)**.

## Captures de pantalla

| **Motor llest** — la targeta d'estat es posa verda quan hi ha una veu disponible, amb el selector d'idioma just a sota. | **Destinació de Compartir** — Share2Speech apareix al menú Compartir del sistema per a text pla. |
|---|---|
| <img src="docs/screenshots-ca/01-engine-ready.png" width="200" alt="Pantalla principal, motor llest"> | <img src="docs/screenshots-ca/02-share-sheet.png" width="200" alt="Menú Compartir del sistema"> |

| **Lectura automàtica** — el text compartit apareix a la targeta, s'escriu al camp «Text a llegir» i comença a llegir-se tot sol. | **Text llarg** — un text de 2.400 caràcters es divideix en locucions i se llegeix sencer. |
|---|---|
| <img src="docs/screenshots-ca/03-auto-read.png" width="200" alt="Lectura d'un text compartit"> | <img src="docs/screenshots-ca/04-long-text.png" width="200" alt="Text llarg llegit"> |

| **Idioma de lectura** — *Automàtic*, català, castellà o anglès: el motor canvia de seguida i la tria es desa. | **Sense motor, sense fallada** — amb el motor TTS desactivat l'app mostra un error clar i continua usable. |
|---|---|
| <img src="docs/screenshots-ca/05-language-picker.png" width="200" alt="Selector de l'idioma de lectura"> | <img src="docs/screenshots-ca/06-engine-unavailable.png" width="200" alt="Estat sense motor de veu"> |

| **Veu → text** — la segona pestanya transcriu àudio 100% al dispositiu amb Vosk: comparteix un fitxer d'àudio o dicta amb el micròfon; el text es pot copiar, compartir o llegir en veu alta. | **Selector de veu** — tria qualsevol veu que ofereixi el motor TTS; la tria es recorda en reiniciar. |
|---|---|
| <img src="docs/screenshots-ca/07-stt-pane.png" width="200" alt="Pestanya veu a text"> | <img src="docs/screenshots-ca/08-voice-picker.png" width="200" alt="Selector de veu"> |

*(Captures fetes a un emulator Pixel 7a amb Android 15. La versió anglesa del README fa servir les
mateixes pantalles en anglès, a [`docs/screenshots/`](docs/screenshots/).)*

---

## 1. Taula de versions (aquestes han quedat verificades compilant)

| Component | Versió |
|---|---|
| Android Gradle Plugin (AGP) | **8.7.3** |
| Gradle (wrapper) | **8.9** |
| Kotlin (KGP) | **2.0.21** |
| JDK | **17 o 21** (verificat amb Corretto 21) |
| compileSdk / targetSdk | **35** |
| minSdk | **24** (Android 7.0) |
| Build Tools | **35.0.0** |
| `androidx.core:core-ktx` | 1.15.0 |
| `androidx.appcompat:appcompat` | 1.7.0 |
| `com.google.android.material:material` | 1.12.0 |
| `com.alphacephei:vosk-android` | 0.3.47 (Apache 2.0, STT al dispositiu) |
| `junit:junit` (només tests) | 4.13.2 |

Totes les versions es declaren en un únic lloc: [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

---

## 2. Arquitectura en 60 segons

La interfície té dues pestanyes, i cada una té el seu propi canal:

```
Pestanya «Text → veu»                                Pestanya «Veu → text»
─────────────────────                                ─────────────────────
Intent ACTION_SEND (text/plain)                      Intent ACTION_SEND (audio/*)
        │                                             o botó «Dicta» (micròfon)
        ▼                                             │
MainActivity ──► SharedTextExtractor                   ▼
        │                                    stt/AudioFileDecoder
        ▼                                    (MediaExtractor/Codec → PCM mono 16 kHz)
TextToSpeechManager ──► TextToSpeech                        │
        ├─ OnInitListener (asíncron)                        ▼
        ├─ SpeechLanguage (ca → es → en → dispositiu)  stt/OnDeviceTranscriber
        ├─ SpeechTextSplitter (text llarg)                  │  Vosk, fora de línia
        ├─ QUEUE_FLUSH i després QUEUE_ADD                  │  resultats parcials + RMS
        ├─ AudioCaptureService (MediaProjection,            ▼
        │    exportació WAV, API 29+)             targeta de transcripció:
        └─ shutdown() a onDestroy()                        │  copia · comparteix · llegir en veu alta
                │                                    util/PcmTools · util/WavFile (purs)
                └─► PcmTools + WavFile ──► WAV ──► FileProvider ──► menú Compartir
                        ▲
        SharedPreferences ┘  (etiqueta d'idioma i veu, restaurades a onCreate)
        stt/VoskModelDownloader + ModelUnzipper: ~42 MB una sola vegada (DownloadManager)
```

Fitxers clau:

| Fitxer | Responsabilitat |
|---|---|
| [`MainActivity.kt`](app/src/main/java/com/share2speech/MainActivity.kt) | UI, cicle de vida, pestanyes, intencions (text i àudio), deduplicació |
| [`tts/TextToSpeechManager.kt`](app/src/main/java/com/share2speech/tts/TextToSpeechManager.kt) | tot el TextToSpeech (inicialització, idioma, veu, paràmetres, locució, alliberament) |
| [`tts/AudioCaptureService.kt`](app/src/main/java/com/share2speech/tts/AudioCaptureService.kt) | servei en primer pla (`mediaProjection`) que captura la sortida del motor i en fa un WAV (API 29+) |
| [`stt/OnDeviceTranscriber.kt`](app/src/main/java/com/share2speech/stt/OnDeviceTranscriber.kt) | cicle de vida del model i del reconèixer de Vosk; transmissió del micròfon amb resultats parcials |
| [`stt/VoskModelDownloader.kt`](app/src/main/java/com/share2speech/stt/VoskModelDownloader.kt) | descàrrega puntual del model català amb el `DownloadManager` del sistema, amb progrés |
| [`stt/ModelUnzipper.kt`](app/src/main/java/com/share2speech/stt/ModelUnzipper.kt) | descomprimeix el model a l'emmagatzematge privat, rebutjant entrades que surtin del directori destí |
| [`stt/AudioFileDecoder.kt`](app/src/main/java/com/share2speech/stt/AudioFileDecoder.kt) | `MediaExtractor` + `MediaCodec` → PCM mono de 16 kHz, la taxa que espera Vosk |
| [`util/PcmTools.kt`](app/src/main/java/com/share2speech/util/PcmTools.kt) · [`util/WavFile.kt`](app/src/main/java/com/share2speech/util/WavFile.kt) | utilitats pures de PCM i WAV (16 bits *little-endian*) per a la captura, la decodificació i l'exportació |
| [`util/SharedTextExtractor.kt`](app/src/main/java/com/share2speech/util/SharedTextExtractor.kt) | interpretació segura de `EXTRA_TEXT` / `EXTRA_TITLE` |
| [`util/SpeechTextSplitter.kt`](app/src/main/java/com/share2speech/util/SpeechTextSplitter.kt) | divideix un text llarg en locucions (els motors TTS rebutgen entrades masses grans) |
| [`util/SpeechLanguage.kt`](app/src/main/java/com/share2speech/util/SpeechLanguage.kt) | mapa pur entre l'etiqueta d'idioma desada a les preferències i els `Locale` candidats que es proposen al motor |
| [`ui/WaveformView.kt`](app/src/main/java/com/share2speech/ui/WaveformView.kt) | vista pròpia: barres animades en llegir i nivells RMS reals en dictar |
| [`res/layout/activity_main.xml`](app/src/main/res/layout/activity_main.xml) | interfície (barra d'aplicació inclosa, per no dependre de l'ActionBar) |
| [`res/values/strings.xml`](app/src/main/res/values/strings.xml) + [`values-en`](app/src/main/res/values-en/strings.xml) + [`values-es`](app/src/main/res/values-es/strings.xml) | textos en català (per defecte), anglès i castellà |
| [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) | intent filters, `<queries>` TTS, `singleTask`, `configChanges` |

Explicació completa: [`AI_PROJECT_CONTEXT.md`](AI_PROJECT_CONTEXT.md).
Regles per a assistents d'IA: [`AGENTS.md`](AGENTS.md) i [`REGENERATE_PROMPT.md`](REGENERATE_PROMPT.md).

---

## 3. Arbre del projecte

```
Share2Speech/
├── AGENTS.md
├── AI_PROJECT_CONTEXT.md
├── REGENERATE_PROMPT.md
├── README.md
├── .gitignore
├── build.gradle.kts                  // arrel: només declara plugins
├── settings.gradle.kts               // repositoris + mòdul :app
├── gradle.properties
├── gradlew / gradlew.bat             // wrapper Gradle 8.9
├── signing.properties.example        // plantilla de signatura (copiar a signing.properties)
├── local.properties                  // Generat a mà: sdk.dir=... (no es comita)
├── .vscode/settings.json
├── gradle/
│   ├── libs.versions.toml            // catàleg de versions
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── java/com/share2speech/
        │   │   ├── MainActivity.kt
        │   │   ├── tts/TextToSpeechManager.kt
        │   │   ├── tts/AudioCaptureService.kt             // exportació WAV (API 29+, primer pla)
        │   │   ├── stt/                                   // veu → text al dispositiu (Vosk)
        │   │   ├── ui/WaveformView.kt                     // ona animada
        │   │   ├── util/SharedTextExtractor.kt
        │   │   ├── util/SpeechLanguage.kt                 // etiqueta d'idioma ↔ Locale
        │   │   ├── util/SpeechTextSplitter.kt
        │   │   ├── util/PcmTools.kt                       // utilitats de PCM (pures)
        │   │   └── util/WavFile.kt                        // escriptor de WAV (pur)
        │   └── res/
        │       ├── drawable/{ic_launcher_background,ic_launcher_foreground,ic_status_dot,bg_card}.xml
        │       ├── layout/activity_main.xml
        │       ├── mipmap-anydpi/{ic_launcher,ic_launcher_round}.xml          // API 24-25
        │       ├── mipmap-anydpi-v26/{ic_launcher,ic_launcher_round}.xml      // API 26+
        │       ├── values/{strings,colors,themes}.xml     // català (per defecte)
        │       ├── values-en/strings.xml                  // anglès
        │       ├── values-es/strings.xml                  // castellà
        │       └── values-night/colors.xml
        ├── test/java/com/share2speech/util/SharedTextExtractorTest.kt
        ├── test/java/com/share2speech/util/SpeechLanguageTest.kt
        ├── test/java/com/share2speech/util/SpeechTextSplitterTest.kt
        ├── test/java/com/share2speech/util/PcmToolsTest.kt
        └── test/java/com/share2speech/util/WavFileTest.kt
```

---

## 4. Configuració de l'entorn

### 4.1 JDK compatible

Cal JDK **17 o 21**. AGP 8.7 no funciona amb JDK 11 ni inferiors.

**Windows (PowerShell)** — amb [winget](https://learn.microsoft.com/windows/package-manager/):

```powershell
winget install --id Amazon.Corretto.21.JDK -e
# Comprovar:
java -version
$env:JAVA_HOME
```

Si `JAVA_HOME` no queda definit, configureu-lo (substituiu el camí si escau):

```powershell
[Environment]::SetEnvironmentVariable("JAVA_HOME", "C:\Program Files\Amazon Corretto\jdk21.0.9_10", "User")
```

**Linux (Debian/Ubuntu)** / **macOS (Homebrew)**:

```bash
# Debian/Ubuntu
sudo apt update && sudo apt install -y openjdk-21-jdk
export JAVA_HOME=$(dirname $(dirname $(readlink -f $(which java))))

# macOS
brew install --cask corretto@21
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

### 4.2 Android SDK (cmdline-tools)

No cal Android Studio. N'hi ha prou amb les *command line tools*:

**Windows (PowerShell)**:

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
New-Item -ItemType Directory -Force -Path "$sdk\cmdline-tools" | Out-Null
Invoke-WebRequest `
  -Uri "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip" `
  -OutFile "$env:TEMP\cmdline.zip"
Expand-Archive "$env:TEMP\cmdline.zip" -DestinationPath "$env:TEMP\cmdline" -Force
Move-Item "$env:TEMP\cmdline\cmdline-tools" "$sdk\cmdline-tools\latest" -Force
```

**Linux / macOS**:

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
mkdir -p "$ANDROID_HOME/cmdline-tools"
curl -o /tmp/cmdline.zip \
  https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
unzip -q /tmp/cmdline.zip -d /tmp/cmdline
mv /tmp/cmdline/cmdline-tools "$ANDROID_HOME/cmdline-tools/latest"
```

### 4.3 Paquets d'SDK necessaris

**Windows (PowerShell)**:

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$bt = "$sdk\cmdline-tools\latest\bin\sdkmanager.bat"
& $bt --licenses
& $bt "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

**Linux / macOS**:

```bash
yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
  "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

### 4.4 Variables d'entorn

**Windows (PowerShell, permanent per a l'usuari)**:

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
[Environment]::SetEnvironmentVariable("ANDROID_HOME", $sdk, "User")
[Environment]::SetEnvironmentVariable(
  "Path", "$([Environment]::GetEnvironmentVariable('Path','User'));$sdk\platform-tools;$sdk\cmdline-tools\latest\bin", "User")
# Reiniciar la sessió de VS Code perquè s'aplichi.
```

**Linux / macOS** (afegir a `~/.bashrc` o `~/.zshrc`):

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"          # compatibilitat retro
export PATH="$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin"
```

### 4.5 `local.properties`

Gradle necessita saber on és l'SDK. Creeu `local.properties` a l'arrel (no es comita):

```properties
# Windows (els barres invertides s'han d'escapar amb \)
sdk.dir=C\:\\Users\\el-teu-usuari\\AppData\\Local\\Android\\Sdk
```

```properties
# Linux / macOS
sdk.dir=/home/el-teu-usuari/Android/Sdk
```

Si `ANDROID_HOME` està exportat, AGP també la pot detectar sense aquest fitxer.

### 4.6 Obertura del projecte a Visual Studio Code

```powershell
cd C:\ruta\a\Share2Speech
code .
```

Extensions recomanades (no obligatòries per compilar):

- **Extension Pack for Java** (`vscjava.vscode-java-pack`) — importa el projecte Gradle i dona
  IntelliSense de Kotlin/Java via `redhat.java` + `java-extension-pack`.
- **Kotlin** (`fwcd.kotlin`) — suport de llenguatge Kotlin.
- **Material Icon Theme** (opcional).

> El projecte **no depend d'Android Studio**: tot es conduïx amb Gradle des del terminal
> integrat (`Ctrl+` `) i s'edita amb VS Code.

### 4.7 Sincronització i preparació de Gradle

```powershell
# Windows (PowerShell)
cd C:\ruta\a\Share2Speech
.\gradlew.bat --version        # valida el wrapper (Gradle 8.9) i el JDK
.\gradlew.bat tasks --console=plain
```

```bash
# Linux / macOS
./gradlew --version
./gradlew tasks --console=plain
```

La primera execució descarrega la distribució de Gradle i les dependències (uns minuts).

---

## 5. Compilació

### 5.1 APK de depuració

```powershell
# Windows
.\gradlew.bat :app:assembleDebug
```

```bash
# Linux / macOS
./gradlew :app:assembleDebug
```

L'APK queda a:

| Sistema | Ruta |
|---|---|
| Windows | `app\build\outputs\apk\debug\app-debug.apk` |
| Linux/macOS | `app/build/outputs/apk/debug/app-debug.apk` |

Per veure'n la mida i el contingut:

```powershell
Get-ChildItem .\app\build\outputs\apk\debug\
# L'eina aapt2 permet inspeccionar l'APK:
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\aapt2.exe" dump badging .\app\build\outputs\apk\debug\app-debug.apk
```

### 5.2 Proves unitàries i anàlisi estàtica

```powershell
.\gradlew.bat :app:testDebugUnitTest   # 41 proves: SharedTextExtractor + SpeechTextSplitter + SpeechLanguage + PcmTools + WavFile + DictationSilence + TranscriptJoiner
.\gradlew.bat :app:lintDebug           # informe a app/build/reports/lint-results-debug.html
.\gradlew.bat :app:assembleRelease     # release minificat (R8), sense signar
.\gradlew.bat clean                    # neteja
```

---

## 6. Generació i signatura de l'APK de producció

### 6.1 Crear el keystore (una sola vegada)

```powershell
# Windows (PowerShell)
keytool -genkeypair -v -keystore share2speech.jks -alias share2speech `
  -keyalg RSA -keysize 2048 -validity 10000
```

```bash
# Linux / macOS
keytool -genkeypair -v -keystore share2speech.jks -alias share2speech \
  -keyalg RSA -keysize 2048 -validity 10000
```

### 6.2 Configurar la signatura

Copieu `signing.properties.example` a `signing.properties` i ompliu-lo:

```properties
STORE_FILE=share2speech.jks
STORE_PASSWORD=la-vostra-contrasenya
KEY_ALIAS=share2speech
KEY_PASSWORD=la-vostra-contrasenya
```

També es poden usar variables d'entorn (`STORE_FILE`, `STORE_PASSWORD`, `KEY_ALIAS`,
`KEY_PASSWORD`), recomanable en CI. **Ni el `.jks` ni `signing.properties` es comiten**
(ja són a `.gitignore`).

```powershell
.\gradlew.bat :app:assembleRelease
# Resultat: app\build\outputs\apk\release\app-release.apk (signat)
```

Si no hi ha configuració de signatura, es genera `app-release-unsigned.apk`.

### 6.3 Signar a mà un APK sense signar (alternativa)

```powershell
$bt = "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0"
& "$bt\apksigner.bat" verify --print-certs .\app\build\outputs\apk\release\app-release.apk
```

### 6.4 Publicar una versió

Les versions es publiquen des d'aquest repositori (no des de Google Play):

1. Pugeu `versionCode` i `versionName` a [`app/build.gradle.kts`](app/build.gradle.kts) i
   afegiu una entrada a [`CHANGELOG.md`](CHANGELOG.md).
2. Etiqueteu i envieu:

   ```powershell
   git tag -a v1.0.1 -m "Share2Speech v1.0.1"
   git push origin v1.0.1
   ```

3. [`.github/workflows/release.yml`](.github/workflows/release.yml) compila l'APK, en calcula el
   SHA-256 i obre la publicació de GitHub amb l'APK adjunt.

Perquè el workflow generi un APK **instal·lable** cal la clau de signatura, a
*Configuració → Secrets i variables → Actions*:

| Secret | Valor |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 keystore/share2speech-release.jks` |
| `KEYSTORE_PASSWORD` | contrasenya del keystore |
| `KEY_ALIAS` | `share2speech` |
| `KEY_PASSWORD` | contrasenya de la clau |

Sense aquests secrets, una execució desencadenada per un **tag** s'atura amb un error en lloc de
publicar: un APK sense signar no s'instal·la i substituiria l'actiu (i el SHA-256) d'una release
ja publicada. Executant el workflow a mà (`workflow_dispatch`) sí que s'obté un APK sense signar per
provar. El keystore no s'ha de comitar mai (`*.jks` i `signing.properties` són al `.gitignore`)
i perdre'l vol dir no poder actualitzar cap instal·lació existent.

---

## 7. Instal·lació manual amb depuració USB (ADB)

### 7.1 Activar opcions de desenvolupador

1. **Ajustos → Informació del telèfon** (o «Sobre el telèfon»).
2. Toqueu **7 vegades** «Número de muntatge» (Build number). Apareix el toast
   «Ara ets desenvolupador».
3. **Ajustos → Sistema → Opcions de desenvolupament** (en alguns fabricants:
   Ajustos → Opcions de desenvolupament).

### 7.2 Activar depuració USB

Dins **Opcions de desenvolupament**: activeu **Depuració USB**.
Opcionalment, activeu *Desbloqueo USB (OEM unlocking)* només si necessiteu `fastboot`.

### 7.3 Connectar i autoritzar

Connecteu el cable USB (dades, no només càrrega) i, al telèfon, accepteu el diàleg
**«Permetir depuració USB?»** marcant *Sempre des d'aquest ordinador*.

```powershell
adb devices
```

Sortida esperada:

```
List of devices attached
R58M12ABCDE       device
```

Estats alternatius:

| Sortida | Significat / solució |
|---|---|
| (buit) | Cable de càrrega, port USB o controlador. Proveu un altre port/cable. |
| `unauthorized` | No heu acceptat el diàleg de depuració. `adb kill-server; adb devices` i accepteu. |
| `offline` | `adb kill-server` i torneu a connectar. |

Si `adb` no es troba:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" devices
```

### 7.4 Instal·lar

```powershell
# Instal·lació inicial (o després de desinstal·lar)
adb install -r -t .\app\build\outputs\apk\debug\app-debug.apk
```

| Opció | Efecte |
|---|---|
| `-r` | Reemplaça una instal·lació existent conservant les dades (actualització). |
| `-t` | Permet APKs de depuració (test packages). |
| `-d` | Permet instal·lar una versió amb `versionCode` inferior. |
| `-g` | Atorga tots els permisos (no n'hi ha cap, en aquest projecte). |

Instal·lar només en un dispositiu concret quan n'hi ha diversos:

```powershell
adb -s R58M12ABCDE install -r -t .\app\build\outputs\apk\debug\app-debug.apk
```

Instal·lació immediata amb Gradle (equivalent, fa servir `ADB_INSTALL_TIMEOUT`):

```powershell
.\gradlew.bat :app:installDebug
```

### 7.5 Desinstal·lar

```powershell
adb uninstall com.share2speech.debug   # muntatge de depuració
adb uninstall com.share2speech         # muntatge de producció
```

### 7.6 Registres (logcat)

```powershell
# Filtrar les etiquetes de l'aplicació
adb logcat -c                                  # neteja el buffer
adb logcat -s MainActivity:V TtsManager:V

# Tot el registre de l'aplicació (per etiqueta de procés)
adb logcat --pid=(adb shell pidof -s com.share2speech.debug)

# Bolcat a fitxer per adjuntar-lo en un informe d'error
adb logcat -d -v time > s2s_logcat.txt
```

> En Windows, `--pid=$(...)` de bash s'escriu `--pid=(...)` en PowerShell.

### 7.7 Llançar i simular una compartició des del terminal

Molt útil per al pla de proves (secció 9) sense haver de tocar el telèfon:

```powershell
# Obrir l'aplicació directament
adb shell am start -n com.share2speech.debug/com.share2speech.MainActivity

# Simular «Comparteix → Share2Speech» amb text pla
adb shell am start -a android.intent.action.SEND -t text/plain `
  --es android.intent.extra.TEXT "Prova de veu en català" `
  -n com.share2speech.debug/com.share2speech.MainActivity

# Simular una compartició amb text buit (cas d'error)
adb shell am start -a android.intent.action.SEND -t text/plain `
  --es android.intent.extra.TEXT "   " `
  -n com.share2speech.debug/com.share2speech.MainActivity
```

```bash
# Linux / macOS (mateix, amb $ per a la interpolació)
adb shell am start -a android.intent.action.SEND -t text/plain \
  --es android.intent.extra.TEXT "Prova de veu en català" \
  -n com.share2speech/com.share2speech.MainActivity
```

---

## 8. Decisions tècniques rellevants

| Decisió | Motiu |
|---|---|
| `<queries>` amb `android.intent.action.TTS_SERVICE` al manifest | Des d'Android 11, sense declaració de visibilitat el sistema no pot veure els motors TTS i la inicialització falla amb `ERROR_SERVICE`. No s'usa `QUERY_ALL_PACKAGES` (permís sensible rebutjat per Play). |
| Cinc `<uses-permission>`, cadascun amb un sol ús | `RECORD_AUDIO` només per al dictat, `POST_NOTIFICATIONS` només per a la notificació de captura, `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PROJECTION` només per a l'exportació WAV i `INTERNET` només perquè el `DownloadManager` del sistema pugui descarregar el model de Vosk. El text a veu continua sense necessitar-ne cap. |
| Vosk per al reconeixement de veu | Apache 2.0, s'executa sencer al telèfon i porta el millor model petit **català** lliure (~42 MB). Cap STT al núvol, cap compte, cap facturació per minut — i cap àudio que surti del dispositiu. |
| El model es descarrega una sola vegada, pel sistema | El `DownloadManager` mostra el seu progrés i la seva notificació i sobreviu quan l'app passa a segon pla; `ModelUnzipper` rebutja les entrades que sortissin de l'emmagatzematge privat. Després, l'app és completament fora de línia. |
| L'exportació d'àudio és un servei en primer pla de tipus `mediaProjection` | Obligatori des d'Android 14. L'inicia l'usuari, mostra una notificació visible i s'atura en acabar la locució: no és un grabador en segon pla. |
| `launchMode="singleTask"` | Una nova compartició arriba per `onNewIntent()` en lloc d'apilar còpies de l'activitat. |
| `configChanges` (rotació, teclat, uiMode…) | Evita recrear l'activitat i reinicialitzar el motor, causa típica de **lectures duplicades**. |
| Deduplicació text + finestra de 3 s | Cobreix el reenviament de la mateixa `Intent` quan el sistema recrea l'activitat. |
| `QUEUE_FLUSH` + `stop()` previ | Mai no queden locucions anteriors pendents. |
| Text en cua si el motor encara **no ha respost** | Mentre el `OnInitListener` no s'ha executat, el text es queda en cua i es llegeix tot i que la compartició arribi abans que el motor: la lectura arrenca sola dins `OnInitListener`, sense interacció. |
| Textos llargs dividits en locucions (`SpeechTextSplitter`) | Els motors TTS (p. ex. el de Google) rebutgen entrades masses grans amb `ERROR_INVALID_REQUEST (-8)`. Es divideix per frases en trossos de ≤1000 caràcters i s'encadenen amb `QUEUE_ADD` després del primer `QUEUE_FLUSH`. |
| `shutdown()` només a `onDestroy()`; `stop()` a `onStop()` | Alliberament correcte i cap àudio en segon pla, a part de la captura explícita d'exportació, que s'atura quan acaba la locució. |
| `SharedTextExtractor` com a objecte pur | Testable a JVM sense Robolectric; aïlla el tractament d'intencions malformades (`ClassCastException` per extras no-String). |
| UI amb vistes clàssiques + `findViewById` | Sense Compose ni ViewBinding: pila mínima, compilació ràpida, edició còmoda des de VS Code. |
| `monochrome` a la icona adaptativa | Icones temàtiques d'Android 13+. |
| Tema `NoActionBar` i barra d'aplicació com a `Toolbar` dins del layout | Android 15 (API 35) obliga les apps amb `targetSdk 35` a dibuixar d'extrem a extrem, i l'ActionBar d'AppCompat quedava **a sobre** de la targeta «Motor de veu». Amb la barra dins del flux normal i `android:fitsSystemWindows="true"` a l'arrel, no se superposa ni a Android 7 ni a Android 15. |
| L'idioma triat es desa a `SharedPreferences` i s'aplica amb `applyPreferredLanguage()` | Recrear el motor seria car trencaria la lectura automàtica: només es torna a resoldre el `Locale`. Si la tria arriba mentre el motor encara s'inicia, `pendingText` es conserva intacte. |
| L'idioma del motor i l'idioma de la interfície són coses separades | La UI la tria Android segons l'idioma del sistema (fitxers `values`, `values-en`, `values-es`); la veu la tria l'usuari. Posar un selector d'idioma d'aplicació dins l'app duplicaria l'estat sense benefici. |
| El text compartit s'escriu també al camp «Text a llegir» | Per poder-lo rellegir, pausar-lo o canviar-lo d'idioma sense tornar a l'app d'origen. Es retalla al mateix límit que la previsualització però **sense** l'el·lipsi, perquè no es locucioni. |

---

## 9. Pla de proves i verificació

Requisit previ: un dispositiu o emulator amb Android 7.0+ i un motor TTS instal·lat
(**Ajustos → Idiomes → Sortida de text a veu**). Per provar el català cal un motor que
l'ofereixi (p. ex. Google Text-to-Speech amb el paquet de veu `ca-ES` descarregat).

Els casos 1-12 cobreixen el mode **text → veu**; els casos 13-15 el mode **veu → text**
(cal el model de Vosk descarregat i, per al cas 14, un micròfon), el 16 el selector de veu i
els casos 17-18 l'exportació d'àudio (Android 10+).

| # | Cas | Acció | Resultat esperat |
|---|---|---|---|
| 1 | Obertura directa | `adb shell am start -n com.share2speech.debug/com.share2speech.MainActivity` o icona de l'inici | Indicador passa de *iniciant…* (groc) a **llest (ca-ES)** (verd). Cap lectura. |
| 2 | Compartir des del navegador | Chrome: seleccioneu text → *Comparteix* → **Share2Speech** | El text apareix a «Text rebut» i comença a llegir-se tot sol. |
| 3 | Compartir des de missatgeria | Telegram/WhatsApp: reenvia un missatge de text | El text es llegeix una sola vegada. |
| 4 | Compartir des de notes | Google Keep / Notes: *Comparteix text* | El contingut de la nota es llegeix. |
| 5 | Text llarg | Compartir un article de ~10.000 caràcters | Es llegeix **sencer**: es retalla a 20.000 caràcters i es divideix en locucions encadenades (≤1000 caràcters cadascuna, tallades per frases); la previsualitat s'acaba amb «…»; la UI no es bloqueja. |
| 6 | Contingut buit o invàlid | Compartir text buit, o només un `content://` sense títol (vegeu §7.7) | Cap lectura; toast «La intenció rebuda no conté text vàlid»; cap `FATAL` a `logcat`. |
| 7 | Motor no disponible | Desactiveu el motor TTS (Ajustos → Aplicacions → Mostra sistemes → *Text to speech* → Desactiva) i reinicieu l'app | Indicador vermell «no n'hi ha cap instal·lat» o codi d'error; l'app continua usable; cap crash. |
| 8 | Selecció d'idioma (automàtica) | Canvieu l'idioma del dispositiu (català → castellà → anglès) i torneu a obrir, amb el selector a *Automàtic* | L'etiqueta mostra l'idioma aplicat. Amb `ca-ES` disponible es llegeix en català; si no, cau a `es-ES` i després a `en-US`. La **interfície** també canvia d'idioma (català / castellà / anglès). |
| 9 | Aturar durant la lectura | Prem **Atura** mentre llegeix | Silenci immediat; la cua queda buida. |
| 10 | Sense lectures duplicades | Compartir el mateix text dues vegades en menys de 3 s; girar el dispositiu mentre llegeix; prémer *Recent → tornar* | Una sola locució per compartició; la rotació no reinicia la lectura ni la duplica. |
| 11 | Selector d'idioma de lectura | Obriu **Idioma de lectura** i trieu *Castellà*, *Anglès* i finalment *Automàtic* | L'etiqueta d'estat passa a `(es-ES)`, `(en-US)` i torna a `(ca-ES)` a l'instant, sense reiniciar l'app. Si el motor no té veu d'aquell idioma, es fa servir el següent candidat i apareix un avís. Forçant la parada i reencetant l'app, la tria es manté. |
| 12 | Rellegir el text compartit | Compartir un text, prémer **Atura** i després **Llegeix** (o canviar la velocitat i tornar a llegir) | El text compartit ja és escrit al camp «Text a llegir» i es torna a llegir sencer, sense tornar a passar per l'aplicació d'origen. |
| 13 | Descarregar el model de veu | Pestanya **Veu → text** → **Descarrega el model** (necessita internet una sola vegada) | La barra de progrés avança i al acabar l'estat passa a «Model de veu llest». El model (~42 MB) queda a l'emmagatzematge privat; amb el wifi desactivat la transcripció continua funcionant. |
| 14 | Dictar amb el micròfon | Pestanya **Veu → text** → **Dicta**; la primera vegada es demana el permís `RECORD_AUDIO` | L'ona mostra el nivell real del micròfon, els resultats parcials apareixen mentre es parla i, en aturar, el text queda a la targeta «Text transcrit» amb les accions *Copia*, *Comparteix el text* i *Llegit en veu alta*. Sense permís, l'app avisa i no es penja. |
| 15 | Transcriure un fitxer d'àudio compartit | Des d'un gravador: *Comparteix* → **Share2Speech** amb un `.m4a`/`.wav` | L'app s'obre a la pestanya **Veu → text** i transcriu el fitxer (decodificat a PCM mono de 16 kHz). Un fitxer no àudio o corrupte produeix un avís clar, sense crash. |
| 16 | Selector de veu | A la pestanya **Text → veu**, obrir **Veu** i triar una veu concreta (i després *Veu predeterminada del motor*) | La veu canvia de seguida i la tria sobreviscu a un tancament forçat de l'app. |
| 17 | Exportar l'àudio (API 29+) | Prem **Exporta àudio** i accepta el diàleg de captura de pantalla | Surt una notificació visible del servei de captura; en acabar la locució es desa un WAV a l'emmagatzematge privat i s'obre el menú Compartir amb el fitxer. Sense compartir-lo, el fitxer no surt del dispositiu. A Android 9 o anterior el botó no s'oferix. |
| 18 | Rellegir la transcripció | A la pestanya **Veu → text**, prémer **Llegit en veu alta** sobre una transcripció | El text transcrit passa al motor TTS i es llegeix en veu alta (a la pestanya **Text → veu**). |

Proves addicionals de regressió:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Registres útils durant la comprovació:

```powershell
adb logcat -s MainActivity:V TtsManager:V
```

---

## 10. Solució de problemes

| Symptom | Causa probable | Solució |
|---|---|---|
| `ERROR: JAVA_HOME is set to an invalid directory` | JDK mal apuntat | Comproveu `java -version` i `JAVA_HOME` (§4.1). |
| `SDK location not found` | Falta `local.properties` o `ANDROID_HOME` | §4.4 i §4.5. |
| `Failed to find target with hash string 'android-35'` | Paquet d'SDK absent | `sdkmanager "platforms;android-35" "build-tools;35.0.0"`. |
| L'aplicació no apareix a «Comparteix» | APK no instal·lat, o el filtre no coincideix (ni `text/plain` ni `audio/*`) | Reinstal·leu; a Android 11+ reinicieu el telèfon després d'instal·lar. |
| El dictat no fa res o la targeta del model és buida | El model de Vosk encara no és descarregat | Pestanya **Veu → text** → **Descarrega el model** (~42 MB, una sola vegada). El permís del micròfon es demana al primer dictat. |
| **Exporta àudio** no fa res | L'exportació requereix **Android 10 (API 29)** o superior | En versions anteriors el botó no s'oferix. |
| Llegeix en castellà tot i tenir català | El motor no té el paquet de veu `ca-ES` | Ajustos → Sortida de text a veu → Idiomes → descarregar *Català*. |
| No se sent res amb la música en curs | Volum del canal *Mèdia* | Pugeu el volum multimèdia; el motor usa `STREAM_MUSIC`. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | Keystore diferent de la instal·lació prèvia | `adb uninstall com.share2speech.debug` i torniu a instal·lar. |
| La lectura es duplica en girar | S'han eliminat els `configChanges` del manifest | Restaurar-los (§8). |

---

## 11. Manteniment

- **Actualitzar versions**: editeu `gradle/libs.versions.toml` i, si canvia AGP, també
  `gradle/wrapper/gradle-wrapper.properties` (Gradle ha de ser ≥ el mínim d'AGP).
- **Afegir un idioma de veu**: amplieu `candidateLocales` a `TextToSpeechManager`.
- **Canviar la icona**: [app/src/main/res/drawable/ic_launcher_foreground.xml](app/src/main/res/drawable/ic_launcher_foreground.xml)
  (primer pla vectorial) i [app/src/main/res/drawable/ic_launcher_background.xml](app/src/main/res/drawable/ic_launcher_background.xml)
  (fons). Els `mipmap-*` només combinen ambdós drawables.
- Documentació per a IA: [`AGENTS.md`](AGENTS.md), [`AI_PROJECT_CONTEXT.md`](AI_PROJECT_CONTEXT.md),
  [`REGENERATE_PROMPT.md`](REGENERATE_PROMPT.md).