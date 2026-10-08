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
gradlew.bat assembleRelease :: APK release da distribuire via file
```

## Stato

Vedi `PLAN.md` — Session 6: probabilità + forma (`ui/MatchExtras.kt`,
`VolleyViewModel`, specchio di `volley/app/main.py _with_probabilities` /
`_team_trend_info` / `_attach_forma`: `%` accanto a ogni squadra, forma `V/S`
ultime-5 + `▲/▼/▬`, valori per campionato — stessa società, `%` diverse,
17FC neutrale al via; «Aggiorna dati» in Session 7). Session 5: UI principale (`ui/VolleyScreens.kt`,
`VolleyViewModel`, specchio di `volley/app/main.py _select_view`: header +
dropdown campionato/giornata + partite + classifica, highlight Ostellato,
stati vuoti italiani, giornata preservata tra campionati). Session 4: refresh FIPAV (`data/Fipav*.kt`,
`RefreshRepository`, specchio di `volley/app/scrape.py` + `refresh_current`)
per campionato (passato congelato, `last_refresh:<chiave>`), offline-first:
senza rete restano i dati in cache. Test parser/refresh su JVM con fixture
`src/test/resources/fixtures` (da `../volley/tests/fixtures`) + seed offline
`assets/seed.db`. Rigenera il seed con `python tools/build_seed.py` dopo ogni
refresh di `../volley/data/volley.db`.
