<p align="center">
  <img src="docs/images/banner.png" alt="Share2Speech" width="860" />
</p>

<h1 align="center">Share2Speech</h1>

<p align="center">
  <b>English</b> · <a href="README.ca.md">Català</a><br/>
  📥 <a href="install.md"><b>Install guide</b></a> — get the APK on any Android 7.0+ phone, no store needed
</p>

<p align="center">
  <a href="https://github.com/elricdog/Share2Speech/releases"><img src="https://img.shields.io/github/v/release/elricdog/Share2Speech?label=release&color=00695C" alt="Latest release"></a>
  <a href="https://github.com/elricdog/Share2Speech/releases"><img src="https://img.shields.io/github/downloads/elricdog/Share2Speech/total?label=downloads&color=FF8F00" alt="Downloads"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-Apache%202.0-blue.svg" alt="License: Apache 2.0"></a>
  <a href="https://github.com/elricdog/Share2Speech/actions/workflows/android.yml"><img src="https://img.shields.io/github/actions/workflow/status/elricdog/Share2Speech/android.yml?label=build" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-8BC34A?logo=android&logoColor=white" alt="Android 7.0+">
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin">
  <img src="https://img.shields.io/badge/on-device-TTS%20%C2%B7%20STT-00695C" alt="On-device TTS and STT">
</p>

Share2Speech is a small **native Android app in Kotlin** that shows up in the system
**Share** sheet. Share any `text/plain` to it — from a browser, a chat app, a notes app —
and it reads the text **out loud immediately**, with the phone's own
`android.speech.tts.TextToSpeech` engine. No tap, no account, no cloud.

It works in **two directions**, both on-device: *Text → voice* (share text, listen) and
*Voice → text* (share an audio file or dictate, get the transcription). You can also export
what the engine spoke as a WAV file and pick the exact engine voice you want.

It is built around one idea: *long-press → Share → listen*. Useful for a paragraph you don't
want to read on a small screen, a note you want read while cooking, or a message you'd rather
hear than look at.

* **Zero tracking.** No HTTP client of our own, no analytics, no Firebase, no ads. The shared
  text and the audio never leave the device — the only network call is the one-time download of
  the speech-recognition model, made by the system `DownloadManager`.
* **Voice → text, 100% on-device.** A second tab transcribes Catalan audio with
  [Vosk](https://alphacephei.com/vosk/) and its small Catalan model (~42 MB, downloaded once,
  Apache 2.0). Audio is never uploaded: transcription runs on the phone.
* **Audio export.** On Android 10+ (API 29) the *Export audio* button records what the engine
  spoke and offers the WAV through the system share sheet — it leaves the device only if you
  share it.
* **Few, justified permissions.** Text-to-speech itself needs none; the microphone, notification
  and audio-capture permissions exist only for dictation and export, and `INTERNET` exists only
  to download the Vosk model. Each one has a written justification in the manifest.
* **One extra dependency**: `com.alphacephei:vosk-android` for on-device recognition. No Compose,
  no Hilt, no Room, no coroutines — classic views and a plain lifecycle, on purpose.
* **Catalan-first voice order**: `ca-ES` → `es-ES` → `en-US` → device locale → generic English,
  with a base-language fallback when the engine doesn't accept the exact region.
* **You choose the voice language**: *Automatic*, Catalan, Spanish or English in the main screen.
  The choice is saved and reapplied on every start. The interface itself follows the phone's
  language — **Catalan, Spanish or English** — with no setting to remember.
* **Shared text stays in the box**: whatever you share is also written into the *Text to read*
  field, so you can press *Read* again (after *Stop*, at another speed, in another language)
  without going back to the source app.
* **Long text works**: anything up to 20 000 characters is split into chained utterances, so a
  whole article is read instead of being rejected by the engine.
* **Robust by design**: engine still initialising? the text waits and is read as soon as it is
  ready. Engine missing or disabled? a clear error state, never a crash. Same text twice in
  three seconds? read once.
* **A waveform that moves**: the custom `WaveformView` animates while the engine speaks and shows
  the real RMS level of the microphone while you dictate.

