package it.volley.ostellato.ui

import androidx.test.core.app.ApplicationProvider
import it.volley.ostellato.data.CampionatoEntity
import it.volley.ostellato.data.MatchEntity
import it.volley.ostellato.data.MatchWithTeams
import it.volley.ostellato.data.SeasonEntity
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * Ostellato scheduler page: all Ostellato matches across the 5 leagues
 * (current seasons), ordered by kickoff date. The youth squads are distinct
 * teams (U15F "VOLLEY OSTELLATO", U13F "QUIETOVIVERE VOLLEY OSTELLATO")
 * with their own stats.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class OstellatoScheduleTest {

    private lateinit var db: VolleyDatabase
    private val testDispatcher = UnconfinedTestDispatcher()
    private val pd = Campionati.PRIMA_DIVISIONE
    private val sc = Campionati.SERIE_C
    private val fc = Campionati.FC17
    private val u15 = Campionati.U15F
    private val u13 = Campionati.U13F

    private var ostPd = 0L
    private var oppPd = 0L
    private var ostSc = 0L
    private var oppSc = 0L
    private var ostFc = 0L
    private var oppFc = 0L
    private var ostU15 = 0L
    private var oppU15 = 0L
    private var ostU13 = 0L
    private var oppU13 = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        db = VolleyDatabase.inMemory(ApplicationProvider.getApplicationContext())
        val dao = db.volleyDao()
        dao.insertSeason(SeasonEntity(2451, "2026/2027"))
        dao.insertSeason(SeasonEntity(2415, "2026/2027"))
        dao.insertCampionato(CampionatoEntity(pd.currentCampionatoId, 2451, "PD"))
        dao.insertCampionato(CampionatoEntity(sc.currentCampionatoId, 2415, "SC"))
        dao.insertCampionato(CampionatoEntity(fc.currentCampionatoId, 2415, "17FC"))
        dao.insertCampionato(CampionatoEntity(u15.currentCampionatoId, 2451, "U15F"))
        dao.insertCampionato(CampionatoEntity(u13.currentCampionatoId, 2451, "U13F"))

        dao.insertTeams(
            listOf(
                TeamEntity(societaId = 4010, campionato = "prima-divisione", nameDisplay = "OSTELLATO PD", isOstellato = true),
                TeamEntity(societaId = 5011, campionato = "prima-divisione", nameDisplay = "AVVERSARIA PD"),
                TeamEntity(societaId = 4010, campionato = "serie-c", nameDisplay = "OSTELLATO SC", isOstellato = true),
                TeamEntity(societaId = 5021, campionato = "serie-c", nameDisplay = "AVVERSARIA SC"),
                TeamEntity(societaId = 4010, campionato = "17fc", nameDisplay = "OSTELLATO 17FC", isOstellato = true),
                TeamEntity(societaId = 5031, campionato = "17fc", nameDisplay = "AVVERSARIA 17FC"),
                TeamEntity(societaId = 4010, campionato = "u15f", nameDisplay = "VOLLEY OSTELLATO", isOstellato = true),
                TeamEntity(societaId = 5041, campionato = "u15f", nameDisplay = "AVVERSARIA U15"),
                TeamEntity(societaId = 4010, campionato = "u13f", nameDisplay = "QUIETOVIVERE VOLLEY OSTELLATO", isOstellato = true),
                TeamEntity(societaId = 5051, campionato = "u13f", nameDisplay = "AVVERSARIA U13"),
            ),
        )
        ostPd = dao.teamBySocieta(4010, "prima-divisione")!!.id
        oppPd = dao.teamBySocieta(5011, "prima-divisione")!!.id
        ostSc = dao.teamBySocieta(4010, "serie-c")!!.id
        oppSc = dao.teamBySocieta(5021, "serie-c")!!.id
        ostFc = dao.teamBySocieta(4010, "17fc")!!.id
        oppFc = dao.teamBySocieta(5031, "17fc")!!.id
        ostU15 = dao.teamBySocieta(4010, "u15f")!!.id
        oppU15 = dao.teamBySocieta(5041, "u15f")!!.id
        ostU13 = dao.teamBySocieta(4010, "u13f")!!.id
        oppU13 = dao.teamBySocieta(5051, "u13f")!!.id

        dao.insertMatches(
            listOf(
                // Inserted out of order on purpose; DAO must sort by date.
                MatchEntity(campionatoId = sc.currentCampionatoId, giornata = 2, gara = 1, kickoffAt = "2026-10-25T18:00:00", homeTeamId = oppSc, awayTeamId = ostSc),
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-15T21:15:00", homeTeamId = oppPd, awayTeamId = ostPd, result = "3 - 0"),
                MatchEntity(campionatoId = fc.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-18T18:00:00", homeTeamId = ostFc, awayTeamId = oppFc),
                // Youth squads: distinct teams with their own fixtures.
                MatchEntity(campionatoId = u15.currentCampionatoId, giornata = 3, gara = 1, kickoffAt = "2026-10-22T19:30:00", homeTeamId = ostU15, awayTeamId = oppU15),
                MatchEntity(campionatoId = u13.currentCampionatoId, giornata = 2, gara = 1, kickoffAt = "2026-10-19T15:30:00", homeTeamId = oppU13, awayTeamId = ostU13),
                // No Ostellato: excluded from the scheduler.
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 1, gara = 2, kickoffAt = "2026-10-14T21:00:00", homeTeamId = oppPd, awayTeamId = oppPd),
                // Unknown date goes last.
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 3, gara = 1, kickoffAt = null, homeTeamId = ostPd, awayTeamId = oppPd),
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun dao_ostellatoMatches_ordersByDateAcrossLeagues() {
        val ids = Campionati.list().map { it.currentCampionatoId }
        val rows = db.volleyDao().ostellatoMatches(ids)
        assertEquals(6, rows.size)
        assertEquals(
            listOf(
                "2026-10-15T21:15:00",
                "2026-10-18T18:00:00",
                "2026-10-19T15:30:00",
                "2026-10-22T19:30:00",
                "2026-10-25T18:00:00",
                null,
            ),
            rows.map { it.match.kickoffAt },
        )
        assertTrue(rows.all { it.home.isOstellato || it.away.isOstellato })
    }

    @Test
    fun viewModel_exposesOrderedSchedule() {
        val vm = VolleyViewModel(
            db.volleyDao(),
            today = { LocalDate.parse("2026-10-04") },
            io = testDispatcher,
        )
        val schedule = vm.state.value.ostellatoSchedule
        assertEquals(6, schedule.size)
        assertEquals(
            listOf(
                "2026-10-15T21:15:00",
                "2026-10-18T18:00:00",
                "2026-10-19T15:30:00",
                "2026-10-22T19:30:00",
                "2026-10-25T18:00:00",
                null,
            ),
            schedule.map { it.match.kickoffAt },
        )
    }

    @Test
    fun viewModel_exposesInjectedToday() {
        val vm = VolleyViewModel(
            db.volleyDao(),
            today = { LocalDate.parse("2026-10-20") },
            io = testDispatcher,
        )
        assertEquals(LocalDate.parse("2026-10-20"), vm.state.value.today)
    }

    @Test
    fun firstUpcomingIndex_pointsAtTodayOrLater() {
        val rows = scheduleRows(
            listOf(
                "2026-10-15T21:15:00",
                "2026-10-19T15:30:00",
                "2026-10-20T19:30:00",
                "2026-10-25T18:00:00",
                null,
            ),
        )
        assertEquals(2, firstUpcomingIndex(rows, LocalDate.parse("2026-10-20")))
        assertEquals(3, firstUpcomingIndex(rows, LocalDate.parse("2026-10-21")))
    }

    @Test
    fun firstUpcomingIndex_allPastOrDateless_returnsMinusOne() {
        val rows = scheduleRows(listOf("2026-10-15T21:15:00", null))
        assertEquals(-1, firstUpcomingIndex(rows, LocalDate.parse("2026-10-20")))
        assertEquals(-1, firstUpcomingIndex(emptyList(), LocalDate.parse("2026-10-20")))
    }

    private fun scheduleRows(kickoffs: List<String?>): List<MatchWithTeams> {
        val home = TeamEntity(societaId = 4010, campionato = "prima-divisione", nameDisplay = "OSTELLATO", isOstellato = true)
        val away = TeamEntity(societaId = 5011, campionato = "prima-divisione", nameDisplay = "AVVERSARIA")
        return kickoffs.mapIndexed { i, kickoff ->
            MatchWithTeams(
                match = MatchEntity(
                    campionatoId = pd.currentCampionatoId, giornata = 1, gara = i + 1,
                    kickoffAt = kickoff, homeTeamId = 1, awayTeamId = 2,
                ),
                home = home,
                away = away,
            )
        }
    }

    @Test
    fun scheduleCampionatoLabel_usesHomeCampionato() {
        val ids = Campionati.list().map { it.currentCampionatoId }
        val rows = db.volleyDao().ostellatoMatches(ids)
        val byKickoff = rows.associateBy { it.match.kickoffAt }
        assertEquals(pd.label, scheduleCampionatoLabel(byKickoff["2026-10-15T21:15:00"]!!))
        assertEquals(fc.label, scheduleCampionatoLabel(byKickoff["2026-10-18T18:00:00"]!!))
        assertEquals(u13.label, scheduleCampionatoLabel(byKickoff["2026-10-19T15:30:00"]!!))
        assertEquals(u15.label, scheduleCampionatoLabel(byKickoff["2026-10-22T19:30:00"]!!))
        assertEquals(sc.label, scheduleCampionatoLabel(byKickoff["2026-10-25T18:00:00"]!!))
    }
}
