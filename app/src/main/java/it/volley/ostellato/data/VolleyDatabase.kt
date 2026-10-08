package it.volley.ostellato.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Room database mirroring `volley/app/db.py` (Session 3).
 *
 * Ships with a bundled offline seed (`assets/seed.db`, exported from
 * `volley/data/volley.db`) so the app works offline on day one;
 * Session 4 adds per-campionato FIPAV refresh on top.
 */
@Database(
    entities = [
        SeasonEntity::class,
        CampionatoEntity::class,
        TeamEntity::class,
        MatchEntity::class,
        StandingEntity::class,
        MetaEntity::class,
    ],
    version = 1,
)
abstract class VolleyDatabase : RoomDatabase() {
    abstract fun volleyDao(): VolleyDao

    companion object {
        const val SEED_ASSET = "seed.db"

        /** Production instance backed by the bundled seed, no network needed. */
        fun create(context: Context): VolleyDatabase =
            Room.databaseBuilder(context, VolleyDatabase::class.java, "volley.db")
                .createFromAsset(SEED_ASSET)
                .build()

        /** Empty in-memory instance for JVM (Robolectric) DAO tests. */
        fun inMemory(context: Context): VolleyDatabase =
            Room.inMemoryDatabaseBuilder(context, VolleyDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }
}
