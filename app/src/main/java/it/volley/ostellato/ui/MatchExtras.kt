package it.volley.ostellato.ui

import it.volley.ostellato.data.MatchWithTeams
import it.volley.ostellato.data.StandingWithTeam
import it.volley.ostellato.model.Model
import it.volley.ostellato.model.TeamStrength
import it.volley.ostellato.model.formAndTrend
import it.volley.ostellato.model.formLetters
import it.volley.ostellato.model.matchProbabilitiesPercent
import it.volley.ostellato.model.trendArrow

/**
 * Session 6: probabilities + forma wiring.
 *
 * Mirrors `volley/app/main.py` (`_with_probabilities`, `_team_trend_info`,
 * `_attach_forma`) over `volley/app/model.py` (`build_team_strengths`,
 * `probabilities_for_match`):
 *
 * - strengths are built from *this* campionato's current + past standings,
 *   so the same società (Ostellato 4010) gets different probabilities per
 *   campionato;
 * - `pastN` is the past standings size when available, else the registry
 *   `pastTeamCount` (13 PD / 14 Serie C / 6 17FC);
 * - current-season `QS`/`QP` quotients ride along into [TeamStrength] so
 *   dominant set/point ratios nudge the probability (missing -> neutral);
 * - missing strengths (team without a standings row) fall back to neutral
 *   [TeamStrength], missing trends to `0.0` — probabilities are always
 *   defined.
 */
data class FormaDisplay(
    val letters: List<String>,
    val arrow: String,
    /** Web `forma_dir`: "up" / "down" / "flat" (drives the arrow color). */
    val dir: String,
) {
    /** `"V S ▲"` — letters oldest-first plus the trend arrow. */
    fun text(): String = (letters + arrow).joinToString(" ")
}

/** Team id -> blended strength, keyed by `teams.id`. */
fun buildTeamStrengths(
    current: List<StandingWithTeam>,
    past: List<StandingWithTeam>,
    pastTeamCount: Int,
): Map<Long, TeamStrength> {
    val pastPosById = mutableMapOf<Long, Int>()
    for (row in past) {
        val pos = row.standing.pos ?: continue
        pastPosById[row.standing.teamId] = pos
    }
    val pastN = if (past.isNotEmpty()) past.size.toDouble() else pastTeamCount.toDouble()
    return current.associate { row ->
        val teamId = row.standing.teamId
        teamId to TeamStrength(
            name = row.team.nameDisplay,
            points = row.standing.points ?: 0,
            pg = row.standing.pg ?: 0,
            pastPos = pastPosById[teamId],
            pastN = pastN,
            qs = row.standing.qs,
            qp = row.standing.qp,
        )
    }
}

/** Team id -> trend value feeding the probability model. */
fun trendsFor(history: Map<Long, List<Pair<Int, Int>>>): Map<Long, Double> =
    history.mapValues { (_, hist) -> formAndTrend(hist).second }

/**
 * Team id -> forma display. Only teams with at least one finished match get
 * an entry (mirrors the web, which hides the forma line otherwise).
 */
fun formaFor(history: Map<Long, List<Pair<Int, Int>>>): Map<Long, FormaDisplay> {
    val out = mutableMapOf<Long, FormaDisplay>()
    for ((teamId, hist) in history) {
        val letters = formLetters(hist)
        if (letters.isEmpty()) continue
        val trend = formAndTrend(hist).second
        val arrow = trendArrow(trend)
        val dir = when {
            trend > Model.TREND_ARROW_THRESHOLD -> "up"
            trend < -Model.TREND_ARROW_THRESHOLD -> "down"
            else -> "flat"
        }
        out[teamId] = FormaDisplay(letters, arrow, dir)
    }
    return out
}

/**
 * Match id -> `(homePct, awayPct)` integer percents summing to 100 (home
 * absorbs rounding, via [matchProbabilitiesPercent]).
 */
fun probsFor(
    matches: List<MatchWithTeams>,
    strengths: Map<Long, TeamStrength>,
    trends: Map<Long, Double>,
): Map<Long, Pair<Int, Int>> =
    matches.associate { row ->
        val home = strengths[row.home.id] ?: TeamStrength(name = row.home.nameDisplay)
        val away = strengths[row.away.id] ?: TeamStrength(name = row.away.nameDisplay)
        row.match.id to matchProbabilitiesPercent(
            home, away,
            trendHome = trends[row.home.id] ?: 0.0,
            trendAway = trends[row.away.id] ?: 0.0,
        )
    }

/** `"64%"` for a percent, `"-"` when unknown (no probabilità calcolata). */
fun formatProb(pct: Int?): String = if (pct == null) "-" else "$pct%"
