# PLAN — Android app `volley-mobile` from `volley` (APK sideload, min Android 10)

Source: `C:\Users\leona\source\repos\volley` — FastAPI + SQLite + scraper
(`app/scrape.py`), model (`app/model.py`), registry (`app/campionati.py`),
3 campionati (Prima Divisione / Serie C / 17FC), Ostellato `societa_id=4010`.

Target: this repo (`volley-mobile`). Sideload via APK, no Play Store.
`minSdk=29` (Android 10).

Plan written 2026-10-08. Each numbered session below is **one agent session**,
is deliberately short, and **ends with a local git commit**.

---

## 1. Stack decision

| Option | Verdict | Why |
|---|---|---|
| **Native Kotlin + Jetpack Compose + Room + OkHttp/Jsoup** | **Chosen** | Standard APK sideload, best Room/SQLite match to `db.py`, `model.py` ports 1:1 to pure Kotlin, Jsoup mirrors `scrape.py` quirks, no extra runtime, Android Studio on Windows is first-class |
| Flutter / React Native | Rejected | Extra toolchain, no benefit for a server-rendered-table port; source project is Python, not Dart/JS |
| Chaquopy/Kivy (Python on Android) | Rejected | APK bloat, slow startup, fragile scraping on mobile, harder signing/maintenance |
| WebView wrapping FastAPI | Rejected | Needs a server; requirement is offline-first local app |

Modules mirror `volley`: `model` (pure) / `data` (Room + scraper) / `ui`
(Compose). UI language Italian, code/plan English — same rule as `volley`
`AGENTS.md`.

Reuse, don't rediscover (from `volley`):

* IDs from `app/campionati.py`: PD `StId 2451/CId 93377`, past
  `2333/85911, N=13`; Serie C `2415/92491`, past `2297/84901, N=14`;
  17FC `2415/93822`, past `2297/86104, N=6`.
* Quirks from `volley/PLAN.md §3`: `btFiltro=CERCA` required + browser
  `User-Agent`, else demo table / HTTP 404.
* Formula from `volley/app/model.py`: `cur=points/(3*PG)`,
  `past=(N-pos+1)/N` (absent → `0.5`), `w=PG/(PG+5)`,
  `p_home=1/(1+exp(-3.0*((s_h-s_a)+0.12+0.3*(t_h-t_a))))`,
  clamp `[0.05,0.95]`, forma/trend last-5.
* Identity: `(societa_id, campionato)`, Ostellato `4010` + name fallback.

---

## 2. Testing on Windows — do you need an emulator?

Yes, use **both**:

1. **Emulator (required for the Android 10 check):** Android Studio →
   Device Manager → create 2 AVDs: `Pixel 4 + API 29 (Android 10, x86_64)`
   to prove min compat, and `Pixel 7 + API 35` for current behavior.
   Needs BIOS VT-x + Windows WHPX/HAXM enabled; use Cold Boot + snapshots.
   Run via `Run > Run app` or drag the APK onto the running emulator.
2. **Physical phone (required before sharing the APK):** enable Developer
   options → USB debugging, `adb install app-release.apk`, or Wi-Fi
   debugging. Catches real-network/FIPAV and font/scaling issues the
   emulator hides.
3. **No-emulator loop:** pure JVM unit tests (`./gradlew test`) for the
   model/DAO — no device needed. Only UI/manual refresh needs
   emulator/phone.

APK path: `Build > Build APK(s)` →
`app/build/outputs/apk/release/`. Sideload = copy via USB/Drive + allow
"Install unknown apps". `debug` APK is enough for dev; `release` signed
with a local keystore for distribution (keep `*.jks` gitignored).

---

## 3. Sessions (one agent session each, each ends with a local git commit)

### Session 0 — Plan + scaffold decision (this file) ✅

* Write this `PLAN.md`. No code.
* **Commit:** `session-0: add android implementation plan`

### Session 1 — Scaffold + git + first build

* Android Studio Kotlin+Compose project, `minSdk 29 / targetSdk 35`,
  package `it.volley.ostellato`, `.gitignore` (`*.jks`, `build/`,
  `local.properties`), `git init`, placeholder screen "Volley Ostellato",
  `./gradlew test` green.
* **Accept:** emulator API 29 boots the placeholder; unit task green.
* **Commit:** `session-1: scaffold android app (minSdk 29)`

### Session 2 — Pure model port

* Port `volley/app/model.py` → `model/VolleyModel.kt` (`TeamStrength`,
  `form_and_trend`, `win_probabilities`, `MODEL` constants) +
  `Campionati.kt` registry (3 entries, `N`, IDs).
