package it.volley.ostellato.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import it.volley.ostellato.data.MatchWithTeams
import it.volley.ostellato.data.RefreshRepository
import it.volley.ostellato.data.VolleyDao
import it.volley.ostellato.data.groupTeamHistory
import it.volley.ostellato.model.Campionati
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

/**
 * Loads matches + standings + probabilities/forma for one campionato from
 * the bundled/offline Room DB, plus per-campionato FIPAV refresh
 * (Session 7: mirrors `main.py POST /aggiorna` + `db.refresh_current`;
 * Session 8: foreground auto-refresh on open).
 *
 * Strengths come from *this* campionato's current + past standings (per
 * `main.py`: same società, different % per campionato); trends/forma from
 * current + past played matches (most recent first). Missing strengths fall
 * back to neutral so every match has a probability.
 *
 * - `null` giornata means "Oggi": today's matches, else the next giornata
 *   with its "Nessuna gara oggi — prossima giornata: N" banner (mirrors
 *   `volley/app/main.py _select_view`). The fallback giornata stays anchored
 *   to Ostellato: it advances only once Ostellato's own kickoff is over
 *   (`nextOstellatoGiornata`, other teams' earlier dates must not advance it).
 * - Each campionato keeps its own giornata selection ([GiornataMemory]), so
 *   switching campionato and back restores the previous view.
 * - [refreshData] re-scrapes only the current season of the visible
 *   campionato; network failures keep the cached data and show the
 *   `"Aggiornamento non riuscito. ..."` flash (airplane mode).
 *   Session 11 throttles manual taps: only when the per-campionato stamp
 *   is missing or older than [MANUAL_REFRESH_THRESHOLD_MINUTES]; a blocked
 *   tap shows [MANUAL_REFRESH_COOLDOWN_FLASH] as info flash with no fetch,
 *   and the button is disabled via [VolleyUiState.canManualRefresh].
 * - [autoRefreshOnStart] re-scrapes every stale campionato (missing stamp
 *   or older than [AUTO_REFRESH_THRESHOLD_HOURS], per-campionato stamp
 *   first, global fallback) when the app returns to the foreground.
 *   Cache shows first; the outcome is silent (no flash) so a cold start
 *   never greets the user with a banner. Failures keep the cache.
 * - Blocking DAO calls stay on [io]; stale results after a fast campionato
 *   switch are dropped.
 */
