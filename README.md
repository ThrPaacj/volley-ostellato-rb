<p align="center">
  <img src="playstore/feature_graphic.png" alt="Volley Ostellato — Calendario, Risultati e Classifiche" width="100%" />
</p>

# Volley Ostellato — Android App

<p align="left">
  <a href="https://github.com/ThrPaacj/volley-ostellato-rb/releases/latest">
    <img src="https://img.shields.io/github/v/release/ThrPaacj/volley-ostellato-rb?label=Release&color=0A2540&labelColor=FFD700" alt="Ultima Release" />
  </a>
  <a href="https://github.com/ThrPaacj/volley-ostellato-rb/releases">
    <img src="https://img.shields.io/github/downloads/ThrPaacj/volley-ostellato-rb/total?label=Download&color=0A2540" alt="Download totali" />
  </a>
  <a href="https://github.com/ThrPaacj/volley-ostellato-rb/actions/workflows/android.yml">
    <img src="https://github.com/ThrPaacj/volley-ostellato-rb/actions/workflows/android.yml/badge.svg" alt="Android CI" />
  </a>
  <img src="https://img.shields.io/badge/Android-10%2B%20(API%2029--36)-3DDC84?logo=android&logoColor=white" alt="Android 10+" />
</p>

Applicazione Android nativa ufficiale nello stile Gialloblù di [**volleyostellato.com**](https://volleyostellato.com), distribuita sia tramite **GitHub Releases (APK firmato)** sia pronta per **Google Play Store (Android App Bundle `.aab`)**.

Mostra calendario, risultati, classifiche, forma (ultime 5 gare) e probabilità di vittoria per le 5 squadre di **ASD Volley Ostellato 2008** (con **Serie C** selezionata di default):
- Serie C Femminile Gir. C *(predefinita)*
- Prima Divisione Femminile
- 17FC Femminile
- U15F Femminile Gir. C
- U13F Femminile Gir. C

## Download e installazione (APK)

Scarica l'ultima versione direttamente dalla pagina [**GitHub Releases**](https://github.com/ThrPaacj/volley-ostellato-rb/releases/latest):

1. Apri l'ultima release e scarica il file **`volley-ostellato-vX.Y.Z.apk`** dagli **Assets**.
2. Apri l'APK sullo smartphone Android (10 o superiore) e, se richiesto, consenti l'installazione da origini sconosciute per il browser/gestore file.
3. Completa l'installazione.

Ogni release include inoltre l'Android App Bundle (`.aab`), la mappa di deoffuscamento R8 (`mapping.txt`), i checksum **`SHA256SUMS.txt`** e l'impronta SHA-256 del certificato di firma per verificare l'integrità dei file. Consulta [`CHANGELOG.md`](CHANGELOG.md) per lo storico delle versioni.

## Anteprima dell'app

| Campionati (Serie C) | Classifica | Calendario Ostellato | Dettaglio Squadra |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01_campionati.png" alt="Schermata Campionati Serie C" width="200" /> | <img src="docs/screenshots/02_classifica.png" alt="Schermata Classifica Serie C" width="200" /> | <img src="docs/screenshots/03_calendario.png" alt="Schermata Calendario Ostellato" width="200" /> | <img src="docs/screenshots/04_dettaglio_squadra.png" alt="Schermata Dettaglio Squadra" width="200" /> |

## Caratteristiche principali

- **Stile coordinato con `volleyostellato.com`**: palette Gialloblù (`#061527` / `#0A2540` navy + `#FFD700` oro + superfici chiare `#F4F6F9` / `#FFFFFF`), font **Poppins** integrato offline, stemma ufficiale del club, header edge-to-edge (Android 10–16).
- **Offline-first**: database locale Room pre-popolato (`assets/seed.db`), consultabile anche in modalità aereo.
- **Aggiornamento automatico e manuale**: auto-refresh silenzioso all'apertura (`ON_START`, soglia 6 ore per campionato) + pulsante **Aggiorna dati** con cooldown di 15 minuti.
- **Navigazione palestra**: pulsante **Naviga** che apre l'app di mappe senza richiedere permessi di localizzazione.
- **Dettaglio squadra**: tocco sul nome di qualsiasi squadra per visualizzare tutte le sue gare della stagione.
- **Pronta per Google Play Store**: formato `.aab` (`bundleRelease`), `minSdk=29` / `targetSdk=36`, R8 + resource shrinking, traffico HTTPS-only (`network_security_config.xml`), icone adattive + asset Play Store in `playstore/`, `PRIVACY_POLICY.md` e CI GitHub Actions.

## Stack tecnico

- Kotlin 2.0.20 + Jetpack Compose (Material 3) + Room + OkHttp / Jsoup + Coil
- `minSdk = 29` (Android 10), `targetSdk = 36`, `compileSdk = 36`, JDK 17, AGP 8.9.1, KSP

## Comandi di build e test

```bash
./gradlew :app:testDebugUnitTest   # unit test JVM (nessun emulatore richiesto)
./gradlew :app:lintDebug           # controlli Android Lint
./gradlew :app:assembleDebug       # APK debug -> app/build/outputs/apk/debug/
./gradlew :app:bundleRelease       # AAB Play Store -> app/build/outputs/bundle/release/
./gradlew :app:assembleRelease     # APK release opzionale -> app/build/outputs/apk/release/
```

Su Windows usare `gradlew.bat` con JDK 17.

## Pubblicazione di una release su GitHub

Il workflow [`.github/workflows/release.yml`](.github/workflows/release.yml) automatizza la creazione di una GitHub Release completa a ogni push di un tag SemVer (`v*`):

1. Aggiorna [`CHANGELOG.md`](CHANGELOG.md) aggiungendo la sezione `## [X.Y.Z] - YYYY-MM-DD`.
2. Crea e pubblica il tag:
   ```bash
   git tag -a v1.0.0 -m "Release v1.0.0"
   git push origin v1.0.0
   ```
3. GitHub Actions esegue unit test e Android Lint, compila e firma APK + AAB con il keystore nei Repository Secrets (`VOLLEY_KEYSTORE_*`), verifica le firme con `apksigner` e `jarsigner`, genera `SHA256SUMS.txt` e pubblica la GitHub Release con le note estratte automaticamente da `CHANGELOG.md`.

## Pubblicazione su Google Play Store

Tutta la documentazione e le risorse grafiche richieste da Google Play Console sono pronte nel repository:
- Guida passo-passo (Upload Keystore, `bundleRelease`, Play App Signing, GitHub Actions): [`playstore/PLAY_STORE_GUIDE.md`](playstore/PLAY_STORE_GUIDE.md)
- Testi scheda store, Data Safety e note di rilascio: [`playstore/STORE_LISTING_IT.md`](playstore/STORE_LISTING_IT.md)
- Informativa sulla privacy: [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md)
- Risorse grafiche: [`playstore/ic_launcher-playstore.png`](playstore/ic_launcher-playstore.png) (`512×512`), [`playstore/feature_graphic.png`](playstore/feature_graphic.png) (`1024×500`) e screenshot smartphone (`1080×2340`) in [`docs/screenshots/`](docs/screenshots/)

## Aggiorna dati (refresh FIPAV)

- L'header di ogni campionato mostra `Ultimo aggiornamento: <gg/mm/aaaa oo:mm>` (chiave per-campionato `last_refresh:<chiave>`).
- Il pulsante **Aggiorna dati** aggiorna la sola stagione corrente del campionato visibile (lo storico resta congelato) ed è limitato a una volta ogni 15 minuti per campionato.
- All'apertura dell'app (`ON_START`) i soli campionati con timbro mancante o più vecchio di 6 ore vengono aggiornati silenziosamente in background. Offline restano sempre visibili i dati in cache.
