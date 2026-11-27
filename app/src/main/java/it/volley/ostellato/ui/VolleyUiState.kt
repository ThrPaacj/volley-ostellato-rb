package it.volley.ostellato.ui

import it.volley.ostellato.data.MatchWithTeams
import it.volley.ostellato.data.StandingWithTeam
import it.volley.ostellato.data.TeamEntity
import it.volley.ostellato.model.Campionati

/** One selectable campionato in the dropdown (key + label, display order). */
data class CampionatoOption(val key: String, val label: String)

/**
 * Screen state for Session 7 (matches + standings + probabilities/forma +
 * FIPAV refresh, offline-first).
 *
 * `selectedGiornata = null` means "Oggi" (today's matches, falling back to
 * the next giornata).
 *
 * - [probs]: match id -> `(homePct, awayPct)` percents summing to 100
 *   (mirrors `main.py _with_probabilities`; missing strengths/trends fall
 *   back to neutral so every shown match has a probability);
 * - [forma]: team id -> last-5 `V/S` letters + `▲/▼/▬` arrow (mirrors
 *   `_attach_forma`; only teams with finished matches have an entry).
 * - [lastUpdate]: display-ready refresh stamp, mirroring the web
 *   `last_update` (`"dati non ancora caricati"` when no refresh is known);
 * - [refreshing]: true while a FIPAV refresh is in flight (button disabled);
 * - [flash]/[flashIsError]: transient outcome of `POST /aggiorna`
 *   (`_refresh_flash`): success or `"Aggiornamento non riuscito. ..."`
 *   error, cleared on the next campionato/giornata navigation.
 * - [canManualRefresh]: false while the visible campionato was refreshed
 *   less than [MANUAL_REFRESH_THRESHOLD_MINUTES] ago (Session 11 throttle
 *   against continuous taps; button disabled, blocked tap shows
 *   [MANUAL_REFRESH_COOLDOWN_FLASH] as info flash).
 */
data class VolleyUiState(
    val campionatoKey: String = Campionati.DEFAULT_KEY,
    val campionati: List<CampionatoOption> =
        Campionati.list().map { CampionatoOption(it.key, it.label) },
    val title: String = Campionati.get(Campionati.DEFAULT_KEY).title,
    val seasonName: String = Campionati.get(Campionati.DEFAULT_KEY).currentSeasonName,
    val giornate: List<Int> = emptyList(),
    val selectedGiornata: Int? = null,
    val matchesHeading: String = "",
    val banner: String? = null,
    val matches: List<MatchWithTeams> = emptyList(),
    val standings: List<StandingWithTeam> = emptyList(),
    val probs: Map<Long, Pair<Int, Int>> = emptyMap(),
    val forma: Map<Long, FormaDisplay> = emptyMap(),
    /** True when this campionato has no seed at all (web: empty giornate + standings). */
    val isEmptySeed: Boolean = false,
    val loading: Boolean = true,
    /** Display stamp for the header (`Ultimo aggiornamento: ...`). */
    val lastUpdate: String = "dati non ancora caricati",
    /** True while `refreshData()` awaits the FIPAV fetch. */
    val refreshing: Boolean = false,
    /** Transient refresh outcome banner (web `flash`); null when none. */
    val flash: String? = null,
    /** True when [flash] is the network-error text (error styling). */
    val flashIsError: Boolean = false,
    /** False while the manual 15-min throttle blocks `Aggiorna dati`. */
    val canManualRefresh: Boolean = true,
    /**
     * All Ostellato matches across the 5 campionati (current seasons),
     * ordered by kickoff date. Backs the "Calendario" tab.
     */
    val ostellatoSchedule: List<MatchWithTeams> = emptyList(),
    /**
     * The day the state was loaded (ViewModel `today`, injected clock in
     * tests). The Calendario tab scrolls to the first row on/after it.
     */
    val today: java.time.LocalDate = java.time.LocalDate.now(),
    /**
     * Team picked by tapping its name (matches/standings tabs) plus all of
     * its current-season matches in the visible campionato. Null when no
     * team detail is open; cleared on campionato/giornata navigation.
     */
    val selectedTeam: TeamEntity? = null,
    val teamMatches: List<MatchWithTeams> = emptyList(),
)

