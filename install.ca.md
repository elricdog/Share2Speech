# Instal·lar Share2Speech

Share2Speech es distribueix com un **APK** des d'aquest repositori — no és a Google Play.
Instal·lar-lo porta un minut i no cal compte de Google, botiga, clau d'API ni accés root.

- Cal **Android 7.0 (API 24)** o més nou, en telèfon o tauleta.
- Cal un **motor de text a veu** al dispositiu. Gairebé tots els telèfons en porten un
  (normalment *Google Text-to-speech*); vegeu [Comprovar el motor](#comprovar-el-motor).
- **El mode text → veu no necessita internet.** La pestanya *Veu → text* (reconeixement de veu)
  demana **una descàrrega puntual del model de reconeixement en català, uns 42 MB** — vegeu
  [Preparar el mode veu → text](#preparar-el-mode-veu--text). Tot el que ve després d'aquesta
  descàrrega funciona fora de línia.
- L'aplicació demana **pocs permisos, cadascun per a una sola cosa**: el micròfon (només la
  primera vegada que dicteu), una notificació i la captura d'àudio (només quan exporteu àudio).
  No es puja res a cap lloc; vegeu [Privadesa](#privadesa).

## 1. Descarregar l'APK

Aneu a l'[última versió publicada](https://github.com/elricdog/Share2Speech/releases) i
baixeu `app-release.apk` (uns 1,4 MB). Guardeu-lo en un lloc que trobeu amb l'aplicació
*Fitxers*, normalment a `Downloads`.

Descarregueu-lo sempre de `github.com/elricdog/Share2Speech`. Si voleu assegurar-vos que el
fitxer no s'ha modificat, compareu el seu SHA-256 amb el resum que GitHub mostra al costat de
l'asset:

```powershell
# Windows (PowerShell)
Get-FileHash .\Downloads\app-release.apk -Algorithm SHA256
```

```bash
# Linux / macOS
sha256sum ~/Downloads/app-release.apk
```

## 2. Instal·lar l'APK

1. Obriu el fitxer descarregat des de l'aplicació *Fitxers* (o des d'una notificació de
   *Downloads*).
2. Android avisa que l'aplicació ve d'una «font desconeguda» — és normal en tot el que no
   s'instal·la des de Play. Toqueu **Configuració** en aquell diàleg i activeu
   **Instal·la aplicacions desconegudes** / **Permetre des d'aquesta font** per a
   l'aplicació *Fitxers* que estigueu fent servir.
3. Torneu enrere i toqueu **Instal·la**.
4. Toqueu **Obre**.

Alternativament, des d'un ordinador amb depuració USB activada:

```powershell
adb install -r app-release.apk
```

Per actualitzar una instal·lació anterior, instal·leu l'APK nou a sobre (`-r`): la configuració
es conserva. Com que l'aplicació està signada amb la mateixa clau, no cal desinstal·lar res.

## 3. Primera vegada

1. Obriu **Share2Speech**. La interfície surt en **català, castellà o anglès**, segons l'idioma
   del telèfon — no cal configurar res.
2. La targeta d'estat passa de *iniciant…* (groc) a **Motor de veu: llest (ca-ES)** (verd) quan
   hi ha una veu disponible.
3. Proveu-ho:
   - Obriu un navegador o una aplicació de notes, seleccioneu text, toqueu **Comparteix** i
     trieu **Share2Speech**. El text comença a llegir-se **tot sol**, sense prémer res — i a més
     es queda escrit al camp **Text a llegir**, per si el voleu tornar a sentir.
   - O escriviu text al camp **Text a llegir** i toqueu **LLEGEIX**.
   - **ATURA** atura la lectura; també ho fa sortir de l'aplicació (prémer *Inici*).
   - Els controls **Velocitat** i **To** ajusten la velocitat de lectura i el to de veu.
4. Voleu una altra veu? Feu servir **Idioma de lectura**: *Automàtic* manté l'ordre de sempre, o
   trieu català, castellà o anglès. La tria es desa i es fa servir d'aquí endavant; només canvia
   la veu, no l'idioma de la interfície.
5. Voleu una veu concreta i no la del motor? Feu servir **Veu**: la llista mostra les veus que
   ofereix el motor (les que requereixen xarxa, al final). La tria també es desa.
6. Voleu guardar el que s'ha llegit? Toqueu **Exporta àudio** (Android 10 o més nou) i accepteu
   el diàleg de captura: l'app enregistra la lectura i després ofereix el fitxer WAV al menú
   Compartir del sistema.

## 4. Preparar el mode veu → text

La segona pestanya, **Veu → text**, transcriu àudio en català **al vostre telèfon** — no es puja
res a cap lloc. Funciona de dues maneres:

- **Compartiu un fitxer d'àudio**: des de qualsevol gravador o nota de veu, trieu
  *Comparteix → Share2Speech* amb un fitxer d'àudio i se'n fa la transcripció.
- **Dicteu**: toqueu **Dicta** i parleu. El primer cop, Android demana el permís del
  **micròfon** (*Grabar àudio*) — toqueu *Permet*. Veureu els resultats parcials i una ona mentre
  parleu.

De totes maneres, cal el model de reconeixement **una sola vegada**:

1. Obriu la pestanya **Veu → text**.
2. Toqueu **Descarrega el model**. És el model petit de Vosk en català, **uns 42 MB**, i és
   l'única vegada que l'aplicació fa servir internet. El gestor de descàrregues del sistema
   mostra el progrés.
3. Quan l'estat digui que el model és llest, tot funciona **fora de línia**: podeu desactivar el
   wifi i les dades mòbils i el dictat continua funcionant.

La transcripció surt a la targeta *Text transcrit*, on la podeu **copiar**, **compartir** o
**fer-la llegir en veu alta** amb el motor de text a veu.

> Si la descàrrega falla, comproveu que teniu connexió i torneu-a a provar: es pot repetir
> sense problema. El model es desa a l'emmagatzematge privat de l'aplicació; si la desinstal·leu,
> desapareix.

## 5. Comprovar el motor

Si la targeta d'estat és vermella, no hi ha cap motor de text a veu disponible:

1. *Configuració del sistema → Idiomes i introducció de text → Sortida de text a veu* (el nom
   canvia segons la marca).
2. Seleccioneu un motor (p. ex. **Google Text-to-speech**) — si no n'hi ha cap a la llista,
   instal·leu-ne un.
3. Toqueu **Instal·la dades de veu** i descarregueu les veus que vulgueu.

### Veu en català

Amb **Idioma de lectura → Automàtic**, l'aplicació prioritza `ca-ES`, després `es-ES`, després
`en-US` i per últim l'idioma del dispositiu. Per obtenir una veu en català amb el motor de
Google: *Sortida de text a veu → Google Text-to-speech → Instal·la dades de veu → Català*. Sense
això, el text se sent igualment — en castellà o en anglès.

Si trieu un idioma concret a **Idioma de lectura**, aquell idioma passa al primer lloc. Si el
motor no en té veu, l'aplicació us ho diu i fa servir el següent idioma disponible.

## 6. Desinstal·lar

*Configuració → Aplicacions → Share2Speech → Desinstal·la*, o bé:

```powershell
adb uninstall com.share2speech
```

No queda res: l'aplicació no desa comptes ni historial, i el model de veu descarregat viu a
l'emmagatzematge privat i s'esborra amb l'aplicació.

## 7. Solució de problemes

| Problema | Solució |
|---|---|
| «No s'ha pogut instal·lar l'aplicació» / «Per motius de seguretat…» | Activeu *Instal·la aplicacions desconegudes* per a l'aplicació des d'on instal·leu, o feu servir `adb install`. Assegureu-vos que és l'APK de producció, no `app-release-unsigned.apk` d'un compilà propi |
| «Ja hi ha una aplicació instal·lada» en actualitzar | Hi ha una versió anterior signada amb una clau diferent (p. ex. la variant de depuració `com.share2speech.debug`). Desinstal·leu-la i torneu a instal·lar |
| Share2Speech no apareix al menú Compartir | L'altra aplicació no comparteix `text/plain`. A Chrome feu *Comparteix → Comparteix com a text*; algunes aplicacions comparteixen una targeta en lloc de text |
| No llegeix res però l'estat és verd | Comproveu el volum multimèdia i que el motor no estigui desactivat a *Sortida de text a veu* |
| Llegeix en castellà, no en català | Instal·leu les dades de veu en català (vegeu més amunt) i poseu *Idioma de lectura* a Català |
| Canvio l'*Idioma de lectura* i no passa res | El motor no té veu d'aquell idioma: l'aplicació us diu quin n'ha aplicat. Descarregueu la veu a *Sortida de text a veu → Instal·la dades de veu* |
| La interfície està en un idioma que no vull | La interfície segueix l'idioma del telèfon (català, castellà o anglès). Canvieu-lo a *Configuració → Idiomes*; l'idioma de la veu és una opció apart, dins l'aplicació |
| Només se'n sent una part d'un text molt llarg | Els textos es retallen a 20.000 caràcters i es divideixen en locucions; ho podeu comentar en una [issue](https://github.com/elricdog/Share2Speech/issues) indicant model de telèfon i motor TTS |
| S'atura quan surto de l'aplicació | És voluntari: la lectura s'atura quan l'aplicació passa a segon pla. L'única excepció és l'exportació d'àudio que vau iniciar vosaltres, que s'atura en acabar la locució |
| El dictat no fa res o la targeta del model és buida | Descarregueu primer el model: pestanya **Veu → text** → **Descarrega el model** (~42 MB, una sola vegada). El permís del micròfon es demana la primera vegada que dicteu |
| La transcripció és buida o errònia | El model està ajustat al **català**. Parleu clar i a prop del micròfon; per a altres idiomes caldria un model per a cada idioma |
| **Exporta àudio** no apareix | L'exportació d'àudio requereix **Android 10 (API 29)** o més nou |
| `adb devices` no llista res | Feu servir un cable de dades, trieu *Transferència de fitxers* com a mode USB, activeu *Depuració USB* i accepteu el diàleg «Permetre la depuració USB?» |

## 8. Privadesa

L'aplicació **no té codi de xarxa propi**. El permís `INTERNET` existeix amb un únic objectiu:
que el gestor de descàrregues del sistema pugui descarregar el model de reconeixement en
català, una sola vegada, quan ho demaneu.

- **El text que compartiu no es puja, no es desa i no s'analitza enlloc.** Es passa al motor TTS
  del sistema, que pot fer servir una veu local o al núvol segons la configuració *vostra* del
  motor — consulteu la política de privadesa del vostre motor si això us importa.
- **L'àudio mai no surt del dispositiu per transcriure'l.** El dictat i els fitxers d'àudio
  compartits es transcriuen al telèfon amb Vosk.
- **L'àudio exportat només surt si el compartiu.** El fitxer WAV s'escriu a l'emmagatzematge
  privat de l'aplicació; després s'obre el menú Compartir i decideixeu vosaltres.
- No hi ha analítica, ni publicitat, ni compte, ni informe de fallades.

---

**English**: [install.md](install.md) · **Català**: aquest fitxer.
Heu trobat un problema? Obriu una [issue](https://github.com/elricdog/Share2Speech/issues).
Us agrada? [Convidiu l'autor a un cafè](https://paypal.me/elricdog).
