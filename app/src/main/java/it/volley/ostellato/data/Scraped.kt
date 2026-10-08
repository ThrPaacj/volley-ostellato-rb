package it.volley.ostellato.data

import it.volley.ostellato.model.Campionati

/**
 * Scraped FIPAV page, ported from `volley/app/scrape.py` (Session 4).
 *
 * Plain data, no Android dependencies — the parser ([FipavParser]) builds
 * these from raw HTML, and [RefreshRepository] persists them via [VolleyDao].
 * `kickoffAt` is already an ISO `yyyy-MM-dd'T'HH:mm:ss` string (or null),
 * matching the `matches.kickoff_at` column written by `volley/app/db.py`.
 */
data class ScrapedTeam(
    val societaId: Int? = null,
    val nameDisplay: String,
    val nameSocieta: String? = null,
    val logoUrl: String? = null,
) {
    /** Ostellato matches on stable società id, with a name fallback. */
    val isOstellato: Boolean
        get() {
            if (societaId == Campionati.OSTELLATO_SOCIETA_ID) return true
            val haystack = "${nameSocieta.orEmpty()} $nameDisplay".uppercase()
            return "OSTELLATO" in haystack
        }
}

data class ScrapedMatch(
    val gara: Int,
    val giornata: Int,
    val kickoffAt: String? = null,
    val home: ScrapedTeam,
    val away: ScrapedTeam,
    val sourceMatchId: Long? = null,
    val setsHome: Int? = null,
    val setsAway: Int? = null,
    val result: String? = null,
    val setsDetail: String? = null,
    val status: String? = null,
    val venue: String? = null,
    val campionatoName: String? = null,
) {
    val played: Boolean
        get() = setsHome != null && setsAway != null
}

data class ScrapedStanding(
    val pos: Int,
    val team: ScrapedTeam,
    val points: Int = 0,
    val pg: Int = 0,
    val pv: Int = 0,
    val pp: Int = 0,
    val sf: Int = 0,
    val ss: Int = 0,
    val qs: Double = 0.0,
    val pf: Int = 0,
    val ps: Int = 0,
    val qp: Double = 0.0,
    val penalty: Int = 0,
)

data class ScrapedPage(
    val seasonId: Int,
    val campionatoId: Int,
    val campionatoName: String? = null,
    val matches: List<ScrapedMatch> = emptyList(),
    val standings: List<ScrapedStanding> = emptyList(),
) {
    val giornate: List<Int>
        get() = matches.map { it.giornata }.distinct().sorted()
}
