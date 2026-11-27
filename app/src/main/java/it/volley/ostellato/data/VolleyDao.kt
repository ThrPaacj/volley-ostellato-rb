package it.volley.ostellato.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** One match with both teams resolved (mirrors `db.matches_by_giornata`). */
data class MatchWithTeams(
    @Embedded val match: MatchEntity,
    @Embedded(prefix = "home_") val home: TeamEntity,
    @Embedded(prefix = "away_") val away: TeamEntity,
)

/** One standings row with its team resolved (mirrors `db.get_standings`). */
data class StandingWithTeam(
    @Embedded val standing: StandingEntity,
    @Embedded(prefix = "t_") val team: TeamEntity,
)

/** One finished match from the perspective of team-history grouping. */
data class HistoryRow(
    @androidx.room.ColumnInfo(name = "home_team_id") val homeTeamId: Long,
    @androidx.room.ColumnInfo(name = "away_team_id") val awayTeamId: Long,
    @androidx.room.ColumnInfo(name = "sets_home") val setsHome: Int,
    @androidx.room.ColumnInfo(name = "sets_away") val setsAway: Int,
    @androidx.room.ColumnInfo(name = "kickoff_at") val kickoffAt: String?,
    val giornata: Int,
    val gara: Int?,
)

/**
 * Group ordered [HistoryRow]s into `teamId -> [(setsFor, setsAgainst), ...]`
 * (most recent first, capped at [perTeam]). Mirrors `db.team_history`;
 * the DAO returns the ordered rows, this pure function caps per team so it
 * stays unit-testable without a database.
 */
fun groupTeamHistory(rows: List<HistoryRow>, perTeam: Int = 10): Map<Long, List<Pair<Int, Int>>> {
    val history = mutableMapOf<Long, MutableList<Pair<Int, Int>>>()
    for (row in rows) {
        for ((teamId, setsFor, setsAgainst) in listOf(
            Triple(row.homeTeamId, row.setsHome, row.setsAway),
            Triple(row.awayTeamId, row.setsAway, row.setsHome),
        )) {
            val entries = history.getOrPut(teamId) { mutableListOf() }
            if (entries.size < perTeam) entries.add(setsFor to setsAgainst)
        }
    }
    return history
}

private const val MATCH_WITH_TEAMS = """
SELECT
    m.id AS id, m.source_match_id AS source_match_id,
    m.campionato_id AS campionato_id, m.giornata AS giornata, m.gara AS gara,
    m.kickoff_at AS kickoff_at, m.home_team_id AS home_team_id,
    m.away_team_id AS away_team_id, m.sets_home AS sets_home,
    m.sets_away AS sets_away, m.result AS result,
    m.sets_detail AS sets_detail, m.status AS status, m.venue AS venue,
    h.id AS home_id, h.societa_id AS home_societa_id,
    h.campionato AS home_campionato, h.name_display AS home_name_display,
    h.name_societa AS home_name_societa, h.logo_url AS home_logo_url,
    h.is_ostellato AS home_is_ostellato,
    a.id AS away_id, a.societa_id AS away_societa_id,
    a.campionato AS away_campionato, a.name_display AS away_name_display,
    a.name_societa AS away_name_societa, a.logo_url AS away_logo_url,
    a.is_ostellato AS away_is_ostellato
FROM matches m
JOIN teams h ON h.id = m.home_team_id
JOIN teams a ON a.id = m.away_team_id
"""

private const val STANDING_WITH_TEAM = """
SELECT
    s.id AS id, s.campionato_id AS campionato_id, s.team_id AS team_id,
    s.giornata AS giornata, s.pos AS pos, s.points AS points, s.pg AS pg,
    s.pv AS pv, s.pp AS pp, s.sf AS sf, s.ss AS ss, s.qs AS qs,
    s.pf AS pf, s.ps AS ps, s.qp AS qp, s.penalty AS penalty,
    t.id AS t_id, t.societa_id AS t_societa_id,
    t.campionato AS t_campionato, t.name_display AS t_name_display,
    t.name_societa AS t_name_societa, t.logo_url AS t_logo_url,
    t.is_ostellato AS t_is_ostellato
FROM standings s
JOIN teams t ON t.id = s.team_id
"""

