package it.volley.ostellato.data

import androidx.test.core.app.ApplicationProvider
import it.volley.ostellato.model.Campionati
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

/**
 * Session 4: per-campionato refresh on a JVM in-memory Room DB.
 *
 * - `applyPage` (fixture-backed, no network) upserts matches/standings and
 *   refreshes team names in place, preserving `teams.id`;
 * - past seasons stay frozen (refresh writes the current CId only);
 * - a network failure leaves the cached data untouched (airplane mode).
 */
@RunWith(RobolectricTestRunner::class)
class RefreshRepositoryTest {

    private lateinit var db: VolleyDatabase
    private lateinit var dao: VolleyDao

    private fun fixture(name: String): String =
        javaClass.getResourceAsStream("/fixtures/$name")!!
            .bufferedReader(Charsets.UTF_8).readText()

    @Before
    fun setUp() {
        db = VolleyDatabase.inMemory(ApplicationProvider.getApplicationContext())
        dao = db.volleyDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun applyPage_writesMatchesStandingsAndMeta() {
        val repo = RefreshRepository(db, failingClient())
        val page = FipavParser.parsePage(
            fixture("u17fc_current_2026_2027.html"), 2415, 93822,
        )
        val summary = repo.applyPage(page, "17fc", "2026/2027")
        assertEquals("17fc", summary.campionato)
        assertEquals(56, summary.currentMatches)
        assertEquals(8, summary.currentTeams)

        assertEquals(8, dao.countStandingsIn(93822))
        assertEquals(56, dao.countMatchesIn(93822))
        assertEquals((1..14).toList(), dao.listGiornate(93822))
        val giornata1 = dao.matchesByGiornata(93822, 1)
        assertEquals(4, giornata1.size)
        assertEquals("VOLLEY OSTELLATO FE", giornata1[0].home.nameDisplay)

        assertNotNull(dao.getMeta("last_refresh"))
        assertNotNull(dao.getMeta("last_refresh:17fc"))
        assertEquals("93822", dao.getMeta("current_campionato_id:17fc"))
    }

    @Test
    fun applyPage_preservesTeamIdsAndRefreshesNames() {
        val repo = RefreshRepository(db, failingClient())
        val page = FipavParser.parsePage(
            fixture("current_2026_2027.html"), 2451, 93377,
        )
        repo.applyPage(page, "prima-divisione", "2026/2027")
        val moscaId = dao.teamBySocieta(4015, "prima-divisione")!!.id
        val before = dao.matchesByGiornata(93377, 1)
        assertTrue(before.isNotEmpty())

        // Re-apply with a renamed sponsor: id stays, display name refreshes.
        // Rename every occurrence (home/away + standings), mirroring a real
        // sponsor change across the whole page — last write wins, as in db.py.
        fun rename(team: ScrapedTeam) =
            if (team.societaId == 4015) team.copy(nameDisplay = "MOSCA NEW") else team
        val renamed = page.copy(
            matches = page.matches.map { it.copy(home = rename(it.home), away = rename(it.away)) },
            standings = page.standings.map { it.copy(team = rename(it.team)) },
        )
        repo.applyPage(renamed, "prima-divisione", "2026/2027")
        val again = dao.teamBySocieta(4015, "prima-divisione")!!
        assertEquals(moscaId, again.id)
        assertEquals("MOSCA NEW", again.nameDisplay)
        assertEquals(182, dao.countMatchesIn(93377))
        assertTrue(dao.matchesByGiornata(93377, 1).any {
            it.home.nameDisplay == "MOSCA NEW" || it.away.nameDisplay == "MOSCA NEW"
        })
    }

    @Test
    fun applyPage_updatesResultsInPlace() {
        val repo = RefreshRepository(db, failingClient())
        val page = FipavParser.parsePage(
            fixture("current_2026_2027.html"), 2451, 93377,
        )
        repo.applyPage(page, "prima-divisione", "2026/2027")
        val target = page.matches.first { it.sourceMatchId == 131639481L }
        val played = target.copy(setsHome = 3, setsAway = 1, result = "3 - 1", status = "gara omologata")
        repo.applyPage(page.copy(matches = listOf(played)), "prima-divisione", "2026/2027")
        val row = dao.matchBySourceId(131639481L)!!
        assertEquals(3, row.setsHome)
        assertEquals(1, row.setsAway)
        assertEquals("3 - 1", row.result)
        // No duplicate rows: one per source id.
        assertEquals(182, dao.countMatchesIn(93377))
    }

    @Test
    fun refreshCurrent_touchesOnlyItsCampionato() {
        val pdPage = FipavParser.parsePage(fixture("current_2026_2027.html"), 2451, 93377)
        val serieCPage = FipavParser.parsePage(fixture("serie_c_current_2026_2027.html"), 2415, 92491)
        val seed = RefreshRepository(db, failingClient())
        seed.applyPage(pdPage, "prima-divisione", "2026/2027")
        seed.applyPage(serieCPage, "serie-c", "2026/2027")

        // Past-season frozen row: refresh must not touch the past CId.
        dao.insertSeason(SeasonEntity(2333, "2025/2026"))
        dao.insertCampionato(CampionatoEntity(85911, 2333, "PAST"))
        val ostId = dao.teamBySocieta(4010, "prima-divisione")!!.id
        dao.insertStandings(
            listOf(StandingEntity(campionatoId = 85911, teamId = ostId, pos = 1, points = 67, pg = 24)),
        )

        val refreshing = RefreshRepository(db, fakeClient(pdPage, "prima-divisione"))
        val summary = refreshing.refreshCurrent("prima-divisione")
        assertEquals(182, summary.currentMatches)
        // Current Serie C untouched, past PD frozen.
        assertEquals(182, dao.countMatchesIn(92491))
        assertEquals(67, dao.standings(85911)[0].standing.points)
        assertEquals("prima-divisione", summary.campionato)
        assertNotNull(dao.getMeta("last_refresh:prima-divisione"))
    }

    @Test
    fun refreshCurrent_networkFailureKeepsCache() {
        val seed = RefreshRepository(db, failingClient())
        val page = FipavParser.parsePage(
            fixture("u17fc_current_2026_2027.html"), 2415, 93822,
        )
        seed.applyPage(page, "17fc", "2026/2027")
        val matchesBefore = dao.countMatchesIn(93822)

        val offline = RefreshRepository(db, failingClient())
        try {
            offline.refreshCurrent("17fc")
            fail("expected IOException")
        } catch (_: IOException) {
            // Expected: airplane mode.
        }
        assertEquals(matchesBefore, dao.countMatchesIn(93822))
        assertEquals(8, dao.countStandingsIn(93822))
    }

    @Test
    fun refreshCurrent_unknownKeyFallsBackToDefault() {
        val scPage = FipavParser.parsePage(fixture("serie_c_current_2026_2027.html"), 2415, 92491)
        val repo = RefreshRepository(db, fakeClient(scPage, Campionati.DEFAULT_KEY))
        val summary = repo.refreshCurrent("unknown-key")
        assertEquals(Campionati.DEFAULT_KEY, summary.campionato)
        assertEquals(182, dao.countMatchesIn(92491))
    }

    @Test
    fun applyPage_persistsFullVenueAddress() {
        // Session 9: refreshed DB rows contain the full palestra address,
        // not the old <b>-only fragment, with no referee paragraphs.
        val repo = RefreshRepository(db, failingClient())
        val page = FipavParser.parsePage(
            fixture("u17fc_current_2026_2027.html"), 2415, 93822,
        )
        repo.applyPage(page, "17fc", "2026/2027")
        val row = dao.matchBySourceId(131658359L)!!
        assertEquals(
            "PALAZZETTO DELLO SPORT, OSTELLATO FE, VIA MARCAVALLO 35-B",
            row.venue,
        )
    }

    // --- fakes ---

    private fun failingClient(): FipavClient = object : FipavClient() {
        override fun fetch(url: String): String = throw IOException("offline (test)")
        override fun scrapeFor(campionatoKey: String, season: String, giornata: Int?): ScrapedPage =
            throw IOException("offline (test)")
    }

    private fun fakeClient(page: ScrapedPage, expectedKey: String): FipavClient =
        object : FipavClient() {
            override fun scrapeFor(campionatoKey: String, season: String, giornata: Int?): ScrapedPage {
                assertEquals(expectedKey, campionatoKey)
                assertEquals("current", season)
                return page
            }
        }
}
