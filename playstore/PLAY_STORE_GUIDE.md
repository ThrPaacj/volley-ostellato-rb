# Guida alla pubblicazione su Google Play Store

Questa app è già configurata per la distribuzione su **Google Play Store** in formato **Android App Bundle (`.aab`)** con:
- `applicationId`: `it.volley.ostellato`
- `minSdk = 29` (Android 10) / `targetSdk = 35` / `compileSdk = 35` (Android 15)
- Supporto **Edge-to-Edge** per Android 15 (`enableEdgeToEdge()`)
- Ottimizzazione release **R8** (`isMinifyEnabled = true`, `isShrinkResources = true`) + regole ProGuard dedicate
- Sicurezza di rete HTTPS-only (`network_security_config.xml`), backup rules (`data_extraction_rules.xml`), configurazione lingua (`locales_config.xml`) e `<queries>` per Android 11+
- Icone adattive con safe-zone + icone legacy multi-densità + asset Play Store (`playstore/ic_launcher-playstore.png` 512×512 e `playstore/feature_graphic.png` 1024×500)

---

## 1. Creare l'Upload Keystore (una sola volta)

Con **Play App Signing** Google gestisce la chiave di firma di produzione; tu firmi l'`.aab` con la tua *Upload Key*. Conserva il file `.jks` in un luogo sicuro (è ignorato da `.gitignore` e non va mai committato su Git).

```bash
keytool -genkeypair -v \
  -keystore ~/volley-ostellato-upload.jks \
  -alias volley-upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Configura i percorsi in `local.properties` (ignorato da Git):

```properties
sdk.dir=/percorso/al/tuo/Android/Sdk
volley.keystore.path=/percorso/a/volley-ostellato-upload.jks
volley.keystore.password=LA_TUA_PASSWORD_STORE
volley.key.alias=volley-upload
volley.key.password=LA_TUA_PASSWORD_CHIAVE
```

(In alternativa usa le variabili d'ambiente `VOLLEY_KEYSTORE_PATH`, `VOLLEY_KEYSTORE_PASSWORD`, `VOLLEY_KEY_ALIAS`, `VOLLEY_KEY_PASSWORD`.)

---

## 2. Generare l'Android App Bundle (`.aab`) firmato

Con JDK 17 e Android SDK (API 35):

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:bundleRelease
```

Per incrementare versione ad ogni aggiornamento Play Store senza modificare manualmente `build.gradle.kts`:

```bash
./gradlew :app:bundleRelease -Pvolley.versionCode=2 -Pvolley.versionName=1.0.1
```

Il file pronto per Google Play Console viene generato in:

```
app/build/outputs/bundle/release/app-release.aab
```

Verifica della firma dell'`.aab`:

```bash
jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab
```

---

## 3. Build automatica e GitHub Releases tramite GitHub Actions

Il repository include due workflow GitHub Actions:
- `.github/workflows/android.yml` — esegue a ogni push/PR unit test (`:app:testDebugUnitTest`), Android Lint (`:app:lintDebug`) e build dell'Android App Bundle (`:app:bundleRelease`).
- `.github/workflows/release.yml` — a ogni push di un tag `v*` (o avvio manuale via *Actions → Run workflow*) esegue test e lint, compila e firma sia **APK** che **AAB**, verifica le firme (`apksigner` + `jarsigner`), genera `SHA256SUMS.txt` + mappa R8 e pubblica automaticamente la **GitHub Release** con le note estratte da `CHANGELOG.md`.

Per firmare APK e AAB direttamente su GitHub Actions, aggiungi nei **Repository Secrets** di GitHub (*Settings → Secrets and variables → Actions*):
- `VOLLEY_KEYSTORE_BASE64` (output di `base64 -w 0 ~/volley-ostellato-upload.jks`)
- `VOLLEY_KEYSTORE_PASSWORD`
- `VOLLEY_KEY_ALIAS`
- `VOLLEY_KEY_PASSWORD`

Una volta configurati i 4 secrets:
- Per una release ufficiale su GitHub: crea e fai push del tag (es. `git tag -a v1.0.0 -m "Release v1.0.0" && git push origin v1.0.0`).
- Per le build di CI: scarica l'artefatto `volley-ostellato-release-aab` dalla scheda **Actions** di GitHub.

---

## 4. Caricamento su Google Play Console

1. Crea una nuova app su [Google Play Console](https://play.google.com/console): nome `Volley Ostellato`, lingua `Italiano`, tipo `App`, `Gratuita`.
2. Compila **Contenuti dell'app** (Privacy Policy, Data Safety, Classificazione contenuti, Pubblico) seguendo `playstore/STORE_LISTING_IT.md` e `PRIVACY_POLICY.md`.
3. Carica `playstore/ic_launcher-playstore.png` (512×512), `playstore/feature_graphic.png` (1024×500) e almeno 2 screenshot reali del telefono.
4. Nella sezione **Test chiuso** (o **Produzione**), attiva **Play App Signing** e carica `app-release.aab`.
5. Invia per la revisione Google Play.
