package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AnimeRepository
import com.example.data.AnimeWithSeasons
import com.example.data.AppConfigEntity
import com.example.data.RatingCriterionEntity
import com.example.data.RatingScaleMode
import com.example.data.SeasonDraft
import com.example.data.SortOption
import com.example.data.WatchStatus
import com.example.data.parseCustomStatusLabels
import com.example.data.serializeCriteriaScores
import com.example.data.serializeCustomStatusLabels
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FilterState(
  val searchQuery: String = "",
  val statusFilter: WatchStatus? = null,
  val tagFilter: String? = null,
)

data class MainUiState(
  val allEntries: List<AnimeWithSeasons> = emptyList(),
  val filteredEntries: List<AnimeWithSeasons> = emptyList(),
  val ratingCriteria: List<RatingCriterionEntity> = emptyList(),
  val config: AppConfigEntity = AppConfigEntity(),
  val searchQuery: String = "",
  val selectedStatusFilter: WatchStatus? = null,
  val selectedTagFilter: String? = null,
  val availableTags: List<String> = emptyList(),
  val totalAnimeCount: Int = 0,
  val completedCount: Int = 0,
  val watchingCount: Int = 0,
  val totalEpisodesWatched: Int = 0,
  val totalEpisodesTracked: Int = 0,
  val overallProgressPercent: Float = 0f,
  val averagePersonalRating: Float? = null,
  val isLoaded: Boolean = false,
) {
  val ratingScaleMode: RatingScaleMode
    get() = RatingScaleMode.fromName(config.ratingScaleMode)

  val sortOption: SortOption
    get() = SortOption.fromName(config.activeSortOption)

  val statusLabelsMap: Map<WatchStatus, String>
    get() = parseCustomStatusLabels(config.customStatusLabels)

  fun labelForStatus(status: WatchStatus): String =
    statusLabelsMap[status] ?: status.defaultLabel
}

class AnimeViewModel(private val repository: AnimeRepository) : ViewModel() {

  private val filterState = MutableStateFlow(FilterState())

  init {
    viewModelScope.launch { repository.ensureDefaults() }
  }

  val uiState: StateFlow<MainUiState> =
    combine(
        repository.allAnime,
        repository.ratingCriteria,
        repository.appConfig,
        filterState,
      ) { entries, criteria, config, filter ->
        val sortOption = SortOption.fromName(config.activeSortOption)
        val sorted = applySorting(entries, sortOption, criteria)

        val filtered =
          sorted.filter { item ->
            val matchesSearch =
              filter.searchQuery.isBlank() ||
                item.anime.title.contains(filter.searchQuery, ignoreCase = true) ||
                item.anime.genreTags.contains(filter.searchQuery, ignoreCase = true) ||
                item.anime.notes.contains(filter.searchQuery, ignoreCase = true)
            val matchesStatus =
              filter.statusFilter == null || item.watchStatus == filter.statusFilter
            val matchesTag =
              filter.tagFilter == null ||
                item.tagsList.any { it.equals(filter.tagFilter, ignoreCase = true) }
            matchesSearch && matchesStatus && matchesTag
          }

        val tags =
          entries
            .flatMap { it.tagsList }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }

        val totalWatched = entries.sumOf { it.watchedEpisodes }
        val totalPlanned = entries.sumOf { it.totalEpisodes }
        val overallPct =
          if (totalPlanned > 0) ((totalWatched.toFloat() / totalPlanned) * 100f).coerceIn(0f, 100f)
          else 0f

        val ratedValues =
          entries.map { it.effectiveRatingNormalized(criteria) }.filter { it >= 0f }
        val avgRating =
          if (ratedValues.isNotEmpty()) ratedValues.average().toFloat() else null

        MainUiState(
          allEntries = sorted,
          filteredEntries = filtered,
          ratingCriteria = criteria,
          config = config,
          searchQuery = filter.searchQuery,
          selectedStatusFilter = filter.statusFilter,
          selectedTagFilter = filter.tagFilter,
          availableTags = tags,
          totalAnimeCount = entries.size,
          completedCount = entries.count { it.watchStatus == WatchStatus.COMPLETED },
          watchingCount = entries.count { it.watchStatus == WatchStatus.WATCHING },
          totalEpisodesWatched = totalWatched,
          totalEpisodesTracked = totalPlanned,
          overallProgressPercent = overallPct,
          averagePersonalRating = avgRating,
          isLoaded = true,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(),
      )

