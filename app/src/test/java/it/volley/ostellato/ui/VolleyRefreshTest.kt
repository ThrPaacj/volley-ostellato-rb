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
import java.time.LocalDate

/**
 * Session 7: per-campionato "Aggiorna dati" flow (mirrors web
 * `POST /aggiorna` + `_refresh_flash` + `last_update`), no emulator.
 *
 * Seed: PD giornata 1 (2026-10-15) + giornata 2, one Serie C giornata,
 * standings for both, per-campionato PD stamp + global fallback stamp.
 *
 * Main is [UnconfinedTestDispatcher], so `viewModelScope` + `io` run eagerly.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VolleyRefreshTest {

    private lateinit var db: VolleyDatabase
    private val testDispatcher = UnconfinedTestDispatcher()
    private val pd = Campionati.PRIMA_DIVISIONE
    private val sc = Campionati.SERIE_C

    private var requestedKey: String? = null

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        requestedKey = null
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
        // LocalDateTime stamps (no zone): exact rendering, TZ-independent.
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
        )

    private fun successRepo(stamp: String = "2026-10-09T10:00:00") =
        object : RefreshRepository(db, failingClient()) {
            override fun refreshCurrent(campionatoKey: String): Summary {
                requestedKey = campionatoKey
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

    @Test
    fun initialState_showsPerCampionatoStamp() {
        val s = viewModel().state.value
        assertEquals("08/10/2026 09:30", s.lastUpdate)
        assertFalse(s.refreshing)
        assertNull(s.flash)
        assertFalse(s.flashIsError)
    }

    @Test
    fun initialState_withoutPerCampionatoStamp_showsDatiNonAncoraCaricati() {
        // serie-c has no per-campionato stamp in setup: no fallback to the
        // global stamp (it reflects another league's refresh, not this one).
        val vm = viewModel()
        vm.selectCampionato("serie-c")
        assertEquals("dati non ancora caricati", vm.state.value.lastUpdate)
    }

    @Test
    fun initialState_withoutMeta_showsDatiNonAncoraCaricati() {
        val empty = VolleyDatabase.inMemory(ApplicationProvider.getApplicationContext())
        try {
            val vm = VolleyViewModel(
                empty.volleyDao(),
                today = { LocalDate.parse("2026-10-04") },
                io = testDispatcher,
            )
            assertEquals("dati non ancora caricati", vm.state.value.lastUpdate)
        } finally {
            empty.close()
        }
    }

    @Test
    fun refreshData_success_showsFlashAndNewStamp() {
        val vm = viewModel(successRepo())
        vm.refreshData()

        val s = vm.state.value
        assertEquals("prima-divisione", requestedKey)
        assertFalse(s.refreshing)
        assertFalse(s.loading)
        assertEquals("Dati aggiornati con successo.", s.flash)
        assertFalse(s.flashIsError)
        assertEquals("09/10/2026 10:00", s.lastUpdate)
        // Cached view is kept (and reloaded): same prossima-giornata banner.
        assertEquals(1, s.matches.size)
        assertEquals("Nessuna gara oggi — prossima giornata: 1", s.banner)
    }

    @Test
    fun refreshData_failure_keepsCacheAndShowsError() {
        val vm = viewModel(RefreshRepository(db, failingClient()))
        vm.refreshData()

        val s = vm.state.value
        assertFalse(s.refreshing)
        assertEquals("Aggiornamento non riuscito. Controlla la connessione e riprova.", s.flash)
        assertTrue(s.flashIsError)
        // Airplane mode: cached data + old stamp stay on screen.
        assertEquals(1, s.matches.size)
        assertEquals(2, s.standings.size)
        assertEquals("08/10/2026 09:30", s.lastUpdate)
    }

    @Test
    fun refreshData_withoutRepo_isNoOp() {
        val vm = viewModel()
        vm.refreshData()
        val s = vm.state.value
        assertFalse(s.refreshing)
        assertNull(s.flash)
        assertEquals("08/10/2026 09:30", s.lastUpdate)
    }

    @Test
    fun navigation_clearsFlash() {
        val vm = viewModel(successRepo())
        vm.refreshData()
        assertEquals("Dati aggiornati con successo.", vm.state.value.flash)

        // Like the web (`?aggiornato` gone on next navigation), picking a
        // giornata drops the transient flash but keeps the new stamp.
        vm.selectGiornata(2)
        val s = vm.state.value
        assertNull(s.flash)
        assertFalse(s.flashIsError)
        assertEquals("09/10/2026 10:00", s.lastUpdate)
        assertEquals("Gare — 2ª giornata", s.matchesHeading)
    }
}
