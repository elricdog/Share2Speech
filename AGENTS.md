# AGENTS.md — instruccions permanents per a assistents d'IA

Aquest fitxer conté les regles que **qualsevol assistent d'IA** ha de seguir quan modifiqui
aquest repositori. Llegeix-lo sencer abans de tocar res.

## 0. Context mínim obligatori

1. Llegeix [`AI_PROJECT_CONTEXT.md`](AI_PROJECT_CONTEXT.md) (arquitectura i decisions).
2. Llegeix [`README.md`](README.md) (entorn, compilació, proves).
3. Després, obre els fitxers concrets que vagis a canviar. **No modifiquis codi abans
   d'haver-los llegit.**

## 1. Què és aquest projecte

Aplicació Android nativa en Kotlin que rep text per `Intent.ACTION_SEND` (`text/plain`)
el llegeix en veu alta amb `android.speech.tts.TextToSpeech`.

- Punt d'entrada únic: [`app/src/main/java/com/share2speech/MainActivity.kt`](app/src/main/java/com/share2speech/MainActivity.kt)
- Capa de veu (l'únic lloc on hi ha `TextToSpeech`): [`app/src/main/java/com/share2speech/tts/TextToSpeechManager.kt`](app/src/main/java/com/share2speech/tts/TextToSpeechManager.kt)
- Interpretació d'intencions (nucli pur, testejable): [`app/src/main/java/com/share2speech/util/SharedTextExtractor.kt`](app/src/main/java/com/share2speech/util/SharedTextExtractor.kt)
- Idioma de lectura (nucli pur, testejable): [`app/src/main/java/com/share2speech/util/SpeechLanguage.kt`](app/src/main/java/com/share2speech/util/SpeechLanguage.kt)
- Textos de la UI en tres idiomes: [`res/values/strings.xml`](app/src/main/res/values/strings.xml) (català, per defecte), [`values-en`](app/src/main/res/values-en/strings.xml) i [`values-es`](app/src/main/res/values-es/strings.xml)
- Versions centralitzades a [`gradle/libs.versions.toml`](gradle/libs.versions.toml)

## 2. Invariants del projecte (NO trencar mai)

Aquests comportaments són la raó de ser de l'app. Si un canvi en trenca un, el canvi és incorrecte:

1. **Lectura automàtica**: en rebre `ACTION_SEND` amb text vàlid, l'app llegeix **sense cap
   clic** de l'usuari, tan aviat com el motor està inicialitzat. Si la compartició arriba
   **abans** que el `OnInitListener` hagi respost, el text ha de quedar a `pendingText` i
   llegir-se des del callback; mai no s'ha de descartar mentre el motor no hagi dit
   explícitament que no és usable (comprovació `engineDetectedFlag == null`).
2. **Cua `QUEUE_FLUSH`**: una nova petició de lectura descarta l'anterior. Mai no s'acumulen
   lectures. Excepció necessària i deliberada: un text llarg es divideix amb
   `SpeechTextSplitter` i els fragments **de la mateixa petició** s'encadenen amb `QUEUE_ADD`
   (el primer continua sent `QUEUE_FLUSH`). No ho canvieu: amb tot `QUEUE_FLUSH` només se'n
   sentiria el primer tros, i amb un sol `speak()` gegant el motor respon
   `ERROR_INVALID_REQUEST (-8)`.
3. **Sense lectures duplicades**: la mateixa `Intent` no pot produir dues locucions, ni tan
   quant si el sistema recrea l'activitat. Depèn de `launchMode="singleTask"`,
   `android:configChanges` i la finestra de deduplicació de `MainActivity`.
4. **Ordre d'idiomes**: `ca-ES` → `es-ES` → `en-US` → idioma del dispositiu → anglès genèric,
   amb fallback per idioma base quan el motor no accepta el país exacte. L'usuari pot posar un
   idioma al davant amb el selector («Automàtic» = la cadena exacta de sempre); el selector
   **afegeix** un candidat, mai no n'elimina. La tria es desa a `SharedPreferences` i
   `applyPreferredLanguage()` **mai** no pot descartar el `pendingText` d'una compartició.
5. **El text compartit no surt del dispositiu**: no afegiu xarxa, analítica, `HttpURLConnection`,
   serveis de tercers ni `Firebase`. Cap `<uses-permission>` nou sense justificació escrita.
6. **Visibilitat TTS**: el manifest ha de conservar el bloc `<queries>` amb
   `android.intent.action.TTS_SERVICE`. Sense això, l'app no funciona a Android 11+.
7. **Alliberament**: `TextToSpeech.shutdown()` només a `onDestroy()`; `stop()` a `onStop()`.
   Cap callback del motor pot tocar la UI després de `shutdown()` (guardià `alive`).
8. **Gestió d'errors**: text nul/buit/`Uri` sense títol → cap lectura, cap crash, missatge
   clar a la UI. Tots els punts d'entrada del framework (`OnInitListener`,
   `UtteranceProgressListener`, `speak()`, `setLanguage()`) van embolicats amb `try/catch`.
