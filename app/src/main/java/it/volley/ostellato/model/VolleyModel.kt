package it.volley.ostellato.model

import kotlin.math.exp

/**
 * Win-probability model ported from `volley/app/model.py`.
 *
 * Pure Kotlin, no Android dependencies — unit-testable on the JVM.
 *
 * Strength `s in [0, 1]` blends the past season's final ranking with the
 * current standings:
 * - `cur = points / (3 * PG)` (undefined when `PG = 0`);
 * - `past = (N - pos + 1) / N` (absent -> neutral `0.5`);
 * - `w = PG / (PG + 5)`; `s = w * cur + (1 - w) * past`.
 *
 * Probability is logistic with home advantage + trend + set/point-quotient
 * adjustment:
 * `p_home = 1 / (1 + exp(-k * ((s_h - s_a) + h + t * (trend_h - trend_a) +`
 * `qsW * (qsScore_h - qsScore_a) + qpW * (qpScore_h - qpScore_a))))`
 * clamped to `[0.05, 0.95]`. Each quotient maps via
 * `score(q) = (q - 1) / (q + 1)` (1.0 -> 0, dominant -> ~+1, winless -> -1;
 * missing/invalid -> 0 = no effect).
 */
object Model {
    const val HOME_ADVANTAGE = 0.12
    const val SCALE = 3.0
    const val PROB_MIN = 0.05
    const val PROB_MAX = 0.95
    const val BLEND_MATCHES = 5.0
    const val PAST_TEAM_COUNT = 13.0
    const val NEUTRAL_PAST = 0.5
    const val TREND_WEIGHT = 0.3
    const val QS_WEIGHT = 0.2
    const val QP_WEIGHT = 0.1
    const val FORM_MATCHES = 5
    const val TREND_ARROW_THRESHOLD = 0.05
}

/**
 * Inputs the model needs for one team.
 *
 * @param pastPos 1-based final position in the past season's standings
 *   (null when the team was not in that season, e.g. 17FC first year).
 * @param pastN that campionato's past standings size (`N`); null falls back
 *   to [Model.PAST_TEAM_COUNT] (13, Prima Divisione size).
 * @param qs current-season set quotient (`QS = SF / SS`); null when unknown
 *   (e.g. season start) -> no effect on the probability.
 * @param qp current-season points quotient (`QP = PF / PS`); null when
 *   unknown -> no effect on the probability.
 */
data class TeamStrength(
    val teamId: Int? = null,
    val name: String = "",
    val points: Int = 0,
    val pg: Int = 0,
    val pastPos: Int? = null,
    val pastN: Double? = null,
    val qs: Double? = null,
    val qp: Double? = null,
) {
    /** Current-season strength `points / (3 * PG)`, or null when no games played. */
    val current: Double?
        get() = if (pg <= 0) null else points.toDouble() / (3.0 * pg)

    /** Past-season strength from the final position (neutral when unknown). */
    val past: Double
        get() {
            if (pastPos == null) return Model.NEUTRAL_PAST
            val n = pastN ?: Model.PAST_TEAM_COUNT
            if (pastPos < 1 || pastPos > n) return Model.NEUTRAL_PAST
            return (n - pastPos + 1) / n
        }

    /** Blended strength `w * current + (1 - w) * past`. */
    val strength: Double
        get() {
            val pastValue = past
            val currentValue = current ?: return pastValue
            val w = pg / (pg + Model.BLEND_MATCHES)
            return w * currentValue + (1.0 - w) * pastValue
        }
}

/** Volleyball league points for one played match: 3/2/1/0. */
fun volleyballPoints(setsFor: Int, setsAgainst: Int): Int {
    if (setsFor == 3) return if (setsAgainst <= 1) 3 else 2
    if (setsAgainst == 3) return if (setsFor == 2) 1 else 0
    return 0
}

/**
 * Returns `(form, trend)` from played matches, most recent first.
 *
 * `history` holds `(setsFor, setsAgainst)` pairs. `form` is the average
 * volleyball points of the last up-to-`n` matches scaled to `[0, 1]`
 * (neutral `0.5` without history — display only). `trend` is
 * `(avg(recent) - avg(previous)) / 3` in `[-1, 1]`, `0.0` when there is no
 * previous history to compare against.
 */
