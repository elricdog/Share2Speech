# REGENERATE_PROMPT.md — prompt de regeneració / actualització del projecte

Copieu el bloc de sota al vostre model d'IA preferit (amb accés de lectura i escriptura al
repositori) **des de l'arrel del projecte**. Serveix tant per regenerar el projecte complet
com per actualitzar-lo parcialment.

---

## Prompt

```text
ACTUA COM: desenvolupador Android sènior, expert en Kotlin, Android SDK natiu, Gradle
(Kotlin DSL), Android Manifest, el motor android.speech.tts.TextToSpeech i el reconeixement
de veu al dispositiu amb Vosk.

OBJECTIU: analitzar, mantenir i (si cal) regenerar el projecte Android "Share2Speech", amb dos
modes en dues pestanyes: (1) rep text mitjançant l'opció «Comparteix» (Intent ACTION_SEND,
text/plain) i el llegeix en veu alta immediatament amb el motor natiu de síntesi de veu;
(2) rep un fitxer d'àudio (ACTION_SEND, audio/*) o graba del micròfon i el transcriu al
dispositiu amb Vosk. A més, la locució es pot exportar com a WAV (API 29+).

CONTEXT QUE HAS DE PRESUPOSAR:
- Codi en Kotlin, UI de vistes clàssiques (XML + findViewById), sense Compose.
- minSdk 24, compileSdk/targetSdk 35, AGP 8.7.3, Gradle 8.9 (wrapper), Kotlin 2.0.21, JDK 17/21.
- Versió actual 2.0.0. Pocs permisos, tots justificats a AI_PROJECT_CONTEXT.md §9.1:
  RECORD_AUDIO, POST_NOTIFICATIONS, FOREGROUND_SERVICE, FOREGROUND_SERVICE_MEDIA_PROJECTION i
  INTERNET (aquest darrer, ÚNICAMENT per descarregar el model de Vosk amb el DownloadManager).
- Una dependència de runtime de tercers: com.alphacephei:vosk-android (Apache 2.0), amb el model
  petit català vosk-model-small-ca-0.4 (~42 MB, descàrrega única).
- Comentaris i textos per defecte en català; UI trilingüe amb `values/` (català),
  `values-en/` (anglès) i `values-es/` (castellà), triats per l'idioma del sistema.
  Fitxers UTF-8 sense BOM.
- Tema `…NoActionBar` amb `Toolbar` (`@+id/appBar`) dins del layout i
  `fitsSystemWindows` a la arrel: així la barra no tapa el contingut amb l'edge-to-edge
  obligatori d'Android 15 (targetSdk 35).

FASE 1 — ANÀLISI OBLIGATÒRIA ABANS DE MODIFICAR RES
1. Llista tots els fitxers del repositori (inclosos ocults: .gitignore, .vscode/, gradle/).
2. Llegeix SENCERS, en aquest ordre:
   AGENTS.md, AI_PROJECT_CONTEXT.md, README.md, REGENERATE_PROMPT.md,
   settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/libs.versions.toml,
   gradle/wrapper/gradle-wrapper.properties, app/build.gradle.kts,
   app/src/main/AndroidManifest.xml, tots els .kt de app/src/main (inclosos tts/ i stt/),
   tots els .kt de app/src/test, tots els .xml de app/src/main/res i app/proguard-rules.pro.
3. Produceix un inventari: ruta → responsabilitat → dependències directes.
4. Detecta i informa: fitxers duplicats o orfes, recursos no referenciats, R.id sense ús,
   depends que no s'usen, versions incompatibles, codi mort, caràcters corruptos
   (mojibake) i discrepàncies entre documentació i codi.
5. NO escriguis encara cap fitxer.

FASE 2 — ENTENDIMENT DE L'ARQUITECTURA
6. Explica (curt) els dos fluxos:
   a) text → veu: Intent ACTION_SEND (text/plain) → intent-filter → MainActivity →
      SharedTextExtractor → TextToSpeechManager → SpeechTextSplitter (text llarg → fragments) →
      TextToSpeech → callbacks al fil principal;
   b) veu → text: Intent ACTION_SEND (audio/*) o micròfon → stt/AudioFileDecoder (PCM mono
      16 kHz) o stream del micròfon → stt/OnDeviceTranscriber (Vosk, model descarregat amb
      stt/VoskModelDownloader + ModelUnzipper) → transcripció a la UI;
   c) exportació: TextToSpeechManager → AudioCaptureService (foreground mediaProjection) →
      util/PcmTools + util/WavFile → WAV privat → FileProvider → menú Compartir.
7. Identifica els INVARIANTS que no es poden trencar:
   a) lectura automàtica en rebre ACTION_SEND sense cap clic de l'usuari;
   b) cua TextToSpeech.QUEUE_FLUSH a la primera locució de cada petició (mai no s'acumulen
      lectures); els fragments d'un text llarg s'encadenen amb QUEUE_ADD i comparteixen
      utteranceId — si se'n elimina la divisió, el motor respon ERROR_INVALID_REQUEST (-8);
   b2) un text vàlid mai no es perd: si el motor encara no ha respost a la inicialització,
      queda a pendingText i es llegeix des del callback;
   c) cap lectura duplicada (singleTask + android:configChanges + finestra de deduplicació);
   d) idioma de lectura: si l'usuari n'ha triat un (SharedPreferences
      `share2speech`/`language_tag`), va primer; després ca-ES → es-ES → en-US → idioma del
      dispositiu → en, amb fallback per idioma base usant getAvailableLanguages(). La tria
      s'aplica amb applyPreferredLanguage() i es reaplica a la següent arrencada;
   d2) la barra superior és un `Toolbar` dins del layout amb el tema `NoActionBar` i
      `fitsSystemWindows` a la arrel (Android 15 edge-to-edge); amb un tema `…DarkActionBar`
      la barra tapa la targeta d'estat;
   d3) el text compartit vàlid també s'escriu al camp «Text a llegir» (sense punts de
      suspensió) perquè es pugui tornar a escoltar;
   d4) les tres còpies de strings.xml (values, values-en, values-es) han de tenir exactament
      les mateixes claus (73 cadascuna a la v2.0.0);
   e) <queries> amb android.intent.action.TTS_SERVICE al manifest (Android 11+);
   f) TextToSpeech.shutdown() només a onDestroy(), stop() a onStop(); cap callback després
      de shutdown();
   g) text nul, buit o Uri sense títol → cap lectura, cap crash, avís clar a la UI;
   h) el text compartit mai no surt del dispositiu (no afegir analítica ni tercers);
   h2) el reconeixement de veu és 100% al dispositiu: cap àudio es puja mai a cap servidor;
   h3) la descàrrega del model Vosk és l'ÚNICA xarxa del projecte: INTERNET només existeix per
       a ella, i no s'afegeix cap client HTTP propi;
   h4) l'àudio exportat només surt del dispositiu per una compartició explícita de l'usuari;
   i) cap treball bloquejant al fil principal.

FASE 3 — PLANIFICACIÓ DE CANVIS
10. Proposa una llista de canvis mínims i ordenats. Per a cada canvi: fitxers afectats,
    motiu, risc i com es verificarà.
11. No afegeixis dependències noves llevat que sigui imprescindible; si n'afegeixes alguna,
    declara-la a gradle/libs.versions.toml i justifica-ho. No reintrodueixis Compose, Hilt,
    Room, Koin ni Coroutines sense raó escrita.
12. No demanis cap permís nou sense justificació explícita.
13. No eliminis funcionalitats existents «per neteja» sense confirmar que no són un invariant.

FASE 4 — IMPLEMENTACIÓ
14. Aplica els canvis amb edicions quirúrgiques sobre els fitxers existents. No reescriguis
    sencers fitxers que ja funcionen; no reformatejos fitxers fora de l'abast.
15. Manté la coherència: R.id del layout ↔ MainActivity.bindViews(); claus de strings.xml
    (values, values-en i values-es han de coincidir) ↔ usos a codi i layouts; opcions del
    selector d'idioma ↔ `SpeechLanguage.OPTION_TAGS` ↔ versions del catàleg ↔ build files ↔
    documentació.
16. Conserva la gestió d'errors: tot punt d'entrada del framework (OnInitListener,
    UtteranceProgressListener, speak, setLanguage, isLanguageAvailable, getAvailableLanguages,
    constructor TextToSpeech, extres de l'Intent) dins de try/catch amb registre.
17. Si afegeixes lògica, fes-ho en funcions objectives i afegeix proves unitàries a
    app/src/test (JUnit 4, sense Robolectric).

FASE 5 — VERIFICACIÓ (obligatòria després de cada modificació rellevant)
18. Compila i valida amb les ordres reals del projecte:
    Windows (PowerShell):
      .\gradlew.bat :app:assembleDebug --console=plain
      .\gradlew.bat :app:testDebugUnitTest --console=plain
      .\gradlew.bat :app:lintDebug --console=plain
      .\gradlew.bat :app:assembleRelease --console=plain
    Linux/macOS:
      ./gradlew :app:assembleDebug --console=plain
      ./gradlew :app:testDebugUnitTest --console=plain
      ./gradlew :app:lintDebug --console=plain
      ./gradlew :app:assembleRelease --console=plain
19. Si una ordre falla, corregeix-i torna-la a executar. No marquis la tasca com a feta amb
    la compilació o els tests en vermell.
20. Comprova la compatibilitat de versions: AGP ↔ Gradle (mínim exigit per l'AGP),
    Kotlin ↔ KGP, compileSdk ↔ llibreries AndroidX, Java/Kotlin jvmTarget,
    minSdk ↔ APIs usades (p. ex. getLocales(), getAvailableLanguages(), speak amb Bundle).
21. Verifica en dispositiu/emulator si tens ADB disponible, seguint el pla de proves de
    README.ca.md (secció 9, 18 casos), com a mínim: obertura directa, compartició amb text
    vàlid, compartició buida, text llarg, aturada, absència de duplicats, selector d'idioma
    (i que la tria sobrevisqui a un tancament forçat), idioma de la interfície, descàrrega del
    model de Vosk, dictat amb el micròfon, transcripció d'un fitxer d'àudio compartit, selector
    de veu i exportació d'àudio (API 29+).
    Ordres útils:
      adb devices
      adb install -r -t app/build/outputs/apk/debug/app-debug.apk
      adb shell am start -a android.intent.action.SEND -t text/plain \
        --es android.intent.extra.TEXT "Prova" -n com.share2speech.debug/com.share2speech.MainActivity
      adb shell am start -a android.intent.action.SEND -t audio/m4a \
        --eu android.intent.extra.STREAM file:///sdcard/notes.m4a \
        -n com.share2speech.debug/com.share2speech.MainActivity
      adb logcat -s MainActivity:V TtsManager:V
      adb shell cmd locale set-app-locales com.share2speech.debug --locales ca-ES
        (força l'idioma de la UI d'aquesta app, Android 13+; equivalent a l'ajust del sistema)
      adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml
        (comprova resource-id, text i bounds: evita solapaments com el de la barra superior)

FASE 6 — DOCUMENTACIÓ
22. Actualitza README.md (taula de versions, instruccions de compilació/signatura/ADB, pla de
    proves, taula de decisions) si has canviat res que hi afecti.
23. Actualitza AI_PROJECT_CONTEXT.md (components, fluxos, model d'estats, gestió d'errors,
    decisions, estat de l'última verificació) i AGENTS.md si canvien les regles o invariants.
24. Si has canviat l'abast del projecte, actualitza també aquest REGENERATE_PROMPT.md.

FASE 7 — INFORME FINAL
25. Llista exacta de fitxers creats, modificats i eliminats, amb una línia de motiu per fitxer.
26. Ordres executades amb el resultat (BUILD SUCCESSFUL / fallides i com s'han resolt).
27. Errors, avisos i limitacions pendents, amb el fitxer i la lína concrets.
28. Pròxims passos recomanats (màxim 5), sense executar-los.

RESTRICCIONS
- No utilitzis pseudocodi ni deixis mètodes sense implementar. Tot el codi ha de ser real,
  coherent i compatible amb la resta de fitxers.
- No inventis API d'Android: comprova cada símbol contra l'SDK (per exemple,
  `javap -classpath $ANDROID_HOME/platforms/android-35/android.jar android.speech.tts.TextToSpeech`).
  Noms reals que s'usen aquí: setSpeechRate(), setPitch(), LANG_COUNTRY_VAR_AVAILABLE,
  ERROR_SERVICE, TextToSpeech.Engine.KEY_PARAM_STREAM.
- No comitis keystore, contrasenyes ni signing.properties.
- Si una petició és ambigua, tries l'opció que preservi els invariants i ho documentes.
- Si no pots compilar (falta JDK o Android SDK), digues-ho clarament i no afirmis que el
  projecte compila.
```