9. **Fil principal**: no s'hi fa cap treball intensiu ni bloqueig. No introduïu
   `Thread.sleep`, E/S de disc ni crides de xarxa al fil d'UI.
10. **Text compartit visible i rellegible**: tot text vàlid que arriba per `ACTION_SEND`
    s'escriu també al camp «Text a llegir», perquè l'usuari el pugui tornar a sentir sense
    compartir-lo de nou.
11. **Interfície en tres idiomes**: `res/values/strings.xml` (català, per defecte),
    `res/values-en/` i `res/values-es/` han de contenir **exactament** les mateixes claus.
    Si afegiu o canvieu una cadena d'un fitxer, canvieu les tres.
12. **Barra d'aplicació dins del layout**: el tema és `NoActionBar` i la barra és un `Toolbar`
    de `activity_main.xml` amb `fitsSystemWindows` a l'arrel. No la torneu a una `ActionBar`
    d'AppCompat: a Android 15 (targetSdk 35, finestra d'extrem a extrem) tornaria a tapar la
    targeta d'estat.

## 3. Regles de codi

- **Kotlin** amb els convenis oficials; comentaris i textos d'UI en **català**.
- **No afegiu dependències externes innecessàries.** Abans d'afegir-ne cap:
  1. Comproveu si `androidx.core`, `appcompat` o el SDK ja ho cobreixen.
  2. Si és imprescindible, afegiu-la a `gradle/libs.versions.toml` i referencieu-la amb
     `libs.` a `app/build.gradle.kts`. Mai no escriviu coordenades literals al `build.gradle.kts`.
- **No introduïu Compose, Hilt, Room, Koin ni Coroutines** sense una raó funcional
  escrita a `AI_PROJECT_CONTEXT.md`. La UI és de vistes clàssiques amb `findViewById` a
  propòsit.
- Separiu UI i lògica: qualsevol novetat de TextToSpeech va a `TextToSpeechManager`;
  `MainActivity` només enllaça vista ↔ gestor.
- No dupliqueu lògica: si necessiteu interpretar intencions fora de `MainActivity`,
  amplieu `SharedTextExtractor` (i els seus tests).
- Cap `!!` sobre dades que vinguin d'un `Intent`, de l'SDK o de fitxers.
- Cap recurs dur (cadenes, colors, mides) dins de `.kt` o de layouts: useu
  `res/values/strings.xml` (i els seus `values-en` / `values-es`) i `colors.xml`.
- Manteniu la coherència de `R.id.*` entre `activity_main.xml` i `MainActivity.bindViews()`.
- La lògica nova que no necessiti Android va a un objecte **pur** de `util/` (com
  `SpeechLanguage`), amb les seves proves a `app/src/test/`. No la poseu a `MainActivity` si
  es pot provar a la JVM.

## 4. Regles de Gradle i versions

- Versions actuals (verificades compilant): AGP **8.7.3**, Gradle **8.9**, Kotlin **2.0.21**,
  compileSdk/targetSdk **35**, minSdk **24**, JDK **17/21**.
