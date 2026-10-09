package it.volley.ostellato.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 4: Jsoup parser tests against the saved FIPAV fixtures (copied
 * from `volley/tests/fixtures`, fetched 2026-10-04). Never hits live FIPAV.
 */
class FipavParserTest {

    private fun fixture(name: String): String =
        javaClass.getResourceAsStream("/fixtures/$name")!!
            .bufferedReader(Charsets.UTF_8).readText()

    // --- Prima Divisione (Ferrara) ---

    @Test
    fun current_matchesCountAndGiornate() {
        val page = FipavParser.parsePage(fixture("current_2026_2027.html"), 2451, 93377)
        assertEquals("PRIMA DIVISIONE FEMMINILE", page.campionatoName)
        assertEquals(182, page.matches.size)
        assertEquals((1..26).toList(), page.giornate)
    }

    @Test
    fun past_matchesCount() {
        val page = FipavParser.parsePage(fixture("past_2025_2026.html"), 2333, 85911)
        assertEquals(156, page.matches.size)
        assertEquals((1..26).toList(), page.giornate)
    }

    @Test
    fun firstMatch_fields() {
        val page = FipavParser.parsePage(fixture("current_2026_2027.html"), 2451, 93377)
        val m = page.matches[0]
        assertEquals(1, m.gara)
        assertEquals(1, m.giornata)
        assertEquals("2026-10-16T21:00:00", m.kickoffAt)
        assertEquals("IMPRESA EDILE MOSCA", m.home.nameDisplay)
        assertEquals(4015, m.home.societaId)
        assertEquals("ASD POLISPORTIVA SANT'AGOSTINO", m.home.nameSocieta)
        assertEquals("ARREDO UNO WORBAS", m.away.nameDisplay)
        assertEquals(4260, m.away.societaId)
        assertEquals(131639481L, m.sourceMatchId)
        assertNull(m.result)
        assertNull(m.setsHome)
        assertNull(m.setsAway)
        assertFalse(m.played)
        assertEquals("da disputare", m.status)
    }

    @Test
    fun playedMatch_resultAndParziali() {
        val page = FipavParser.parsePage(fixture("past_2025_2026.html"), 2333, 85911)
        val m = page.matches[0]
        assertEquals("3 - 0", m.result)
        assertEquals(3, m.setsHome)
        assertEquals(0, m.setsAway)
        assertEquals("25-19 25-11 25-18", m.setsDetail)
        assertEquals("gara omologata", m.status)
        assertTrue(m.played)
    }

    @Test
    fun venue_parsedFromInfoTooltip() {
        val page = FipavParser.parsePage(fixture("current_2026_2027.html"), 2451, 93377)
        val venue = page.matches[0].venue
        assertEquals(
            "Scuola Media Statale \" Capitano Giorgio Gonelli\" -, MIRABELLO FE, VIA GIOVECCA 34",
            venue,
        )
    }

    @Test
    fun venue_skipsDesignazioneParagraph() {
        // Past fixtures carry `<p class="designazione">` referee paragraphs
        // after the address — they must not leak into the venue.
        val pdPast = FipavParser.parsePage(fixture("past_2025_2026.html"), 2333, 85911)
        assertEquals(
            "IST. TECNICO MONTI 1, FERRARA FE, VIA AZZO NOVELLO",
            pdPast.matches[0].venue,
        )
        val serieCPast = FipavParser.parsePage(fixture("serie_c_past_2025_2026.html"), 2297, 84901)
        assertEquals(
            "Palasport nuovo Pederzini, CALDERARA DI RENO BO, Via Garibaldi, 8",
            serieCPast.matches[0].venue,
        )
        val fc17Past = FipavParser.parsePage(fixture("u17fc_past_2025_2026.html"), 2297, 86104)
        assertEquals(
            "Pal.Kennedy, SAN LAZZARO DI SAVENA BO, Via Kennedy 63",
            fc17Past.matches[0].venue,
        )
        for (venue in listOf(pdPast.matches[0].venue, serieCPast.matches[0].venue, fc17Past.matches[0].venue)) {
            assertTrue(venue != null && "Designazioni" !in venue && "arbitro" !in venue.lowercase())
        }
    }

    @Test
    fun current_standingsTiesPresent() {
        val page = FipavParser.parsePage(fixture("current_2026_2027.html"), 2451, 93377)
        assertEquals(14, page.standings.size)
        assertEquals((1..14).toList(), page.standings.map { it.pos })
        assertTrue(page.standings.all { it.points == 0 && it.pg == 0 })
    }

    @Test
    fun past_standingsFirstRow() {
        val page = FipavParser.parsePage(fixture("past_2025_2026.html"), 2333, 85911)
        assertEquals(13, page.standings.size)
        val first = page.standings[0]
        assertEquals(1, first.pos)
        assertEquals("MAZZANTI VOLLEY OSTELLATO", first.team.nameDisplay)
        assertEquals(4010, first.team.societaId)
        assertEquals(67, first.points)
        assertEquals(24, first.pg)
        assertEquals(4.18, first.qs, 0.001)
        assertEquals(1.25, first.qp, 0.001)
        assertEquals(0, first.penalty)
        assertEquals(19, page.standings.last().points)
    }

