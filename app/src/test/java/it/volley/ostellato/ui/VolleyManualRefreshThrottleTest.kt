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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Instant
import java.time.LocalDate

/**
 * Session 11: manual refresh throttle (15 min per campionato).
 *
 * Fixed clock `now = 2026-10-09T10:00:00Z` so staleness is deterministic.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VolleyManualRefreshThrottleTest {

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
        // Stale by default: old per-campionato + global stamps.
        dao.setMeta(MetaEntity("last_refresh:serie-c", "2026-10-08T09:30:00"))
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

    private fun trackingRepo() =
        object : RefreshRepository(db, failingClient()) {
            override fun refreshCurrent(campionatoKey: String): Summary {
                requested.add(campionatoKey)
                val stamp = now.toString()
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

    // --- pure helper ---

    @Test
    fun allowed_missingOrGarbageIsAllowed() {
        assertTrue(isManualRefreshAllowed(null, now))
        assertTrue(isManualRefreshAllowed("", now))
        assertTrue(isManualRefreshAllowed("not-a-stamp", now))
    }

    @Test
    fun allowed_boundaryIs15Minutes() {
        // 14:59 fresh -> blocked; exactly 15:00 stale -> allowed.
        assertFalse(isManualRefreshAllowed("2026-10-09T09:45:01Z", now))
        assertTrue(isManualRefreshAllowed("2026-10-09T09:45:00Z", now))
        assertTrue(isManualRefreshAllowed("2026-10-09T09:00:00Z", now))
    }

    @Test
    fun allowed_futureStampIsBlocked() {
        assertFalse(isManualRefreshAllowed("2026-10-09T11:00:00Z", now))
    }

    // --- ViewModel wiring ---

    @Test
    fun initialState_staleStamp_canRefresh() {
        val vm = viewModel()
        assertTrue(vm.state.value.canManualRefresh)
    }

    @Test
    fun initialState_freshStamp_cannotRefresh() {
        db.volleyDao().setMeta(MetaEntity("last_refresh:serie-c", "2026-10-09T09:55:00Z"))
        val vm = viewModel()
        assertFalse(vm.state.value.canManualRefresh)
    }

    @Test
    fun initialState_ignoresGlobalStamp() {
        // prima-divisione has no per-campionato stamp in setup: the old global
        // stamp (another league's refresh) neither allows nor blocks — a missing
        // own stamp always means "never fetched" -> allowed.
        val vm = viewModel()
        vm.selectCampionato("prima-divisione")
        assertTrue(vm.state.value.canManualRefresh)

        // A fresh global stamp must NOT block a league without its own
        // stamp (regression: fresh global starved never-fetched leagues).
        db.volleyDao().setMeta(MetaEntity("last_refresh", "2026-10-09T09:55:00Z"))
        val vm2 = viewModel()
        vm2.selectCampionato("prima-divisione")
        assertTrue(vm2.state.value.canManualRefresh)

        // Only a fresh per-campionato stamp blocks.
        db.volleyDao().setMeta(MetaEntity("last_refresh:prima-divisione", "2026-10-09T09:55:00Z"))
        val vm3 = viewModel()
        vm3.selectCampionato("prima-divisione")
        assertFalse(vm3.state.value.canManualRefresh)
    }

    @Test
    fun refreshData_freshStamp_blockedWithInfoFlashAndNoFetch() {
        db.volleyDao().setMeta(MetaEntity("last_refresh:serie-c", "2026-10-09T09:55:00Z"))
        val vm = viewModel(trackingRepo())
        vm.refreshData()

        assertTrue(requested.isEmpty())
        val s = vm.state.value
        assertFalse(s.refreshing)
        assertEquals(MANUAL_REFRESH_COOLDOWN_FLASH, s.flash)
        assertFalse(s.flashIsError)
        assertFalse(s.canManualRefresh)
    }

    @Test
    fun refreshData_staleStamp_fetchesThenBlocksSecondTap() {
        val vm = viewModel(trackingRepo())
        vm.refreshData()

        assertEquals(listOf("serie-c"), requested)
        var s = vm.state.value
        assertEquals("Dati aggiornati con successo.", s.flash)
        assertFalse(s.canManualRefresh)

        // Continuous second tap: no second fetch, info flash instead.
        vm.refreshData()
        assertEquals(listOf("serie-c"), requested)
        s = vm.state.value
        assertEquals(MANUAL_REFRESH_COOLDOWN_FLASH, s.flash)
        assertFalse(s.flashIsError)
        assertFalse(s.refreshing)
    }

    @Test
    fun refreshData_failure_keepsStaleTappable() {
        val vm = viewModel(RefreshRepository(db, failingClient()))
        vm.refreshData()

        val s = vm.state.value
        assertEquals("Aggiornamento non riuscito. Controlla la connessione e riprova.", s.flash)
        // Stamp never moved (still old) -> still allowed to retry.
        assertTrue(s.canManualRefresh)
    }
}
