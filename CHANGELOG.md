# Changelog

All notable changes to Share2Speech are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

_Nothing pending._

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

[Unreleased]: https://github.com/elricdog/Share2Speech/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/elricdog/Share2Speech/releases/tag/v1.0.0
