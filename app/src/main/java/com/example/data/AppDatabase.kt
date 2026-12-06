package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      AnimeEntity::class,
      SeasonEntity::class,
      RatingCriterionEntity::class,
      AppConfigEntity::class,
    ],
  version = 3,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun animeDao(): AnimeDao

  companion object {
    @Volatile private var instance: AppDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE anime_entries ADD COLUMN posterUri TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "UPDATE app_config SET collectionTitle = 'My Anime List' WHERE collectionTitle = 'My Enemy List'"
          )
        }
      }

    private val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            "ALTER TABLE anime_entries ADD COLUMN mediaType TEXT NOT NULL DEFAULT 'ANIME'"
          )
          db.execSQL(
            "ALTER TABLE anime_entries ADD COLUMN parentAnimeId INTEGER DEFAULT NULL"
          )
          db.execSQL(
            "ALTER TABLE anime_entries ADD COLUMN syncId TEXT NOT NULL DEFAULT ''"
          )
          db.execSQL(
            "UPDATE anime_entries SET syncId = lower(hex(randomblob(16))) WHERE syncId = ''"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_anime_entries_parentAnimeId ON anime_entries(parentAnimeId)"
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_anime_entries_syncId ON anime_entries(syncId)"
          )
          db.execSQL(
            "ALTER TABLE season_entries ADD COLUMN isComingSoon INTEGER NOT NULL DEFAULT 0"
          )
          db.execSQL(
            "ALTER TABLE season_entries ADD COLUMN releaseNote TEXT NOT NULL DEFAULT ''"
          )
        }
      }

    fun getInstance(context: Context): AppDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "my_enemy_list.db",
              )
              .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
              .build()
              .also { instance = it }
        }
    }
  }
}
