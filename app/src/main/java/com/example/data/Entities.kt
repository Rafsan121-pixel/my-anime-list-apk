package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "anime_entries")
data class AnimeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val genreTags: String = "",
  val status: String = WatchStatus.WATCHING.name,
  val coverTintHex: Long = 0xFF7B2CBF,
  val coverStyleIndex: Int = 0,
  val posterUri: String = "",
  val manualRatingNormalized: Float = -1f,
  val useCriteriaBreakdown: Boolean = false,
  val criteriaScoresJson: String = "",
  val notes: String = "",
  val isPinned: Boolean = false,
  val customOrder: Int = 0,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "season_entries",
  foreignKeys =
    [
      ForeignKey(
        entity = AnimeEntity::class,
        parentColumns = ["id"],
        childColumns = ["animeId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index(value = ["animeId"])],
)
data class SeasonEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val animeId: Long,
  val seasonNumber: Int,
  val name: String,
  val totalEpisodes: Int,
  val watchedEpisodes: Int,
) {
  val safeTotalEpisodes: Int
    get() = totalEpisodes.coerceAtLeast(0)

  val safeWatchedEpisodes: Int
    get() = watchedEpisodes.coerceIn(0, safeTotalEpisodes)

  val completionPercent: Float
    get() =
      if (safeTotalEpisodes > 0) {
        ((safeWatchedEpisodes.toFloat() / safeTotalEpisodes) * 100f).coerceIn(0f, 100f)
      } else {
        0f
      }

  val isCompleted: Boolean
    get() = safeTotalEpisodes > 0 && safeWatchedEpisodes >= safeTotalEpisodes
}

@Entity(tableName = "rating_criteria")
data class RatingCriterionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val weight: Float = 1f,
  val isEnabled: Boolean = true,
  val sortOrder: Int = 0,
)

@Entity(tableName = "app_config")
data class AppConfigEntity(
  @PrimaryKey val id: Int = 1,
  val collectionTitle: String = "My Anime List",
  val collectionSubtitle: String = "Black & Purple Anime Tracker",
  val ratingScaleMode: String = RatingScaleMode.TEN_POINT.name,
  val tierLabels: String = "S+,S,A,B,C,D",
  val accentColorHex: Long = 0xFFB366FF,
  val compactCards: Boolean = false,
  val autoCompleteWhenAllWatched: Boolean = true,
  val activeSortOption: String = SortOption.CUSTOM_ORDER.name,
  val customStatusLabels: String = "",
)

data class AnimeWithSeasons(
  @Embedded val anime: AnimeEntity,
  @Relation(parentColumn = "id", entityColumn = "animeId") val seasons: List<SeasonEntity>,
) {
  val sortedSeasons: List<SeasonEntity>
    get() = seasons.sortedBy { it.seasonNumber }

  val totalSeasons: Int
    get() = seasons.size

  val completedSeasons: Int
    get() = seasons.count { it.isCompleted }

  val totalEpisodes: Int
    get() = seasons.sumOf { it.safeTotalEpisodes }

  val watchedEpisodes: Int
    get() = seasons.sumOf { it.safeWatchedEpisodes }

  val completionPercent: Float
    get() =
      if (totalEpisodes > 0) {
        ((watchedEpisodes.toFloat() / totalEpisodes) * 100f).coerceIn(0f, 100f)
      } else {
        0f
      }

  val watchStatus: WatchStatus
    get() = WatchStatus.fromName(anime.status)

  val tagsList: List<String>
    get() = anime.genreTags.split(",").map { it.trim() }.filter { it.isNotEmpty() }

  fun effectiveRatingNormalized(criteria: List<RatingCriterionEntity>): Float {
    if (!anime.useCriteriaBreakdown) return anime.manualRatingNormalized
    val enabled = criteria.filter { it.isEnabled }
    if (enabled.isEmpty()) return anime.manualRatingNormalized
    val scoreMap = parseCriteriaScores(anime.criteriaScoresJson)
    var weightedSum = 0f
    var totalWeight = 0f
    enabled.forEach { criterion ->
      val value = scoreMap[criterion.id]
      if (value != null) {
        val w = criterion.weight.coerceAtLeast(0.5f)
        weightedSum += value * w
        totalWeight += w
      }
    }
    return if (totalWeight > 0f) (weightedSum / totalWeight).coerceIn(0f, 10f) else anime.manualRatingNormalized
  }
}
