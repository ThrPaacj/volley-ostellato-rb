package it.volley.ostellato.model

/**
 * Campionato registry ported from `volley/app/campionati.py`.
 *
 * Single source of truth for the leagues we follow. Keys are stable slugs
 * also used as `teams.campionato` discriminators (Session 3 DB layer).
 *
 * Verified 2026-10-04 (see volley PLAN_SERIE_C.md §1):
 * - `prima-divisione`: Ferrara source, current StId=2451/CId=93377, past N=13.
 * - `serie-c`: CRER source, current StId=2415/CId=92491, past N=14.
 * - `17fc`: CRER source, current StId=2415/CId=93822, past N=6
 *   (Ostellato absent from past season — first year -> neutral 0.5).
 * - `u15f`: Ferrara source, current StId=2451/CId=93454 (U15F GIRONE C),
 *   past UNDER 14 FEMMINILE GIRONE B StId=2333/CId=86312, N=7.
 * - `u13f`: Ferrara source, current StId=2451/CId=94544 (U13F GIRONE C),
 *   past U12 6vs6 GIRONE B StId=2333/CId=87871, N=5.
 *   Youth IDs verified 2026-11-20 against the Ferrara portal; each youth
 *   league fields its own Ostellato squad (U15F "VOLLEY OSTELLATO",
 *   U13F "QUIETOVIVERE VOLLEY OSTELLATO"), so probabilities/forma are
 *   per-squad like the senior teams.
 */
data class Campionato(
    val key: String,
    val label: String,
    val baseUrl: String,
    val pageId: Int,
    val comitatoId: Int,
    val currentSeasonId: Int,
    val currentCampionatoId: Int,
    val currentSeasonName: String,
    val pastSeasonId: Int,
    val pastCampionatoId: Int,
    val pastSeasonName: String,
    val pastTeamCount: Int,
) {
    /** Page title for the current season (e.g. header `<h1>`). */
    val title: String
        get() = "$label — Stagione $currentSeasonName"
}

object Campionati {
    const val DEFAULT_KEY = "serie-c"

    const val OSTELLATO_SOCIETA_ID = 4010

    val PRIMA_DIVISIONE = Campionato(
        key = "prima-divisione",
        label = "Prima Divisione Femminile",
        baseUrl = "https://ferrara.portalefipav.net/risultati-classifiche.aspx",
        pageId = 10133,
        comitatoId = 71,
        currentSeasonId = 2451,
        currentCampionatoId = 93377,
        currentSeasonName = "2026/2027",
        pastSeasonId = 2333,
        pastCampionatoId = 85911,
        pastSeasonName = "2025/2026",
        pastTeamCount = 13,
    )

    val SERIE_C = Campionato(
        key = "serie-c",
        label = "Serie C Femminile CF Gir. C",
        baseUrl = "https://crer.portalefipav.net/risultati-classifiche.aspx",
        pageId = 29422,
        comitatoId = 35,
        currentSeasonId = 2415,
        currentCampionatoId = 92491,
        currentSeasonName = "2026/2027",
        pastSeasonId = 2297,
        pastCampionatoId = 84901,
        pastSeasonName = "2025/2026",
        pastTeamCount = 14,
    )

    val FC17 = Campionato(
        key = "17fc",
        label = "17FC Femminile",
        baseUrl = "https://crer.portalefipav.net/risultati-classifiche.aspx",
        pageId = 29422,
        comitatoId = 35,
        currentSeasonId = 2415,
        currentCampionatoId = 93822,
        currentSeasonName = "2026/2027",
        pastSeasonId = 2297,
        pastCampionatoId = 86104,
        pastSeasonName = "2025/2026",
        pastTeamCount = 6,
    )

    val U15F = Campionato(
        key = "u15f",
        label = "U15F Femminile Gir. C",
        baseUrl = "https://ferrara.portalefipav.net/risultati-classifiche.aspx",
        pageId = 10133,
        comitatoId = 71,
        currentSeasonId = 2451,
        currentCampionatoId = 93454,
        currentSeasonName = "2026/2027",
        pastSeasonId = 2333,
        pastCampionatoId = 86312,
        pastSeasonName = "2025/2026",
        pastTeamCount = 7,
    )

    val U13F = Campionato(
        key = "u13f",
        label = "U13F Femminile Gir. C",
        baseUrl = "https://ferrara.portalefipav.net/risultati-classifiche.aspx",
        pageId = 10133,
        comitatoId = 71,
        currentSeasonId = 2451,
        currentCampionatoId = 94544,
        currentSeasonName = "2026/2027",
        pastSeasonId = 2333,
        pastCampionatoId = 87871,
        pastSeasonName = "2025/2026",
        pastTeamCount = 5,
    )

    val ALL: Map<String, Campionato> = mapOf(
        SERIE_C.key to SERIE_C,
        PRIMA_DIVISIONE.key to PRIMA_DIVISIONE,
        FC17.key to FC17,
        U15F.key to U15F,
        U13F.key to U13F,
    )

    /** All known campionati in display order (Serie C first as default). */
    fun list(): List<Campionato> = listOf(SERIE_C, PRIMA_DIVISIONE, FC17, U15F, U13F)

    /** Entry for [key], falling back to the default (Serie C). */
    fun get(key: String?): Campionato = ALL[key] ?: ALL.getValue(DEFAULT_KEY)

    /** Entry owning a numeric season-specific `CId` (or null). */
    fun getByCampionatoId(campionatoId: Int): Campionato? =
        ALL.values.firstOrNull {
            campionatoId == it.currentCampionatoId || campionatoId == it.pastCampionatoId
        }

    /** Entry owning a `(StId, CId)` pair (or null). */
    fun getBySeasonCampionato(seasonId: Int, campionatoId: Int): Campionato? =
        ALL.values.firstOrNull {
            (seasonId == it.currentSeasonId && campionatoId == it.currentCampionatoId) ||
                (seasonId == it.pastSeasonId && campionatoId == it.pastCampionatoId)
        }
}
