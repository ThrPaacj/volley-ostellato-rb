package it.volley.ostellato.ui

import androidx.test.core.app.ApplicationProvider
import it.volley.ostellato.data.CampionatoEntity
import it.volley.ostellato.data.MatchEntity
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * Session 5: ViewModel loads matches + standings from the offline DB and
 * preserves each campionato's giornata across switches (no emulator).
 *
 * Seed: PD giornata 1 (2026-10-15, WORBAS–Ostellato) + giornata 2, one Serie C
 * giornata, standings for both; 17FC left empty for the "Dati non ancora
 * caricati" state.
 *
 * Main is [UnconfinedTestDispatcher], so `viewModelScope` + `io` run eagerly
 * and no scheduler advancement is needed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VolleyViewModelTest {

    private lateinit var db: VolleyDatabase
    private val testDispatcher = UnconfinedTestDispatcher()
    private val pd = Campionati.PRIMA_DIVISIONE
    private val sc = Campionati.SERIE_C

    private var ostSc = 0L
    private var avvSc = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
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
        ostSc = dao.teamBySocieta(4010, "serie-c")!!.id
        avvSc = dao.teamBySocieta(4020, "serie-c")!!.id

        dao.insertMatches(
            listOf(
                MatchEntity(campionatoId = sc.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-15T21:15:00", homeTeamId = avvSc, awayTeamId = ostSc),
                MatchEntity(campionatoId = sc.currentCampionatoId, giornata = 2, gara = 1, kickoffAt = "2026-10-23T21:00:00", homeTeamId = ostSc, awayTeamId = avvSc),
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-18T18:00:00", homeTeamId = ostPd, awayTeamId = worbas),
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
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(today: String) =
        VolleyViewModel(
            db.volleyDao(),
            today = { LocalDate.parse(today) },
            io = testDispatcher,
        )

    @Test
    fun oggiBeforeSeason_showsProssimaGiornata() {
        val vm = viewModel("2026-10-04")

        val s = vm.state.value
        assertEquals("serie-c", s.campionatoKey)
        assertEquals(listOf(1, 2), s.giornate)
        assertNull(s.selectedGiornata)
        assertEquals("Gare — 1ª giornata", s.matchesHeading)
        assertEquals("Nessuna gara oggi — prossima giornata: 1", s.banner)
        assertEquals(1, s.matches.size)
        assertEquals("AVVERSARIE SC", s.matches[0].home.nameDisplay)
        assertTrue(s.matches[0].away.isOstellato)
        assertEquals(2, s.standings.size)
        assertEquals("VOLLEY OSTELLATO FE", s.standings[0].team.nameDisplay)
    }

    @Test
    fun oggiWithMatches_showsGareDiOggi() {
        val vm = viewModel("2026-10-15")

        val s = vm.state.value
        assertEquals("Gare di oggi", s.matchesHeading)
        assertNull(s.banner)
        assertEquals(1, s.matches.size)
    }

    @Test
    fun selectGiornata_thenSwitch_preservesEachSelection() {
        val vm = viewModel("2026-10-04")

        vm.selectGiornata(2)
        assertEquals(2, vm.state.value.selectedGiornata)
        assertEquals("Gare — 2ª giornata", vm.state.value.matchesHeading)
        assertNull(vm.state.value.banner)
        assertEquals(ostSc, vm.state.value.matches[0].home.id)

        // Switch to Prima Divisione: its own (default Oggi) view, Serie C's giornata kept.
        vm.selectCampionato("prima-divisione")
        val switched = vm.state.value
        assertEquals("prima-divisione", switched.campionatoKey)
        assertNull(switched.selectedGiornata)
        assertEquals("MAZZANTI VOLLEY OSTELLATO", switched.matches[0].home.nameDisplay)

        // Back to Serie C: giornata 2 restored.
        vm.selectCampionato("serie-c")
        val back = vm.state.value
        assertEquals(2, back.selectedGiornata)
        assertEquals("Gare — 2ª giornata", back.matchesHeading)
        assertEquals(1, back.matches.size)
    }

    @Test
    fun emptySeed_showsDatiNonAncoraCaricati() {
        val vm = viewModel("2026-10-04")

        vm.selectCampionato("17fc")
        val s = vm.state.value
        assertEquals("17fc", s.campionatoKey)
        assertTrue(s.isEmptySeed)
        assertEquals("Dati non ancora caricati", s.banner)
        assertEquals("Gare", s.matchesHeading)
        assertTrue(s.matches.isEmpty())
        assertTrue(s.standings.isEmpty())
        // Fallback range keeps the dropdown usable pre-seed (mirrors the web).
        assertEquals((1..26).toList(), s.giornate)
    }

    @Test
    fun selectTeam_showsCurrentSeasonMatchesOfThatTeam() {
        val vm = viewModel("2026-10-04")

        vm.selectTeam(avvSc)
        val s = vm.state.value
        assertEquals(avvSc, s.selectedTeam!!.id)
        assertEquals("AVVERSARIE SC", s.selectedTeam!!.nameDisplay)
        // Both giornata-1 and giornata-2 matches involving AVVERSARIE SC.
        assertEquals(2, s.teamMatches.size)
        assertEquals(listOf(1, 2), s.teamMatches.map { it.match.giornata })
        assertTrue(s.teamMatches.all { it.home.id == avvSc || it.away.id == avvSc })
    }

    @Test
    fun selectTeam_unknownIdIgnoredAndClearCloses() {
        val vm = viewModel("2026-10-04")

        vm.selectTeam(999999L)
        assertNull(vm.state.value.selectedTeam)
        assertTrue(vm.state.value.teamMatches.isEmpty())

        vm.selectTeam(ostSc)
        assertEquals(ostSc, vm.state.value.selectedTeam!!.id)
        vm.clearSelectedTeam()
        assertNull(vm.state.value.selectedTeam)
        assertTrue(vm.state.value.teamMatches.isEmpty())
    }

    @Test
    fun selectTeam_clearedOnCampionatoSwitch() {
        val vm = viewModel("2026-10-04")

        vm.selectTeam(ostSc)
        assertEquals(ostSc, vm.state.value.selectedTeam!!.id)
        vm.selectCampionato("prima-divisione")
        assertNull(vm.state.value.selectedTeam)
        assertTrue(vm.state.value.teamMatches.isEmpty())
    }

    @Test
    fun unknownCampionato_fallsBackToDefault() {
        val vm = viewModel("2026-10-04")

        vm.selectCampionato("unknown-key")
        assertEquals(Campionati.DEFAULT_KEY, vm.state.value.campionatoKey)
    }
}