* JUnit tests: ~95% Ostellato–Vigarano, ~64% Jolanda–Pasquali, neutral
  `0.5` (17FC first-year), clamp/sum-to-1.
* **Accept:** `./gradlew test` green with the worked-example values.
* **Commit:** `session-2: port probability model with tests`

### Session 3 — Database + pre-seed

* Room schema mirroring `volley/app/db.py`: `teams(societa_id,campionato)`,
  `matches`, `standings`, `meta`.
* Export `volley/data/volley.db` → `assets/seed.db` via
  `Room.createFromAsset()` so the app works offline day 1.
* DAOs: `matchesByGiornata`, `matchesOnDate`, `nextGiornata`,
  `standings`, `teamHistory`.
* **Accept:** fresh install shows PD + Serie C + 17FC data with 3 Ostellato
  rows, no network.
* **Commit:** `session-3: add Room DB with bundled seed`

### Session 4 — Scraper + refresh repo

* OkHttp + Jsoup port of `volley/app/scrape.py`: `btFiltro=CERCA` +
  browser UA, 8-col `tbl-risultati`, `tbl-classifica` comma decimals,
  logo-URL società id, per-campionato `refreshCurrent()` (past frozen),
  last-refresh per campionato.
* **Accept:** refresh on emulator updates current season only; airplane
  mode keeps showing cached data + error banner.
* **Commit:** `session-4: add FIPAV refresh`

### Session 5 — Core UI

* Compose: header + campionato dropdown (3) + giornata dropdown +
  partite list + classifica table, Ostellato highlight, Italian strings,
  empty states ("Nessuna gara oggi — prossima giornata: N",
  "Dati non ancora caricati").
* **Accept:** manual pass on API 29 + API 35 AVDs; giornata preserved
  across campionato switch.
* **Commit:** `session-5: campionato/giornata/matches/standings UI`

### Session 6 — Probabilities + forma in UI

* Wire Session 2 into Session 5: `%` next to each team, forma `V/S +
  ▲/▼/▬`, per-campionato values (same società, different %).
* **Accept:** 17FC Ostellato differs from PD/Serie C at season start
  (neutral-`0.5` vs 1st/13 vs 12th/14).
* **Commit:** `session-6: show probabilities and forma`

### Session 7 — Aggiorna + release APK ✅

* "Aggiorna dati" button per campionato + timestamp + error banner,
  `./gradlew assembleRelease`, sideload test on API-29 emulator +
  physical phone, README runbook (build/install/update).
* **Accept:** release APK installs on Android 10 device; full flow
  install → offline view → switch → giornata → Aggiorna works.
* **Commit:** `session-7: refresh flow and release APK`

### Session 8 — Auto-refresh on open

* `VolleyViewModel.autoRefreshOnStart()` + `ON_START` hook in
  `ui/VolleyScreens.kt` (`VolleyApp`): cache shows first, then
  background refresh of stale campionati only (threshold 6h on
  `last_refresh:<chiave>`/global fallback, missing stamp = stale).
  Silent outcome: no success/error flash on auto (manual button keeps
  its flash); offline keeps cache. Guard concurrent refresh via
  `refreshing`.
* Pure helpers `parseRefreshInstant` / `isRefreshStale` in
  `ui/VolleyUiState.kt` (testable on JVM, same stamp formats as
  `formatLastUpdate`).
* Tests: `ui/VolleyAutoRefreshTest.kt` (stale → refreshes all 3 +
  reloads view silently; fresh → no-op; failure → cache kept, no
  flash; skips while `refreshing`) + `isRefreshStale` unit cases.
* **Accept:** `./gradlew test` green; emulator cold start online
  updates stamp, airplane mode shows cache with no crash.
* **Commit:** `session-8: auto-refresh on open`

### Session 9 — Venue parser + storage (palestra address)

* Extend `data/FipavParser.kt parseVenue()`: return full tooltip
  address (`PALAZZETTO DELLO SPORT, OSTELLATO FE, VIA MARCAVALLO 35-B`,
  skipping `designazione` referee paragraphs) instead of `<b>`-only.
  No Room migration (`matches.venue` already stored + selected).
* Regenerate `assets/seed.db` via `python tools/build_seed.py` after
  `../volley/data/volley.db` refresh.
* Tests: update `data/FipavParserTest.kt` full-address assertions
  (PD/Serie C/17FC fixtures).
* **Accept:** `./gradlew test` green; refreshed DB rows contain the
  full address.
* **Commit:** `session-9: full venue address parsing`