fun formAndTrend(
    history: List<Pair<Int, Int>>,
    n: Int? = null,
): Pair<Double, Double> {
    val window = n ?: Model.FORM_MATCHES
    val recent = history.take(window)
    if (recent.isEmpty()) return Model.NEUTRAL_PAST to 0.0
    val previous = history.drop(window).take(window)
    val avgRecent = recent.sumOf { (sf, sa) -> volleyballPoints(sf, sa) }.toDouble() / recent.size
    val form = avgRecent / 3.0
    if (previous.isEmpty()) return form to 0.0
    val avgPrev = previous.sumOf { (sf, sa) -> volleyballPoints(sf, sa) }.toDouble() / previous.size
    return form to (avgRecent - avgPrev) / 3.0
}

/** Last up-to-`n` results as `V` (win) / `S` (sconfitta), oldest first. */
fun formLetters(history: List<Pair<Int, Int>>, n: Int? = null): List<String> {
    val window = n ?: Model.FORM_MATCHES
    return history.take(window).reversed().map { (sf, sa) -> if (sf > sa) "V" else "S" }
}

/** `▲` for a positive trend, `▼` for negative, `▬` when flat. */
fun trendArrow(trend: Double): String {
    val threshold = Model.TREND_ARROW_THRESHOLD
    if (trend > threshold) return "▲"
    if (trend < -threshold) return "▼"
    return "▬"
}

/**
 * Current-season quotient mapped to a centered edge term in `[-1, 1]`.
 *
 * `1.0` (even sets/points) -> `0.0`; dominant (`q -> +inf`) -> `+1.0`;
 * winless (`q = 0`) -> `-1.0`. Missing, `NaN` or negative input means the
 * quotient is unknown -> `0.0` (no effect, keeps pre-ratio values stable).
 */
fun quotientScore(q: Double?): Double {
    if (q == null || q.isNaN() || q < 0.0) return 0.0
    if (q.isInfinite()) return 1.0
    return (q - 1.0) / (q + 1.0)
}

/**
 * Probability that the **home** team wins, clamped to `[0.05, 0.95]`.
 *
 * @param trendHome / @param trendAway recent-trend values (see [formAndTrend]);
 *   default `0.0` (no adjustment). Current-season `QS`/`QP` quotients ride
 *   along inside [TeamStrength] (see [quotientScore]); null -> no effect.
 */
fun winProbability(
    home: TeamStrength,
    away: TeamStrength,
    trendHome: Double = 0.0,
    trendAway: Double = 0.0,
): Double {
    val edge = (home.strength - away.strength) +
        Model.HOME_ADVANTAGE +
        Model.TREND_WEIGHT * (trendHome - trendAway) +
        Model.QS_WEIGHT * (quotientScore(home.qs) - quotientScore(away.qs)) +
        Model.QP_WEIGHT * (quotientScore(home.qp) - quotientScore(away.qp))
    val pHome = 1.0 / (1.0 + exp(-Model.SCALE * edge))
    return pHome.coerceIn(Model.PROB_MIN, Model.PROB_MAX)
}

/** Returns `(p_home, p_away)`; both clamped and summing to exactly `1`. */
fun winProbabilities(
    home: TeamStrength,
    away: TeamStrength,
    trendHome: Double = 0.0,
    trendAway: Double = 0.0,
): Pair<Double, Double> {
    val pHome = winProbability(home, away, trendHome = trendHome, trendAway = trendAway)
    return pHome to (1.0 - pHome)
}

/**
 * [winProbabilities] as integer percents summing to 100 (home absorbs
 * the rounding remainder). Mirrors `match_probabilities(..., as_percent=True)`.
 */
fun matchProbabilitiesPercent(
    home: TeamStrength,
    away: TeamStrength,
    trendHome: Double = 0.0,
    trendAway: Double = 0.0,
): Pair<Int, Int> {
    val (pHome, _) = winProbabilities(home, away, trendHome = trendHome, trendAway = trendAway)
    val homePct = Math.round(pHome * 100).toInt()
    return homePct to (100 - homePct)
}