  private fun applySorting(
    entries: List<AnimeWithSeasons>,
    sortOption: SortOption,
    criteria: List<RatingCriterionEntity>,
  ): List<AnimeWithSeasons> {
    return when (sortOption) {
      SortOption.CUSTOM_ORDER ->
        entries.sortedWith(
          compareByDescending<AnimeWithSeasons> { it.anime.isPinned }
            .thenBy { it.anime.customOrder }
            .thenByDescending { it.anime.updatedAt }
        )
      SortOption.RATING_HIGH ->
        entries.sortedWith(
          compareByDescending<AnimeWithSeasons> { it.anime.isPinned }
            .thenByDescending { it.effectiveRatingNormalized(criteria) }
            .thenByDescending { it.completionPercent }
        )
      SortOption.RATING_LOW ->
        entries.sortedWith(
          compareByDescending<AnimeWithSeasons> { it.anime.isPinned }
            .thenBy {
              val r = it.effectiveRatingNormalized(criteria)
              if (r < 0f) Float.MAX_VALUE else r
            }
            .thenBy { it.anime.title.lowercase() }
        )
      SortOption.PROGRESS_HIGH ->
        entries.sortedWith(
          compareByDescending<AnimeWithSeasons> { it.anime.isPinned }
            .thenByDescending { it.completionPercent }
            .thenByDescending { it.watchedEpisodes }
        )
      SortOption.RECENTLY_UPDATED ->
        entries.sortedWith(
          compareByDescending<AnimeWithSeasons> { it.anime.isPinned }
            .thenByDescending { it.anime.updatedAt }
        )
      SortOption.TITLE_AZ ->
        entries.sortedWith(
          compareByDescending<AnimeWithSeasons> { it.anime.isPinned }
            .thenBy { it.anime.title.lowercase() }
        )
    }
  }

  fun observeAnime(id: Long): Flow<AnimeWithSeasons?> = repository.observeAnime(id)

  fun setSearchQuery(query: String) {
    filterState.value = filterState.value.copy(searchQuery = query)
  }

  fun setStatusFilter(status: WatchStatus?) {
    filterState.value = filterState.value.copy(statusFilter = status)
  }

  fun setTagFilter(tag: String?) {
    filterState.value = filterState.value.copy(tagFilter = tag)
  }

  fun setSortOption(option: SortOption) {
    viewModelScope.launch {
      repository.updateAppConfig { it.copy(activeSortOption = option.name) }
    }
  }

  fun saveAnime(
    existingId: Long = 0L,
    title: String,
    genreTags: String,
    status: WatchStatus,
    coverTintHex: Long,
    coverStyleIndex: Int,
    posterUri: String,
    manualRatingNormalized: Float,
    useCriteriaBreakdown: Boolean,
    criteriaScores: Map<Long, Float>,
    notes: String,
    isPinned: Boolean,
    seasons: List<SeasonDraft>,
    onSaved: (Long) -> Unit = {},
  ) {
    viewModelScope.launch {
      val id =
        repository.saveAnime(
          existingId = existingId,
          title = title,
          genreTags = genreTags,
          status = status,
          coverTintHex = coverTintHex,
          coverStyleIndex = coverStyleIndex,
          posterUri = posterUri,
          manualRatingNormalized = manualRatingNormalized,
          useCriteriaBreakdown = useCriteriaBreakdown,
          criteriaScoresJson = serializeCriteriaScores(criteriaScores),
          notes = notes,
          isPinned = isPinned,
          seasons = seasons,
        )
      onSaved(id)
    }
  }

  fun incrementNextEpisode(anime: AnimeWithSeasons) {
    val nextSeason =
      anime.sortedSeasons.firstOrNull { it.safeWatchedEpisodes < it.safeTotalEpisodes } ?: return
    val autoComplete = uiState.value.config.autoCompleteWhenAllWatched
    viewModelScope.launch {
      repository.updateEpisodeDelta(anime.anime.id, nextSeason.id, +1, autoComplete)
    }
  }

  fun decrementLastEpisode(anime: AnimeWithSeasons) {
    val lastWatchedSeason =
      anime.sortedSeasons.lastOrNull { it.safeWatchedEpisodes > 0 } ?: return
    val autoComplete = uiState.value.config.autoCompleteWhenAllWatched
    viewModelScope.launch {
      repository.updateEpisodeDelta(anime.anime.id, lastWatchedSeason.id, -1, autoComplete)
    }
  }

  fun updateSeasonDelta(animeId: Long, seasonId: Long, delta: Int) {
    val autoComplete = uiState.value.config.autoCompleteWhenAllWatched
    viewModelScope.launch {
      repository.updateEpisodeDelta(animeId, seasonId, delta, autoComplete)
    }
  }