### Session 10 — Venue UI + Maps navigation

* `ui/VolleyScreens.kt MatchCard`: venue line + `Naviga` button per
  match (all matches; Ostellato-home highlighted). Pure helper
  `venueQuery`/`mapsUri` (`geo:0,0?q=` + Google-Maps-https fallback),
  `ACTION_VIEW` via `Context`, try/catch + toast when no Maps app.
  No location permission.
* Tests: JVM URI-encoding test; manual emulator + phone check
  (17FC gara 3012 → Maps `VIA MARCAVALLO 35-B, OSTELLATO FE`).
* **Accept:** `./gradlew test` green; tap Naviga opens Maps, missing
  venue hides the button, offline venue still shown.
* **Commit:** `session-10: palestra navigation`

### Session 11 — Manual refresh throttle (15 min)

* Gate `VolleyViewModel.refreshData()` on staleness: allow network refresh
  only when per-campionato `last_refresh:<chiave>` (global `last_refresh`
  fallback) is missing/unparseable or older than
  `MANUAL_REFRESH_THRESHOLD_MINUTES = 15` (same stamp formats as
  `formatLastUpdate`/`parseRefreshInstant`).
* `VolleyUiState`: `canManualRefresh: Boolean` (computed in `load()`),
  `MANUAL_REFRESH_COOLDOWN_FLASH = "Dati già aggiornati. Riprova tra qualche minuto."`
  (info flash, `flashIsError=false`). `isRefreshStale()` gains a
  `Duration` overload so the 6h auto-refresh keeps exact semantics while
  manual uses 15 min; `isManualRefreshAllowed()` helper.
* `VolleyScreens.kt`: `Aggiorna dati` button `enabled = !refreshing && !loading && canManualRefresh`.
  Blocked tap (programmatic, button is disabled) shows the info flash, no network call.
  Success reload sets `canManualRefresh=false`; navigation clears flash.
* Tests: `VolleyManualRefreshThrottleTest.kt` (blocked when fresh, allowed when stale/missing,
  boundary 14:59/15:00, per-campionato vs global, no repo call when blocked, success then blocked).
* **Accept:** `./gradlew test` green; emulator: tap Aggiorna twice → second shows info flash, no second fetch.
* **Commit:** `session-11: throttle manual refresh to 15 min`

### Session 12 — Team logos near names (lightweight)

* `ui/TeamLogos.kt` (new): pure `resolveLogoUrl(logoPath, campionatoKey)`
  + `TeamLogo` composable. Stored `logo_url` values are relative
  (`/mngArea/Societa/img/<id>/Loghi/...`, 40px thumbnails in source);
  resolver joins them onto the per-campionato host from `Campionati`
  (`ferrara.` for PD, `crer.` for Serie C/17FC), passes absolute URLs
  through, null/blank → null (placeholder). No Room migration, no seed
  rebuild (`logo_url` already persisted + refreshed in place).
* Image loading via Coil 2.x `coil-compose` (`AsyncImage`, disk cache so
  offline keeps showing cached logos, placeholder = team initial on
  `secondaryContainer`, failure → placeholder, never crash). APK cost
  ~150-300KB; runtime 24-28dp thumbnails; lists are small (giornata ~7
  matches, classifica 6-14 rows).
* `VolleyScreens.kt`: `TeamLine` gains `logoUrl`/`campionatoKey` and rows
  `logo + name + prob`; classifica `Squadra` cell gains 24dp logo.
  Missing logo hides nothing — placeholder shows.
* Tests: `ui/TeamLogosTest.kt` (null/blank→null, absolute passthrough,
  PD→ferrara host, Serie C/17FC→crer host, unknown key→default host).
  No live FIPAV from unit tests.
* **Accept:** `./gradlew test` green; API-29 AVD boots, logos show online,
  placeholders offline; tap Naviga/refresh flows unchanged.
* **Commit:** `session-12: show team logos near names`

(If a session grows too big, split it — never merge two steps into one commit.)

---

## 4. Verification strategy

* Every session: `./gradlew test` + boot API-29 AVD before the commit;
  assert rendered values, not just exit codes.
* Never hit live FIPAV from unit tests (fixture HTML from
  `volley/tests/fixtures`).
* Final: fresh install → offline seed visible → switch 3 campionati →
  `giornata=1` → Aggiorna → APK installs on Android 10 device.

## 5. Out of scope

Formula retune, playoffs/playouts, background scheduler/WorkManager
(Session 8 covers foreground auto-refresh on open only), calendar
export, Play Store signing/upload.
