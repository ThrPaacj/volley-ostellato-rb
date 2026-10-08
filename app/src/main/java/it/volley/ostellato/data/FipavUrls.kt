package it.volley.ostellato.data

import it.volley.ostellato.model.Campionati

/**
 * FIPAV request contract, ported from `volley/app/scrape.py` (Session 4).
 *
 * - `btFiltro=CERCA` is **mandatory**: without it the server returns a wrong
 *   static demo table.
 * - A browser-like `User-Agent` is required, else the source answers HTTP 404.
 */
object FipavUrls {
    const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    // Ferrara defaults (Prima Divisione); unknown IDs fall back here.
    const val BASE_URL = "https://ferrara.portalefipav.net/risultati-classifiche.aspx"
    const val PAGE_ID = 10133
    const val COMITATO_ID = 71

    /** Canonical request URL (`btFiltro=CERCA` always present). */
    fun buildUrl(
        seasonId: Int,
        campionatoId: Int,
        giornata: Int? = null,
        baseUrl: String? = null,
        pageId: Int? = null,
        comitatoId: Int? = null,
    ): String {
        val base = baseUrl ?: BASE_URL
        val pid = pageId ?: PAGE_ID
        val cid = comitatoId ?: COMITATO_ID
        val params = StringBuilder()
        params.append("PId=").append(pid)
        params.append("&ComitatoId=").append(cid)
        params.append("&StId=").append(seasonId)
        params.append("&DataDa=")
        params.append("&StatoGara=")
        params.append("&CId=").append(campionatoId)
        params.append("&SId=")
        params.append("&btFiltro=CERCA")
        if (giornata != null) params.append("&GG=").append(giornata)
        return "$base?$params"
    }

    /** `(baseUrl, pageId, comitatoId)` for a `(StId, CId)` pair. */
    fun sourceFor(seasonId: Int, campionatoId: Int): Triple<String, Int, Int> {
        val entry = Campionati.getBySeasonCampionato(seasonId, campionatoId)
            ?: return Triple(BASE_URL, PAGE_ID, COMITATO_ID)
        return Triple(entry.baseUrl, entry.pageId, entry.comitatoId)
    }

    /** URL for a registry entry (`season` = `current` / `past`). */
    fun buildUrlFor(campionatoKey: String, season: String = "current", giornata: Int? = null): String {
        val entry = Campionati.get(campionatoKey)
        val (seasonId, campionatoId) = if (season == "past") {
            entry.pastSeasonId to entry.pastCampionatoId
        } else {
            entry.currentSeasonId to entry.currentCampionatoId
        }
        return buildUrl(
            seasonId, campionatoId, giornata,
            baseUrl = entry.baseUrl, pageId = entry.pageId, comitatoId = entry.comitatoId,
        )
    }
}
