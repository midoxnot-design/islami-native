package com.islami.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "prayer_logs")
data class PrayerLogEntity(
    @PrimaryKey val prayerKey: String,
    val loggedAtEpochMs: Long
)

@Entity(tableName = "quran_bookmarks")
data class BookmarkEntity(
    @PrimaryKey val ayahKey: String,
    val surahNumber: Int,
    val ayahNumber: Int,
    val savedAtEpochMs: Long
)

@Entity(tableName = "read_prophets")
data class ReadProphetEntity(
    @PrimaryKey val prophetId: String,
    val completedAtEpochMs: Long
)

@Dao
interface IslamiDao {
    @Query("SELECT prayerKey FROM prayer_logs")
    fun observePrayerLogs(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrayerLog(entity: PrayerLogEntity)

    @Query("DELETE FROM prayer_logs WHERE prayerKey = :key")
    suspend fun deletePrayerLog(key: String)

    @Query("DELETE FROM prayer_logs")
    suspend fun clearPrayerLogs()

    @Query("SELECT ayahKey FROM quran_bookmarks ORDER BY surahNumber ASC, ayahNumber ASC")
    fun observeBookmarks(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(entity: BookmarkEntity)

    @Query("DELETE FROM quran_bookmarks WHERE ayahKey = :key")
    suspend fun deleteBookmark(key: String)

    @Query("DELETE FROM quran_bookmarks")
    suspend fun clearBookmarks()

    @Query("SELECT prophetId FROM read_prophets")
    fun observeReadProphets(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadProphet(entity: ReadProphetEntity)

    @Query("DELETE FROM read_prophets WHERE prophetId = :id")
    suspend fun deleteReadProphet(id: String)

    @Query("DELETE FROM read_prophets")
    suspend fun clearReadProphets()
}

@Database(
    entities = [PrayerLogEntity::class, BookmarkEntity::class, ReadProphetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class IslamiDatabase : RoomDatabase() {
    abstract fun islamiDao(): IslamiDao

    companion object {
        @Volatile
        private var INSTANCE: IslamiDatabase? = null

        fun getInstance(context: Context): IslamiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IslamiDatabase::class.java,
                    "islami_native_room.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
