# Volley Ostellato — Android app (volley-mobile)

Native Android port of
[`volley`](../volley) (FastAPI local site: matches, standings, win
probabilities for Prima Divisione / Serie C / 17FC, Ostellato highlighted).

* Sideload via APK, no Play Store. `minSdk=29` (Android 10).
* Stack: Kotlin + Jetpack Compose + Room + OkHttp/Jsoup.
* UI language: Italian; code/tests in English.

## Prerequisiti

* JDK 17 (`winget install Microsoft.OpenJDK.17`)
* Android SDK (`%LOCALAPPDATA%\Android\Sdk`): `platform-tools`,
  `platforms;android-35`, `build-tools;35.0.0`
* `local.properties` with `sdk.dir` (gitignored, creato dal setup)

## Comandi

```bat
gradlew.bat test            :: unit test JVM (nessun emulatore)
gradlew.bat assembleDebug   :: APK debug in app\build\outputs\apk\debug\
gradlew.bat assembleRelease :: APK release in app\build\outputs\apk\release\
```

## Aggiorna dati (refresh FIPAV)

L'header mostra `Ultimo aggiornamento: <gg/mm/aaaa oo:mm>` (per campionato,
chiave `last_refresh:<chiave>`, specchio del `last_update` web) e il pulsante
**Aggiorna dati**, che riscarica la sola stagione corrente del campionato
visibile (specchio di `POST /aggiorna` + `db.refresh_current`: lo storico è
congelato). Esito nel banner sopra la lista (specchio di `_refresh_flash`):

* `Dati aggiornati con successo.` — vista ricaricata, timbro aggiornato;
* `Aggiornamento non riuscito. Controlla la connessione e riprova.` — in
  modalità aereo restano i dati in cache, nulla viene sovrascritto.

Il banner è transitorio: sparisce alla prossima navigazione
(campionato/giornata), come il `?aggiornato`/`?errore` web.

All'apertura l'app si auto-aggiorna in silenzio (`ON_START`):
mostra subito la cache, poi riscarica in background i soli campionati
con timbro mancante o più vecchio di 6 ore (`last_refresh:<chiave>`
per-campionato, senza fallback globale: un timbro mancante significa
"mai scaricato" ed è sempre da aggiornare). L'esito è silenzioso — nessun banner di successo o
errore; offline restano i dati in cache. Il pulsante **Aggiorna dati**
resta per il refresh manuale immediato del campionato visibile.

## Release e sideload

1. Crea una volta il keystore locale (fuori git: `*.jks` ignorato):
   ```bat
   "%JAVA_HOME%\bin\keytool.exe" -genkeypair -keystore %USERPROFILE%\volley-release.jks -alias volley -keyalg RSA -keysize 2048 -validity 3650
   ```
2. Punta `local.properties` (ignorato da git) al keystore:
   ```properties
   volley.keystore.path=C\:\\Users\\tu\\volley-release.jks
   volley.keystore.password=...
   volley.key.alias=volley
   volley.key.password=...
   ```
   (in alternativa le env `VOLLEY_KEYSTORE_PATH/PASSWORD`,
   `VOLLEY_KEY_ALIAS/PASSWORD`). Senza keystore la release resta
   `app-release-unsigned.apk`; con keystore esce `app-release.apk` firmato
   (verifica: `apksigner verify --print-certs app-release.apk`).
3. `gradlew.bat assembleRelease`, poi installa: copia l'APK sul telefono
   (USB/Drive), consenti "Installa app sconosciute", oppure
   `adb install app-release.apk`. APK debug: trascinalo sull'emulatore.
4. Collaudo completo (su emulatore API 29 + telefono fisico): installazione
   fresca → dati offline visibili → cambio dei 5 campionati → scelta
   giornata → **Aggiorna dati** (online aggiorna, offline mostra l'errore e
   tiene la cache).

## Stato

Vedi `PLAN.md` — Session 8: auto-refresh all'apertura (`VolleyViewModel.autoRefreshOnStart`
+ hook `ON_START` in `ui/VolleyScreens.kt`, helper `isRefreshStale`/
`parseRefreshInstant` in `ui/VolleyUiState.kt`: cache subito, poi background
dei soli campionati stale >6h, esito silenzioso, offline tiene la cache).
Session 7: refresh in UI (`ui/VolleyScreens.kt`,
`VolleyViewModel.refreshData`, `MainActivity` inietta `RefreshRepository`,
specchio di `volley/app/main.py POST /aggiorna` + `_refresh_flash` +
`_last_update`: header `Ultimo aggiornamento: ...` per campionato +
pulsante **Aggiorna dati** + banner d'esito transitorio, offline tiene la
cache; firma release opzionale via keystore locale (`app/build.gradle.kts`
legge `local.properties`/env, `*.jks` ignorato) + runbook build/install qui
sopra. Session 6: probabilità + forma (`ui/MatchExtras.kt`,
`VolleyViewModel`, specchio di `volley/app/main.py _with_probabilities` /
`VolleyViewModel`, specchio di `volley/app/main.py _with_probabilities` /
`_team_trend_info` / `_attach_forma`: `%` accanto a ogni squadra, forma `V/S`
ultime-5 + `▲/▼/▬`, valori per campionato — stessa società, `%` diverse,
17FC neutrale al via). Session 5: UI principale (`ui/VolleyScreens.kt`,
`VolleyViewModel`, specchio di `volley/app/main.py _select_view`: header +
dropdown campionato/giornata + partite + classifica, highlight Ostellato,
stati vuoti italiani, giornata preservata tra campionati). Session 4: refresh FIPAV (`data/Fipav*.kt`,
`RefreshRepository`, specchio di `volley/app/scrape.py` + `refresh_current`)
per campionato (passato congelato, `last_refresh:<chiave>`), offline-first:
senza rete restano i dati in cache. Test parser/refresh su JVM con fixture
`src/test/resources/fixtures` (da `../volley/tests/fixtures`) + seed offline
`assets/seed.db`. Rigenera il seed con `python tools/build_seed.py` dopo ogni
refresh di `../volley/data/volley.db`.
