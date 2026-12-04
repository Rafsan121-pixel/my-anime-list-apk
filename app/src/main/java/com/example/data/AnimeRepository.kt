package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AnimeRepository(private val dao: AnimeDao) {
  val allAnime: Flow<List<AnimeWithSeasons>> = dao.observeAllAnimeWithSeasons()

  val ratingCriteria: Flow<List<RatingCriterionEntity>> = dao.observeRatingCriteria()

  val appConfig: Flow<AppConfigEntity> =
    dao.observeAppConfig().map { it ?: AppConfigEntity() }

  fun observeAnime(id: Long): Flow<AnimeWithSeasons?> = dao.observeAnimeWithSeasons(id)

  suspend fun ensureDefaults() {
    val existingConfig = dao.getAppConfigOnce()
    if (existingConfig == null) {
      dao.upsertAppConfig(AppConfigEntity())
    } else if (existingConfig.collectionTitle == "My Enemy List") {
      dao.upsertAppConfig(existingConfig.copy(collectionTitle = "My Anime List"))
    }
    if (dao.getRatingCriteriaCount() == 0) {
      val defaults =
        listOf(
          RatingCriterionEntity(name = "Story & Pacing", weight = 1.5f, sortOrder = 0),
          RatingCriterionEntity(name = "Animation & Art", weight = 1.0f, sortOrder = 1),
          RatingCriterionEntity(name = "Characters", weight = 1.0f, sortOrder = 2),
          RatingCriterionEntity(name = "Sound & OST", weight = 1.0f, sortOrder = 3),
          RatingCriterionEntity(name = "Enjoyment", weight = 1.5f, sortOrder = 4),
        )
      defaults.forEach { dao.insertRatingCriterion(it) }
    }
  }

  suspend fun saveAnime(
    existingId: Long = 0L,
    title: String,
    genreTags: String,
    status: WatchStatus,
    coverTintHex: Long,
    coverStyleIndex: Int,
    posterUri: String,
    manualRatingNormalized: Float,
    useCriteriaBreakdown: Boolean,
    criteriaScoresJson: String,
    notes: String,
    isPinned: Boolean,
    seasons: List<SeasonDraft>,
  ): Long {
    val existing = if (existingId != 0L) dao.getAnimeById(existingId) else null
    val customOrder = existing?.customOrder ?: (dao.getMaxCustomOrder() + 1)
    val entity =
      AnimeEntity(
        id = existingId,
        title = title.trim(),
        genreTags = genreTags.trim(),
        status = status.name,
        coverTintHex = coverTintHex,
        coverStyleIndex = coverStyleIndex,
        posterUri = posterUri.trim(),
        manualRatingNormalized = manualRatingNormalized,
        useCriteriaBreakdown = useCriteriaBreakdown,
        criteriaScoresJson = criteriaScoresJson,
        notes = notes.trim(),
        isPinned = isPinned,
        customOrder = customOrder,
        updatedAt = System.currentTimeMillis(),
      )
    val seasonEntities =
      seasons.mapIndexed { idx, draft ->
        SeasonEntity(
          animeId = existingId,
          seasonNumber = idx + 1,
          name = draft.name.trim().ifEmpty { "Season ${idx + 1}" },
          totalEpisodes = draft.totalEpisodes.coerceAtLeast(1),
          watchedEpisodes = draft.watchedEpisodes.coerceIn(0, draft.totalEpisodes.coerceAtLeast(1)),
        )
      }
    return dao.saveAnimeWithSeasons(entity, seasonEntities)
  }

  suspend fun updateEpisodeDelta(
    animeId: Long,
    seasonId: Long,
    delta: Int,
    autoComplete: Boolean,
  ) {
    val season = dao.getSeasonById(seasonId) ?: return
    val newWatched = (season.watchedEpisodes + delta).coerceIn(0, season.safeTotalEpisodes)
    if (newWatched == season.watchedEpisodes) return
    dao.updateSeason(season.copy(watchedEpisodes = newWatched))
    reconcileAnimeAfterEpisodeChange(animeId, autoComplete)
  }

  suspend fun setSeasonWatched(
    animeId: Long,
    seasonId: Long,
    watchedCount: Int,
    autoComplete: Boolean,
  ) {
    val season = dao.getSeasonById(seasonId) ?: return
    val newWatched = watchedCount.coerceIn(0, season.safeTotalEpisodes)
    dao.updateSeason(season.copy(watchedEpisodes = newWatched))
    reconcileAnimeAfterEpisodeChange(animeId, autoComplete)
  }

  private suspend fun reconcileAnimeAfterEpisodeChange(animeId: Long, autoComplete: Boolean) {
    val anime = dao.getAnimeById(animeId) ?: return
    val seasons = dao.getSeasonsForAnime(animeId)
    val totalEps = seasons.sumOf { it.safeTotalEpisodes }
    val watchedEps = seasons.sumOf { it.safeWatchedEpisodes }
    val nextStatus =
      when {
        autoComplete && totalEps > 0 && watchedEps >= totalEps -> WatchStatus.COMPLETED.name
        anime.status == WatchStatus.PLAN_TO_WATCH.name && watchedEps > 0 -> WatchStatus.WATCHING.name
        anime.status == WatchStatus.COMPLETED.name && watchedEps < totalEps -> WatchStatus.WATCHING.name
        else -> anime.status
      }
    dao.updateAnime(anime.copy(status = nextStatus, updatedAt = System.currentTimeMillis()))
  }

  suspend fun updateStatus(animeId: Long, status: WatchStatus) {
    val anime = dao.getAnimeById(animeId) ?: return
    dao.updateAnime(anime.copy(status = status.name, updatedAt = System.currentTimeMillis()))
  }

  suspend fun updatePosterUri(animeId: Long, posterUri: String) {
    val anime = dao.getAnimeById(animeId) ?: return
    dao.updateAnime(
      anime.copy(posterUri = posterUri.trim(), updatedAt = System.currentTimeMillis())
    )
  }

  suspend fun updateAnimeRating(
    animeId: Long,
    manualRatingNormalized: Float,
    useCriteriaBreakdown: Boolean,
    criteriaScoresJson: String,
  ) {
    val anime = dao.getAnimeById(animeId) ?: return
    dao.updateAnime(
      anime.copy(
        manualRatingNormalized = manualRatingNormalized,
        useCriteriaBreakdown = useCriteriaBreakdown,
        criteriaScoresJson = criteriaScoresJson,
        updatedAt = System.currentTimeMillis(),
      )
    )
  }

  suspend fun togglePin(animeId: Long) {
    val anime = dao.getAnimeById(animeId) ?: return
    dao.updateAnime(anime.copy(isPinned = !anime.isPinned, updatedAt = System.currentTimeMillis()))
  }

  suspend fun swapCustomOrder(first: AnimeEntity, second: AnimeEntity) {
    dao.updateAnime(first.copy(customOrder = second.customOrder))
    dao.updateAnime(second.copy(customOrder = first.customOrder))
  }

  suspend fun deleteAnime(animeId: Long) {
    dao.deleteAnimeById(animeId)
  }

  suspend fun updateAppConfig(transform: (AppConfigEntity) -> AppConfigEntity) {
    val current = dao.getAppConfigOnce() ?: AppConfigEntity()
    dao.upsertAppConfig(transform(current))
  }

  suspend fun addRatingCriterion(name: String, weight: Float) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    val count = dao.getRatingCriteriaCount()
    dao.insertRatingCriterion(
      RatingCriterionEntity(
        name = trimmed,
        weight = weight.coerceIn(0.5f, 3f),
        isEnabled = true,
        sortOrder = count,
      )
    )
  }

  suspend fun updateRatingCriterion(criterion: RatingCriterionEntity) {
    dao.updateRatingCriterion(criterion)
  }

  suspend fun deleteRatingCriterion(criterion: RatingCriterionEntity) {
    dao.deleteRatingCriterion(criterion)
  }
}

data class SeasonDraft(
  val localKey: Long,
  val name: String,
  val totalEpisodes: Int,
  val watchedEpisodes: Int,
)