@Dao
interface VolleyDao {
    // --- meta ---

    @Query("SELECT value FROM meta WHERE `key` = :key")
    fun getMeta(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun setMeta(meta: MetaEntity)

    // --- giornate / matches (mirrors db.list_giornate / matches_by_giornata) ---

    @Query("SELECT DISTINCT giornata FROM matches WHERE campionato_id = :campionatoId ORDER BY giornata")
    fun listGiornate(campionatoId: Int): List<Int>

    @Query("$MATCH_WITH_TEAMS WHERE m.campionato_id = :campionatoId AND m.giornata = :giornata ORDER BY m.gara")
    fun matchesByGiornata(campionatoId: Int, giornata: Int): List<MatchWithTeams>

    @Query("$MATCH_WITH_TEAMS WHERE m.campionato_id = :campionatoId AND date(m.kickoff_at) = :dayIso ORDER BY m.kickoff_at, m.gara")
    fun matchesOnDate(campionatoId: Int, dayIso: String): List<MatchWithTeams>

    /** First giornata whose earliest kickoff is strictly after [afterIso]. */
    @Query(
        """SELECT m.giornata FROM matches m
        WHERE m.campionato_id = :campionatoId AND m.kickoff_at IS NOT NULL
        GROUP BY m.giornata HAVING MIN(m.kickoff_at) > :afterIso
        ORDER BY MIN(m.kickoff_at) LIMIT 1"""
    )
    fun nextGiornata(campionatoId: Int, afterIso: String): Int?

    /**
     * Giornata of Ostellato's next match strictly after [afterIso].
     * The default "Oggi" view stays on Ostellato's giornata until Ostellato's
     * own match is over; other teams' earlier kickoffs must not advance it.
     * Null when Ostellato has no future kickoff (bye / season over / unknown).
     */
    @Query(
        """SELECT m.giornata FROM matches m
        JOIN teams h ON h.id = m.home_team_id
        JOIN teams a ON a.id = m.away_team_id
        WHERE m.campionato_id = :campionatoId AND m.kickoff_at IS NOT NULL
          AND m.kickoff_at > :afterIso AND (h.is_ostellato = 1 OR a.is_ostellato = 1)
        ORDER BY m.kickoff_at LIMIT 1"""
    )
    fun nextOstellatoGiornata(campionatoId: Int, afterIso: String): Int?

    /**
     * All Ostellato matches across the given campionati (current seasons),
     * ordered by kickoff date (null kickoffs last). Backs the
     * "Calendario Ostellato" page: one scheduler over the 5 leagues.
     */
    @Query(
        "$MATCH_WITH_TEAMS WHERE (h.is_ostellato = 1 OR a.is_ostellato = 1) " +
            "AND m.campionato_id IN (:campionatoIds) " +
            "ORDER BY CASE WHEN m.kickoff_at IS NULL THEN 1 ELSE 0 END, m.kickoff_at, m.gara"
    )
    fun ostellatoMatches(campionatoIds: List<Int>): List<MatchWithTeams>

    // --- standings (mirrors db.get_standings; giornata 0 = latest) ---

    @Query("$STANDING_WITH_TEAM WHERE s.campionato_id = :campionatoId AND s.giornata = :giornata ORDER BY s.pos")
    fun standings(campionatoId: Int, giornata: Int = 0): List<StandingWithTeam>

    // --- history (mirrors db.team_history; grouping via groupTeamHistory) ---

    @Query(
        """SELECT home_team_id, away_team_id, sets_home, sets_away, kickoff_at, giornata, gara
        FROM matches
        WHERE campionato_id IN (:currentCampionatoId, :pastCampionatoId)
          AND sets_home IS NOT NULL AND sets_away IS NOT NULL
        ORDER BY kickoff_at DESC, giornata DESC, gara DESC"""
    )
    fun playedMatches(currentCampionatoId: Int, pastCampionatoId: Int): List<HistoryRow>

    // --- teams ---

    @Query("SELECT * FROM teams WHERE is_ostellato = 1 ORDER BY campionato")
    fun ostellatoTeams(): List<TeamEntity>

    @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
    fun teamById(teamId: Long): TeamEntity?

    /**
     * All matches of one team in one campionato (current season), ordered
     * by giornata/gara. Backs the tap-on-team-name detail view.
     */
    @Query("$MATCH_WITH_TEAMS WHERE m.campionato_id = :campionatoId AND (m.home_team_id = :teamId OR m.away_team_id = :teamId) ORDER BY m.giornata, m.gara")
    fun teamMatches(campionatoId: Int, teamId: Long): List<MatchWithTeams>

    @Query("SELECT * FROM teams WHERE societa_id = :societaId AND campionato = :campionatoKey LIMIT 1")
    fun teamBySocieta(societaId: Int, campionatoKey: String): TeamEntity?

    /** Lookup for rare teams without a società id (per-campionato name fallback). */
    @Query("SELECT * FROM teams WHERE societa_id IS NULL AND campionato = :campionatoKey AND name_display = :nameDisplay LIMIT 1")
    fun teamByName(campionatoKey: String, nameDisplay: String): TeamEntity?

    @Query("SELECT * FROM matches WHERE source_match_id = :sourceMatchId LIMIT 1")
    fun matchBySourceId(sourceMatchId: Long): MatchEntity?

    @Query("SELECT * FROM matches WHERE campionato_id = :campionatoId AND giornata = :giornata AND gara = :gara LIMIT 1")
    fun matchByGiornataGara(campionatoId: Int, giornata: Int, gara: Int?): MatchEntity?

    @Query("SELECT * FROM standings WHERE campionato_id = :campionatoId AND team_id = :teamId AND giornata = :giornata LIMIT 1")
    fun standingFor(campionatoId: Int, teamId: Long, giornata: Int): StandingEntity?

    /**
     * Refresh a team's display data in place, preserving `teams.id` so
     * existing matches/standings keep resolving. Mirrors the `ON CONFLICT
     * DO UPDATE` branch of `volley/app/db.py get_or_create_team`, written
     * as portable UPDATE (works on API-29 SQLite, which has no UPSERT).
     * Returns the number of rows updated (0 when the team is new — the
     * caller then INSERTs).
     */
    @Query(
        """UPDATE teams SET name_display = :nameDisplay,
            name_societa = COALESCE(:nameSocieta, name_societa),
            logo_url = COALESCE(:logoUrl, logo_url),
            is_ostellato = MAX(is_ostellato, :isOstellato)
        WHERE societa_id = :societaId AND campionato = :campionato"""
    )
    fun updateTeamBySocieta(
        societaId: Int,
        campionato: String,
        nameDisplay: String,
        nameSocieta: String?,
        logoUrl: String?,
        isOstellato: Boolean,
    ): Int

    // --- seed counts (used by the bundled-seed test) ---

    @Query("SELECT COUNT(*) FROM teams")
    fun countTeams(): Int

    @Query("SELECT COUNT(*) FROM matches")
    fun countMatches(): Int

    @Query("SELECT COUNT(*) FROM matches WHERE campionato_id = :campionatoId")
    fun countMatchesIn(campionatoId: Int): Int

    @Query("SELECT COUNT(*) FROM standings WHERE campionato_id = :campionatoId AND giornata = 0")
    fun countStandingsIn(campionatoId: Int): Int

    @Query("SELECT COUNT(*) FROM campionati")
    fun countCampionati(): Int

    // --- inserts (tests + Session 4 refresh) ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertSeason(season: SeasonEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertCampionato(campionato: CampionatoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertTeams(teams: List<TeamEntity>)

    /** Single-team insert for Session 4 get-or-create (returns the new row id). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertTeam(team: TeamEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertMatches(matches: List<MatchEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertStandings(standings: List<StandingEntity>)
}
