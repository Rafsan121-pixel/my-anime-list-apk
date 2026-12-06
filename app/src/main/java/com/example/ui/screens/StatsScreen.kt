package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.WatchStatus
import com.example.data.formatRatingDisplay
import com.example.data.formatShortRating
import com.example.data.parseTierLabels
import com.example.ui.MainUiState
import com.example.ui.components.CoverArtPoster
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.RatingChip
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.PlumSurface
import com.example.ui.theme.PlumSurfaceElevated
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

@Composable
fun StatsScreen(
  uiState: MainUiState,
  onAnimeClick: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = MaterialTheme.colorScheme.primary
  val tierLabels = remember(uiState.config.tierLabels) { parseTierLabels(uiState.config.tierLabels) }

  val totalSeasons = uiState.allEntries.sumOf { it.totalSeasons }
  val completedSeasons = uiState.allEntries.sumOf { it.completedSeasons }
  val topRated =
    remember(uiState.allEntries, uiState.ratingCriteria) {
      uiState.allEntries
        .map { it to it.effectiveRatingNormalized(uiState.ratingCriteria) }
        .filter { it.second >= 0f }
        .sortedByDescending { it.second }
        .take(5)
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "stats_header") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Watchlist Telemetry",
            style = MaterialTheme.typography.headlineMedium,
            color = FrostWhite,
          )
          Text(
            text = "Live completion across all seasons, episodes & personal scores",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedLavender,
          )
        }
      }

      // Completion Gauge Card
      item(key = "gauge_card") {
        val pctInt = uiState.overallProgressPercent.roundToInt()
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = PlumSurface,
          border = BorderStroke(1.dp, PlumBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 11.dp.toPx()
                drawArc(
                  color = VoidBlack,
                  startAngle = -90f,
                  sweepAngle = 360f,
                  useCenter = false,
                  style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                  brush = Brush.sweepGradient(listOf(accent.copy(alpha = 0.6f), accent, SoftLavender)),
                  startAngle = -90f,
                  sweepAngle = (uiState.overallProgressPercent / 100f) * 360f,
                  useCenter = false,
                  style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = "$pctInt%",
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = FrostWhite,
                )
                Text(
                  text = "Watched",
                  style = MaterialTheme.typography.labelSmall,
                  color = MutedLavender,
                )
              }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              MetricRow("Anime Series", "${uiState.totalAnimeCount}")
              MetricRow("Anime Movies", "${uiState.totalMovieCount}")
              MetricRow("Coming Soon", "${uiState.comingSoonCount}")
              MetricRow("Episodes", "${uiState.totalEpisodesWatched} / ${uiState.totalEpisodesTracked}")
              MetricRow("Seasons Done", "$completedSeasons / $totalSeasons")
              MetricRow(
                "Avg Rating",
                uiState.averagePersonalRating?.let {
                  formatRatingDisplay(it, uiState.ratingScaleMode, tierLabels)
                } ?: "Unrated",
              )
            }
          }
        }
      }

      // Status Distribution
      item(key = "status_breakdown") {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = PlumSurface,
          border = BorderStroke(1.dp, PlumBorder),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Status Breakdown", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
            val total = uiState.allEntries.size.coerceAtLeast(1)
            WatchStatus.entries.forEach { status ->
              val count = uiState.countForStatus(status, uiState.allEntries)
              val frac = if (uiState.allEntries.isNotEmpty()) count.toFloat() / total else 0f
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = uiState.labelForStatus(status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = status.accentColor,
                  )
                  Text(
                    text = "$count (${(frac * 100f).roundToInt()}%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = SoftLavender,
                  )
                }
                GlowingProgressBar(
                  progressFraction = frac,
                  accentColor = status.accentColor,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
        }
      }

      // Personal Top Ranked
      item(key = "top_ranked_header") {
        Text(
          text = "Your Highest Rated",
          style = MaterialTheme.typography.titleLarge,
          color = FrostWhite,
        )
      }

      if (topRated.isEmpty()) {
        item(key = "no_ratings_yet") {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = PlumSurfaceElevated,
            border = BorderStroke(1.dp, PlumBorder),
          ) {
            Text(
              text = "Rate any anime using your Personal Rating System to build your top ranking here.",
              style = MaterialTheme.typography.bodyMedium,
              color = MutedLavender,
              modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
          }
        }
      } else {
        itemsIndexed(topRated, key = { _, pair -> pair.first.anime.id }) { idx, (entry, score) ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = PlumSurfaceElevated,
            border = BorderStroke(1.dp, PlumBorder.copy(alpha = 0.7f)),
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { onAnimeClick(entry.anime.id) },
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = "#${idx + 1}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
              )
              CoverArtPoster(
                title = entry.anime.title,
                tintHex = entry.anime.coverTintHex,
                styleIndex = entry.anime.coverStyleIndex,
                posterUri = entry.anime.posterUri,
                modifier = Modifier.size(width = 44.dp, height = 56.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = entry.anime.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = FrostWhite,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${entry.totalSeasons} Seasons · ${entry.completionPercent.roundToInt()}% watched",
                  style = MaterialTheme.typography.bodySmall,
                  color = MutedLavender,
                )
              }
              RatingChip(
                ratingText = formatShortRating(score, uiState.ratingScaleMode, tierLabels),
                isRated = true,
                accentColor = accent,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MetricRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = MutedLavender)
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.Bold,
      color = FrostWhite,
    )
  }
}
