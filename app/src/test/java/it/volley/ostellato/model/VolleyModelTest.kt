package it.volley.ostellato.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Session 2: pure-model tests ported from `volley/tests/test_model.py`.
 *
 * Uses fixed inputs only — never hits live FIPAV. Worked examples:
 * Ostellato–Vigarano ~95%, Jolanda–Pasquali ~64%.
 */
class VolleyModelTest {

    private fun assertApprox(expected: Double, actual: Double, abs: Double = 1e-9) {
        assertTrue("expected ~$expected but was $actual (tol $abs)", kotlin.math.abs(expected - actual) <= abs)
    }

    // --- past strength ---

    @Test
    fun pastStrength_fromPosition() {
        assertApprox(1.0, TeamStrength(pastPos = 1).past)
        assertApprox(1.0 / 13.0, TeamStrength(pastPos = 13).past)
        assertApprox(10.0 / 13.0, TeamStrength(pastPos = 4).past)
    }

    @Test
    fun pastStrength_neutralWhenAbsent() {
        assertEquals(Model.NEUTRAL_PAST, TeamStrength(pastPos = null).past, 0.0)
        assertEquals(Model.NEUTRAL_PAST, TeamStrength(pastPos = 0).past, 0.0)
        assertEquals(Model.NEUTRAL_PAST, TeamStrength(pastPos = 99).past, 0.0)
    }

    @Test
    fun pastStrength_neutralForFirstYear17FC() {
        // Ostellato absent from the 17FC past season (N=6) -> neutral 0.5.
        val firstYear = TeamStrength(name = "OSTELLATO", pastPos = null, pastN = 6.0)
        assertEquals(0.5, firstYear.past, 0.0)
        assertEquals(0.5, firstYear.strength, 0.0)
    }

    @Test
    fun pastStrength_usesPerCampionatoN() {
        // Serie C past N=14: Ostellato 12th -> 3/14.
        assertApprox(3.0 / 14.0, TeamStrength(pastPos = 12, pastN = 14.0).past)
        assertApprox(1.0, TeamStrength(pastPos = 1, pastN = 14.0).past)
        assertEquals(Model.NEUTRAL_PAST, TeamStrength(pastPos = 15, pastN = 14.0).past, 0.0)
        // Default (no pastN) stays Prima Divisione N=13.
        assertApprox(2.0 / 13.0, TeamStrength(pastPos = 12).past)
    }

    // --- current strength ---

    @Test
    fun currentStrength_undefinedWithoutGames() {
        assertNull(TeamStrength(points = 0, pg = 0).current)
        assertEquals(Model.NEUTRAL_PAST, TeamStrength(points = 0, pg = 0).strength, 0.0)
    }

    @Test
    fun currentStrength_isPointsOverThreePg() {
        assertApprox(48.0 / 72.0, TeamStrength(points = 48, pg = 24).current!!)
    }

    @Test
    fun seasonStart_usesOnlyPastRanking() {
        val team = TeamStrength(points = 0, pg = 0, pastPos = 3)
        assertApprox(team.past, team.strength)
    }

    @Test
    fun blendWeight_halfAtFiveGames() {
        // w = PG / (PG + 5) = 0.5 when PG = 5; cur = 15/15 = 1.0.
        val team = TeamStrength(points = 15, pg = 5, pastPos = 13)
        assertApprox(0.5 * 1.0 + 0.5 * (1.0 / 13.0), team.strength)
    }

    @Test
    fun currentRanking_dominatesAfterGamesPlayed() {
        val home = TeamStrength(points = 60, pg = 24, pastPos = null)
        val away = TeamStrength(points = 12, pg = 24, pastPos = null)
        val (pHome, _) = winProbabilities(home, away)
        assertTrue("expected > 0.8 but was $pHome", pHome > 0.8)
    }

    // --- probability ---

    @Test
    fun ostellatoVsVigarano_example() {
        // 2025/26: Ostellato 1st (past = 1.0), Vigarano 12th (past = 2/13).
        val (pHome, pAway) = winProbabilities(
            TeamStrength(name = "OSTELLATO", pastPos = 1),
            TeamStrength(name = "VIGARANO", pastPos = 12),
        )
        assertApprox(0.948, pHome, 0.005)
        assertApprox(0.052, pAway, 0.005)
        assertApprox(1.0, pHome + pAway, 1e-9)
    }

