# Changelog

All notable changes to Share2Speech are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

_Nothing pending._

## [2.0.2] - 2026-12-05

### Added
- **Version next to the app title**: the toolbar now reads *Share2Speech 2.0.2*, taken from
  the package's `versionName` at runtime (the debug build shows its `-debug` suffix), so the
  installed build is always identifiable without opening settings.
- **Donation button at the bottom** of both tabs: opens `https://paypal.me/elricdog` — the
  same link as the README badges and `.github/FUNDING.yml`. No new permission: it is a plain
  `ACTION_VIEW` intent handled by the system browser.

## [2.0.1] - 2026-12-05

### Added
- **Automatic stop at the end of the conversation**: dictation now ends by itself after 3
  seconds of silence following the last phrase (`util/DictationSilence`, pure and tested);
  the microphone button and the listening hint return to rest state on their own.
- **Clear button** in the transcript card (*Esborra* / *Clear* / *Borrar*) to start over.

### Fixed
- **Separated sentences are concatenated**: each closed recognition fragment is appended to
  the transcript instead of replacing it, so saying two sentences with a pause in between
  keeps both. Partial hypotheses are shown as a preview on top of the confirmed text.
- Transcribing a whole audio file replaces the transcript (a document is not appended to a
  dictation), while microphone dictation keeps accumulating across sessions.

## [2.0.0] - 2026-12-05

### Added
- **Voice → text (speech-to-text), 100% on-device**: a second tab runs the inverse of the app.
  Audio can arrive in two ways — shared from any app (`ACTION_SEND` with an `audio/*` mimetype) or
  recorded live with the **Dictate** microphone button. Transcribed text can be copied, shared or
  read aloud with the TTS engine.
- **Vosk** (`com.alphacephei:vosk-android:0.3.47`, Apache 2.0) with the Catalan small model
  (`vosk-model-small-ca-0.4`, ~42 MB, Apache 2.0): the best free on-device option for Catalan.
  The model is downloaded once through the system `DownloadManager`, unpacked with a traversal
  guard and cached in private storage. Nothing is ever sent to the network for transcription.
- `stt/` package: `VoskModelDownloader` (download + progress + completion), `ModelUnzipper`,
  `AudioFileDecoder` (`MediaExtractor`/`MediaCodec` → mono 16 kHz PCM) and `OnDeviceTranscriber`
  (model/recognizer lifecycle, microphone streaming with partial results).
- **Audio export**: the *Export audio* button captures the TTS voice output with
  `MediaProjection` + `AudioPlaybackCaptureConfiguration` (API 29+) in a foreground service
  (`AudioCaptureService`, type `mediaProjection`), saves a WAV and offers it through the system
  share sheet. The captured audio leaves the device only when the user shares it explicitly.
- **Voice selector**: a spinner lists the engine's available voices (non-network first); the
  choice is persisted in `SharedPreferences` and re-applied on start.
- **Modern UI**: Material 3 cards and tabs (*Text → voice* / *Voice → text*), sliders for speed
  and pitch, and an animated `WaveformView` that visualises speech while reading and shows the
  real RMS level while dictating.
- New permissions, each justified in the manifest: `RECORD_AUDIO` (dictation), `POST_NOTIFICATIONS`
  (capture service notification), `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PROJECTION`
  (audio capture) and `INTERNET` (only to download the Vosk model; transcription is offline).
- 9 more JVM unit tests (`PcmToolsTest`, `WavFileTest`): 33 in total.

### Changed
- `PcmTools` reads and writes PCM 16-bit **little-endian** (the WAV standard and what
  `MediaCodec` produces); the previous big-endian assumption corrupted resampled audio.
- `WavFile` writes the `fmt` chunk fields as 16-bit entries (the previous 32-bit writes produced
  an invalid header that players rejected).
- The transcription engine feeds the recognizer in 0.5-second chunks and accumulates every
  closed fragment, which is the pattern Vosk handles most reliably.

### Fixed
- `AudioCaptureService` now calls `startForeground()` before anything else, as Android 14+
  requires after `startForegroundService()`; the previous order crashed with
  `ForegroundServiceDidNotStartInTimeException`.
- `AudioFileDecoder` uses the codec **output** format's sample rate, not the input track's, so
  resampled decodes are fed to Vosk at the correct rate.

## [1.1.0] - 2026-12-04

### Added
- **Reading language selector**: *Automatic* (the built-in priority order), Catalan, Spanish or
  English. The choice is applied to the running engine immediately and stored in
  `SharedPreferences`, so it is restored on every start. If the engine has no voice for the
  chosen language, the next candidate is used and a toast reports which one was applied.
