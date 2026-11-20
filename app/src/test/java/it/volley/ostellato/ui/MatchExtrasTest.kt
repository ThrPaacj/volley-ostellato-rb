package it.volley.ostellato.ui

import it.volley.ostellato.data.MatchEntity
import it.volley.ostellato.data.MatchWithTeams
import it.volley.ostellato.data.StandingEntity
import it.volley.ostellato.data.StandingWithTeam
import it.volley.ostellato.data.TeamEntity
import it.volley.ostellato.model.TeamStrength
import it.volley.ostellato.model.matchProbabilitiesPercent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 6: pure JVM tests for the probability/forma wiring.
 *
 * Mirrors `volley/app/main.py` (`_with_probabilities`, `_team_trend_info`)
 * over `volley/app/model.py` — per-campionato strengths, neutral fallbacks,
 * last-5 forma. No database, no emulator.
 */
class MatchExtrasTest {

    private var nextId = 1L

    private fun team(id: Long, name: String, campionato: String = "prima-divisione"): TeamEntity =
        TeamEntity(id = id, societaId = (4000 + id).toInt(), campionato = campionato, nameDisplay = name)

    private fun standingRow(
        team: TeamEntity,
        campionatoId: Int,
        pos: Int?,
        points: Int = 0,
        pg: Int = 0,
        qs: Double? = null,
        qp: Double? = null,
    ): StandingWithTeam =
        StandingWithTeam(
            standing = StandingEntity(
                campionatoId = campionatoId, teamId = team.id,
                pos = pos, points = points, pg = pg, qs = qs, qp = qp,
            ),
            team = team,
        )

    private fun matchRow(home: TeamEntity, away: TeamEntity, campionatoId: Int = 93377): MatchWithTeams {
        val id = nextId++
        return MatchWithTeams(
            match = MatchEntity(
                id = id, campionatoId = campionatoId, giornata = 1, gara = 1,
                kickoffAt = "2026-10-15T21:15:00",
                homeTeamId = home.id, awayTeamId = away.id,
            ),
            home = home,
            away = away,
        )
    }

    // --- buildTeamStrengths ---

    @Test
    fun pastSizeOverridesRegistryN() {
        val ost = team(1, "OST")
        val avv = team(2, "AVV")
        // 2-row past, registry says 99: pos 2 -> (2-2+1)/2 = 0.5, not ~0.99.
        val current = listOf(
            standingRow(ost, 93377, pos = 1),
            standingRow(avv, 93377, pos = 2),
        )
        val past = listOf(
            standingRow(ost, 85911, pos = 1),
            standingRow(avv, 85911, pos = 2),
        )
        val strengths = buildTeamStrengths(current, past, pastTeamCount = 99)
        assertEquals(1.0, strengths[1L]!!.past, 0.0)
        assertEquals(0.5, strengths[2L]!!.past, 0.0)
    }

    @Test
    fun emptyPastFallsBackToRegistryN_forStrengthLookup() {
        // No past rows at all: every team is neutral (pastPos null -> 0.5),
        // so the call must not crash and must return both teams.
        val ost = team(1, "OST")
        val avv = team(2, "AVV")
        val current = listOf(
            standingRow(ost, 93822, pos = 1),
            standingRow(avv, 93822, pos = 2),
        )
        val strengths = buildTeamStrengths(current, emptyList(), pastTeamCount = 6)
        assertEquals(0.5, strengths[1L]!!.strength, 0.0)
        assertEquals(0.5, strengths[2L]!!.strength, 0.0)
    }

    @Test
    fun ostellatoSeasonStart_differsPerCampionato() {
        // PLAN Session 6 accept at the pure level: same società, different %
        // per campionato at season start (PG = 0 -> strength = past).
        // PD: Ostellato 1st/13 -> 1.0; Serie C: 12th/14 -> 3/14;
        // 17FC: absent (first year) -> neutral 0.5. Opponent neutral everywhere.
        val neutral = TeamStrength(name = "AVV")
        val pd = TeamStrength(name = "OST", pastPos = 1, pastN = 13.0)
        val sc = TeamStrength(name = "OST", pastPos = 12, pastN = 14.0)
        val fc = TeamStrength(name = "OST", pastPos = null, pastN = 6.0)

        val (pdHome, pdAway) = matchProbabilitiesPercent(pd, neutral)
        val (scHome, scAway) = matchProbabilitiesPercent(sc, neutral)
        val (fcHome, fcAway) = matchProbabilitiesPercent(fc, neutral)

        assertEquals(100, pdHome + pdAway)
        assertEquals(100, scHome + scAway)
        assertEquals(100, fcHome + fcAway)
        // PD strong favourite at home, Serie C underdog, 17FC ~ home edge only.
        assertEquals(87 to 13, pdHome to pdAway)
        assertEquals(38 to 62, scHome to scAway)
        assertEquals(59 to 41, fcHome to fcAway)
    }

