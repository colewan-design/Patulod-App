package com.patulod.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.patulod.core.network.ErrandDto
import kotlinx.serialization.json.Json

/**
 * One errand as the API last showed it to this person, in one of their lists.
 * Kept as the API's own JSON, so the screens map it exactly as they map a
 * fresh read, and the cache needs no migration when the API grows.
 */
@Entity(tableName = "cached_errands", primaryKeys = ["userId", "scope", "errandId"])
data class CachedErrand(
    val userId: Long,
    /** Which list: see [ErrandCache.Scope]. */
    val scope: String,
    val errandId: Long,
    /** Where it sat in the list, to keep the API's order. */
    val position: Int,
    val json: String,
    val savedAt: Long,
)

@Dao
interface CachedErrandDao {
    @Query("SELECT * FROM cached_errands WHERE userId = :userId AND scope = :scope ORDER BY position")
    suspend fun list(userId: Long, scope: String): List<CachedErrand>

    @Query("DELETE FROM cached_errands WHERE userId = :userId AND scope = :scope")
    suspend fun clear(userId: Long, scope: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<CachedErrand>)

    /** The whole list at once, so a reader never sees half of it. */
    @Transaction
    suspend fun replace(userId: Long, scope: String, rows: List<CachedErrand>) {
        clear(userId, scope)
        insertAll(rows)
    }

    @Query("DELETE FROM cached_errands")
    suspend fun clearAll()
}

@Database(entities = [CachedErrand::class], version = 1, exportSchema = false)
abstract class PatulodDatabase : RoomDatabase() {
    abstract fun cachedErrands(): CachedErrandDao

    companion object {
        /**
         * The app's one database. It is only a cache, so a schema change
         * simply starts it over rather than migrating.
         */
        fun create(context: Context): PatulodDatabase =
            Room.databaseBuilder(context.applicationContext, PatulodDatabase::class.java, "patulod-cache.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}

/**
 * The errands last read from the API, per person and per list, so a screen
 * can show them before the network answers. Cleared on sign-out: a shared
 * phone must not show the last person's addresses.
 */
class ErrandCache(private val dao: CachedErrandDao) {

    /** The lists the apps keep. */
    enum class Scope(val key: String) {
        /** The customer's own errands (GET errands). */
        CustomerErrands("customer"),

        /** The errand a rider is carrying, if any (GET rider/active). */
        RiderActive("rider_active"),

        /** Errands a rider carried (GET rider/errands). */
        RiderRecent("rider_recent"),
    }

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    /** What was last saved; empty when nothing was, or it can't be read any more. */
    suspend fun read(userId: Long, scope: Scope): List<ErrandDto> =
        dao.list(userId, scope.key).mapNotNull { row ->
            runCatching { json.decodeFromString(ErrandDto.serializer(), row.json) }.getOrNull()
        }

    suspend fun write(userId: Long, scope: Scope, errands: List<ErrandDto>) {
        val now = System.currentTimeMillis()
        dao.replace(
            userId,
            scope.key,
            errands.mapIndexed { index, errand ->
                CachedErrand(userId, scope.key, errand.id, index, json.encodeToString(ErrandDto.serializer(), errand), now)
            },
        )
    }

    /** Everything, for everyone: on sign-out. */
    suspend fun clear() = dao.clearAll()
}