## Install

Want to try it? The app is distributed from this repository: download the APK from the
[latest release](https://github.com/elricdog/Share2Speech/releases) and install it on any
**Android 7.0 (API 24) or newer** phone or tablet. Step-by-step instructions — sideloading,
"unknown sources", updates, uninstalling and troubleshooting — are in
**[install.md](install.md)**, also in [Català](install.ca.md).

> The app only speaks if a **TTS engine** is installed on the device (almost all phones have
> Google Text-to-Speech). For Catalan voice, install the `ca-ES` voice data in
> *System settings → Languages → Text-to-speech output*.
>
> Text → voice needs no internet at all. The *Voice → text* tab asks for a **one-time download
> of the Catalan recognition model** (~42 MB) the first time you press **Download model**; after
> that, transcription is fully offline too.

## Support the project

Share2Speech is free, open source, ad-free and free of tracking. If it is useful to you
and you want to support its development, you can buy the author a coffee:

<p align="center">
  <a href="https://paypal.me/elricdog"><img src="https://img.shields.io/badge/PayPal-Donate-00457C?logo=paypal&logoColor=white" alt="Donate with PayPal"></a>
  <a href="https://github.com/sponsors/elricdog"><img src="https://img.shields.io/badge/GitHub_Sponsors-Donate-ea4aaa?logo=githubsponsors&logoColor=white" alt="Sponsor on GitHub"></a>
</p>

Every donation goes to coffee, test devices and the time to keep this (and its sister projects)
maintained. Thank you 🙏

## Screenshots

| **Ready to listen** — the engine status card turns green when a voice is available; the manual field lets you test without using Share. | **A share target** — Share2Speech appears in the Android share sheet for plain text. |
|---|---|
| <img src="docs/screenshots/01-engine-ready.png" width="200" alt="Main screen, engine ready"> | <img src="docs/screenshots/02-share-sheet.png" width="200" alt="Android share sheet"> |

| **Automatic reading** — the shared text appears in the "Text received" card, is written into the *Text to read* box and starts playing on its own. | **Long text** — a 2 400-character text is split into chained utterances and read to the end. |
|---|---|
| <img src="docs/screenshots/03-auto-read.png" width="200" alt="Reading a shared text"> | <img src="docs/screenshots/04-long-text.png" width="200" alt="Long text being read"> |

| **Reading language** — *Automatic*, Catalan, Spanish or English: the engine switches immediately and the choice survives a restart. | **No engine, no crash** — with the TTS engine disabled the app shows a clear error state and stays usable. |
|---|---|
| <img src="docs/screenshots/05-language-picker.png" width="200" alt="Reading language selector"> | <img src="docs/screenshots/06-engine-unavailable.png" width="200" alt="Engine unavailable state"> |

| **Voice → text** — the second tab transcribes audio entirely on-device with Vosk: share an audio file or dictate with the microphone; the transcript can be copied, shared or read aloud. | **Voice picker** — choose any voice the TTS engine offers; the choice is remembered across restarts. |
|---|---|
| <img src="docs/screenshots/07-stt-pane.png" width="200" alt="Voice to text tab"> | <img src="docs/screenshots/08-voice-picker.png" width="200" alt="Voice picker"> |

*(Screenshots taken on a Pixel 7a emulator, Android 15, with the system language set to English.
The [Catalan README](README.ca.md) shows the very same screens in Catalan.)*

---

## 1. What it does

| Area | Behaviour |
|---|---|
| Share target | `ACTION_SEND` + `text/plain` intent filter, so it appears in the share sheet of any app |
| Automatic reading | As soon as the engine is initialised the received text is spoken — no user interaction. If the share arrives while the engine is still starting, the text is queued and read from `OnInitListener` |
| Voice order | `ca-ES` → `es-ES` → `en-US` → device locale → generic `en`, with a base-language fallback when the exact region is refused, using `getAvailableLanguages()` |
| Language choice | A spinner offers *Automatic* (the order above), Catalan, Spanish or English. The choice is persisted in `SharedPreferences`, applied to the running engine immediately and restored on the next start; if the engine has no voice for it, the next candidate is used and a toast says so |
| Interface language | Catalan (default), Spanish and English resource sets — Android picks one from the system locale, no in-app switch |
| Voice choice | A second spinner lists the engine's voices (non-network voices first, plus an *Engine default voice* entry). The choice is persisted in `SharedPreferences` and re-applied on start |
| Speech-to-text (on-device) | A second tab transcribes **Catalan** audio with Vosk. Two inputs: share an `audio/*` file from any app, or press **Dictate** and speak into the microphone (`RECORD_AUDIO`, asked on first use). Partial results and a live waveform while listening |
| Transcription output | The transcript appears in its own card with **Copy**, **Share the text** and **Read aloud** buttons — the last one feeds the text back to the TTS engine |
| Audio export | *Export audio* (API 29+) captures the engine's output with `MediaProjection` + `AudioPlaybackCaptureConfiguration` in a foreground service (`AudioCaptureService`, type `mediaProjection`, visible notification), saves a WAV to private storage and offers it through the system share sheet |
| Long text | Text is trimmed to 20 000 characters and split into ≤1000-character fragments (cut at sentence, then word boundaries); the first fragment uses `QUEUE_FLUSH`, the rest `QUEUE_ADD`, all sharing one `utteranceId` |
| Stop and cleanup | `stop()` in `onStop()` (never audio in the background), `shutdown()` in `onDestroy()`; the `HOME` button stops playback immediately |
| No duplicates | `launchMode="singleTask"` + `android:configChanges` + a 3-second dedupe window: the same intent is never read twice, even across rotation or activity recreation |
| Manual testing | The *Text to read* field (pre-filled with the last shared text), *Read* and *Stop* buttons, speed and pitch sliders |
| Engine status | Live status dot + label: initialising / ready (with locale) / missing voice data / not installed / init error code |
| Error handling | Null, empty, whitespace-only or bare `content://` extras → no reading, no crash, clear message. Every framework callback is wrapped in `try/catch` and guarded by an `alive` flag |
| Privacy | Nothing is stored, nothing is uploaded. `INTERNET` exists only so the system `DownloadManager` can fetch the Vosk model; audio and text leave the device only through an explicit share |

## 2. Architecture in 60 seconds

The UI has two tabs, and each one owns a pipeline:

```
Tab «Text → voice»                                     Tab «Voice → text»
─────────────────                                     ────────────────────
Intent ACTION_SEND (text/plain)                       Intent ACTION_SEND (audio/*)
        │                                             or «Dictate» button (mic)
        ▼                                             │
MainActivity ──► SharedTextExtractor                   ▼
        │                                    stt/AudioFileDecoder
        ▼                                    (MediaExtractor/Codec → mono 16 kHz)
TextToSpeechManager ──► TextToSpeech                        │
        ├─ OnInitListener (async)                           ▼
        ├─ SpeechLanguage (ca → es → en → device)   stt/OnDeviceTranscriber
        ├─ SpeechTextSplitter (long text)                  │  Vosk, offline
        ├─ QUEUE_FLUSH then QUEUE_ADD                      │  partial results + RMS
        ├─ AudioCaptureService (MediaProjection,           ▼
        │    export WAV, API 29+)                transcript card: copy · share · read aloud
        └─ shutdown() in onDestroy()                        │
                │                                    util/PcmTools · util/WavFile (pure)
                └─► PcmTools + WavFile ──► WAV ──► FileProvider ──► share sheet
                        ▲
        SharedPreferences ┘  (language tag, voice name, restored at onCreate)
        stt/VoskModelDownloader + ModelUnzipper: one-time ~42 MB via DownloadManager
```

| File | Responsibility |
|---|---|
| [`MainActivity.kt`](app/src/main/java/com/share2speech/MainActivity.kt) | View ↔ manager glue, tabs, intent handling (text and audio), dedupe, status rendering, lifecycle |
| [`tts/TextToSpeechManager.kt`](app/src/main/java/com/share2speech/tts/TextToSpeechManager.kt) | The **only** place that touches `android.speech.tts.*`: init, locale, parameters, voice, queue, release |
| [`tts/AudioCaptureService.kt`](app/src/main/java/com/share2speech/tts/AudioCaptureService.kt) | Foreground service (`mediaProjection`) that captures the engine's output and writes a WAV (API 29+) |
| [`stt/OnDeviceTranscriber.kt`](app/src/main/java/com/share2speech/stt/OnDeviceTranscriber.kt) | Vosk model/recognizer lifecycle; microphone streaming with partial results |
| [`stt/VoskModelDownloader.kt`](app/src/main/java/com/share2speech/stt/VoskModelDownloader.kt) | One-time download of the Catalan model through the system `DownloadManager`, with progress |
| [`stt/ModelUnzipper.kt`](app/src/main/java/com/share2speech/stt/ModelUnzipper.kt) | Unpacks the model into private storage, refusing entries that escape the target directory |
| [`stt/AudioFileDecoder.kt`](app/src/main/java/com/share2speech/stt/AudioFileDecoder.kt) | `MediaExtractor` + `MediaCodec` → mono 16 kHz PCM, the rate Vosk expects |
| [`util/PcmTools.kt`](app/src/main/java/com/share2speech/util/PcmTools.kt) · [`util/WavFile.kt`](app/src/main/java/com/share2speech/util/WavFile.kt) | Pure PCM and WAV helpers (little-endian 16-bit) used by the capture, decode and export paths |
| [`util/SharedTextExtractor.kt`](app/src/main/java/com/share2speech/util/SharedTextExtractor.kt) | Safe, pure parsing of `EXTRA_TEXT` / `EXTRA_TITLE` |
| [`util/SpeechTextSplitter.kt`](app/src/main/java/com/share2speech/util/SpeechTextSplitter.kt) | Pure chunker that keeps long texts readable (engines reject oversized input) |
| [`util/SpeechLanguage.kt`](app/src/main/java/com/share2speech/util/SpeechLanguage.kt) | Pure mapping between the language tag stored in preferences and the `Locale` candidates handed to the engine |
| [`ui/WaveformView.kt`](app/src/main/java/com/share2speech/ui/WaveformView.kt) | Custom view: animated bars while reading, real RMS levels while dictating |

`TextToSpeechManager → MainActivity` (`onStateChange`) is the only way the engine state
reaches the UI; the UI never queries `TextToSpeech` directly.

## 3. Project layout

```
Share2Speech/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/libs.versions.toml            # single source of truth for versions
├── gradle/wrapper/…                     # Gradle 8.9 wrapper
├── app/
│   ├── build.gradle.kts                 # optional release signing
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/AndroidManifest.xml
│       ├── main/java/com/share2speech/
│       │   ├── MainActivity.kt
│       │   ├── tts/TextToSpeechManager.kt
│       │   ├── tts/AudioCaptureService.kt  # WAV export (API 29+, foreground service)
│       │   ├── stt/                        # on-device speech-to-text (Vosk)
│       │   ├── ui/WaveformView.kt          # animated waveform
│       │   ├── util/SharedTextExtractor.kt
│       │   ├── util/SpeechLanguage.kt      # language tag ↔ Locale (pure)
│       │   ├── util/SpeechTextSplitter.kt
│       │   ├── util/PcmTools.kt            # PCM helpers (pure)
│       │   └── util/WavFile.kt             # WAV writer (pure)
│       ├── main/res/…                   # layout, strings (ca default, en, es), colors, icons
│       └── test/java/com/share2speech/util/…   # 41 JVM unit tests
├── docs/                                # banner, screenshots, install guides
├── README.md · README.ca.md             # this file, and the Catalan one
├── install.md · install.ca.md           # end-user install guide
├── AGENTS.md                            # permanent rules for AI maintainers
├── AI_PROJECT_CONTEXT.md                # architecture + decisions
└── REGENERATE_PROMPT.md                 # prompt to have an AI update the project
```

The project is designed to be **maintained from Visual Studio Code**: no Android Studio needed
to edit, build or test. [`AGENTS.md`](AGENTS.md) contains the rules any AI assistant must
follow when changing it, and [`AI_PROJECT_CONTEXT.md`](AI_PROJECT_CONTEXT.md) explains the
architecture and the reasoning behind it.

## 4. Versions (verified by building)

| Tool | Version |
|---|---|
| Android Gradle Plugin | 8.7.3 |
| Gradle | 8.9 (wrapper included) |
| Kotlin | 2.0.21 |
| compileSdk / targetSdk | 35 |
| minSdk | 24 (Android 7.0) |
| JDK | 17 or 21 |
| androidx.core:core-ktx | 1.15.0 |
| androidx.appcompat:appcompat | 1.7.0 |
| com.google.android.material:material | 1.12.0 |
| com.alphacephei:vosk-android | 0.3.47 (Apache 2.0, on-device STT) |
| junit:junit | 4.13.2 (tests only) |

All versions live in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

## 5. Building from source

### 5.1 Requirements

1. **JDK 17 or 21** (`winget install Amazon.Corretto.21.JDK`, `sudo apt install openjdk-21-jdk`,
   `brew install --cask corretto21`). Check with `java -version`.
2. **Android SDK** — the easiest route is `cmdline-tools`:

   ```powershell
   # Windows (PowerShell). Linux/macOS: same, with ~/Android/Sdk
   $sdk = "$env:LOCALAPPDATA\Android\Sdk"
   New-Item -ItemType Directory -Force -Path "$sdk\cmdline-tools" | Out-Null
   # download commandlinetools-win-*.zip from developer.android.com/studio and unzip it as
   #   $sdk\cmdline-tools\latest
   ```

3. **Packages** (license accepted):

   ```powershell
   $sdkmeta = "$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat"
   & $sdkmeta "platforms;android-35" "build-tools;35.0.0" "platform-tools" --sdk_root=$env:LOCALAPPDATA\Android\Sdk
   ```

4. **Environment**: `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) pointing at the SDK, and
   `platform-tools` on `PATH`.
5. **`local.properties`** in the project root (not committed):

   ```properties
   sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
   ```

### 5.2 Build, test, lint

```powershell
# Windows (PowerShell)
.\gradlew.bat :app:assembleDebug            # -> app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat :app:testDebugUnitTest        # 41 unit tests (pure JVM, no emulator)
.\gradlew.bat :app:lintDebug                # 0 errors expected
```

```bash
# Linux / macOS
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Inspect the APK with:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\aapt2.exe" dump badging .\app\build\outputs\apk\debug\app-debug.apk
```

## 6. Release build and signing

Without a keystore, `:app:assembleRelease` produces `app-release-unsigned.apk` (R8 +
resource shrinking, ~1.4 MB) which **cannot be installed**. To get an installable APK:

```powershell
# 1. create a keystore (once)
keytool -genkeypair -v -keystore keystore\share2speech-release.jks -keyalg RSA `
        -keysize 2048 -validity 10000 -alias share2speech

# 2. copy signing.properties.example to signing.properties and fill it in
#    (signing.properties and *.jks are gitignored — never commit them)

# 3. build
.\gradlew.bat :app:assembleRelease          # -> app\build\outputs\apk\release\app-release.apk (signed)

# 4. verify
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\35.0.0\apksigner.bat" verify --print-certs `
    .\app\build\outputs\apk\release\app-release.apk
```

The same four values can be supplied as environment variables (`STORE_FILE`,
`STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`), which is what CI should do.

### 6.4 Publishing a release

Releases are published from this repository (not from Google Play). To ship a version:

1. Bump `versionCode` and `versionName` in [`app/build.gradle.kts`](app/build.gradle.kts) and add
   an entry to [`CHANGELOG.md`](CHANGELOG.md).
2. Commit, tag and push:

   ```powershell
   git tag -a v1.0.1 -m "Share2Speech v1.0.1"
   git push origin v1.0.1
   ```

3. [`.github/workflows/release.yml`](.github/workflows/release.yml) builds the APK, computes its
   SHA-256 and opens the GitHub Release with the APK attached.

For the workflow to produce an **installable** APK it needs the signing key. In
*Settings → Secrets and variables → Actions* add:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 keystore/share2speech-release.jks` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | `share2speech` |
| `KEY_PASSWORD` | key password |

Without them a **tag** run stops with an error instead of publishing: an unsigned APK cannot be
installed, and uploading it would replace the asset (and the checksum) of an already published
release. Running the workflow manually (`workflow_dispatch`) still produces an unsigned APK you
can test. Keep the keystore itself out of git — `*.jks` and `signing.properties` are ignored, and
losing the key means nobody can update an existing installation.

## 7. Installing on a device (ADB)

1. *Settings → About phone* → tap **Build number** 7 times → *System → Developer options*.
2. Enable **USB debugging**; connect the phone with a **data** cable and pick
   *File transfer* as the USB mode.
3. Accept the **“Allow USB debugging?”** dialog on the phone, then:

   ```powershell
   adb devices                       # must list your device
   adb install -r -t .\app\build\outputs\apk\debug\app-debug.apk
   adb uninstall com.share2speech.debug
   adb logcat -s MainActivity:V TtsManager:V
   ```

4. Simulate a share from the terminal (note the **uppercase** `TEXT`):

   ```powershell
   adb shell "am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT 'Hola, això es una prova.' -n com.share2speech.debug/com.share2speech.MainActivity"
   ```

The debug variant uses the application id `com.share2speech.debug`, so the debug and release
builds can be installed side by side.

## 8. Technical decisions worth knowing

| Decision | Why |
|---|---|
| `<queries>` with `android.intent.action.TTS_SERVICE` | From Android 11, without it the system hides TTS engines and initialisation fails with `ERROR_SERVICE`. `QUERY_ALL_PACKAGES` is a sensitive permission and is not used |
| Five permissions, each used once | `RECORD_AUDIO` only for dictation, `POST_NOTIFICATIONS` only for the capture notification, `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PROJECTION` only for the WAV export, and `INTERNET` only so the system `DownloadManager` can fetch the Vosk model. Text-to-speech itself still requires none |
| Vosk for speech-to-text | Apache 2.0, runs entirely on the phone and ships the best free **Catalan** small model (~42 MB). No cloud STT, no account, no per-minute billing — and no audio ever leaves the device |
| The model is downloaded once, by the system | `DownloadManager` shows its own progress and notification and survives the app going to the background; `ModelUnzipper` refuses entries that would escape private storage. After that the app is fully offline |
| Audio export is a foreground service of type `mediaProjection` | Required from Android 14 on. It is user-initiated, shows a visible notification and stops as soon as the speech ends — it is not a background recorder |
| `launchMode="singleTask"` + `configChanges` | A new share arrives through `onNewIntent()` instead of stacking copies, and rotation does not recreate the activity — the classic cause of duplicate readings |
| Text queued while the engine has not answered | Guarantees automatic reading even when the share arrives during initialisation |
| Long text split into fragments | Engines (Google's included) reject oversized input with `ERROR_INVALID_REQUEST (-8)`; the real limit is implementation-specific and not queryable from the public SDK, so a conservative 1000-character threshold is used and text is cut at sentence boundaries |
| `stop()` in `onStop()`, `shutdown()` in `onDestroy()` | No audio in the background outside the explicit export capture; the capture service stops when the speech ends |
| Pure `SharedTextExtractor` / `SpeechTextSplitter` / `SpeechLanguage` / `PcmTools` / `WavFile` | Testable on the JVM without Robolectric or an emulator: 41 unit tests |
| Classic views + `findViewById` | No Compose/ViewBinding: minimal stack, fast builds, comfortable editing from VS Code |
| App bar is a `Toolbar` inside the layout, theme is `NoActionBar` | Android 15 (API 35) forces edge-to-edge windows for apps targeting SDK 35, and AppCompat's `ActionBar` then floats over the content — it covered the engine status card. The toolbar is a normal view and the root pays the window inset with `fitsSystemWindows` |
| Language choice stored in `SharedPreferences`, applied through `applyPreferredLanguage()` | The engine object is expensive to recreate and the invariant "read as soon as it is ready" must survive a language change; only the locale is re-resolved, and a share that arrives mid-change stays queued |
| Three `strings.xml` (Catalan default, `values-en`, `values-es`) | Android already localises the UI from the system locale; an in-app language switch would be a second source of truth and extra state |

The full list, with the reasoning, is in [`AI_PROJECT_CONTEXT.md`](AI_PROJECT_CONTEXT.md).

## 9. Test plan

Manual regression plan (18 cases, in Catalan, with the exact `adb` commands):
**[README.ca.md §9](README.ca.md#9-pla-de-proves-i-verificació)**. Cases 1–12 cover text →
voice; 13–15 cover voice → text (model download, dictation, shared audio file); 16 the voice
selector; 17–18 the WAV export and reading the transcript back aloud.

Automated:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Verified on a Pixel 7a emulator (Android 15): engine init with `ca-ES`, automatic reading of a
shared text, 5000-character text read in 6 chained utterances, `ATURA` and `HOME` stopping
playback, empty/`Uri` shares rejected without crashing, duplicate share suppressed, rotation
without activity recreation, engine disabled → error state without crash and recovery after
re-enabling it. On v2.0.0 the same emulator run also covered the Vosk model download, live
dictation with partial results, transcription of a shared audio file and the WAV export.

## 10. Troubleshooting

| Symptom | Cause and fix |
|---|---|
| The app never appears in the share sheet | The share is not `text/plain` or an `audio/*` file (e.g. a link shared as a card). Try *Share → Share as text* |
| Dictation does nothing, or the model card stays empty | The Vosk model has not been downloaded yet: open the *Voice → text* tab and press **Download model** (~42 MB, needs internet once). The microphone permission is asked on the first dictation |
| *Export audio* does nothing | Audio export needs **Android 10 (API 29)** or newer; on older versions the button is not offered |
| Status stays red "no engine installed" | No TTS engine, or package visibility blocked. Install/enable Google Text-to-Speech; the `<queries>` block must stay in the manifest |
| It reads in Spanish instead of Catalan | No `ca-ES` voice data: *System settings → Languages → Text-to-speech output → Install voice data* |
| Nothing is read but the status is green | Volume/media stream muted, or the engine is still initialising — the text is queued and read when ready; check `adb logcat -s TtsManager:V` |
| A very long text is only partly read | Look for `Error de síntesi (-8)`; the splitter limit (`SpeechTextSplitter.DEFAULT_LIMIT`) can be lowered for that engine |
| `adb devices` shows nothing | Charge-only cable, USB mode "Charging", or the authorisation dialog was dismissed |

## 11. Contributing

Contributions are welcome: open an [issue](https://github.com/elricdog/Share2Speech/issues) for
bugs and voice/engine quirks (device model, Android version, TTS engine and voice help a lot),
or a pull request. Please keep the invariants of [`AGENTS.md`](AGENTS.md) intact — especially
automatic reading, no duplicates, transcription staying on-device and no new permission or
network call without a written justification — and run
`:app:testDebugUnitTest` and `:app:lintDebug` before opening a PR.

See [`CONTRIBUTING.md`](CONTRIBUTING.md), [`SECURITY.md`](SECURITY.md) and
[`CHANGELOG.md`](CHANGELOG.md).

## 12. Licence and donations

Licensed under the **Apache License 2.0** — see [`LICENSE`](LICENSE).

If this project saves you reading a screen somewhere out there, consider supporting it — the
app itself has a **Donate via PayPal** button at the bottom of both tabs (since v2.0.2):

<p align="center">
  <a href="https://paypal.me/elricdog"><img src="https://img.shields.io/badge/PayPal-Donate-00457C?logo=paypal&logoColor=white" alt="Donate with PayPal"></a>
  <a href="https://github.com/sponsors/elricdog"><img src="https://img.shields.io/badge/GitHub_Sponsors-Donate-ea4aaa?logo=githubsponsors&logoColor=white" alt="Sponsor on GitHub"></a>
</p>

— Oriol Ribell Bachs ([@elricdog](https://github.com/elricdog))