class VolleyViewModel(
    private val dao: VolleyDao,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val refreshRepo: RefreshRepository? = null,
    private val now: () -> Instant = { Instant.now() },
) : ViewModel() {

    private val _state = MutableStateFlow(VolleyUiState())
    val state: StateFlow<VolleyUiState> = _state

    private val memory = GiornataMemory()
    private var currentKey: String = Campionati.DEFAULT_KEY

    init {
        refresh()
    }

    /** Switch campionato (unknown keys fall back to the default, like the web). */
    fun selectCampionato(key: String) {
        memory.save(currentKey, _state.value.selectedGiornata)
        currentKey = Campionati.get(key).key
        refresh()
    }

    /** `null` = "Oggi". */
    fun selectGiornata(giornata: Int?) {
        memory.save(currentKey, giornata)
        refresh()
    }

    /**
     * Show all current-season matches of [teamId] in the visible campionato
     * (tap on a team name). Unknown ids and teams from another campionato
     * are ignored; the view is closed via [clearSelectedTeam] and cleared
     * on the next campionato/giornata navigation (fresh [load] state).
     */
    fun selectTeam(teamId: Long) {
        val key = currentKey
        viewModelScope.launch {
            val entry = Campionati.get(key)
            val team = withContext(io) { dao.teamById(teamId) } ?: return@launch
            if (team.campionato != entry.key) return@launch
            val rows = withContext(io) { dao.teamMatches(entry.currentCampionatoId, teamId) }
            if (key == currentKey) {
                _state.value = _state.value.copy(selectedTeam = team, teamMatches = rows)
            }
        }
    }

    /** Close the team detail view opened by [selectTeam]. */
    fun clearSelectedTeam() {
        _state.value = _state.value.copy(selectedTeam = null, teamMatches = emptyList())
    }

    /**
     * Re-scrape the visible campionato's current season (web
     * `POST /aggiorna`). No-op when no [RefreshRepository] was injected
     * (pure-offline previews/tests). Success reloads the view and shows
     * `"Dati aggiornati con successo."`; failure keeps the cache and shows
     * the error flash.
     *
     * Session 11 throttle: when the per-campionato stamp (global fallback)
     * is fresher than [MANUAL_REFRESH_THRESHOLD_MINUTES], the fetch is
     * skipped and [MANUAL_REFRESH_COOLDOWN_FLASH] is shown as info flash
     * instead, so continuous taps never hit the network.
     */
    fun refreshData() {
        val repo = refreshRepo ?: return
        if (_state.value.refreshing) return
        val key = currentKey
        // Fast-path from the last load so a disabled button's programmatic
        // call answers instantly without touching the DB.
        if (!_state.value.canManualRefresh) {
            _state.value = _state.value.copy(
                flash = MANUAL_REFRESH_COOLDOWN_FLASH,
                flashIsError = false,
            )
            return
        }
        _state.value = _state.value.copy(refreshing = true, flash = null, flashIsError = false)
        viewModelScope.launch {
            // Authoritative stamp check (covers a just-finished auto-refresh).
            // Per-campionato stamp only: a missing stamp means "never
            // fetched" and must stay tappable even when the global stamp
            // (written by another league's refresh) is fresh.
            val blocked = withContext(io) {
                val entry = Campionati.get(key)
                val stamp = dao.getMeta("last_refresh:${entry.key}")
                !isManualRefreshAllowed(stamp, now())
            }
            if (blocked) {
                if (key == currentKey) {
                    _state.value = _state.value.copy(
                        refreshing = false,
                        flash = MANUAL_REFRESH_COOLDOWN_FLASH,
                        flashIsError = false,
                        canManualRefresh = false,
                    )
                }
                return@launch
            }
            try {
                withContext(io) { repo.refreshCurrent(key) }
            } catch (_: Exception) {
                if (key == currentKey) {
                    // Keep the throttle state from the last load: the stamp
                    // did not move, so a stale campionato stays tappable.
                    _state.value = _state.value.copy(
                        refreshing = false,
                        flash = refreshFlash(updated = false, error = true),
                        flashIsError = true,
                    )
                }
                return@launch
            }
            val selected = memory.restore(key)
            val at = now()
            val loaded = withContext(io) { load(key, selected, at) }
            if (key == currentKey) {
                _state.value = loaded.copy(
                    refreshing = false,
                    flash = refreshFlash(updated = true, error = false),
                    flashIsError = false,
                )
            }
        }
    }

    /**
     * Foreground auto-refresh (Session 8): call from `ON_START` so the app
     * refreshes when the user opens it or returns to it. Cache shows first;
     * only stale campionati are re-scraped (missing stamp or older than
     * [AUTO_REFRESH_THRESHOLD_HOURS]); the outcome is silent — no success
     * or error flash — and failures keep the cache.
     *
     * Throttling is via the stored stamps, so repeated foregrounding within
     * the threshold is a cheap no-op. Skips when a refresh is already in
     * flight or no [RefreshRepository] was injected.
     */
    fun autoRefreshOnStart() {
        val repo = refreshRepo ?: return
        if (_state.value.refreshing) return
        viewModelScope.launch {
            val staleKeys = withContext(io) {
                // Per-campionato stamps only: a missing stamp means "never
                // fetched" and is always stale. Never fall back to the global
                // stamp here — it reflects other leagues' refreshes and would
                // let a fresh global starve a never-fetched league forever.
                Campionati.list().map { it.key }.filter { key ->
                    val entry = Campionati.get(key)
                    val stamp = dao.getMeta("last_refresh:${entry.key}")
                    isRefreshStale(stamp, now())
                }
            }
            if (staleKeys.isEmpty()) return@launch
            if (_state.value.refreshing) return@launch
            _state.value = _state.value.copy(refreshing = true)
            for (key in staleKeys) {
                try {
                    withContext(io) { repo.refreshCurrent(key) }
                } catch (_: Exception) {
                    // Best-effort per campionato: airplane mode keeps the cache.
                }
            }
            val current = currentKey
            val selected = memory.restore(current)
            val at = now()
            val loaded = withContext(io) { load(current, selected, at) }
            if (current != currentKey) return@launch
            // A manual refresh owns its banner: don't clobber its flash
            // (its data is already fresh).
            val curState = _state.value
            if (!curState.refreshing && curState.flash != null) return@launch
            _state.value = loaded.copy(refreshing = false)
        }
    }

    private fun refresh() {
        val key = currentKey
        val selected = memory.restore(key)
        // Web flash (`?aggiornato`/`?errore`) is transient: a navigation
        // clears it, so a campionato/giornata switch drops flash/refreshing.
        _state.value = _state.value.copy(loading = true)
        viewModelScope.launch {
            val at = now()
            val loaded = withContext(io) { load(key, selected, at) }
            if (key == currentKey) _state.value = loaded
        }
    }

    private fun load(campionatoKey: String, selected: Int?, nowInstant: Instant): VolleyUiState {
        val entry = Campionati.get(campionatoKey)
        val campionatoId = entry.currentCampionatoId
        val storedGiornate = dao.listGiornate(campionatoId)
        // Mirror the web fallback so the dropdown stays usable pre-seed.
        val giornate = storedGiornate.ifEmpty { (1..26).toList() }
        val standings = dao.standings(campionatoId)

        val day = today()
        val dayIso = day.toString()
        val matches: List<MatchWithTeams>
        val effective: Int?
        val hasToday: Boolean
        val upcoming: Int?
        if (selected != null) {
            matches = dao.matchesByGiornata(campionatoId, selected)
            effective = selected
            hasToday = false
            upcoming = null
        } else {
            val todays = dao.matchesOnDate(campionatoId, dayIso)
            if (todays.isNotEmpty()) {
                matches = todays
                effective = null
                hasToday = true
                upcoming = null
            } else {
                // Ostellato-anchored fallback: stay on Ostellato's giornata
                // until Ostellato's own match is over. Other teams playing
                // earlier in the same giornata must not push the view ahead.
                val afterIso = "${dayIso}T00:00:00"
                val next = dao.nextOstellatoGiornata(campionatoId, afterIso)
                    ?: dao.nextGiornata(campionatoId, afterIso)
                matches = if (next != null) dao.matchesByGiornata(campionatoId, next) else emptyList()
                effective = next
                hasToday = false
                upcoming = next
            }
        }

        val emptySeed = storedGiornate.isEmpty() && standings.isEmpty()

        // Session 6: per-campionato probabilities + forma (mirrors main.py).
        val pastStandings = dao.standings(entry.pastCampionatoId)
        val strengths = buildTeamStrengths(standings, pastStandings, entry.pastTeamCount)
        val history = groupTeamHistory(dao.playedMatches(campionatoId, entry.pastCampionatoId))
        val trends = trendsFor(history)
        val forma = formaFor(history)
        val probs = probsFor(matches, strengths, trends)

        // Calendario Ostellato: all current-season Ostellato matches across
        // the 5 leagues, ordered by kickoff date (DAO sorts nulls last).
        val scheduleIds = Campionati.list().map { it.currentCampionatoId }
        val schedule = dao.ostellatoMatches(scheduleIds)

        // Session 7: header stamp (web `last_update`, per-campionato only).
        // Never fall back to the global stamp: it would show another
        // league's refresh time on a league with no data of its own.
        // Session 11 reuses the same stamp for the manual 15-min throttle
        // (missing stamp = never fetched = always allowed).
        val stamp = dao.getMeta("last_refresh:${entry.key}")
        val lastUpdate = formatLastUpdate(stamp)

        return VolleyUiState(
            campionatoKey = entry.key,
            title = entry.title,
            seasonName = entry.currentSeasonName,
            giornate = giornate,
            selectedGiornata = selected,
            matchesHeading = matchesHeadingFor(selected, hasToday, effective),
            banner = bannerFor(selected, hasToday, upcoming, emptySeed),
            matches = matches,
            standings = standings,
            probs = probs,
            forma = forma,
            isEmptySeed = emptySeed,
            loading = false,
            lastUpdate = lastUpdate,
            refreshing = false,
            flash = null,
            flashIsError = false,
            canManualRefresh = isManualRefreshAllowed(stamp, nowInstant),
            ostellatoSchedule = schedule,
            today = day,
        )
    }
}

/** Factory so [MainActivity] can inject the DAO + refresh repo (and tests a fixed clock). */
class VolleyViewModelFactory(
    private val dao: VolleyDao,
    private val today: () -> LocalDate = { LocalDate.now() },
    private val refreshRepo: RefreshRepository? = null,
    private val now: () -> Instant = { Instant.now() },
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(VolleyViewModel::class.java))
        return VolleyViewModel(dao, today, refreshRepo = refreshRepo, now = now) as T
    }
}
