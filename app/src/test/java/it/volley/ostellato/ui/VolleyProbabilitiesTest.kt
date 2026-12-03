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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * Session 6: ViewModel wires probabilities + forma per campionato.
 *
 * Season-start seed (all current `PG = 0`, so strength = past):
 * - PD past N=13: Ostellato 1st (1.0), opponent absent (neutral);
 * - Serie C past N=14: Ostellato 12th (3/14), opponent absent;
 * - 17FC past N=6: Ostellato absent (first year, neutral), opponent absent.
 *
 * One upcoming Ostellato-home match per campionato plus one played PD match
 * for the forma line. Accept: the same società gets different % per view,
 * with 17FC neutral.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VolleyProbabilitiesTest {

    private lateinit var db: VolleyDatabase
    private val testDispatcher = UnconfinedTestDispatcher()
    private val pd = Campionati.PRIMA_DIVISIONE
    private val sc = Campionati.SERIE_C
    private val fc = Campionati.FC17

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        db = VolleyDatabase.inMemory(ApplicationProvider.getApplicationContext())
        val dao = db.volleyDao()
        dao.insertSeason(SeasonEntity(2451, "2026/2027"))
        dao.insertSeason(SeasonEntity(2333, "2025/2026"))
        dao.insertSeason(SeasonEntity(2415, "2026/2027"))
        dao.insertSeason(SeasonEntity(2297, "2025/2026"))
        for ((cid, sid, name) in listOf(
            Triple(pd.currentCampionatoId, 2451, "PD"),
            Triple(pd.pastCampionatoId, 2333, "PD PAST"),
            Triple(sc.currentCampionatoId, 2415, "SC"),
            Triple(sc.pastCampionatoId, 2297, "SC PAST"),
            Triple(fc.currentCampionatoId, 2415, "17FC"),
            Triple(fc.pastCampionatoId, 2297, "17FC PAST"),
        )) {
            dao.insertCampionato(CampionatoEntity(cid, sid, name))
        }

        // Current-season teams (PG = 0 everywhere: season start).
        dao.insertTeams(
            listOf(
                TeamEntity(societaId = 4010, campionato = "prima-divisione", nameDisplay = "OST PD", isOstellato = true),
                TeamEntity(societaId = 4016, campionato = "prima-divisione", nameDisplay = "AVV PD"),
                TeamEntity(societaId = 4010, campionato = "serie-c", nameDisplay = "OST SC", isOstellato = true),
                TeamEntity(societaId = 4020, campionato = "serie-c", nameDisplay = "AVV SC"),
                TeamEntity(societaId = 4010, campionato = "17fc", nameDisplay = "OST 17", isOstellato = true),
                TeamEntity(societaId = 4030, campionato = "17fc", nameDisplay = "AVV 17"),
            ),
        )
        val ostPd = dao.teamBySocieta(4010, "prima-divisione")!!.id
        val avvPd = dao.teamBySocieta(4016, "prima-divisione")!!.id
        val ostSc = dao.teamBySocieta(4010, "serie-c")!!.id
        val avvSc = dao.teamBySocieta(4020, "serie-c")!!.id
        val ostFc = dao.teamBySocieta(4010, "17fc")!!.id
        val avvFc = dao.teamBySocieta(4030, "17fc")!!.id

        // Past fillers so past sizes equal the registry N.
        fun fillers(key: String, ids: IntRange): List<TeamEntity> =
            ids.map { TeamEntity(societaId = it, campionato = key, nameDisplay = "FILL $key $it") }
        dao.insertTeams(fillers("prima-divisione", 5000..5011)) // 12 fillers + OST = 13
        dao.insertTeams(fillers("serie-c", 6000..6012)) // 13 fillers + OST = 14
        dao.insertTeams(fillers("17fc", 7000..7005)) // 6 fillers, no OST/AVV

        // Current standings: season start, PG = 0.
        dao.insertStandings(
            listOf(
                StandingEntity(campionatoId = pd.currentCampionatoId, teamId = ostPd, pos = 1, points = 0, pg = 0),
                StandingEntity(campionatoId = pd.currentCampionatoId, teamId = avvPd, pos = 2, points = 0, pg = 0),
                StandingEntity(campionatoId = sc.currentCampionatoId, teamId = ostSc, pos = 1, points = 0, pg = 0),
                StandingEntity(campionatoId = sc.currentCampionatoId, teamId = avvSc, pos = 2, points = 0, pg = 0),
                StandingEntity(campionatoId = fc.currentCampionatoId, teamId = ostFc, pos = 1, points = 0, pg = 0),
                StandingEntity(campionatoId = fc.currentCampionatoId, teamId = avvFc, pos = 2, points = 0, pg = 0),
            ),
        )

        // Past standings (giornata 0 = final).
        val pdPastFillers = (5000..5011).map { dao.teamBySocieta(it, "prima-divisione")!!.id }
        val pdPast = mutableListOf(
            StandingEntity(campionatoId = pd.pastCampionatoId, teamId = ostPd, pos = 1, points = 67, pg = 24),
        )
        pdPastFillers.forEachIndexed { i, id ->
            pdPast.add(StandingEntity(campionatoId = pd.pastCampionatoId, teamId = id, pos = i + 2, points = 60 - i, pg = 24))
        }
        dao.insertStandings(pdPast)
        assertEquals(13, dao.standings(pd.pastCampionatoId).size)

        val scPastFillers = (6000..6012).map { dao.teamBySocieta(it, "serie-c")!!.id }
        val scPast = mutableListOf(
            StandingEntity(campionatoId = sc.pastCampionatoId, teamId = ostSc, pos = 12, points = 10, pg = 26),
        )
        var pos = 1
        for (id in scPastFillers) {
            if (pos == 12) pos++
            scPast.add(StandingEntity(campionatoId = sc.pastCampionatoId, teamId = id, pos = pos, points = 60 - pos, pg = 26))
            pos++
        }
        dao.insertStandings(scPast)
        assertEquals(14, dao.standings(sc.pastCampionatoId).size)

        val fcPastFillers = (7000..7005).map { dao.teamBySocieta(it, "17fc")!!.id }
        dao.insertStandings(
            fcPastFillers.mapIndexed { i, id ->
                StandingEntity(campionatoId = fc.pastCampionatoId, teamId = id, pos = i + 1, points = 30 - i, pg = 10)
            },
        )
        assertEquals(6, dao.standings(fc.pastCampionatoId).size)

        // One upcoming Ostellato-home match per campionato + one played PD
        // match (past final) giving Ostellato a "V" forma line.
        dao.insertMatches(
            listOf(
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-15T21:15:00", homeTeamId = ostPd, awayTeamId = avvPd),
                MatchEntity(campionatoId = sc.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-18T18:00:00", homeTeamId = ostSc, awayTeamId = avvSc),
                MatchEntity(campionatoId = fc.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-19T18:00:00", homeTeamId = ostFc, awayTeamId = avvFc),
                MatchEntity(campionatoId = pd.pastCampionatoId, giornata = 24, gara = 100, kickoffAt = "2026-05-01T21:00:00", homeTeamId = ostPd, awayTeamId = avvPd, setsHome = 3, setsAway = 0, result = "3 - 0", status = "gara omologata"),
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(today: String) =
        VolleyViewModel(db.volleyDao(), today = { LocalDate.parse(today) }, io = testDispatcher)

    private fun homePctFor(key: String): Int {
        val vm = viewModel("2026-10-04")
        vm.selectCampionato(key)
        val s = vm.state.value
        assertEquals(1, s.matches.size)
        val matchId = s.matches[0].match.id
        val (home, away) = s.probs[matchId]
            ?: throw AssertionError("no probs for $key match $matchId")
        assertEquals(100, home + away)
        return home
    }

    @Test
    fun sameSocieta_getsDifferentProbabilitiesPerCampionato() {
        val pdHome = homePctFor("prima-divisione")
        val scHome = homePctFor("serie-c")
        val fcHome = homePctFor("17fc")

        // PD 1st/13 vs neutral -> ~87; SC 12th/14 vs neutral -> ~38;
        // 17FC first year (neutral) vs neutral -> home edge only -> ~59.
        assertEquals(87, pdHome)
        assertEquals(38, scHome)
        assertEquals(59, fcHome)
    }

    @Test
    fun forma_showsLastFiveLettersAndArrow() {
        val vm = viewModel("2026-10-04")
        vm.selectCampionato("prima-divisione")
        val s = vm.state.value
        assertEquals("prima-divisione", s.campionatoKey)
        val ostId = s.matches[0].home.id
        val forma = s.forma[ostId]
            ?: throw AssertionError("no forma for PD Ostellato $ostId")
        assertEquals(listOf("V"), forma.letters)
        // Single played match -> no previous history -> flat trend arrow.
        assertEquals("▬", forma.arrow)
        assertEquals("flat", forma.dir)
        // The opponent lost that same final -> "S" line (mirrors the web:
        // every team with finished matches shows letters).
        val avvId = s.matches[0].away.id
        assertEquals(listOf("S"), s.forma[avvId]!!.letters)
    }
}