- `util/SpeechLanguage`: pure mapping between the stored language tag and the `Locale` candidates
  handed to the engine (normalises `ca_ES`, `CA-es`, `ca`; treats an invalid tag as *Automatic*),
  plus `matches()` to tell whether the engine actually honoured the request.
- **Trilingual interface**: Catalan (default, `values/`), Spanish (`values-es/`) and English
  (`values-en/`). Android picks one from the system language — nothing to configure in the app.
- Shared text is now also written into the *Text to read* field, so it can be replayed with the
  **Read** button (after **Stop**, at another speed or in another language) without sharing again.
- 10 more JVM unit tests (`SpeechLanguageTest`): 24 in total.

### Changed
- The section label "Prova-ho manualment" ("Try it manually") is now **"Text a llegir"**
  (*Text to read*, `Texto a leer`), which is what the field actually holds now.
- Screenshots in the READMEs were retaken on Android 15: the English README uses
  `docs/screenshots/` and the Catalan one `docs/screenshots-ca/`, so each shows its own language.

### Fixed
- **The app bar covered the engine status card.** Android 15 forces edge-to-edge windows for apps
  targeting SDK 35, and AppCompat's `ActionBar` was drawn over the first card. The theme is now
  `NoActionBar` and the app bar is a `Toolbar` inside the layout, with the root view paying the
  window inset through `android:fitsSystemWindows="true"` — correct on API 24 through API 35.

## [1.0.0] - 2026-12-04

First public release.

### Added
- `ACTION_SEND` / `text/plain` share target: Share2Speech appears in the system share sheet.
- **Automatic reading**: the received text is spoken as soon as the TTS engine is ready, with no
  user interaction. Text shared while the engine is still initialising is queued and read from
  the `OnInitListener` callback.
- `TextToSpeechManager`: async initialisation, locale selection with fallback chain
  `ca-ES → es-ES → en-US → device locale → en` (including base-language fallback through
  `getAvailableLanguages()`), speed and pitch control, `QUEUE_FLUSH` queueing, error reporting and
  a guarded `shutdown()`.
- `SpeechTextSplitter`: long texts (up to 20 000 characters) are split into ≤1000-character
  fragments cut at sentence boundaries; the first fragment is queued with `QUEUE_FLUSH` and the
  rest with `QUEUE_ADD`, sharing a single `utteranceId`.
- `SharedTextExtractor`: defensive parsing of `EXTRA_TEXT` / `EXTRA_TITLE`, including non-`String`
  extras and bare `content://` / `file://` / `android.resource://` values, which are never opened.
- UI (Catalan): engine status dot and label, "Text received" card, manual input field, `LLEGEIX`
  and `ATURA` buttons, speed and pitch sliders, light and dark themes, adaptive launcher icon with
  `monochrome` support.
- Duplicate protection: `launchMode="singleTask"`, `android:configChanges` and a 3-second dedupe
  window, so the same intent is never read twice.
- 14 JVM unit tests (`SharedTextExtractorTest`, `SpeechTextSplitterTest`), Android Lint clean.
- Documentation for humans and AI maintainers: `README.md`, `README.ca.md`, `install.md`,
  `install.ca.md`, `AGENTS.md`, `AI_PROJECT_CONTEXT.md`, `REGENERATE_PROMPT.md`.
- GitHub Actions workflow that builds, tests, lints and publishes the signed APK on release.

### Fixed
- Long shared text was rejected by the engine with `ERROR_INVALID_REQUEST (-8)`; it is now split
  into chained utterances and read in full.
- A share arriving before the engine finished initialising was silently dropped; it is now queued
  and read as soon as the engine is ready.
- Documentation examples used the wrong extra key (`android.intent.extra.text`); the correct key
  `android.intent.extra.TEXT` is now used everywhere.

[Unreleased]: https://github.com/elricdog/Share2Speech/compare/v2.0.2...HEAD
[2.0.2]: https://github.com/elricdog/Share2Speech/releases/tag/v2.0.2
[2.0.1]: https://github.com/elricdog/Share2Speech/releases/tag/v2.0.1
[2.0.0]: https://github.com/elricdog/Share2Speech/releases/tag/v2.0.0
[1.1.0]: https://github.com/elricdog/Share2Speech/releases/tag/v1.1.0
[1.0.0]: https://github.com/elricdog/Share2Speech/releases/tag/v1.0.0
