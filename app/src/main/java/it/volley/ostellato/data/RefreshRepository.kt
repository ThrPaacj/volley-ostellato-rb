package it.volley.ostellato.data

import it.volley.ostellato.model.Campionati
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Per-campionato FIPAV refresh, porting `volley/app/db.py refresh_current`
 * (Session 4).
 *
 * - Re-scrapes **only** the current season of one campionato; the past
 *   season's final standings stay frozen.
 * - Team identity is `(societa_id, campionato)`: display names/logos refresh
 *   in place via [VolleyDao.updateTeamBySocieta] so existing
 *   matches/standings keep resolving through the stable `teams.id`.
 * - Refresh timestamps mirror the Python `meta` keys (`last_refresh`,
 *   `last_refresh:<key>`, `current_campionato_id:<key>`).
 * - Network failures ([FipavClient.fetch] throws) propagate before any write,
 *   so airplane mode keeps showing the cached data (the UI adds the error
 *   banner in Session 7).
 *
 * All writes run inside one `runInTransaction` block; calls are blocking and
 * must stay off the main thread.
 *
 * Open for Session 7 ViewModel tests, which fake [refreshCurrent] without
 * network fixtures.
 */
open class RefreshRepository(
    private val db: VolleyDatabase,
    private val client: FipavClient = FipavClient(),
) {
    data class Summary(
        val campionato: String,
        val currentMatches: Int,
        val currentTeams: Int,
    )

    /** Fetch the current season of [campionatoKey] and persist it. */
    open fun refreshCurrent(campionatoKey: String = Campionati.DEFAULT_KEY): Summary {
        val entry = Campionati.get(campionatoKey)
        // Fetch first: on network failure nothing below runs, cache is kept.
        val page = client.scrapeFor(entry.key, season = "current")
        return applyPage(page, entry.key, entry.currentSeasonName)
    }

    /**
     * Persist one already-fetched page (fixture-backed in tests).
     * `standingsGiornata` is `0` (latest available), mirroring `db.py`.
     */
    fun applyPage(
        page: ScrapedPage,
        campionatoKey: String,
        seasonName: String,
        standingsGiornata: Int = 0,
    ): Summary {
        val dao = db.volleyDao()
        db.runInTransaction {
            dao.insertSeason(SeasonEntity(page.seasonId, seasonName))
            dao.insertCampionato(CampionatoEntity(page.campionatoId, page.seasonId, page.campionatoName))
            for (match in page.matches) {
                val homeId = getOrCreateTeam(dao, match.home, campionatoKey)
                val awayId = getOrCreateTeam(dao, match.away, campionatoKey)
                upsertMatch(dao, page.campionatoId, match, homeId, awayId)
            }
            for (standing in page.standings) {
                val teamId = getOrCreateTeam(dao, standing.team, campionatoKey)
                upsertStanding(dao, page.campionatoId, standing, teamId, standingsGiornata)
            }
            val entry = Campionati.get(campionatoKey)
            val now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()
            dao.setMeta(MetaEntity("last_refresh", now))
            dao.setMeta(MetaEntity("last_refresh:${entry.key}", now))
            dao.setMeta(MetaEntity("current_campionato_id:${entry.key}", entry.currentCampionatoId.toString()))
            if (entry.key == Campionati.DEFAULT_KEY) {
                dao.setMeta(MetaEntity("current_campionato_id", entry.currentCampionatoId.toString()))
            }
        }
        return Summary(
            campionato = Campionati.get(campionatoKey).key,
            currentMatches = page.matches.size,
            currentTeams = page.standings.size,
        )
    }

    private fun getOrCreateTeam(dao: VolleyDao, team: ScrapedTeam, campionatoKey: String): Long {
        if (team.societaId != null) {
            val updated = dao.updateTeamBySocieta(
                team.societaId, campionatoKey,
                team.nameDisplay, team.nameSocieta, team.logoUrl, team.isOstellato,
            )
            if (updated > 0) return dao.teamBySocieta(team.societaId, campionatoKey)!!.id
            return dao.insertTeam(
                TeamEntity(
                    societaId = team.societaId,
                    campionato = campionatoKey,
                    nameDisplay = team.nameDisplay,
                    nameSocieta = team.nameSocieta,
                    logoUrl = team.logoUrl,
                    isOstellato = team.isOstellato,
                ),
            )
        }
        // Rare teams without a società id: per-campionato name lookup.
        val existing = dao.teamByName(campionatoKey, team.nameDisplay)
        if (existing != null) {
            dao.insertTeams(
                listOf(
                    existing.copy(
                        nameSocieta = team.nameSocieta ?: existing.nameSocieta,
                        logoUrl = team.logoUrl ?: existing.logoUrl,
                        isOstellato = existing.isOstellato || team.isOstellato,
                    ),
                ),
            )
            return existing.id
        }
        return dao.insertTeam(
            TeamEntity(
                societaId = null,
                campionato = campionatoKey,
                nameDisplay = team.nameDisplay,
                nameSocieta = team.nameSocieta,
                logoUrl = team.logoUrl,
                isOstellato = team.isOstellato,
            ),
        )
    }

    private fun upsertMatch(
        dao: VolleyDao,
        campionatoId: Int,
        match: ScrapedMatch,
        homeId: Long,
        awayId: Long,
    ) {
        // Mirror db.py: stable source id wins, else (campionato, giornata, gara).
        val existing = if (match.sourceMatchId != null) {
            dao.matchBySourceId(match.sourceMatchId)
        } else {
            null
        } ?: dao.matchByGiornataGara(campionatoId, match.giornata, match.gara)
        dao.insertMatches(
            listOf(
                MatchEntity(
                    id = existing?.id ?: 0,
                    sourceMatchId = match.sourceMatchId ?: existing?.sourceMatchId,
                    campionatoId = campionatoId,
                    giornata = match.giornata,
                    gara = match.gara,
                    kickoffAt = match.kickoffAt,
                    homeTeamId = homeId,
                    awayTeamId = awayId,
                    setsHome = match.setsHome,
                    setsAway = match.setsAway,
                    result = match.result,
                    setsDetail = match.setsDetail,
                    status = match.status,
                    venue = match.venue,
                ),
            ),
        )
    }

    private fun upsertStanding(
        dao: VolleyDao,
        campionatoId: Int,
        standing: ScrapedStanding,
        teamId: Long,
        giornata: Int,
    ) {
        val existing = dao.standingFor(campionatoId, teamId, giornata)
        dao.insertStandings(
            listOf(
                StandingEntity(
                    id = existing?.id ?: 0,
                    campionatoId = campionatoId,
                    teamId = teamId,
                    giornata = giornata,
                    pos = standing.pos,
                    points = standing.points,
                    pg = standing.pg,
                    pv = standing.pv,
                    pp = standing.pp,
                    sf = standing.sf,
                    ss = standing.ss,
                    qs = standing.qs,
                    pf = standing.pf,
                    ps = standing.ps,
                    qp = standing.qp,
                    penalty = standing.penalty,
                ),
            ),
        )
    }
}
