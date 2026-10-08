package it.volley.ostellato.data

import it.volley.ostellato.model.Campionati
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * OkHttp fetch layer for FIPAV pages (Session 4).
 *
 * Sends the mandatory browser `User-Agent` with `btFiltro=CERCA` URLs built
 * by [FipavUrls]; parsing stays in [FipavParser] so unit tests can verify the
 * parser against fixture HTML without touching the network.
 *
 * Calls are blocking — callers must stay off the main thread (the Session 7
 * "Aggiorna dati" button moves this to a background dispatcher). On any
 * network failure an [IOException] propagates and the cached Room data is
 * left untouched (airplane mode keeps showing cached data + error banner).
 */
open class FipavClient(
    private val http: OkHttpClient = defaultClient(),
) {
    /** GET [url] with the browser UA; throws [IOException] on failure. */
    open fun fetch(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", FipavUrls.BROWSER_UA)
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("FIPAV HTTP ${response.code} for $url")
            return response.body?.string() ?: throw IOException("Empty body for $url")
        }
    }

    /** Fetch and parse one season/campionato (optionally one giornata). */
    open fun scrape(
        seasonId: Int,
        campionatoId: Int,
        giornata: Int? = null,
        baseUrl: String? = null,
        pageId: Int? = null,
        comitatoId: Int? = null,
    ): ScrapedPage {
        val (base, pid, cid) = if (baseUrl == null || pageId == null || comitatoId == null) {
            val inferred = FipavUrls.sourceFor(seasonId, campionatoId)
            Triple(baseUrl ?: inferred.first, pageId ?: inferred.second, comitatoId ?: inferred.third)
        } else {
            Triple(baseUrl, pageId, comitatoId)
        }
        val url = FipavUrls.buildUrl(seasonId, campionatoId, giornata, base, pid, cid)
        val html = fetch(url)
        return FipavParser.parsePage(html, seasonId = seasonId, campionatoId = campionatoId)
    }

    /** Fetch and parse one registry entry (`season` = `current` / `past`). */
    open fun scrapeFor(campionatoKey: String, season: String = "current", giornata: Int? = null): ScrapedPage {
        val entry = Campionati.get(campionatoKey)
        val (seasonId, campionatoId) = if (season == "past") {
            entry.pastSeasonId to entry.pastCampionatoId
        } else {
            entry.currentSeasonId to entry.currentCampionatoId
        }
        return scrape(
            seasonId, campionatoId, giornata,
            baseUrl = entry.baseUrl, pageId = entry.pageId, comitatoId = entry.comitatoId,
        )
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
