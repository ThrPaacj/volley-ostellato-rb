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

Vedi `PLAN.md` — Session 3: Room DB (`data/`, specchio di `volley/app/db.py`)
con seed offline `assets/seed.db` (51 squadre, 758 gare, 3 formazioni
Ostellato) + test DAO/seed su JVM via Robolectric. Rigenera il seed con
`python tools/build_seed.py` dopo ogni refresh di `../volley/data/volley.db`.
