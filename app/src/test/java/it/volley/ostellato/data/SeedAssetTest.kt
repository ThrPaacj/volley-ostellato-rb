package it.volley.ostellato.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import it.volley.ostellato.ui.resolveLogoUrl
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Session 3 accept, automated: the bundled `assets/seed.db` opens through
 * Room (proving the prepackaged schema validates) and serves PD + Serie C +
 * 17FC data with 3 Ostellato rows, no network.
 */
@RunWith(RobolectricTestRunner::class)
class SeedAssetTest {

    private lateinit var db: VolleyDatabase
    private lateinit var dao: VolleyDao

    @Before
    fun setUp() {
        // Same asset + validation as production VolleyDatabase.create(),
        // plus main-thread queries for the JVM test thread.
        db = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            VolleyDatabase::class.java,
            "seed-test.db",
        ).createFromAsset(VolleyDatabase.SEED_ASSET)
            .allowMainThreadQueries()
            .build()
        dao = db.volleyDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun seed_hasThreeOstellatoSquads() {
        val rows = dao.ostellatoTeams()
        assertEquals(
            listOf(
                "17fc" to "VOLLEY OSTELLATO FE",
                "prima-divisione" to "MAZZANTI VOLLEY OSTELLATO",
                "serie-c" to "VOLLEY OSTELLATO FE",
            ),
            rows.map { it.campionato to it.nameDisplay },
        )
    }

    @Test
    fun seed_hasCurrentSeasonsForAllCampionati() {
        // 14 PD + 14 Serie C + 8 17FC teams in the latest classifica.
        assertEquals(14, dao.countStandingsIn(93377))
        assertEquals(14, dao.countStandingsIn(92491))
        assertEquals(8, dao.countStandingsIn(93822))
        // Full schedules, no network needed.
        assertTrue(dao.countMatchesIn(93377) > 0)
        assertTrue(dao.countMatchesIn(92491) > 0)
        assertTrue(dao.countMatchesIn(93822) > 0)
    }

    @Test
    fun seed_matchesByGiornataAndNextGiornata() {
        val giornata1 = dao.matchesByGiornata(93377, 1)
        assertEquals(7, giornata1.size)
        assertTrue(giornata1.all { it.match.giornata == 1 })
        assertEquals((1..26).toList(), dao.listGiornate(93377))
        assertEquals(1, dao.nextGiornata(93377, "2026-10-04T00:00:00"))
        // Empty state for a day before the season starts (Italian empty UI).
        assertEquals(emptyList<MatchWithTeams>(), dao.matchesOnDate(93377, "2026-10-04"))
    }

    @Test
    fun seed_17fcFirstMatchIsOstellatoAtHome() {
        val giornata1 = dao.matchesByGiornata(93822, 1)
        assertEquals(4, giornata1.size)
        assertEquals("VOLLEY OSTELLATO FE", giornata1[0].home.nameDisplay)
        assertEquals(4010, giornata1[0].home.societaId)
    }

    @Test
    fun seed_metaHasRefreshStamps() {
        assertNotNull(dao.getMeta("last_refresh"))
        assertNotNull(dao.getMeta("last_refresh:17fc"))
    }

    @Test
    fun seed_teamsCarryLogoUrls() {
        // Session 12: every seeded team resolves a logo (relative FIPAV path
        // joined onto the per-campionato host); Ostellato included.
        val rows = dao.ostellatoTeams()
        assertEquals(3, rows.size)
        for (team in rows) {
            val resolved = resolveLogoUrl(team.logoUrl, team.campionato)
            assertNotNull("missing logo for ${team.campionato}/${team.nameDisplay}", resolved)
            assertTrue(resolved!!.startsWith("https://"))
        }
    }
}
