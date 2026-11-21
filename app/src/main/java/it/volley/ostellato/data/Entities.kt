package it.volley.ostellato.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room schema mirroring `volley/app/db.py` (Session 3).
 *
 * Table/column names match the Python SQLite schema exactly so that
 * `volley/data/volley.db` can ship as `assets/seed.db` via
 * `Room.createFromAsset()`. Identity is `(societa_id, campionato)`:
 * societa 4010 fields five squads (PD / Serie C / 17FC / U15F / U13F).
 *
 * No `@ForeignKey`s: the Python schema only has inline `REFERENCES`
 * (no-ops in SQLite), so Room must expect no foreign keys either —
 * otherwise prepackaged-DB validation fails.
 */

/** FIPAV seasons (`id` = StId, shared between Serie C and 17FC). */
@Entity(tableName = "seasons")
data class SeasonEntity(
    @PrimaryKey val id: Int,
    val name: String,
)

/** Season-specific campionati (`id` = CId). */
@Entity(tableName = "campionati")
data class CampionatoEntity(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "season_id") val seasonId: Int,
    val name: String?,
)

/** Teams scoped per `(societa_id, campionato)`. */
@Entity(
    tableName = "teams",
    indices = [Index(value = ["societa_id", "campionato"], unique = true)],
)
data class TeamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "societa_id") val societaId: Int? = null,
    @ColumnInfo(name = "campionato", defaultValue = "'prima-divisione'")
    val campionato: String = "prima-divisione",
    @ColumnInfo(name = "name_display") val nameDisplay: String,
    @ColumnInfo(name = "name_societa") val nameSocieta: String? = null,
    @ColumnInfo(name = "logo_url") val logoUrl: String? = null,
    @ColumnInfo(name = "is_ostellato", defaultValue = "0")
    val isOstellato: Boolean = false,
)

/** Full schedules, keyed by the source match id. */
@Entity(
    tableName = "matches",
    indices = [
        Index(value = ["source_match_id"], unique = true),
        Index(value = ["campionato_id", "giornata", "gara"], unique = true),
        Index(value = ["campionato_id", "giornata"], name = "idx_matches_campionato_giornata"),
    ],
)
data class MatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "source_match_id") val sourceMatchId: Long? = null,
    @ColumnInfo(name = "campionato_id") val campionatoId: Int,
    val giornata: Int,
    val gara: Int? = null,
    @ColumnInfo(name = "kickoff_at") val kickoffAt: String? = null,
    @ColumnInfo(name = "home_team_id") val homeTeamId: Long,
    @ColumnInfo(name = "away_team_id") val awayTeamId: Long,
    @ColumnInfo(name = "sets_home") val setsHome: Int? = null,
    @ColumnInfo(name = "sets_away") val setsAway: Int? = null,
    val result: String? = null,
    @ColumnInfo(name = "sets_detail") val setsDetail: String? = null,
    val status: String? = null,
    val venue: String? = null,
)

/** One standings snapshot per `giornata` (`0` = latest available). */
@Entity(
    tableName = "standings",
    indices = [Index(value = ["campionato_id", "team_id", "giornata"], unique = true)],
)
data class StandingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "campionato_id") val campionatoId: Int,
    @ColumnInfo(name = "team_id") val teamId: Long,
    @ColumnInfo(defaultValue = "0") val giornata: Int = 0,
    val pos: Int? = null,
    val points: Int? = null,
    val pg: Int? = null,
    val pv: Int? = null,
    val pp: Int? = null,
    val sf: Int? = null,
    val ss: Int? = null,
    val qs: Double? = null,
    val pf: Int? = null,
    val ps: Int? = null,
    val qp: Double? = null,
    val penalty: Int? = null,
)

/** Refresh timestamps (global + per-campionato) and bookkeeping. */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String?,
)