    @Test
    fun standings_teamIdentityFromLogo() {
        val page = FipavParser.parsePage(fixture("past_2025_2026.html"), 2333, 85911)
        val second = page.standings[1]
        assertNull(second.team.nameSocieta)
        assertTrue(second.team.societaId != null)
        assertTrue(second.team.logoUrl != null)
    }

    // --- Ostellato detection ---

    @Test
    fun ostellato_bySocietaIdAndNameFallback() {
        assertTrue(ScrapedTeam(4010, "MAZZANTI VOLLEY OSTELLATO").isOstellato)
        assertTrue(ScrapedTeam(4010, "Qualunque Sponsor").isOstellato)
        assertTrue(ScrapedTeam(null, "Volley Ostellato").isOstellato)
        assertTrue(ScrapedTeam(null, "Sponsor", "ASD VOLLEY OSTELLATO").isOstellato)
        assertFalse(ScrapedTeam(4260, "ARREDO UNO WORBAS").isOstellato)
    }

    @Test
    fun ostellato_presentInBothSeasons() {
        val current = FipavParser.parsePage(fixture("current_2026_2027.html"), 2451, 93377)
        val past = FipavParser.parsePage(fixture("past_2025_2026.html"), 2333, 85911)
        val currentHits = current.matches.filter { it.home.isOstellato || it.away.isOstellato }
        val pastHits = past.matches.filter { it.home.isOstellato || it.away.isOstellato }
        assertEquals(26, currentHits.size)
        assertTrue(currentHits.all { it.home.societaId == 4010 || it.away.societaId == 4010 })
        assertTrue(past.standings[0].team.isOstellato)
        assertEquals(24, pastHits.size)
    }

    // --- robustness ---

    @Test
    fun emptyPage_returnsEmptyLists() {
        assertEquals(emptyList<ScrapedMatch>(), FipavParser.parseMatches("<html><body>Nessuna gara trovata</body></html>"))
        assertEquals(emptyList<ScrapedStanding>(), FipavParser.parseStandings("<html><body>Nessuna gara trovata</body></html>"))
    }

    @Test
    fun parsePage_withoutTables() {
        val page = FipavParser.parsePage("<html></html>", seasonId = 1, campionatoId = 2)
        assertTrue(page.matches.isEmpty() && page.standings.isEmpty())
        assertNull(page.campionatoName)
    }

    // --- Serie C (CRER) ---

    @Test
    fun serieC_currentMatchesCountAndGiornate() {
        val page = FipavParser.parsePage(fixture("serie_c_current_2026_2027.html"), 2415, 92491)
        assertEquals("CF Gir. C", page.campionatoName)
        assertEquals(182, page.matches.size)
        assertEquals((1..26).toList(), page.giornate)
    }

    @Test
    fun serieC_firstMatchFields() {
        val page = FipavParser.parsePage(fixture("serie_c_current_2026_2027.html"), 2415, 92491)
        val m = page.matches[0]
        assertEquals(764, m.gara)
        assertEquals(1, m.giornata)
        assertEquals("2026-10-17T18:30:00", m.kickoffAt)
        assertEquals("VOLLEY CASTELLO BO", m.home.nameDisplay)
        assertEquals(4732, m.home.societaId)
        assertEquals(131626051L, m.sourceMatchId)
        assertEquals("da disputare", m.status)
        assertEquals("Pal.Alberghiero, CASTEL SAN PIETRO TERME BO, Viale delle Terme 1054", m.venue)
    }

    @Test
    fun serieC_pastStandingsOstellato12th() {
        val page = FipavParser.parsePage(fixture("serie_c_past_2025_2026.html"), 2297, 84901)
        assertEquals(14, page.standings.size)
        val ost = page.standings[11]
        assertEquals(12, ost.pos)
        assertEquals(4010, ost.team.societaId)
        assertEquals(24, ost.points)
        assertEquals(0.54, ost.qs, 0.001)
        assertTrue(ost.team.isOstellato)
    }

    // --- 17FC (CRER) ---

    @Test
    fun fc17_currentMatchesCountAndGiornate() {
        val page = FipavParser.parsePage(fixture("u17fc_current_2026_2027.html"), 2415, 93822)
        assertEquals("17FC", page.campionatoName)
        assertEquals(56, page.matches.size)
        assertEquals((1..14).toList(), page.giornate)
    }

    @Test
    fun fc17_firstMatchIsOstellatoAtHome() {
        val page = FipavParser.parsePage(fixture("u17fc_current_2026_2027.html"), 2415, 93822)
        val m = page.matches[0]
        assertEquals(3012, m.gara)
        assertEquals("2026-10-18T10:30:00", m.kickoffAt)
        assertEquals("VOLLEY OSTELLATO FE", m.home.nameDisplay)
        assertEquals(4010, m.home.societaId)
        assertEquals("ASD VOLLEY OSTELLATO", m.home.nameSocieta)
        assertEquals(131658359L, m.sourceMatchId)
        assertEquals("PALAZZETTO DELLO SPORT, OSTELLATO FE, VIA MARCAVALLO 35-B", m.venue)
    }

    @Test
    fun fc17_pastHasNoOstellatoFirstYear() {
        val past = FipavParser.parsePage(fixture("u17fc_past_2025_2026.html"), 2297, 86104)
        assertEquals(6, past.standings.size)
        assertTrue(past.standings.none { it.team.societaId == 4010 })
        val pastHits = past.matches.filter { it.home.isOstellato || it.away.isOstellato }
        assertEquals(0, pastHits.size)
    }
}