    // --- forma ---

    @Test
    fun forma_onlyTeamsWithHistory() {
        val forma = formaFor(
            mapOf(
                1L to listOf(3 to 0, 3 to 1),
                2L to emptyList(),
            ),
        )
        assertTrue(forma.containsKey(1L))
        assertEquals(listOf("V", "V"), forma[1L]!!.letters)
        assertNull(forma[2L])
    }

    @Test
    fun forma_dirMirrorsWeb() {
        val up = formaFor(mapOf(1L to (List(5) { 3 to 0 } + List(5) { 0 to 3 })))
        assertEquals("▲", up[1L]!!.arrow)
        assertEquals("up", up[1L]!!.dir)

        val down = formaFor(mapOf(1L to (List(5) { 0 to 3 } + List(5) { 3 to 0 })))
        assertEquals("▼", down[1L]!!.arrow)
        assertEquals("down", down[1L]!!.dir)

        val flat = formaFor(mapOf(1L to listOf(3 to 0)))
        assertEquals("▬", flat[1L]!!.arrow)
        assertEquals("flat", flat[1L]!!.dir)
    }

    @Test
    fun formaText_lettersPlusArrow() {
        assertEquals("V S ▲", FormaDisplay(listOf("V", "S"), "▲", "up").text())
    }

    // --- probsFor ---

    @Test
    fun probs_missingStrengthIsNeutralHomeEdge() {
        val home = team(1, "HOME")
        val away = team(2, "AWAY")
        val probs = probsFor(listOf(matchRow(home, away)), emptyMap(), emptyMap())
        // Neutral vs neutral -> home edge only -> 59/41.
        assertEquals(59 to 41, probs[1L])
    }

    @Test
    fun strengths_carryQsQpFromStandings() {
        val ost = team(1, "OST")
        val avv = team(2, "AVV")
        val current = listOf(
            standingRow(ost, 93377, pos = 1, points = 9, pg = 3, qs = 4.18, qp = 1.25),
            standingRow(avv, 93377, pos = 2, points = 0, pg = 3, qs = 0.2, qp = 0.8),
        )
        val strengths = buildTeamStrengths(current, emptyList(), pastTeamCount = 13)
        assertEquals(4.18, strengths[1L]!!.qs!!, 0.0)
        assertEquals(1.25, strengths[1L]!!.qp!!, 0.0)
        assertEquals(0.2, strengths[2L]!!.qs!!, 0.0)
        // Quotients nudge the favourite further than points alone.
        val row = matchRow(ost, avv)
        val withRatios = probsFor(listOf(row), strengths, emptyMap())[row.match.id]!!.first
        val noRatios = probsFor(
            listOf(row),
            strengths.mapValues { (_, s) -> s.copy(qs = null, qp = null) },
            emptyMap(),
        )[row.match.id]!!.first
        assertTrue("expected $withRatios > $noRatios", withRatios > noRatios)
    }

    @Test
    fun probs_trendShiftsProbability() {
        val home = team(1, "HOME")
        val away = team(2, "AWAY")
        val row = matchRow(home, away)
        val strengths = mapOf(
            1L to TeamStrength(name = "HOME", pastPos = 7),
            2L to TeamStrength(name = "AWAY", pastPos = 7),
        )
        val base = probsFor(listOf(row), strengths, emptyMap())[row.match.id]!!.first
        val boosted = probsFor(
            listOf(row), strengths,
            mapOf(1L to 0.5, 2L to -0.5),
        )[row.match.id]!!.first
        assertTrue("expected boosted ($boosted) > base ($base)", boosted > base)
    }

    // --- formatProb ---

    @Test
    fun formatProb_percentOrDash() {
        assertEquals("64%", formatProb(64))
        assertEquals("-", formatProb(null))
    }
}