    @Test
    fun jolandaVsPasquali_example() {
        // 2025/26: Jolanda 4th (10/13), Pasquali 5th (9/13).
        val (pHome, _) = winProbabilities(
            TeamStrength(name = "JOLANDA", pastPos = 4),
            TeamStrength(name = "PASQUALI", pastPos = 5),
        )
        assertApprox(0.644, pHome, 0.005)
    }

    @Test
    fun probability_clampedToBounds() {
        val strongest = TeamStrength(pastPos = 1)
        val weakest = TeamStrength(pastPos = 13)
        // Realistic strengths saturate the upper clamp (strong home side + trend).
        assertEquals(Model.PROB_MAX, winProbability(strongest, weakest, trendHome = 1.0, trendAway = -1.0), 0.0)
        // Weak at home with bad trend saturates the lower clamp.
        val (pHome, pAway) = winProbabilities(weakest, strongest, trendHome = -1.0, trendAway = 1.0)
        assertEquals(Model.PROB_MIN, pHome, 0.0)
        assertEquals(Model.PROB_MAX, pAway, 0.0)
    }

    @Test
    fun probabilities_sumToOneEvenWhenClamped() {
        for ((homePos, awayPos) in listOf(1 to 13, 13 to 1, 4 to 5, 7 to 7)) {
            val (pHome, pAway) = winProbabilities(
                TeamStrength(pastPos = homePos), TeamStrength(pastPos = awayPos)
            )
            assertApprox(1.0, pHome + pAway, 1e-9)
            assertTrue(pHome in Model.PROB_MIN..Model.PROB_MAX)
            assertTrue(pAway in Model.PROB_MIN..Model.PROB_MAX)
        }
    }

    @Test
    fun homeAdvantage_favoursHomeWhenEqual() {
        val even = TeamStrength(pastPos = 7)
        val (pHome, pAway) = winProbabilities(even, even)
        assertTrue(pHome > pAway)
        // Neutral vs neutral: edge = 0.12 -> 1/(1+exp(-0.36)) ~= 0.589.
        assertApprox(0.589, pHome, 0.005)
    }

    @Test
    fun matchProbabilities_percentRounding() {
        val (homePct, awayPct) = matchProbabilitiesPercent(
            TeamStrength(pastPos = 4), TeamStrength(pastPos = 5)
        )
        assertEquals(64 to 36, homePct to awayPct)
        assertEquals(100, homePct + awayPct)
    }

    // --- form / trend ---

    @Test
    fun volleyballPoints_scores() {
        assertEquals(3, volleyballPoints(3, 0))
        assertEquals(3, volleyballPoints(3, 1))
        assertEquals(2, volleyballPoints(3, 2))
        assertEquals(1, volleyballPoints(2, 3))
        assertEquals(0, volleyballPoints(1, 3))
        assertEquals(0, volleyballPoints(0, 3))
    }

    @Test
    fun formAndTrend_emptyHistoryIsNeutral() {
        val (form, trend) = formAndTrend(emptyList())
        assertEquals(Model.NEUTRAL_PAST, form, 0.0)
        assertEquals(0.0, trend, 0.0)
    }

    @Test
    fun formAndTrend_surgingTeam() {
        val history = List(5) { 3 to 0 } + List(5) { 0 to 3 }
        val (form, trend) = formAndTrend(history)
        assertApprox(1.0, form)
        assertApprox(1.0, trend)
    }

    @Test
    fun formAndTrend_slumpingTeam() {
        val history = List(5) { 0 to 3 } + List(5) { 3 to 0 }
        val (form, trend) = formAndTrend(history)
        assertApprox(0.0, form)
        assertApprox(-1.0, trend)
    }

    @Test
    fun formAndTrend_withoutPreviousIsZero() {
        val history = listOf(3 to 0, 3 to 1, 2 to 3)
        val (form, trend) = formAndTrend(history)
        assertApprox((3.0 + 3.0 + 1.0) / 9.0, form)
        assertEquals(0.0, trend, 0.0)
    }

    @Test
    fun formAndTrend_staysInBounds() {
        val history = listOf(3 to 2, 1 to 3, 3 to 0, 0 to 3, 2 to 3, 3 to 1, 0 to 3)
        val (form, trend) = formAndTrend(history)
        assertTrue(form in 0.0..1.0)
        assertTrue(trend in -1.0..1.0)
        // Recent five: (2+0+3+0+1)/5 = 1.2 avg; previous two: (3+0)/2 = 1.5 avg.
        assertApprox((1.2 - 1.5) / 3.0, trend)
    }

