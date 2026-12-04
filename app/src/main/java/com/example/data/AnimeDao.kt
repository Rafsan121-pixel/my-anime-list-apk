package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AnimeDao {
  @Transaction
  @Query("SELECT * FROM anime_entries ORDER BY isPinned DESC, customOrder ASC, updatedAt DESC")
  fun observeAllAnimeWithSeasons(): Flow<List<AnimeWithSeasons>>

  @Transaction
  @Query("SELECT * FROM anime_entries WHERE id = :id")
  fun observeAnimeWithSeasons(id: Long): Flow<AnimeWithSeasons?>

  @Query("SELECT COALESCE(MAX(customOrder), 0) FROM anime_entries")
  suspend fun getMaxCustomOrder(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAnime(anime: AnimeEntity): Long

  @Update
  suspend fun updateAnime(anime: AnimeEntity)

  @Query("DELETE FROM anime_entries WHERE id = :animeId")
  suspend fun deleteAnimeById(animeId: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSeasons(seasons: List<SeasonEntity>)

  @Update
  suspend fun updateSeason(season: SeasonEntity)

  @Query("DELETE FROM season_entries WHERE animeId = :animeId")
  suspend fun deleteSeasonsForAnime(animeId: Long)

  @Query("SELECT * FROM season_entries WHERE id = :seasonId")
  suspend fun getSeasonById(seasonId: Long): SeasonEntity?

  @Query("SELECT * FROM anime_entries WHERE id = :animeId")
  suspend fun getAnimeById(animeId: Long): AnimeEntity?

  @Query("SELECT * FROM season_entries WHERE animeId = :animeId ORDER BY seasonNumber ASC")
  suspend fun getSeasonsForAnime(animeId: Long): List<SeasonEntity>

  @Transaction
  suspend fun saveAnimeWithSeasons(anime: AnimeEntity, seasons: List<SeasonEntity>): Long {
    val animeId =
      if (anime.id == 0L) {
        insertAnime(anime)
      } else {
        updateAnime(anime)
        anime.id
      }
    deleteSeasonsForAnime(animeId)
    val normalizedSeasons =
      seasons.mapIndexed { idx, season ->
        val safeTotal = season.totalEpisodes.coerceAtLeast(1)
        val safeWatched = season.watchedEpisodes.coerceIn(0, safeTotal)
        season.copy(
          id = 0,
          animeId = animeId,
          seasonNumber = idx + 1,
          name = season.name.ifBlank { "Season ${idx + 1}" },
          totalEpisodes = safeTotal,
          watchedEpisodes = safeWatched,
        )
      }
    if (normalizedSeasons.isNotEmpty()) {
      insertSeasons(normalizedSeasons)
    }
    return animeId
  }

  @Query("SELECT * FROM rating_criteria ORDER BY sortOrder ASC, id ASC")
  fun observeRatingCriteria(): Flow<List<RatingCriterionEntity>>

  @Query("SELECT COUNT(*) FROM rating_criteria")
  suspend fun getRatingCriteriaCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRatingCriterion(criterion: RatingCriterionEntity): Long

  @Update
  suspend fun updateRatingCriterion(criterion: RatingCriterionEntity)

  @Delete
  suspend fun deleteRatingCriterion(criterion: RatingCriterionEntity)

  @Query("SELECT * FROM app_config WHERE id = 1")
  fun observeAppConfig(): Flow<AppConfigEntity?>

  @Query("SELECT * FROM app_config WHERE id = 1")
  suspend fun getAppConfigOnce(): AppConfigEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAppConfig(config: AppConfigEntity)
}
