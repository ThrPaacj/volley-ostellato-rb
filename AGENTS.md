# AGENTS.md — volley-mobile

Native Android port of `volley` (matches, standings, win probabilities for
Serie C / Prima Divisione / 17FC / U15F / U13F — Serie C default, Ostellato highlighted),
styled after `https://volleyostellato.com` (Gialloblù palette + Poppins)
and configured for **Google Play Store** distribution via Android App Bundle
(`.aab`, R8 minification, Play App Signing upload key).

## Stack

- Kotlin + Jetpack Compose (Material3) + Room + OkHttp/Jsoup + Coil.
- `minSdk=29` (Android 10), `targetSdk=35`, `compileSdk=35`, JDK 17, AGP 8.5.2,
  Kotlin 2.0.20, KSP (Room compiler).
- Modules mirror `volley`: `model` (pure) / `data` (Room + scraper) / `ui`
  (Compose + `ui/theme/` Gialloblù design system).
- UI language Italian, code/tests/comments in English.

## Layout

- `app/src/main/java/it/volley/ostellato/`:
  - `model/`: `Campionati.kt` (3 registry entries, IDs, `N`), `VolleyModel.kt`
    (strength/forma/win-probability port of `volley/app/model.py`).
  - `data/`: `Entities.kt`, `VolleyDao.kt`, `VolleyDatabase.kt`
    (`createFromAsset("seed.db")`), `FipavUrls.kt`, `FipavClient.kt`,
    `FipavParser.kt`, `Scraped.kt`, `RefreshRepository.kt`
    (per-campionato `refreshCurrent()`, past season frozen).
  - `ui/`: `VolleyViewModel.kt`, `VolleyUiState.kt` (pure helpers:
    `formatLastUpdate`, `parseRefreshInstant`, `isRefreshStale`,
    `isManualRefreshAllowed`), `VolleyScreens.kt`, `MatchExtras.kt`
    (probabilities/forma), `VenueMaps.kt` (`venueQuery`/`mapsUri`).
  - `MainActivity.kt`: injects DAO + `RefreshRepository`.
- `app/src/main/assets/seed.db`: bundled offline seed (export of
  `../volley/data/volley.db`). Regenerate with `python tools/build_seed.py`
  after refreshing `../volley/data/volley.db`.
- `app/schemas/`: committed Room schema JSON (KSP `room.schemaLocation`).
- `app/src/test/resources/fixtures/`: FIPAV HTML fixtures (from
  `../volley/tests/fixtures`).
- `tools/build_seed.py`: seed rebuild script.
- `PLAN.md`: per-session plan (one session = one commit).

## Tools & commands (Windows, PowerShell)

JDK (verified): `%LOCALAPPDATA%\Microsoft\jdk-17.0.21.1-hotspot`
(portable .zip install, 17.0.21.1+2 — fixes CVE-2026-114938/Java4Shell;
the old `C:\Program Files\Microsoft\jdk-17.0.20.101-hotspot` MSI is in
the affected range and its winget uninstall fails without elevation).
Always set before Gradle:

```powershell
$env:JAVA_HOME="$env:LOCALAPPDATA\Microsoft\jdk-17.0.21.1-hotspot"
$env:PATH="$env:JAVA_HOME\bin;$env:PATH"
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew assembleDebug      # app/build/outputs/apk/debug/
./gradlew bundleRelease      # app/build/outputs/bundle/release/ (Google Play AAB)
./gradlew assembleRelease    # app/build/outputs/apk/release/
```

Android SDK: `%LOCALAPPDATA%\Android\Sdk` with `platform-tools`,
`platforms;android-35`, `build-tools;35.0.0`. `local.properties` (gitignored)
holds `sdk.dir` + optional release-signing secrets (`volley.keystore.*`,
or `VOLLEY_KEYSTORE_*` env). Without keystore, release stays
`app-release-unsigned.apk`; with keystore it is signed `app-release.apk`.

Emulator/phone: API 29 AVD (min-compat proof) + API 35 AVD; physical phone via
`adb install app-release.apk` before sharing.

## Tests

- JVM-only, no emulator: `./gradlew :app:testDebugUnitTest`
  (JUnit4 + Robolectric + `kotlinx-coroutines-test` + MockWebServer).
- `Dispatchers.Main` via `UnconfinedTestDispatcher`; ViewModels take
  `today`/`now` lambdas — always inject a fixed clock in new tests.
- DAO/ViewModel tests use `VolleyDatabase.inMemory()`; never hit live FIPAV
  (fixture HTML + fake `RefreshRepository`/`FipavClient`).
- Current suites: `data/` (parser/urls/client/dao/refresh/seed),
  `model/` (campionati/probabilities), `ui/` (viewmodel/logic/refresh/
  auto-refresh/manual-throttle/venue-maps/match-extras).

## Refresh rules (do not break)

- Stamps: per-campionato `last_refresh:<key>` is authoritative — never fall
  back to global `last_refresh` (it reflects other leagues' refreshes and
  starved never-fetched leagues: fresh global + no own stamp skipped them in
  auto-refresh, blocked manual refresh, and showed a wrong stamp in the
  header). Missing/blank/unparseable = never fetched = stale = refresh
  allowed. Future stamps (clock skew) = fresh = blocked. Header shows
  `dati non ancora caricati` until a league's own first refresh.
- Formats accepted everywhere: `Instant "...Z"`, `OffsetDateTime "+00:00"`,
  bare `LocalDateTime` (system zone) — see `parseRefreshInstant`.
- Auto-refresh (`autoRefreshOnStart`, `ON_START`): silent, throttled at
  `AUTO_REFRESH_THRESHOLD_HOURS = 6`. No success/error flash; failures keep
  cache; skip while `refreshing`.
- Manual refresh (`refreshData`, `Aggiorna dati` button): allowed only when
  `isManualRefreshAllowed` = stale vs `MANUAL_REFRESH_THRESHOLD_MINUTES = 15`.
  Button enabled = `!refreshing && !loading && canManualRefresh`
  (`canManualRefresh` computed in `load()` from the same stamp as
  `lastUpdate`). Blocked tap = info flash
  `MANUAL_REFRESH_COOLDOWN_FLASH` (`flashIsError=false`), no network call.
  Success = `Dati aggiornati con successo.`; failure keeps cache +
  `Aggiornamento non riuscito. ...` (`flashIsError=true`). Flash is transient:
  cleared on next campionato/giornata navigation. Manual owns its banner:
  auto-refresh must not clobber a non-`refreshing` flash.
- Past season standings stay frozen; refresh rewrites only the current season.
  Team identity is `(societa_id, campionato)`; display names/logos refresh
  in place. Blocking DAO/network calls stay on `io`; drop stale results
  after fast campionato switches (`currentKey` guard).

## Guardrails

- Offline-first: airplane mode must keep showing cache, never crash.
- No live FIPAV from unit tests. No location permission (Maps via
  `ACTION_VIEW` `geo:` + https fallback, try/catch + toast).
- Out of scope: formula retune, playoffs/playouts, WorkManager/background
  scheduler (foreground `ON_START` only), calendar export.
- Secrets: never commit `*.jks`, `*.keystore`, `local.properties`, `*.apk`,
  `*.aab` (all gitignored). Upload keystore stays outside git.
- Commits: one PLAN session per commit (`session-N: ...`), `./gradlew test`
  green + boot API-29 AVD before committing; assert rendered values, not
  just exit codes.