- Si canvieu AGP, actualitzeu també `gradle/wrapper/gradle-wrapper.properties` (Gradle ha de
  ser ≥ el mínim exigit per l'AGP) i compileu per verificar-ho.
- No baixeu `minSdk` de 24 ni pujeu `targetSdk` sense comprovar els canvis de comportament
  (package visibility, permisos en temps d'execució, `foregroundServiceType`, etc.).
- No esborreu `local.properties` del `.gitignore` ni comiteu keystore ni `signing.properties`.
- No desactiveu R8 (`isMinifyEnabled = false`) al variant `release` per «arreglar» un error:
  afegiu regles a `app/proguard-rules.pro`.

## 5. Procediment de treball obligatori

1. **Analitzar**: llisteu i llegiu els fitxers afectats (`git status`/`git diff` si hi ha
   canvis pendents).
2. **Entendre abans de canviar**: localitzeu on viu la responsabilitat que toqueu
   (UI ↔ gestor de veu ↔ extractor d'intencions ↔ recursos ↔ Gradle).
3. **Preservar el que ja funciona**: canvieu només el que calgui per a la petició.
   No reformatejis fitxers sencers ni renomeu símbols sense demanar-ho.
4. **Modificar amb eines d'edició sobre els fitxers existents**; no regenereu un fitxer
   sencer des de zero si hi podeu fer una edició quirúrgica.
5. **Compilar després de cada modificació rellevant**:
   ```powershell
   .\gradlew.bat :app:assembleDebug --console=plain
   ```
   i, si heu tocat lògica:
   ```powershell
   .\gradlew.bat :app:testDebugUnitTest :app:lintDebug --console=plain
   ```
   (a Linux/macOS: `./gradlew ...`)
6. **Actualitzar la documentació** al mateix canvi:
   - `README.md` (anglès) **i** `README.ca.md` (català): instruccions, taula de versions,
     decisions. Són la mateixa informació en dos idiomes: si en canvieu una, canvieu l'altra.
   - `install.md` / `install.ca.md`: guia per a qui només vol instal·lar l'APK.
   - `AI_PROJECT_CONTEXT.md` (arquitectura, decisions, fluxos) i, si canvia l'abast,
     `REGENERATE_PROMPT.md`.
   - `CHANGELOG.md`: afegiu una entrada a `Unreleased` en qualsevol canvis visible per a
     l'usuari. En publicar una versió, moviu-la sota un encapçalament `## [x.y.z] - data`.
   - Si canvien les versions compilades, actualitzeu la taula de verificació de
     `AI_PROJECT_CONTEXT.md` §11.
7. **Informar**: al final, llisteu els fitxers modificats, les ordres executades amb el seu
   resultat i qualsevol error o limitació pendent.

## 6. Proves

- Proves unitàries existents (JUnit 4 pla, sense Robolectric), 24 en total:
  [`SharedTextExtractorTest.kt`](app/src/test/java/com/share2speech/util/SharedTextExtractorTest.kt) (7),
  [`SpeechTextSplitterTest.kt`](app/src/test/java/com/share2speech/util/SpeechTextSplitterTest.kt) (7) i
  [`SpeechLanguageTest.kt`](app/src/test/java/com/share2speech/util/SpeechLanguageTest.kt) (10).
- Si afegiu comportament a `SharedTextExtractor`, a `SpeechTextSplitter` o a `SpeechLanguage`,
  afegiu-hi proves.
- Si afegiu lògica nova, poseu-la en un objecte/funció **pura** perquè sigui testejable a JVM
  sense emulador.
- El pla de proves manual de 10 casos és la secció 9 del `README.md`; cal verificar-lo després
  de canvis que afecten intencions, idioma o cicle de vida.

## 7. Qualitat i estil

- Text d'UI en català, amb accents correctes i fitxers **UTF-8 sense BOM**.
- No deixeu codi comentat «per si de cas», `println`, `Log.d` de depuració temporal ni
  TODOs sense issue.
- Registre amb `android.util.Log` i etiquetes estables: `MainActivity`, `TtsManager`.
- Cap `runBlocking`, cap `GlobalScope`, cap `Handler` amb `postDelayed` sense cancel·lació.

## 8. Límits

- No obriu cap connexió de xarxa ni envieu mostres de text a serveis externs.
- No demaneu permisos «per si de cas» (`INTERNET`, `READ_EXTERNAL_STORAGE`,
  `QUERY_ALL_PACKAGES`, `FOREGROUND_SERVICE`…).
- No introduïu `Service` en segon pla sense una decisió escrita a
  `AI_PROJECT_CONTEXT.md`: l'app actualment atura la locució a `onStop()` a propòsit.
- No modifiqueu aquests fitxers fora de l'abast d'una petició explícita:
  `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `gradlew.bat`.

## 9. Llista de comprovació final

- [ ] `:app:assembleDebug` correcte
- [ ] `:app:testDebugUnitTest` correcte
- [ ] `:app:lintDebug` sense errors (avisos justificats)
- [ ] `:app:assembleRelease` correcte (R8 + shrinkResources)
- [ ] Lectura automàtica i sense duplicats verificada (casos 1-12 del README.ca.md §9)
- [ ] `README.md` i `AI_PROJECT_CONTEXT.md` actualitzats
- [ ] Cap dependència ni permís nou no justificat