/**
 * Matches heading, mirroring `volley/app/main.py _select_view`:
 * explicit giornata -> "Gare — Nª giornata", today's matches -> "Gare di
 * oggi", otherwise the fallback giornata (or bare "Gare" when none exists).
 */
fun matchesHeadingFor(
    selectedGiornata: Int?,
    hasTodayMatches: Boolean,
    effectiveGiornata: Int?,
): String = when {
    selectedGiornata != null -> "Gare — ${selectedGiornata}ª giornata"
    hasTodayMatches -> "Gare di oggi"
    effectiveGiornata != null -> "Gare — ${effectiveGiornata}ª giornata"
    else -> "Gare"
}

/**
 * Banner above the matches, mirroring `main.py`:
 * - empty seed -> "Dati non ancora caricati" (short form; Session 7 adds the
 *   "Aggiorna dati" button the web text points to);
 * - explicit giornata or today's matches -> no banner;
 * - otherwise "Nessuna gara oggi — prossima giornata: N" (or the bare
 *   "Nessuna gara oggi." when nothing is scheduled).
 */
fun bannerFor(
    selectedGiornata: Int?,
    hasTodayMatches: Boolean,
    upcomingGiornata: Int?,
    isEmptySeed: Boolean,
): String? = when {
    isEmptySeed -> "Dati non ancora caricati"
    selectedGiornata != null -> null
    hasTodayMatches -> null
    upcomingGiornata != null -> "Nessuna gara oggi — prossima giornata: $upcomingGiornata"
    else -> "Nessuna gara oggi."
}

/**
 * Refresh outcome banner, mirroring `volley/app/main.py _refresh_flash`:
 * error text wins, then the success text, else no banner.
 */
fun refreshFlash(updated: Boolean, error: Boolean): String? = when {
    error -> "Aggiornamento non riuscito. Controlla la connessione e riprova."
    updated -> "Dati aggiornati con successo."
    else -> null
}

/**
 * Display stamp for the header, mirroring `volley/app/main.py _last_update`:
 * `"dati non ancora caricati"` when unknown, else `"dd/MM/yyyy HH:mm"`.
 * Accepts the ISO stamps written by `db.py _now_iso`
 * (`"...+00:00"`) and by [RefreshRepository] (`Instant` `"...Z"`); an
 * unparseable non-blank stamp is returned as-is.
 */
fun formatLastUpdate(stamp: String?): String {
    if (stamp.isNullOrBlank()) return "dati non ancora caricati"
    val text = stamp.trim()
    val zoned = try {
        java.time.Instant.parse(text).atZone(java.time.ZoneId.systemDefault())
    } catch (_: Exception) {
        try {
            java.time.OffsetDateTime.parse(text).atZoneSameInstant(java.time.ZoneId.systemDefault())
        } catch (_: Exception) {
            try {
                java.time.LocalDateTime.parse(text).atZone(java.time.ZoneId.systemDefault())
            } catch (_: Exception) {
                return text
            }
        }
    }
    return zoned.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
}

/**
 * Per-campionato giornata memory: switching campionato preserves each
 * campionato's selection (PLAN Session 5 accept). `null` means "Oggi",
 * which is also the default for a never-visited campionato.
 */
class GiornataMemory {
    private val saved = mutableMapOf<String, Int?>()

    fun save(campionatoKey: String, giornata: Int?) {
        saved[campionatoKey] = giornata
    }

    fun restore(campionatoKey: String): Int? = saved[campionatoKey]

    fun snapshot(): Map<String, Int?> = saved.toMap()
}

/**
 * `"2026-10-16T21:00:00"` -> `"16/10/26 21:00"`, mirroring the web
 * `strftime('%d/%m/%y %H:%M')`. Null/blank/unparseable -> `"-"`.
 */
fun formatKickoff(kickoffAt: String?): String {
    if (kickoffAt.isNullOrBlank()) return "-"
    val match = Regex("""^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})""").find(kickoffAt)
        ?: return "-"
    val (year, month, day, hour, minute) = match.destructured
    return "$day/$month/${year.takeLast(2)} $hour:$minute"
}

