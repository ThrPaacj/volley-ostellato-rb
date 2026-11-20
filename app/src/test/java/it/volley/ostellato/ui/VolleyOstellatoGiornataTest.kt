package it.volley.ostellato.ui

import androidx.test.core.app.ApplicationProvider
import it.volley.ostellato.data.CampionatoEntity
import it.volley.ostellato.data.MatchEntity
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

/**
 * Ostellato-anchored "Oggi" fallback: the default view stays on Ostellato's
 * giornata until Ostellato's own match is over. Other teams' earlier kickoffs
 * in the same giornata must not push the view to the next giornata.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VolleyOstellatoGiornataTest {

    private lateinit var db: VolleyDatabase
    private val testDispatcher = UnconfinedTestDispatcher()
    private val pd = Campionati.PRIMA_DIVISIONE

    private var ost = 0L
    private var oppA = 0L
    private var oppB = 0L
    private var oppC = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        db = VolleyDatabase.inMemory(ApplicationProvider.getApplicationContext())
        val dao = db.volleyDao()
        dao.insertSeason(SeasonEntity(2451, "2026/2027"))
        dao.insertCampionato(CampionatoEntity(pd.currentCampionatoId, 2451, "PD"))
        dao.insertTeams(
            listOf(
                TeamEntity(societaId = 4010, campionato = "prima-divisione", nameDisplay = "OSTELLATO", isOstellato = true),
                TeamEntity(societaId = 5011, campionato = "prima-divisione", nameDisplay = "AVVERSARIA A"),
                TeamEntity(societaId = 5012, campionato = "prima-divisione", nameDisplay = "AVVERSARIA B"),
                TeamEntity(societaId = 5013, campionato = "prima-divisione", nameDisplay = "AVVERSARIA C"),
            ),
        )
        ost = dao.teamBySocieta(4010, "prima-divisione")!!.id
        oppA = dao.teamBySocieta(5011, "prima-divisione")!!.id
        oppB = dao.teamBySocieta(5012, "prima-divisione")!!.id
        oppC = dao.teamBySocieta(5013, "prima-divisione")!!.id

        dao.insertMatches(
            listOf(
                // Giornata 1 split over two dates: others play 15/10, Ostellato plays 18/10.
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 1, gara = 1, kickoffAt = "2026-10-15T21:00:00", homeTeamId = oppA, awayTeamId = oppB),
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 1, gara = 2, kickoffAt = "2026-10-18T18:00:00", homeTeamId = ost, awayTeamId = oppC),
                // Giornata 2: Ostellato + others.
                MatchEntity(campionatoId = pd.currentCampionatoId, giornata = 2, gara = 1, kickoffAt = "2026-10-25T18:00:00", homeTeamId = oppA, awayTeamId = ost),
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

    @Test
    fun dao_nextOstellatoGiornata_ignoresEarlierOtherMatches() {
        val dao = db.volleyDao()
        // Old MIN-based query would return 2 here (MIN(g1)=15/10 is past 16/10).
        assertEquals(2, dao.nextGiornata(pd.currentCampionatoId, "2026-10-16T00:00:00"))
        // Ostellato still has g1 on 18/10, so the anchored query stays on 1.
        assertEquals(1, dao.nextOstellatoGiornata(pd.currentCampionatoId, "2026-10-16T00:00:00"))
        // After Ostellato's g1 is over, both advance to 2.
        assertEquals(2, dao.nextOstellatoGiornata(pd.currentCampionatoId, "2026-10-19T00:00:00"))
        assertEquals(2, dao.nextGiornata(pd.currentCampionatoId, "2026-10-19T00:00:00"))
        // Season over: Ostellato has nothing left.
        assertNull(dao.nextOstellatoGiornata(pd.currentCampionatoId, "2026-10-26T00:00:00"))
    }

    @Test
    fun oggi_gapDay_staysOnOstellatoGiornata() {
        // 16/10: no matches today; g1 other match (15/10) is over but
        // Ostellato g1 (18/10) is still upcoming -> must show giornata 1.
        val s = viewModel("2026-10-16").state.value
        assertNull(s.selectedGiornata)
        assertEquals("Gare — 1ª giornata", s.matchesHeading)
        assertEquals("Nessuna gara oggi — prossima giornata: 1", s.banner)
        assertEquals(2, s.matches.size)
    }

    @Test
    fun oggi_afterOstellato_advancesToNextGiornata() {
        // 19/10: Ostellato g1 (18/10) is over -> show giornata 2.
        val s = viewModel("2026-10-19").state.value
        assertEquals("Gare — 2ª giornata", s.matchesHeading)
        assertEquals("Nessuna gara oggi — prossima giornata: 2", s.banner)
        assertEquals(1, s.matches.size)
    }
}
