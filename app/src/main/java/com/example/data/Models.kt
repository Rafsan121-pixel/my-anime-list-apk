package com.example.data

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonRose
import com.example.ui.theme.NeonSky
import kotlin.math.roundToInt

enum class MediaType(val label: String, val shortLabel: String) {
  ANIME("Anime Series", "Series"),
  MOVIE("Movie", "Movie");

  companion object {
    fun fromName(value: String): MediaType =
      entries.firstOrNull { it.name == value } ?: ANIME
  }
}

enum class WatchStatus(
  val defaultLabel: String,
  val accentColor: Color,
) {
  WATCHING("Watching", ElectricViolet),
  COMPLETED("Completed", NeonEmerald),
  PLAN_TO_WATCH("Plan to Watch", NeonSky),
  COMING_SOON("Coming Soon", NeonMagenta),
  ON_HOLD("On Hold", NeonAmber),
  DROPPED("Dropped", NeonRose);

  companion object {
    fun fromName(value: String): WatchStatus =
      entries.firstOrNull { it.name == value } ?: WATCHING
  }
}

enum class RatingScaleMode(
  val title: String,
  val subtitle: String,
  val maxValueLabel: String,
) {
  TEN_POINT("10-Point", "0.0 to 10.0 decimal", "/ 10"),
  FIVE_STAR("5-Star", "0.5 to 5.0 stars", "★"),
  HUNDRED_POINT("100-Point", "0 to 100 precision", "/ 100"),
  TIER_RANK("Tier Rank", "Custom S+ to D tiers", "Tier");

  companion object {
    fun fromName(value: String): RatingScaleMode =
      entries.firstOrNull { it.name == value } ?: TEN_POINT
  }
}

enum class SortOption(val label: String) {
  CUSTOM_ORDER("My Custom Order"),
  RATING_HIGH("Highest Rated"),
  RATING_LOW("Lowest Rated"),
  PROGRESS_HIGH("Highest Completion %"),
  RECENTLY_UPDATED("Recently Updated"),
  TITLE_AZ("Title A–Z");

  companion object {
    fun fromName(value: String): SortOption =
      entries.firstOrNull { it.name == value } ?: CUSTOM_ORDER
  }
}

data class PurpleThemePreset(
  val name: String,
  val hex: Long,
)

val PurpleAccentPresets =
  listOf(
    PurpleThemePreset("Electric Violet", 0xFFB366FF),
    PurpleThemePreset("Royal Amethyst", 0xFF9D4EDD),
    PurpleThemePreset("Neon Orchid", 0xFFE879F9),
    PurpleThemePreset("Deep Cyber", 0xFF7C3AED),
    PurpleThemePreset("Moonlight Lilac", 0xFFC084FC),
  )

val CardTintPresets =
  listOf(
    0xFF7B2CBF,
    0xFF9D4EDD,
    0xFF5A189A,
    0xFF4C1D95,
    0xFFA21CAF,
    0xFF3B0764,
  )

fun parseTierLabels(raw: String): List<String> {
  val parsed = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
  return if (parsed.size >= 3) parsed else listOf("S+", "S", "A", "B", "C", "D")
}

fun parseCustomStatusLabels(raw: String): Map<WatchStatus, String> {
  if (raw.isBlank()) return emptyMap()
  val result = mutableMapOf<WatchStatus, String>()
  raw.split("|").forEach { entry ->
    val parts = entry.split("=", limit = 2)
    if (parts.size == 2) {
      val status = WatchStatus.entries.firstOrNull { it.name == parts[0] }
      val label = parts[1].trim()
      if (status != null && label.isNotEmpty()) {
        result[status] = label
      }
    }
  }
  return result
}

fun serializeCustomStatusLabels(map: Map<WatchStatus, String>): String =
  map.entries.joinToString("|") { "${it.key.name}=${it.value.replace("|", "").replace("=", "")}" }

fun parseCriteriaScores(raw: String): Map<Long, Float> {
  if (raw.isBlank()) return emptyMap()
  val result = mutableMapOf<Long, Float>()
  raw.split("|").forEach { token ->
    val parts = token.split(":", limit = 2)
    if (parts.size == 2) {
      val id = parts[0].toLongOrNull()
      val score = parts[1].toFloatOrNull()
      if (id != null && score != null) {
        result[id] = score.coerceIn(0f, 10f)
      }
    }
  }
  return result
}

fun serializeCriteriaScores(scores: Map<Long, Float>): String =
  scores.entries.joinToString("|") { "${it.key}:${((it.value * 10f).roundToInt() / 10f)}" }

fun formatRatingDisplay(
  normalizedRating: Float,
  scaleMode: RatingScaleMode,
  tierLabels: List<String>,
): String {
  if (normalizedRating < 0f) return "Unrated"
  val clamped = normalizedRating.coerceIn(0f, 10f)
  return when (scaleMode) {
    RatingScaleMode.TEN_POINT -> String.format("%.1f / 10", clamped)
    RatingScaleMode.FIVE_STAR -> String.format("%.1f ★", clamped / 2f)
    RatingScaleMode.HUNDRED_POINT -> "${(clamped * 10f).roundToInt()} / 100"
    RatingScaleMode.TIER_RANK -> {
      val tiers = tierLabels.ifEmpty { listOf("S+", "S", "A", "B", "C", "D") }
      val fraction = (1f - (clamped / 10f)).coerceIn(0f, 0.999f)
      val index = (fraction * tiers.size).toInt().coerceIn(0, tiers.lastIndex)
      tiers[index]
    }
  }
}

fun formatShortRating(
  normalizedRating: Float,
  scaleMode: RatingScaleMode,
  tierLabels: List<String>,
): String {
  if (normalizedRating < 0f) return "—"
  val clamped = normalizedRating.coerceIn(0f, 10f)
  return when (scaleMode) {
    RatingScaleMode.TEN_POINT -> String.format("%.1f", clamped)
    RatingScaleMode.FIVE_STAR -> String.format("%.1f★", clamped / 2f)
    RatingScaleMode.HUNDRED_POINT -> "${(clamped * 10f).roundToInt()}"
    RatingScaleMode.TIER_RANK -> {
      val tiers = tierLabels.ifEmpty { listOf("S+", "S", "A", "B", "C", "D") }
      val fraction = (1f - (clamped / 10f)).coerceIn(0f, 0.999f)
      val index = (fraction * tiers.size).toInt().coerceIn(0, tiers.lastIndex)
      tiers[index]
    }
  }
}
