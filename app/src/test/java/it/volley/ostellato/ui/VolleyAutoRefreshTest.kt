package it.volley.ostellato.ui

import androidx.test.core.app.ApplicationProvider
import it.volley.ostellato.data.CampionatoEntity
import it.volley.ostellato.data.FipavClient
import it.volley.ostellato.data.MatchEntity
import it.volley.ostellato.data.MetaEntity
import it.volley.ostellato.data.RefreshRepository
import it.volley.ostellato.data.ScrapedPage
import it.volley.ostellato.data.SeasonEntity
import it.volley.ostellato.data.StandingEntity
import it.volley.ostellato.data.TeamEntity
import it.volley.ostellato.data.VolleyDatabase
import it.volley.ostellato.model.Campionati
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/**
 * Session 8: foreground auto-refresh on open (silent, throttled at
 * [AUTO_REFRESH_THRESHOLD_HOURS]), no emulator.
 *
 * Seed mirrors [VolleyRefreshTest]: PD giornata 1 (2026-10-15) + giornata 2,
 * one Serie C giornata, standings for both, old per-campionato PD stamp +
 * old global stamp. Freshness is per-campionato only: leagues without their
 * own stamp are always stale, regardless of the global stamp.
 *
 * Main is [UnconfinedTestDispatcher], so `viewModelScope` + `io` run eagerly.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VolleyAutoRefreshTest {

    private lateinit var db: VolleyDatabase
    private val testDispatcher = UnconfinedTestDispatcher()
    private val pd = Campionati.PRIMA_DIVISIONE
    private val sc = Campionati.SERIE_C
    private val now: Instant = Instant.parse("2026-10-09T10:00:00Z")

    private val requested = mutableListOf<String>()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        requested.clear()
        db = VolleyDatabase.inMemory(ApplicationProvider.getApplicationContext())
        val dao = db.volleyDao()
        dao.insertSeason(SeasonEntity(2451, "2026/2027"))
        dao.insertSeason(SeasonEntity(2415, "2026/2027"))
        dao.insertCampionato(CampionatoEntity(pd.currentCampionatoId, 2451, "PD"))
        dao.insertCampionato(CampionatoEntity(sc.currentCampionatoId, 2415, "SC"))
        dao.insertTeams(
            listOf(
                TeamEntity(societaId = 4010, campionato = "prima-divisione", nameDisplay = "MAZZANTI VOLLEY OSTELLATO", isOstellato = true),
                TeamEntity(societaId = 4016, campionato = "prima-divisione", nameDisplay = "ARREDO UNO WORBAS"),
                TeamEntity(societaId = 4010, campionato = "serie-c", nameDisplay = "VOLLEY OSTELLATO FE", isOstellato = true),
                TeamEntity(societaId = 4020, campionato = "serie-c", nameDisplay = "AVVERSARIE SC"),
            ),
        )
        val ostPd = dao.teamBySocieta(4010, "prima-divisione")!!.id
        val worbas = dao.teamBySocieta(4016, "prima-divisione")!!.id
        val ostSc = dao.teamBySocieta(4010, "serie-c")!!.id
        val avvSc = dao.teamBySocieta(4020, "serie-c")!!.id
        dao.insertMatches(
            listOf(
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-15T21:15:00", homeTeamId = worbas, awayTeamId = ostPd),
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 2, gara = 1, kickoffAt = "2026-10-23T21:00:00", homeTeamId = ostPd, awayTeamId = worbas),
                MatchEntity(campionatoId = sc.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-18T18:00:00", homeTeamId = ostSc, awayTeamId = avvSc),
            ),
        )
        dao.insertStandings(
            listOf(
                StandingEntity(campionatoId = pd.currentCampionatoId, teamId = ostPd, pos = 1, points = 0, pg = 0),
                StandingEntity(campionatoId = pd.currentCampionatoId, teamId = worbas, pos = 2, points = 0, pg = 0),
                StandingEntity(campionatoId = sc.currentCampionatoId, teamId = ostSc, pos = 1, points = 0, pg = 0),
                StandingEntity(campionatoId = sc.currentCampionatoId, teamId = avvSc, pos = 2, points = 0, pg = 0),
            ),
        )
        // Old stamps: PD per-campionato + global (SC/17FC/U15F/U13F have no
        // stamp yet -> always stale). Both are >24h before `now`, stale in
        // every real timezone.
        dao.setMeta(MetaEntity("last_refresh:prima-divisione", "2026-10-08T09:30:00"))
        dao.setMeta(MetaEntity("last_refresh", "2026-10-07T08:00:00"))
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(repo: RefreshRepository? = null) =
        VolleyViewModel(
            db.volleyDao(),
            today = { LocalDate.parse("2026-10-04") },
            io = testDispatcher,
            refreshRepo = repo,
            now = { now },
        )

    private fun trackingRepo(stamp: String = "2026-10-09T10:00:00") =
        object : RefreshRepository(db, failingClient()) {
            override fun refreshCurrent(campionatoKey: String): Summary {
                requested.add(campionatoKey)
                val dao = db.volleyDao()
                dao.setMeta(MetaEntity("last_refresh", stamp))
                dao.setMeta(MetaEntity("last_refresh:$campionatoKey", stamp))
                return Summary(campionatoKey, 1, 1)
            }
        }

    private fun failingClient(): FipavClient = object : FipavClient() {
        override fun fetch(url: String): String = throw IOException("offline (test)")
        override fun scrapeFor(campionatoKey: String, season: String, giornata: Int?): ScrapedPage =
            throw IOException("offline (test)")
    }

    // --- isRefreshStale (pure, timezone-safe Instant stamps) ---

    @Test
    fun stale_missingOrGarbageIsStale() {
        assertTrue(isRefreshStale(null, now))
        assertTrue(isRefreshStale("", now))
        assertTrue(isRefreshStale("   ", now))
        assertTrue(isRefreshStale("not-a-stamp", now))
    }

    @Test
    fun stale_thresholdBoundary() {
        // Exactly 6h old counts as stale (>= threshold).
        assertTrue(isRefreshStale("2026-10-09T03:00:00Z", now))
        assertTrue(isRefreshStale("2026-10-09T04:00:00Z", now))
        assertFalse(isRefreshStale("2026-10-09T04:00:01Z", now))
        assertFalse(isRefreshStale("2026-10-09T09:30:00Z", now))
    }

    @Test
    fun stale_futureStampIsFresh() {
        assertFalse(isRefreshStale("2026-10-09T11:00:00Z", now))
    }

    @Test
    fun stale_offsetFormat() {
        assertFalse(isRefreshStale("2026-10-09T09:00:00+00:00", now))
        assertTrue(isRefreshStale("2026-10-08T09:30:00+00:00", now))
    }

    // --- autoRefreshOnStart ---

    @Test
    fun autoRefresh_staleKeys_refreshesAllFiveSilently() {
        val vm = viewModel(trackingRepo())

        vm.autoRefreshOnStart()

        assertEquals(
            listOf("prima-divisione", "serie-c", "17fc", "u15f", "u13f"),
            requested,
        )
        val s = vm.state.value
        assertFalse(s.refreshing)
        assertFalse(s.loading)
        // Silent: no success banner on auto-refresh.
        assertNull(s.flash)
        assertFalse(s.flashIsError)
        assertEquals("09/10/2026 10:00", s.lastUpdate)
        // Cached view kept (and reloaded).
        assertEquals(1, s.matches.size)
        assertEquals("Nessuna gara oggi — prossima giornata: 1", s.banner)
    }

    @Test
    fun autoRefresh_secondCallIsThrottled() {
        val vm = viewModel(trackingRepo())
        vm.autoRefreshOnStart()
        assertEquals(5, requested.size)

        requested.clear()
        vm.autoRefreshOnStart()

        assertTrue(requested.isEmpty())
        assertEquals("09/10/2026 10:00", vm.state.value.lastUpdate)
        assertNull(vm.state.value.flash)
    }

    @Test
    fun autoRefresh_freshGlobal_missingPerKeyStamps_stillRefreshes() {
        // Regression: a fresh global stamp (written by another league's
        // refresh) must not starve never-fetched leagues. Only PD has its
        // own (old) stamp here; SC/17FC/U15F/U13F have none -> all five
        // are stale and get refreshed.
        db.volleyDao().setMeta(MetaEntity("last_refresh", "2026-10-09T09:55:00Z"))
        val vm = viewModel(trackingRepo())

        vm.autoRefreshOnStart()

        assertEquals(
            listOf("prima-divisione", "serie-c", "17fc", "u15f", "u13f"),
            requested,
        )
        assertNull(vm.state.value.flash)
    }

    @Test
    fun autoRefresh_freshStamps_isNoOp() {
        val dao = db.volleyDao()
        val freshStamp = "2026-10-09T09:30:00Z"
        dao.setMeta(MetaEntity("last_refresh:prima-divisione", freshStamp))
        dao.setMeta(MetaEntity("last_refresh:serie-c", freshStamp))
        dao.setMeta(MetaEntity("last_refresh:17fc", freshStamp))
        dao.setMeta(MetaEntity("last_refresh:u15f", freshStamp))
        dao.setMeta(MetaEntity("last_refresh:u13f", freshStamp))
        dao.setMeta(MetaEntity("last_refresh", freshStamp))
        val vm = viewModel(trackingRepo())

        vm.autoRefreshOnStart()

        assertTrue(requested.isEmpty())
        val s = vm.state.value
        assertFalse(s.refreshing)
        assertNull(s.flash)
        // Instant stamps render in the device zone: compare via the same
        // formatter instead of a hardcoded string (TZ-independent).
        assertEquals(formatLastUpdate(freshStamp), s.lastUpdate)
    }

    @Test
    fun autoRefresh_failure_keepsCacheSilently() {
        val vm = viewModel(RefreshRepository(db, failingClient()))

        vm.autoRefreshOnStart()

        val s = vm.state.value
        assertFalse(s.refreshing)
        // Silent: airplane mode on open shows the cache with NO error banner
        // (unlike the manual "Aggiorna dati" button).
        assertNull(s.flash)
        assertFalse(s.flashIsError)
        assertEquals(1, s.matches.size)
        assertEquals(2, s.standings.size)
        assertEquals("08/10/2026 09:30", s.lastUpdate)
    }

    @Test
    fun autoRefresh_withoutRepo_isNoOp() {
        val vm = viewModel()

        vm.autoRefreshOnStart()

        val s = vm.state.value
        assertFalse(s.refreshing)
        assertNull(s.flash)
        assertEquals("08/10/2026 09:30", s.lastUpdate)
    }
}