---

## Com fer-lo servir

1. Obre el projecte a Visual Studio Code des de l'arrel (`code .`).
2. Enganxa el prompt al xat de l'assistent i afegeix a sota la petició concreta, per exemple:

   ```text
   PETICIÓ CONCRETA: afegeix un botó que llegeixi el text del porta-retalls quan l'app s'obre
   sense intenció de compartició, sense demanar permisos nous i sense trencar la lectura
   automàtica, la deduplicació ni la transcripció al dispositiu.
   ```

3. Deixa que l'assistent completi les fases 1 i 2 abans d'acceptar cap canvi de codi.
4. Si el model no pot executar ordres, executa-les tu (fase 5) i enganxa'n la sortida perquè
   corregeixi els errors.

## Variant curta (per a models amb poc context)

```text
Analitza Share2Speech (Kotlin, AGP 8.7.3, Gradle 8.9, Kotlin 2.0.21, compileSdk 35, minSdk 24,
versió 2.0.0). Llegeix primer AGENTS.md i AI_PROJECT_CONTEXT.md; després app/build.gradle.kts,
AndroidManifest.xml, MainActivity.kt, tts/TextToSpeechManager.kt, tts/AudioCaptureService.kt,
stt/ (VoskModelDownloader, ModelUnzipper, AudioFileDecoder, OnDeviceTranscriber),
util/SharedTextExtractor.kt, util/SpeechTextSplitter.kt, util/SpeechLanguage.kt,
util/PcmTools.kt, util/WavFile.kt i els tres res/values*/strings.xml.
Preserva aquests invariants: lectura automàtica amb ACTION_SEND (encara que arribi abans que
el motor estigui llest), QUEUE_FLUSH a la primera locució i QUEUE_ADD per als fragments d'un
text llarg, cap lectura duplicada (singleTask + configChanges + deduplicació), idioma de
lectura triat per l'usuari (SharedPreferences) i si és «automàtic» ca-ES→es-ES→en-US→
dispositiu, UI trilingüe (values=ca per defecte, values-en, values-es) amb les mateixes claus,
Toolbar dins del layout amb tema NoActionBar + fitsSystemWindows, <queries> TTS_SERVICE,
shutdown() a onDestroy(). El reconeixement de veu és 100% al dispositiu i la descàrrega del
model Vosk és l'única xarxa del projecte; l'àudio exportat només surt per una compartició
explícita. Cap permís ni cap ús de xarxa nous.
Després de cada canvi: .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
Actualitza README.md i AI_PROJECT_CONTEXT.md. Informa fitxers modificats i errors pendents.
Petició: <ESCRIU-HI EL CANVI>
```
