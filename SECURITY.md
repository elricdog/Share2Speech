# Security Policy

## The promise

Share2Speech is built so that there is very little to attack:

| Aspect | State |
|---|---|
| Declared permissions | five, each with a single purpose: `RECORD_AUDIO` (dictation), `POST_NOTIFICATIONS` (capture notification), `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PROJECTION` (WAV export), `INTERNET` (model download only). Justified in [`AI_PROJECT_CONTEXT.md`](AI_PROJECT_CONTEXT.md) |
| Network | **no network code of our own**: no HTTP client, no sockets, no WebView. `INTERNET` exists solely so the **system** `DownloadManager` can fetch the Vosk speech model (~42 MB, once, on user request) — there is no other outbound call in the app |
| Analytics / ads / crash reporters | none |
| Accounts, tokens, credentials | none |
| Storage | `SharedPreferences` for the reading language and the chosen voice; the Vosk model and any exported WAV live in private storage. No database, nothing on shared storage |
| Incoming data | the `text/plain` or `audio/*` extra of an `ACTION_SEND` intent, parsed defensively; audio is decoded locally and never uploaded |
| Outgoing data | nothing, except a WAV file the user explicitly chooses to share through the system share sheet |
| Dependencies | `androidx.core:core-ktx`, `androidx.appcompat`, `com.google.android.material`, `com.alphacephei:vosk-android` (Apache 2.0, runs on-device), plus JUnit for tests |

The shared text is passed to the device's own `android.speech.tts` engine and nowhere else, and
shared audio is transcribed on the device by Vosk and nowhere else. Note that the *TTS engine* is
a system component outside this repository: some engines can offer a cloud-based voice, governed
by **your** system settings, not by this app.

## Hardening already in place

* `SharedTextExtractor` treats every field of an incoming `Intent` as hostile: wrong types
  (`Uri`, `Spannable`, non-`String` extras) are caught instead of crashing, and a bare
  `content://` / `file://` / `android.resource://` extra is **never opened** — no path traversal,
  no read of other apps' files, no permission needed.
* Text is trimmed to 20 000 characters before reaching the engine (no unbounded memory growth).
* `ModelUnzipper` refuses any ZIP entry whose path would escape the model directory (no path
  traversal when unpacking the downloaded speech model).
* `AudioCaptureService` is `exported="false"`, is only started by an explicit user action, shows
  a visible notification and stops when the reading ends. Exported WAV files are served through
  a `FileProvider` with `grantUriPermissions` — never world-readable, never on shared storage.
* Every framework callback (`OnInitListener`, `UtteranceProgressListener`, `speak()`,
  `setLanguage()`) is wrapped in `try/catch` and guarded by an `alive` flag, so a destroyed
  activity cannot be touched by a late callback.
* No `WebView`, no JavaScript, no dynamic code loading, no reflection into internals.
* The release build runs R8 with resource shrinking.

## Reporting a vulnerability

If you believe you found a security issue, please **do not open a public issue**. Use GitHub
private vulnerability reporting: [Report a vulnerability](https://github.com/elricdog/Share2Speech/security/advisories/new),
or write to the maintainer through [GitHub](https://github.com/elricdog).

Please include device model, Android version, TTS engine and the exact steps or the `Intent` that
triggers it. You will get an answer within a week; if the report is confirmed, a fix and a new
release are published before any public disclosure.

## Scope

Reports about the **system TTS engine** (Google, Samsung, etc.), about voices downloaded by those
engines, about the **Vosk library or the downloaded speech model** themselves, or about Android
itself are out of scope here — they belong to their respective vendors and upstream projects.
This repository only covers the code in it.
