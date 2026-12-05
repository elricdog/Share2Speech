# Installing Share2Speech

Share2Speech is distributed as an **APK** from this repository — it is not on Google Play.
Installing it takes about a minute and does not require a Google account, a store, an API key
or root.

- Requires **Android 7.0 (API 24)** or newer, on phones and tablets.
- Requires a **text-to-speech engine** on the device. Almost every phone ships one
  (usually *Google Text-to-speech*); see [Checking the engine](#checking-the-engine).
- **Text → voice needs no internet at all.** The *Voice → text* tab (speech-to-text) asks for a
  **one-time download of the Catalan recognition model, about 42 MB** — see
  [Setting up voice → text](#setting-up-voice--text). Everything after that download is offline.
- The app asks for **few permissions, each for one job**: the microphone (only when you first
  dictate), a notification and audio capture (only when you export audio). Nothing is ever
  uploaded; see [Privacy](#privacy).

## 1. Download the APK

Go to the [latest release](https://github.com/elricdog/Share2Speech/releases) and download
`app-release.apk` (about 1.4 MB). Save it somewhere you can find with the *Files* app, usually
`Downloads`.

Always download from `github.com/elricdog/Share2Speech`. If you want to be sure the file was not
modified, compare its SHA-256 with the digest GitHub shows next to the asset:

```powershell
# Windows (PowerShell)
Get-FileHash .\Downloads\app-release.apk -Algorithm SHA256
```

```bash
# Linux / macOS
sha256sum ~/Downloads/app-release.apk
```

## 2. Install the APK

1. Open the downloaded file from the *Files* app (or a notification in *Downloads*).
2. Android warns that the app comes from an "unknown source" — this is normal for anything not
   installed from Play. Tap **Settings** in that dialog, then enable **Install unknown apps** /
   **Allow from this source** for the *Files* app you are using.
3. Go back and tap **Install**.
4. Tap **Open**.

Alternatively, from a computer with USB debugging enabled:

```powershell
adb install -r app-release.apk
```

To update a previous installation, install the newer APK over it (`-r`): your settings are kept.
Because the app is signed with the same key, no uninstall is needed.

## 3. First run

1. Open **Share2Speech**. The interface appears in **Catalan, Spanish or English**, whichever
   language your phone uses — there is nothing to configure.
2. The status card goes from *initialising…* (yellow) to **Speech engine: ready (ca-ES)** (green)
   when a voice is available.
3. Try it:
   - Open a browser or a notes app, select some text, tap **Share**, choose **Share2Speech**.
     The text starts being read **immediately**, without pressing anything — and it also appears
     in the **Text to read** box, so you can play it again later.
   - Or type text in the **Text to read** box and tap **READ**.
   - **STOP** ends the reading, and so does leaving the app (pressing *Home*).
   - The **Speed** and **Pitch** sliders adjust the reading speed and pitch.
4. Want a different voice language? Use **Reading language**: *Automatic* keeps the built-in
   order, or pick Catalan, Spanish or English. The choice is saved and used from then on — it
   does not change the language of the interface, only the voice.
5. Want a specific voice instead of the engine's default? Use **Voice**: the list shows the
   voices the engine offers (network voices last). The choice is saved too.
6. Want to keep what was read? Tap **Export audio** (Android 10 and newer) and approve the
   capture prompt: the app records the reading and then offers the WAV file through the system
   share sheet.

## 4. Setting up voice → text

The second tab, **Voice → text**, transcribes Catalan audio **on your phone** — nothing is
uploaded. It works in two ways:

- **Share an audio file**: from any recorder or voice-memo app, choose *Share → Share2Speech*
  with an audio file and it gets transcribed.
- **Dictate**: tap **Dictate** and speak. The first time, Android asks for the **microphone
  permission** (`Record audio`) — tap *Allow*. You'll see live partial results and a waveform
  while you speak.

Either way, you need the recognition model **once**:

1. Open the **Voice → text** tab.
2. Tap **Download model**. It is the small Catalan Vosk model, **about 42 MB**, and it is the
   only time the app uses the internet. The system download manager shows the progress.
3. When the status says the model is ready, everything works **offline** — you can turn off
   Wi-Fi and mobile data and dictation keeps working.

The transcription appears in the *Transcribed text* card, where you can **copy** it, **share**
it, or **read it aloud** with the text-to-speech engine.

> If the download fails, check that you have a working connection and try again — the download
> is safe to repeat. The model is stored in the app's private storage; uninstalling the app
> removes it.

## 5. Checking the engine

If the status card is red, no text-to-speech engine is available:

1. *System settings → Languages & input → Text-to-speech output* (wording varies by brand).
2. Select an engine (e.g. **Google Text-to-speech**) — if none is listed, install one.
3. Tap **Install voice data** and download the voices you want.

### Catalan voice

With **Reading language → Automatic**, the app prefers `ca-ES`, then `es-ES`, then `en-US`, then
the device language. To get a Catalan voice with the Google engine: *Text-to-speech output →
Google Text-to-speech → Install voice data → Català*. Without it, the text is still read — in
Spanish or English.

Picking a language in **Reading language** forces that one first. If the engine has no voice for
it, the app says so and falls back to the next available language.

## 6. Uninstall

*Settings → Apps → Share2Speech → Uninstall*, or:

```powershell
adb uninstall com.share2speech
```

Nothing is left behind: the app stores no accounts, no history, and the downloaded voice model
lives in its private storage and is removed with the app.

## 7. Troubleshooting

| Problem | Fix |
|---|---|
| "App not installed" / "for security reasons, your phone doesn't allow…" | Enable *Install unknown apps* for the app you are installing from, or use `adb install`. Make sure the APK is the release one, not `app-release-unsigned.apk` from a source build |
| "App already installed" when updating | An older build signed with a different key is present (e.g. the debug variant `com.share2speech.debug`). Uninstall it and reinstall |
| Share2Speech is not in the share sheet | The other app is not sharing `text/plain`. In Chrome use *Share → Share as text*; some apps share a card instead of text |
| Nothing is read, status is green | Check the media volume. Also check *Text-to-speech output* — the engine may have been disabled |
| Reads in Spanish, not Catalan | Install the Catalan voice data (see above), and set *Reading language* to Catalan |
| I changed *Reading language* and nothing changed | The engine has no voice for that language: the app shows which one it applied instead. Install the voice data in *Text-to-speech output → Install voice data* |
| The interface is in a language I don't want | The interface follows the phone's language (Catalan, Spanish or English). Change it in *System settings → Languages*; the voice language is a separate setting inside the app |
| Only part of a very long text is read | Texts are trimmed to 20 000 characters and split into chunks; report it as an [issue](https://github.com/elricdog/Share2Speech/issues) with your device model and TTS engine |
| It stops when I leave the app | Intentional: reading is stopped when the app goes to the background. The only exception is the audio export you explicitly started, which stops as soon as the reading ends |
| Dictation does nothing / the model card is empty | Download the model first: *Voice → text* tab → **Download model** (~42 MB, one time). The microphone permission is asked on your first dictation |
| The transcription is empty or wrong | The model is tuned for **Catalan**. Speak clearly and close to the microphone; for other languages you would need a model for that language |
| *Export audio* is not offered | Audio export needs **Android 10 (API 29)** or newer |
| `adb devices` lists nothing | Use a data cable, select *File transfer* as the USB mode, enable *USB debugging* and accept the "Allow USB debugging?" prompt |

## 8. Privacy

The app has **no network code of its own**. The `INTERNET` permission exists for one single
purpose: letting the system download manager fetch the Catalan speech-recognition model, once,
when you ask for it.

- **The text you share is never uploaded, stored or analysed anywhere.** It is passed to the
  system TTS engine, which may use a local or cloud voice depending on *your* engine's settings —
  see your engine's own privacy policy if that matters to you.
- **Audio never leaves the device for transcription.** Dictation and shared audio files are
  transcribed on the phone by Vosk.
- **Exported audio leaves the device only if you share it.** The WAV file is written to the
  app's private storage; the share sheet is opened for you to decide.
- There is no analytics, no advertising, no account and no crash reporter.

---

**Català**: [install.ca.md](install.ca.md) · **English**: this file.
Found a problem? Open an [issue](https://github.com/elricdog/Share2Speech/issues).
Like it? [Buy the author a coffee](https://paypal.me/elricdog).
