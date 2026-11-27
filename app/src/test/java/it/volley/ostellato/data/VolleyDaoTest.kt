package it.volley.ostellato.data

import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Session 3: DAO tests on a JVM in-memory Room DB (no emulator).
 * Mirrors the query semantics of `volley/tests/test_db.py`.
 */
@RunWith(RobolectricTestRunner::class)
class VolleyDaoTest {

    private lateinit var db: VolleyDatabase
    private lateinit var dao: VolleyDao

    // Internal team ids, assigned on insert.
    private var ostPd = 0L
    private var mosca = 0L
    private var worbas = 0L
    private var ostSc = 0L

    @Before
    fun setUp() {
        db = VolleyDatabase.inMemory(ApplicationProvider.getApplicationContext())
        dao = db.volleyDao()

        dao.insertSeason(SeasonEntity(2451, "2026/2027"))
        dao.insertSeason(SeasonEntity(2333, "2025/2026"))
        dao.insertCampionato(CampionatoEntity(93377, 2451, "PRIMA DIVISIONE FEMMINILE"))
        dao.insertCampionato(CampionatoEntity(85911, 2333, "PRIMA DIVISIONE FEMMINILE FIPAV-AVIS"))

        dao.insertTeams(
            listOf(
                TeamEntity(societaId = 4010, campionato = "prima-divisione", nameDisplay = "MAZZANTI VOLLEY OSTELLATO", isOstellato = true),
                TeamEntity(societaId = 4015, campionato = "prima-divisione", nameDisplay = "IMPRESA EDILE MOSCA"),
                TeamEntity(societaId = 4016, campionato = "prima-divisione", nameDisplay = "ARREDO UNO WORBAS"),
                TeamEntity(societaId = 4010, campionato = "serie-c", nameDisplay = "VOLLEY OSTELLATO FE", isOstellato = true),
            )
        )
        ostPd = dao.teamBySocieta(4010, "prima-divisione")!!.id
        mosca = dao.teamBySocieta(4015, "prima-divisione")!!.id
        worbas = dao.teamBySocieta(4016, "prima-divisione")!!.id
        ostSc = dao.teamBySocieta(4010, "serie-c")!!.id

        dao.insertMatches(
            listOf(
                MatchEntity(sourceMatchId = 1, campionatoId = 93377, giornata = 1, gara = 2, kickoffAt = "2026-10-16T21:00:00", homeTeamId = ostPd, awayTeamId = mosca),
                MatchEntity(sourceMatchId = 2, campionatoId = 93377, giornata = 1, gara = 1, kickoffAt = "2026-10-15T21:15:00", homeTeamId = worbas, awayTeamId = ostPd),
                MatchEntity(sourceMatchId = 3, campionatoId = 93377, giornata = 2, gara = 8, kickoffAt = "2026-10-23T21:00:00", homeTeamId = mosca, awayTeamId = worbas),
                // Played past-season match (shares the per-campionato team rows).
                MatchEntity(sourceMatchId = 4, campionatoId = 85911, giornata = 24, gara = 100, kickoffAt = "2026-05-01T21:00:00", homeTeamId = ostPd, awayTeamId = worbas, setsHome = 3, setsAway = 0, result = "3 - 0", status = "gara omologata"),
            )
        )
        dao.insertStandings(
            listOf(
                StandingEntity(campionatoId = 93377, teamId = ostPd, pos = 1, points = 0, pg = 0),
                StandingEntity(campionatoId = 93377, teamId = mosca, pos = 2, points = 0, pg = 0),
                StandingEntity(campionatoId = 93377, teamId = worbas, pos = 3, points = 0, pg = 0),
                StandingEntity(campionatoId = 85911, teamId = ostPd, pos = 1, points = 67, pg = 24),
            )
        )
        dao.setMeta(MetaEntity("last_refresh:prima-divisione", "2026-10-04T19:49:36+00:00"))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun listGiornate_ordersDistinctGiornate() {
        assertEquals(listOf(1, 2), dao.listGiornate(93377))
        assertEquals(listOf(24), dao.listGiornate(85911))
        assertEquals(emptyList<Int>(), dao.listGiornate(424242))
    }

    @Test
    fun matchesByGiornata_resolvesTeamsAndOrdersByGara() {
        val matches = dao.matchesByGiornata(93377, 1)
        assertEquals(2, matches.size)
        assertEquals(listOf(1, 2), matches.map { it.match.gara })
        assertEquals("ARREDO UNO WORBAS", matches[0].home.nameDisplay)
        assertEquals("MAZZANTI VOLLEY OSTELLATO", matches[0].away.nameDisplay)
        assertTrue(matches[0].away.isOstellato)
        assertEquals("2026-10-15T21:15:00", matches[0].match.kickoffAt)
    }

    @Test
    fun matchesOnDate_filtersByDay() {
        val matches = dao.matchesOnDate(93377, "2026-10-16")
        assertEquals(1, matches.size)
        assertEquals("MAZZANTI VOLLEY OSTELLATO", matches[0].home.nameDisplay)
        assertEquals(emptyList<MatchWithTeams>(), dao.matchesOnDate(93377, "2026-10-04"))
    }

    @Test
    fun nextGiornata_firstKickoffAfterGivenInstant() {
        assertEquals(1, dao.nextGiornata(93377, "2026-10-04T00:00:00"))
        assertEquals(2, dao.nextGiornata(93377, "2026-10-20T00:00:00"))
        assertNull(dao.nextGiornata(93377, "2027-10-20T00:00:00"))
    }

    @Test
    fun standings_orderedByPosWithTeam() {
        val standings = dao.standings(93377)
        assertEquals(listOf(1, 2, 3), standings.map { it.standing.pos })
        assertEquals("MAZZANTI VOLLEY OSTELLATO", standings[0].team.nameDisplay)
        assertTrue(standings[0].team.isOstellato)
        val past = dao.standings(85911)
        assertEquals(1, past.size)
        assertEquals(67, past[0].standing.points)
    }

    @Test
    fun teamHistory_mostRecentFirstIgnoresUnplayed() {
        val grouped = groupTeamHistory(dao.playedMatches(93377, 85911))
        // Only the played past match counts; current-season games are unplayed.
        assertEquals(listOf(3 to 0), grouped[ostPd])
        assertEquals(listOf(0 to 3), grouped[worbas])
        assertNull(grouped[mosca])
    }

    @Test
    fun groupTeamHistory_capsPerTeam() {
        val rows = (1..12).map {
            HistoryRow(ostPd, mosca, 3, 0, "2026-05-%02dT21:00:00".format(it), giornata = it, gara = it)
        }
        val grouped = groupTeamHistory(rows, perTeam = 10)
        assertEquals(10, grouped[ostPd]!!.size)
        assertEquals(10, grouped[mosca]!!.size)
    }

    @Test
    fun ostellatoTeams_onePerCampionatoOrdered() {
        val rows = dao.ostellatoTeams()
        assertEquals(listOf("prima-divisione", "serie-c"), rows.map { it.campionato })
        assertEquals("MAZZANTI VOLLEY OSTELLATO", rows[0].nameDisplay)
        assertEquals("VOLLEY OSTELLATO FE", rows[1].nameDisplay)
    }

    @Test
    fun sameSocietaDifferentCampionato_areDistinctRows() {
        assertTrue(ostPd != ostSc)
        assertEquals("MAZZANTI VOLLEY OSTELLATO", dao.teamBySocieta(4010, "prima-divisione")!!.nameDisplay)
        assertEquals("VOLLEY OSTELLATO FE", dao.teamBySocieta(4010, "serie-c")!!.nameDisplay)
    }

    @Test
    fun naturalKeyUpsert_preservesIdAndRefreshesName() {
        // Mirrors volley/app/db.py get_or_create_team: identity is
        // (societa_id, campionato); re-seed updates the display name in place
        // (portable UPDATE — API-29 SQLite has no UPSERT syntax) so existing
        // matches/standings references stay valid. Session 4 refresh builds
        // get-or-create on updateTeamBySocieta + insert.
        assertEquals(1, dao.updateTeamBySocieta(4015, "prima-divisione", "MOSCA NEW", null, null, false))
        assertEquals(0, dao.updateTeamBySocieta(9999, "prima-divisione", "NEW TEAM", null, null, false))
        val again = dao.teamBySocieta(4015, "prima-divisione")!!
        assertEquals(mosca, again.id)
        assertEquals("MOSCA NEW", again.nameDisplay)
        // Existing matches still resolve through the stable id.
        val matches = dao.matchesByGiornata(93377, 1)
        assertEquals(2, matches.size)
        assertTrue(matches.any { it.home.nameDisplay == "MOSCA NEW" || it.away.nameDisplay == "MOSCA NEW" })
    }

    @Test
    fun teamById_resolvesRow() {
        assertEquals("MAZZANTI VOLLEY OSTELLATO", dao.teamById(ostPd)!!.nameDisplay)
        assertNull(dao.teamById(999999L))
    }

    @Test
    fun teamMatches_onlyThatTeamCurrentSeasonOrdered() {
        // Ostellato PD: 2 current-season matches (giornata 1 x2), the past-season
        // match (campionato 85911) is excluded.
        val ost = dao.teamMatches(93377, ostPd)
        assertEquals(2, ost.size)
        assertEquals(listOf(1, 1), ost.map { it.match.giornata })
        assertEquals(listOf(1, 2), ost.map { it.match.gara })
        assertTrue(ost.all { it.home.id == ostPd || it.away.id == ostPd })
        // Mosca only plays giornata 1 (home) + giornata 2 (away).
        val moscaRows = dao.teamMatches(93377, mosca)
        assertEquals(2, moscaRows.size)
        assertEquals(listOf(1, 2), moscaRows.map { it.match.giornata })
        // Cross-league isolation: PD team id finds nothing in the past-season id.
        assertTrue(dao.teamMatches(85911, mosca).isEmpty())
        // Unknown team id finds nothing.
        assertTrue(dao.teamMatches(93377, 999999L).isEmpty())
    }

    @Test
    fun meta_roundtrip() {
        assertEquals("2026-10-04T19:49:36+00:00", dao.getMeta("last_refresh:prima-divisione"))
        assertNull(dao.getMeta("missing"))
        dao.setMeta(MetaEntity("k", "v1"))
        dao.setMeta(MetaEntity("k", "v2"))
        assertEquals("v2", dao.getMeta("k"))
    }
}