  fun setSeasonWatched(animeId: Long, seasonId: Long, watchedCount: Int) {
    val autoComplete = uiState.value.config.autoCompleteWhenAllWatched
    viewModelScope.launch {
      repository.setSeasonWatched(animeId, seasonId, watchedCount, autoComplete)
    }
  }

  fun updateStatus(animeId: Long, status: WatchStatus) {
    viewModelScope.launch { repository.updateStatus(animeId, status) }
  }

  fun updatePosterUri(animeId: Long, posterUri: String) {
    viewModelScope.launch { repository.updatePosterUri(animeId, posterUri) }
  }

  fun updateAnimeRating(
    animeId: Long,
    manualRatingNormalized: Float,
    useCriteriaBreakdown: Boolean,
    criteriaScores: Map<Long, Float>,
  ) {
    viewModelScope.launch {
      repository.updateAnimeRating(
        animeId = animeId,
        manualRatingNormalized = manualRatingNormalized,
        useCriteriaBreakdown = useCriteriaBreakdown,
        criteriaScoresJson = serializeCriteriaScores(criteriaScores),
      )
    }
  }

  fun togglePin(animeId: Long) {
    viewModelScope.launch { repository.togglePin(animeId) }
  }

  fun moveEntryUp(animeId: Long) {
    val list = uiState.value.filteredEntries
    val index = list.indexOfFirst { it.anime.id == animeId }
    if (index <= 0) return
    val current = list[index].anime
    val previous = list[index - 1].anime
    if (current.isPinned != previous.isPinned) return
    viewModelScope.launch { repository.swapCustomOrder(current, previous) }
  }

  fun moveEntryDown(animeId: Long) {
    val list = uiState.value.filteredEntries
    val index = list.indexOfFirst { it.anime.id == animeId }
    if (index < 0 || index >= list.lastIndex) return
    val current = list[index].anime
    val next = list[index + 1].anime
    if (current.isPinned != next.isPinned) return
    viewModelScope.launch { repository.swapCustomOrder(current, next) }
  }

  fun deleteAnime(animeId: Long) {
    viewModelScope.launch { repository.deleteAnime(animeId) }
  }

  fun updateCollectionHeader(title: String, subtitle: String) {
    val cleanTitle = title.trim().ifEmpty { "My Anime List" }
    val cleanSub = subtitle.trim().ifEmpty { "Black & Purple Anime Tracker" }
    viewModelScope.launch {
      repository.updateAppConfig {
        it.copy(collectionTitle = cleanTitle, collectionSubtitle = cleanSub)
      }
    }
  }

  fun setRatingScaleMode(mode: RatingScaleMode) {
    viewModelScope.launch {
      repository.updateAppConfig { it.copy(ratingScaleMode = mode.name) }
    }
  }

  fun setTierLabels(raw: String) {
    viewModelScope.launch {
      repository.updateAppConfig { it.copy(tierLabels = raw.trim().ifEmpty { "S+,S,A,B,C,D" }) }
    }
  }

  fun setAccentColor(hex: Long) {
    viewModelScope.launch {
      repository.updateAppConfig { it.copy(accentColorHex = hex) }
    }
  }

  fun setCompactCards(compact: Boolean) {
    viewModelScope.launch {
      repository.updateAppConfig { it.copy(compactCards = compact) }
    }
  }

  fun setAutoCompleteWhenAllWatched(enabled: Boolean) {
    viewModelScope.launch {
      repository.updateAppConfig { it.copy(autoCompleteWhenAllWatched = enabled) }
    }
  }

  fun updateCustomStatusLabel(status: WatchStatus, customLabel: String) {
    viewModelScope.launch {
      repository.updateAppConfig { current ->
        val map = parseCustomStatusLabels(current.customStatusLabels).toMutableMap()
        val trimmed = customLabel.trim()
        if (trimmed.isEmpty() || trimmed == status.defaultLabel) {
          map.remove(status)
        } else {
          map[status] = trimmed
        }
        current.copy(customStatusLabels = serializeCustomStatusLabels(map))
      }
    }
  }

  fun addRatingCriterion(name: String, weight: Float) {
    viewModelScope.launch { repository.addRatingCriterion(name, weight) }
  }

  fun updateRatingCriterion(criterion: RatingCriterionEntity) {
    viewModelScope.launch { repository.updateRatingCriterion(criterion) }
  }

  fun deleteRatingCriterion(criterion: RatingCriterionEntity) {
    viewModelScope.launch { repository.deleteRatingCriterion(criterion) }
  }

  class Factory(private val repository: AnimeRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      if (modelClass.isAssignableFrom(AnimeViewModel::class.java)) {
        return AnimeViewModel(repository) as T
      }
      throw IllegalArgumentException("Unknown ViewModel class")
    }
  }
}
