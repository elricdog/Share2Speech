# Instal·lar Share2Speech

Share2Speech es distribueix com un **APK** des d'aquest repositori — no és a Google Play.
Instal·lar-lo porta un minut i no cal compte de Google, botiga, clau d'API ni accés root.

- Cal **Android 7.0 (API 24)** o més nou, en telèfon o tauleta.
- Cal un **motor de text a veu** al dispositiu. Gairebé tots els telèfons en porten un
  (normalment *Google Text-to-speech*); vegeu [Comprovar el motor](#comprovar-el-motor).
- L'aplicació **no demana cap permís**. Si un diàleg del sistema us ofereix de concedir-ne un,
  alguna cosa no va bé amb el fitxer que heu descarregat.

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

## 4. Comprovar el motor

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

## 5. Desinstal·lar

*Configuració → Aplicacions → Share2Speech → Desinstal·la*, o bé:

```powershell
adb uninstall com.share2speech
```

No queda res: l'aplicació no desa comptes, ni historial, ni fitxers.

## 6. Solució de problemes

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
| S'atura quan surto de l'aplicació | És voluntari: l'àudio s'atura quan l'aplicació passa a segon pla, i així no cal cap servei en primer pla ni notificació |
| `adb devices` no llista res | Feu servir un cable de dades, trieu *Transferència de fitxers* com a mode USB, activeu *Depuració USB* i accepteu el diàleg «Permetre la depuració USB?» |

## 7. Privadesa

L'aplicació no conté codi de xarxa ni demana el permís `INTERNET`: **el text que compartiu no
s puja, no es desa i no s'analitza enlloc**. Es passa al motor TTS del sistema, que pot fer servir
una veu local o al núvol segons la configuració *vostra* del motor — consulteu la política de
privadesa del vostre motor si això us importa.

---

**English**: [install.md](install.md) · **Català**: aquest fitxer.
Heu trobat un problema? Obriu una [issue](https://github.com/elricdog/Share2Speech/issues).
Us agrada? [Convidiu l'autor a un cafè](https://paypal.me/elricdog).
