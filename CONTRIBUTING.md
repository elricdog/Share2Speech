# Contributing to Share2Speech

Thanks for taking an interest! Share2Speech is a deliberately small app, and most of its value
is in what it does **not** do: no tracking, no cloud, no extra frameworks. Everything — reading
aloud and transcription — happens on the device. Keeping it that way is the main rule of
contributing.

## Before you start

1. Read [`AGENTS.md`](AGENTS.md) — the permanent rules for anyone (human or AI) changing this
   repository.
2. Read [`AI_PROJECT_CONTEXT.md`](AI_PROJECT_CONTEXT.md) — architecture, invariants and the
   reasoning behind the design.
3. Skim the [issues](https://github.com/elricdog/Share2Speech/issues) so we don't duplicate work.

## Environment

* JDK 17 or 21, Android SDK with `platforms;android-35` and `build-tools;35.0.0`
  (see [README §5](README.md#5-building-from-source)).
* Visual Studio Code is enough — Android Studio is not required. Open the folder and let Gradle
  sync; [`.vscode/settings.json`](.vscode/settings.json) configures the Java/Gradle importer.

## Making a change

```bash
git checkout -b my-topic        # short, descriptive branch name
# edit...
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
```

Before opening a pull request, make sure:

* [ ] `:app:assembleDebug` succeeds
* [ ] `:app:testDebugUnitTest` succeeds (currently 33 tests)
* [ ] `:app:lintDebug` has no errors
* [ ] `:app:assembleRelease` succeeds (R8 + resource shrinking)
* [ ] The manual test cases still pass ([README.ca.md §9](README.ca.md#9-pla-de-proves-i-verificació), 18 cases)
* [ ] `README.md` / `AI_PROJECT_CONTEXT.md` are updated when behaviour or architecture changed

## Invariants that must not break

These are the reasons the app exists. A change that breaks one of them is wrong, however nice it
looks (the full list, with details, is in [`AGENTS.md`](AGENTS.md) §2):

1. A valid shared text is read **automatically**, with no user tap — even when it arrives before
   the engine finished initialising.
2. One request = one reading: the first utterance uses `QUEUE_FLUSH`; the fragments of a *single*
   long text are chained with `QUEUE_ADD`.
3. No duplicate readings (`singleTask` + `configChanges` + the 3-second dedupe window).
4. Language order `ca-ES` → `es-ES` → `en-US` → device locale → generic English.
5. The shared text never leaves the device: no analytics, no third-party services.
6. The `<queries>` block for `android.intent.action.TTS_SERVICE` stays in the manifest.
7. `shutdown()` only in `onDestroy()`, `stop()` in `onStop()`; no engine callback touches the UI
   after shutdown.
8. Invalid input never crashes and always explains itself in the UI.
9. No blocking work on the main thread.
10. Speech-to-text is **100% on-device**: no audio, not even a fragment, is ever uploaded.
11. The one-time Vosk model download is the **only** network use; `INTERNET` exists solely for it.
12. Exported audio leaves the device **only** through an explicit user share.

## Style

* Kotlin, official conventions. **Code comments are in Catalan** and so are the default UI
  strings (the app is Catalan-first); files are UTF-8 **without BOM**.
* UI text, colours and dimensions live in `res/values/*.xml`, never hardcoded. Every string you
  add must also be translated in `res/values-en/strings.xml` and `res/values-es/strings.xml` —
  the three files must keep exactly the same keys, or `lintDebug` fails with `MissingTranslation`.
* All new TTS behaviour goes in [`tts/TextToSpeechManager.kt`](app/src/main/java/com/share2speech/tts/TextToSpeechManager.kt);
  all speech-recognition behaviour goes in [`stt/`](app/src/main/java/com/share2speech/stt/);
  `MainActivity` only wires view ↔ manager.
* New pure logic goes in `util/` as an object/function testable on the JVM, **with tests**
  (`PcmTools` and `WavFile` are the model to follow).
* No `!!` on data coming from an `Intent`, the SDK or files.
* No new dependencies unless the SDK/appcompat/material really can't do it, and then declare the
  version in [`gradle/libs.versions.toml`](gradle/libs.versions.toml) only.
* Do not add Compose, Hilt, Room, Koin or coroutines without a written functional justification in
  `AI_PROJECT_CONTEXT.md`.

## Reporting bugs

Use the [bug report template](.github/ISSUE_TEMPLATE/bug_report.yml) and include: device model,
Android version, TTS engine and voice, exact steps, what you expected, what happened, and — if
you can — `adb logcat -s MainActivity:V TtsManager:V`.

Voice behaviour is engine-specific: what works with Google Text-to-speech may not work with
Samsung or a Play-store-less device. That information is genuinely useful.

## Pull requests

* One topic per PR, small and focused.
* Describe *what* and *why*; link the issue if there is one.
* If you changed behaviour, mention which manual test cases you ran.
* The CI workflow ([`.github/workflows/android.yml`](.github/workflows/android.yml)) must be green.

## Language

Issues and PRs in Catalan, Spanish or English are all fine. Code comments stay in Catalan.
