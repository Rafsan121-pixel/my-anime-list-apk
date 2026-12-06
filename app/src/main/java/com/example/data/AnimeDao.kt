package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import java.util.UUID
import kotlinx.coroutines.flow.Flow

@Dao
interface AnimeDao {
  @Transaction
  @Query("SELECT * FROM anime_entries ORDER BY isPinned DESC, customOrder ASC, updatedAt DESC")
  fun observeAllAnimeWithSeasons(): Flow<List<AnimeWithSeasons>>

  @Transaction
  @Query("SELECT * FROM anime_entries ORDER BY isPinned DESC, customOrder ASC, updatedAt DESC")
  suspend fun getAllAnimeWithSeasonsOnce(): List<AnimeWithSeasons>

  @Transaction
  @Query("SELECT * FROM anime_entries WHERE id = :id")
  fun observeAnimeWithSeasons(id: Long): Flow<AnimeWithSeasons?>

  @Query("SELECT COALESCE(MAX(customOrder), 0) FROM anime_entries")
  suspend fun getMaxCustomOrder(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAnime(anime: AnimeEntity): Long

  @Update
  suspend fun updateAnime(anime: AnimeEntity)

  @Query("UPDATE anime_entries SET parentAnimeId = NULL WHERE parentAnimeId = :animeId")
  suspend fun clearParentLinks(animeId: Long)

  @Query("DELETE FROM anime_entries WHERE id = :animeId")
  suspend fun deleteAnimeRow(animeId: Long)

  @Transaction
  suspend fun deleteAnimeById(animeId: Long) {
    clearParentLinks(animeId)
    deleteAnimeRow(animeId)
  }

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

  @Query("SELECT * FROM anime_entries WHERE syncId = :syncId LIMIT 1")
  suspend fun getAnimeBySyncId(syncId: String): AnimeEntity?

  @Query("SELECT * FROM season_entries WHERE animeId = :animeId ORDER BY seasonNumber ASC")
  suspend fun getSeasonsForAnime(animeId: Long): List<SeasonEntity>

  @Transaction
  suspend fun saveAnimeWithSeasons(anime: AnimeEntity, seasons: List<SeasonEntity>): Long {
    val ensuredSyncId = anime.syncId.ifBlank { UUID.randomUUID().toString() }
    val animeToSave = anime.copy(syncId = ensuredSyncId)
    val animeId =
      if (animeToSave.id == 0L) {
        insertAnime(animeToSave)
      } else {
        updateAnime(animeToSave)
        animeToSave.id
      }
    deleteSeasonsForAnime(animeId)
    val normalizedSeasons =
      seasons.mapIndexed { idx, season ->
        val minEps = if (season.isComingSoon) 0 else 1
        val safeTotal = season.totalEpisodes.coerceAtLeast(minEps)
        val safeWatched =
          if (season.isComingSoon) 0 else season.watchedEpisodes.coerceIn(0, safeTotal)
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

  @Query("SELECT * FROM rating_criteria ORDER BY sortOrder ASC, id ASC")
  suspend fun getAllRatingCriteriaOnce(): List<RatingCriterionEntity>

  @Query("SELECT COUNT(*) FROM rating_criteria")
  suspend fun getRatingCriteriaCount(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRatingCriterion(criterion: RatingCriterionEntity): Long

  @Update
  suspend fun updateRatingCriterion(criterion: RatingCriterionEntity)

  @Delete
  suspend fun deleteRatingCriterion(criterion: RatingCriterionEntity)

  @Query("DELETE FROM anime_entries")
  suspend fun deleteAllAnimeEntries()

  @Query("DELETE FROM rating_criteria")
  suspend fun deleteAllRatingCriteria()

  @Query("SELECT * FROM app_config WHERE id = 1")
  fun observeAppConfig(): Flow<AppConfigEntity?>

  @Query("SELECT * FROM app_config WHERE id = 1")
  suspend fun getAppConfigOnce(): AppConfigEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAppConfig(config: AppConfigEntity)

  @Transaction
  suspend fun executeCloneImport(
    bundle: CloneTransferBundle,
    mode: CloneImportMode,
  ): CloneImportResult {
    if (mode == CloneImportMode.REPLACE) {
      deleteAllAnimeEntries()
      deleteAllRatingCriteria()
      bundle.config?.let { upsertAppConfig(it.copy(id = 1)) }
    } else if (getAppConfigOnce() == null && bundle.config != null) {
      upsertAppConfig(bundle.config.copy(id = 1))
    }

    // Reconcile criteria by name so weighted scores remap cleanly
    val existingCriteria = getAllRatingCriteriaOnce().toMutableList()
    val nameToCriterionId = mutableMapOf<String, Long>()
    existingCriteria.forEach { nameToCriterionId[it.name.lowercase()] = it.id }

    bundle.criteria.forEach { importedCriterion ->
      val key = importedCriterion.name.trim().lowercase()
      if (key.isNotEmpty() && !nameToCriterionId.containsKey(key)) {
        val insertedId =
          insertRatingCriterion(
            RatingCriterionEntity(
              name = importedCriterion.name.trim(),
              weight = importedCriterion.weight.coerceIn(0.5f, 3f),
              isEnabled = importedCriterion.isEnabled,
              sortOrder = existingCriteria.size + importedCriterion.sortOrder,
            )
          )
        nameToCriterionId[key] = insertedId
      }
    }

    // First pass: insert or merge anime/movie rows without parent links
    val existingAll = getAllAnimeWithSeasonsOnce()
    val syncIdToLocalId = mutableMapOf<String, Long>()
    existingAll.forEach { entry ->
      if (entry.anime.syncId.isNotBlank()) {
        syncIdToLocalId[entry.anime.syncId] = entry.anime.id
      }
    }

    var insertedCount = 0
    var updatedCount = 0
    var orderCursor = getMaxCustomOrder() + 1

    val pendingParentLinks = mutableListOf<Pair<Long, String>>()

    bundle.entries.forEach { exported ->
      val cleanSyncId = exported.syncId.ifBlank { UUID.randomUUID().toString() }
      val remappedCriteriaScores =
        exported.criteriaScoresByName.entries.mapNotNull { (name, score) ->
          val targetId = nameToCriterionId[name.trim().lowercase()]
          if (targetId != null) targetId to score else null
        }.toMap()

      val existingMatch =
        if (mode == CloneImportMode.MERGE) {
          getAnimeBySyncId(cleanSyncId)
            ?: existingAll
              .firstOrNull {
                it.anime.title.equals(exported.title.trim(), ignoreCase = true) &&
                  it.anime.mediaType == exported.mediaType
              }
              ?.anime
        } else {
          null
        }

      val targetEntity =
        if (existingMatch != null) {
          updatedCount++
          existingMatch.copy(
            title = exported.title.trim(),
            genreTags = exported.genreTags,
            status = exported.status,
            mediaType = exported.mediaType,
            coverTintHex = exported.coverTintHex,
            coverStyleIndex = exported.coverStyleIndex,
            manualRatingNormalized = exported.manualRatingNormalized,
            useCriteriaBreakdown = exported.useCriteriaBreakdown,
            criteriaScoresJson = serializeCriteriaScores(remappedCriteriaScores),
            notes = exported.notes,
            isPinned = exported.isPinned,
            updatedAt = exported.updatedAt,
          )
        } else {
          insertedCount++
          AnimeEntity(
            title = exported.title.trim(),
            genreTags = exported.genreTags,
            status = exported.status,
            mediaType = exported.mediaType,
            parentAnimeId = null,
            syncId = cleanSyncId,
            coverTintHex = exported.coverTintHex,
            coverStyleIndex = exported.coverStyleIndex,
            posterUri = "",
            manualRatingNormalized = exported.manualRatingNormalized,
            useCriteriaBreakdown = exported.useCriteriaBreakdown,
            criteriaScoresJson = serializeCriteriaScores(remappedCriteriaScores),
            notes = exported.notes,
            isPinned = exported.isPinned,
            customOrder = if (mode == CloneImportMode.REPLACE) exported.customOrder else orderCursor++,
            updatedAt = exported.updatedAt,
          )
        }

      val seasonEntities =
        exported.seasons.mapIndexed { idx, s ->
          SeasonEntity(
            animeId = 0L,
            seasonNumber = idx + 1,
            name = s.name.ifBlank { "Season ${idx + 1}" },
            totalEpisodes = s.totalEpisodes,
            watchedEpisodes = s.watchedEpisodes,
            isComingSoon = s.isComingSoon,
            releaseNote = s.releaseNote,
          )
        }

      val savedId = saveAnimeWithSeasons(targetEntity, seasonEntities)
      syncIdToLocalId[cleanSyncId] = savedId
      if (!exported.parentSyncId.isNullOrBlank()) {
        pendingParentLinks.add(savedId to exported.parentSyncId)
      }
    }

    // Second pass: resolve parent anime links cleanly by syncId
    pendingParentLinks.forEach { (movieLocalId, parentSyncId) ->
      val parentLocalId = syncIdToLocalId[parentSyncId]
      if (parentLocalId != null && parentLocalId != movieLocalId) {
        val movieRow = getAnimeById(movieLocalId)
        if (movieRow != null) {
          updateAnime(movieRow.copy(parentAnimeId = parentLocalId))
        }
      }
    }

    return CloneImportResult(
      addedCount = insertedCount,
      updatedCount = updatedCount,
      totalEntries = bundle.entries.size,
    )
  }
}