    @Test
    fun formLetters_oldestFirst() {
        assertEquals(listOf("V", "V", "S"), formLetters(listOf(0 to 3, 3 to 1, 3 to 0)))
        assertEquals(emptyList<String>(), formLetters(emptyList()))
    }

    @Test
    fun trendArrow_thresholds() {
        assertEquals("▲", trendArrow(0.5))
        assertEquals("▼", trendArrow(-0.5))
        assertEquals("▬", trendArrow(0.0))
        assertEquals("▬", trendArrow(0.04))
    }

    @Test
    fun winProbability_trendShiftsInTrendDirection() {
        val evenHome = TeamStrength(pastPos = 7)
        val evenAway = TeamStrength(pastPos = 7)
        val (base, _) = winProbabilities(evenHome, evenAway)
        val (boosted, _) = winProbabilities(evenHome, evenAway, trendHome = 0.5, trendAway = -0.5)
        assertTrue(boosted > base)
        // edge = 0 + 0.12 + 0.3 * 1.0 = 0.42.
        assertApprox(0.779, boosted, 0.005)
        val (same, _) = winProbabilities(evenHome, evenAway, trendHome = 0.4, trendAway = 0.4)
        assertApprox(base, same)
    }

    @Test
    fun winProbability_defaultTrendZeroKeepsOldValues() {
        val (pHome, _) = winProbabilities(
            TeamStrength(name = "OSTELLATO", pastPos = 1),
            TeamStrength(name = "VIGARANO", pastPos = 12),
        )
        assertApprox(0.948, pHome, 0.005)
    }

    // --- QS / QP quotients ---

    @Test
    fun quotientScore_mapping() {
        assertEquals(0.0, quotientScore(null), 0.0)
        assertEquals(0.0, quotientScore(Double.NaN), 0.0)
        assertEquals(0.0, quotientScore(-1.0), 0.0)
        assertEquals(0.0, quotientScore(1.0), 0.0)
        assertEquals(-1.0, quotientScore(0.0), 0.0)
        assertEquals(1.0, quotientScore(Double.POSITIVE_INFINITY), 0.0)
        assertApprox(0.25 / 2.25, quotientScore(1.25))
        assertApprox(-0.2 / 1.8, quotientScore(0.8))
    }

    @Test
    fun winProbability_missingQuotientsKeepOldValues() {
        // Null QS/QP (e.g. season start) must not move pre-ratio values.
        val (pHome, _) = winProbabilities(
            TeamStrength(pastPos = 4),
            TeamStrength(pastPos = 5),
        )
        assertApprox(0.644, pHome, 0.005)
    }

    @Test
    fun winProbability_dominantQuotientsFavourTeam() {
        val evenHome = TeamStrength(pastPos = 7)
        val evenAway = TeamStrength(pastPos = 7)
        val (base, _) = winProbabilities(evenHome, evenAway)
        val (boosted, _) = winProbabilities(
            evenHome.copy(qs = 4.18, qp = 1.25),
            evenAway.copy(qs = 0.5, qp = 0.8),
        )
        assertTrue("expected boosted ($boosted) > base ($base)", boosted > base)
        // QS 4.18 -> 0.614, 0.5 -> -1/3; QP 1.25 -> 1/9, 0.8 -> -1/9.
        // edge = 0.12 + 0.2 * 0.947 + 0.1 * 0.222 ~= 0.332 -> p ~= 0.730.
        assertApprox(0.730, boosted, 0.005)
        val (penalized, _) = winProbabilities(
            evenHome.copy(qs = 0.0, qp = 0.0),
            evenAway,
        )
        assertTrue(penalized < base)
    }

    @Test
    fun winProbability_equalQuotientsCancelOut() {
        val (base, _) = winProbabilities(TeamStrength(pastPos = 7), TeamStrength(pastPos = 7))
        val (same, _) = winProbabilities(
            TeamStrength(pastPos = 7, qs = 2.0, qp = 1.1),
            TeamStrength(pastPos = 7, qs = 2.0, qp = 1.1),
        )
        assertApprox(base, same)
    }
}