/**
 * Italian decimal comma (`4.18` -> `"4,18"`, `"-"` when null), mirroring the
 * web `it_num` filter. Rendered via the US locale + comma swap so output is
 * deterministic regardless of device locale.
 */
fun formatItNum(value: Double?, digits: Int = 2): String {
    if (value == null) return "-"
    return "%.${digits}f".format(java.util.Locale.US, value).replace('.', ',')
}

/** Result cell: the stored result, or `"-"` when the match is unplayed. */
fun formatResult(result: String?): String = result ?: "-"

/**
 * Campionato label for an Ostellato scheduler row. The match belongs to one
 * league: both teams share the same `campionato` slug, so the home side is
 * enough (falls back to the registry default for unknown slugs).
 */
fun scheduleCampionatoLabel(row: MatchWithTeams): String =
    Campionati.get(row.home.campionato).label

/**
 * Index of the first schedule row whose kickoff date is [today] or later
 * (schedule is date-ordered, nulls/unparseable last). -1 when every row is
 * in the past or dateless. Backs the Calendario auto-scroll.
 */
fun firstUpcomingIndex(
    schedule: List<MatchWithTeams>,
    today: java.time.LocalDate,
): Int = schedule.indexOfFirst { row ->
    val date = runCatching {
        java.time.LocalDate.parse(row.match.kickoffAt?.trim()?.take(10))
    }.getOrNull()
    date != null && !date.isBefore(today)
}

/** Hours after which `autoRefreshOnStart` treats a campionato as stale. */
const val AUTO_REFRESH_THRESHOLD_HOURS = 6L

/** Minutes after which a manual `Aggiorna dati` is allowed again (Session 11). */
const val MANUAL_REFRESH_THRESHOLD_MINUTES = 15L

/** Info flash when a manual refresh is tapped inside the 15-min throttle. */
const val MANUAL_REFRESH_COOLDOWN_FLASH = "Dati già aggiornati. Riprova tra qualche minuto."

/**
 * Parse a refresh stamp written by `db.py _now_iso` (`...+00:00`), by
 * [it.volley.ostellato.data.RefreshRepository] (`Instant ...Z`), or as a bare
 * `LocalDateTime`. Null when blank/unparseable (caller treats it as stale).
 */
fun parseRefreshInstant(stamp: String?): java.time.Instant? {
    if (stamp.isNullOrBlank()) return null
    val text = stamp.trim()
    try {
        return java.time.Instant.parse(text)
    } catch (_: Exception) {
    }
    try {
        return java.time.OffsetDateTime.parse(text).toInstant()
    } catch (_: Exception) {
    }
    try {
        return java.time.LocalDateTime.parse(text)
            .atZone(java.time.ZoneId.systemDefault()).toInstant()
    } catch (_: Exception) {
        return null
    }
}

/**
 * True when [stamp] is missing/unparseable or older than [thresholdHours]
 * relative to [now]. Same stamp formats as [formatLastUpdate].
 */
fun isRefreshStale(
    stamp: String?,
    now: java.time.Instant,
    thresholdHours: Long = AUTO_REFRESH_THRESHOLD_HOURS,
): Boolean = isRefreshStale(stamp, now, java.time.Duration.ofHours(thresholdHours))

/**
 * True when [stamp] is missing/unparseable or older than [threshold]
 * relative to [now]. Future stamps (clock skew) count as fresh.
 */
fun isRefreshStale(
    stamp: String?,
    now: java.time.Instant,
    threshold: java.time.Duration,
): Boolean {
    val at = parseRefreshInstant(stamp) ?: return true
    val age = java.time.Duration.between(at, now)
    // Future stamps (clock skew) count as fresh.
    if (age.isNegative()) return false
    return age.compareTo(threshold) >= 0
}

/**
 * True when a manual refresh is allowed: per-campionato stamp missing or
 * older than [MANUAL_REFRESH_THRESHOLD_MINUTES] relative to [now].
 */
fun isManualRefreshAllowed(
    stamp: String?,
    now: java.time.Instant,
): Boolean = isRefreshStale(stamp, now, java.time.Duration.ofMinutes(MANUAL_REFRESH_THRESHOLD_MINUTES))
