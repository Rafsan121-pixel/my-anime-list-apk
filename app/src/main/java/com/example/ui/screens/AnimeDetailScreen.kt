package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AnimeWithSeasons
import com.example.data.PosterStorage
import com.example.data.RatingCriterionEntity
import com.example.data.RatingScaleMode
import com.example.data.SeasonEntity
import com.example.data.WatchStatus
import com.example.data.formatRatingDisplay
import com.example.data.parseCriteriaScores
import com.example.ui.components.CoverArtPoster
import com.example.ui.components.GlowingProgressBar
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.PlumSurface
import com.example.ui.theme.PlumSurfaceElevated
import com.example.ui.theme.PlumSurfaceHigh
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeDetailScreen(
  entry: AnimeWithSeasons,
  ratingCriteria: List<RatingCriterionEntity>,
  scaleMode: RatingScaleMode,
  tierLabels: List<String>,
  statusLabelFor: (WatchStatus) -> String,
  onBack: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onTogglePin: () -> Unit,
  onStatusChange: (WatchStatus) -> Unit,
  onSeasonDelta: (Long, Int) -> Unit,
  onSeasonSetWatched: (Long, Int) -> Unit,
  onSaveRating: (Float, Boolean, Map<Long, Float>) -> Unit,
  onUpdatePoster: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri ->
        if (uri != null) {
          scope.launch {
            val savedPath = PosterStorage.copyUriToInternalStorage(context, uri)
            if (savedPath != null) {
              onUpdatePoster(savedPath)
            }
          }
        }
      },
    )
  val accent = MaterialTheme.colorScheme.primary
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var editingSeason by remember { mutableStateOf<SeasonEntity?>(null) }

  val enabledCriteria = remember(ratingCriteria) { ratingCriteria.filter { it.isEnabled } }
  val initialScores = remember(entry.anime.criteriaScoresJson) { parseCriteriaScores(entry.anime.criteriaScoresJson) }
  var isRated by remember(entry.anime.id, entry.anime.manualRatingNormalized, entry.anime.useCriteriaBreakdown) {
    mutableStateOf(entry.anime.manualRatingNormalized >= 0f || entry.anime.useCriteriaBreakdown)
  }
  var useCriteria by remember(entry.anime.id, entry.anime.useCriteriaBreakdown) {
    mutableStateOf(entry.anime.useCriteriaBreakdown)
  }
  var directRating by remember(entry.anime.id, entry.anime.manualRatingNormalized) {
    mutableFloatStateOf(
      if (entry.anime.manualRatingNormalized >= 0f) entry.anime.manualRatingNormalized else 8.0f
    )
  }
  val criteriaScores = remember(entry.anime.id, entry.anime.criteriaScoresJson, enabledCriteria) {
    mutableStateMapOf<Long, Float>().apply {
      putAll(initialScores)
      enabledCriteria.forEach { c -> if (!containsKey(c.id)) put(c.id, 8.0f) }
    }
  }

  val effectiveRating = entry.effectiveRatingNormalized(ratingCriteria)

  Box(
    modifier = Modifier.fillMaxSize().background(VoidBlack).statusBarsPadding().navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top Action Bar + Header
      item(key = "detail_header") {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .background(
                Brush.verticalGradient(
                  colors =
                    listOf(
                      Color(entry.anime.coverTintHex).copy(alpha = 0.42f),
                      ObsidianBg,
                      VoidBlack,
                    )
                )
              )
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("detail_back_button"),
              ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = FrostWhite)
              }
              Row {
                IconButton(
                  onClick = onTogglePin,
                  modifier = Modifier.testTag("detail_pin_button"),
                ) {
                  Icon(
                    imageVector = if (entry.anime.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = "Pin",
                    tint = if (entry.anime.isPinned) accent else MutedLavender,
                  )
                }
                IconButton(
                  onClick = onEdit,
                  modifier = Modifier.testTag("detail_edit_button"),
                ) {
                  Icon(Icons.Filled.Edit, contentDescription = "Edit anime & seasons", tint = FrostWhite)
                }
                IconButton(
                  onClick = { showDeleteConfirm = true },
                  modifier = Modifier.testTag("detail_delete_button"),
                ) {
                  Icon(
                    Icons.Filled.DeleteOutline,
                    contentDescription = "Delete anime",
                    tint = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier.size(width = 80.dp, height = 104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                      photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    }
                    .testTag("detail_pick_poster_button")
              ) {
                CoverArtPoster(
                  title = entry.anime.title,
                  tintHex = entry.anime.coverTintHex,
                  styleIndex = entry.anime.coverStyleIndex,
                  posterUri = entry.anime.posterUri,
                  modifier = Modifier.fillMaxSize(),
                )
                Box(
                  modifier =
                    Modifier.align(Alignment.BottomEnd)
                      .padding(4.dp)
                      .size(24.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(VoidBlack.copy(alpha = 0.8f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.AddAPhoto,
                    contentDescription = "Change poster photo",
                    tint = SoftLavender,
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = entry.anime.title,
                  style = MaterialTheme.typography.headlineMedium,
                  color = FrostWhite,
                )
                if (entry.tagsList.isNotEmpty()) {
                  Text(
                    text = entry.tagsList.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftLavender,
                  )
                }
                Text(
                  text = "Score: ${formatRatingDisplay(effectiveRating, scaleMode, tierLabels)}",
                  style = MaterialTheme.typography.labelLarge,
                  color = accent,
                )
              }
            }

            // Quick Watch Status Picker
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              WatchStatus.entries.forEach { status ->
                val selected = entry.watchStatus == status
                FilterChip(
                  selected = selected,
                  onClick = { onStatusChange(status) },
                  label = { Text(statusLabelFor(status)) },
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = status.accentColor.copy(alpha = 0.22f),
                      selectedLabelColor = status.accentColor,
                      containerColor = PlumSurface,
                      labelColor = MutedLavender,
                    ),
                  border =
                    FilterChipDefaults.filterChipBorder(
                      enabled = true,
                      selected = selected,
                      borderColor = PlumBorder,
                      selectedBorderColor = status.accentColor,
                    ),
                )
              }
            }
          }
        }
      }

      // Overall Completion Summary
      item(key = "overall_progress") {
        val pct = entry.completionPercent.roundToInt()
        Surface(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          shape = RoundedCornerShape(18.dp),
          color = PlumSurface,
          border = BorderStroke(1.dp, PlumBorder),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("Overall Watch Progress", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                Text(
                  text = "${entry.completedSeasons} of ${entry.totalSeasons} Seasons Completed",
                  style = MaterialTheme.typography.bodySmall,
                  color = MutedLavender,
                )
              }
              Text(
                text = "$pct%",
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
              )
            }
            GlowingProgressBar(
              progressFraction = entry.completionPercent / 100f,
              accentColor = accent,
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text = "${entry.watchedEpisodes} / ${entry.totalEpisodes} total episodes watched",
              style = MaterialTheme.typography.labelMedium,
              color = SoftLavender,
            )
          }
        }
      }

      // Seasons Header
      item(key = "seasons_title") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Seasons & Episode Breakdown",
            style = MaterialTheme.typography.titleLarge,
            color = FrostWhite,
          )
          TextButton(onClick = onEdit) {
            Text("Edit Seasons", color = accent)
          }
        }
      }

      // Per-Season Cards
      items(items = entry.sortedSeasons, key = { it.id }) { season ->
        val seasonPct = season.completionPercent.roundToInt()
        Surface(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          shape = RoundedCornerShape(16.dp),
          color = PlumSurfaceElevated,
          border =
            BorderStroke(
              1.dp,
              if (season.isCompleted) NeonEmerald.copy(alpha = 0.5f) else PlumBorder,
            ),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = season.name,
                  style = MaterialTheme.typography.titleMedium,
                  color = FrostWhite,
                )
                Text(
                  text = "${season.safeWatchedEpisodes} / ${season.safeTotalEpisodes} Episodes · $seasonPct%",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (season.isCompleted) NeonEmerald else SoftLavender,
                  modifier =
                    Modifier.clip(RoundedCornerShape(6.dp))
                      .clickable { editingSeason = season }
                      .padding(vertical = 2.dp),
                )
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = { onSeasonDelta(season.id, -1) },
                  enabled = season.safeWatchedEpisodes > 0,
                  modifier =
                    Modifier.size(48.dp)
                      .background(PlumSurface, RoundedCornerShape(12.dp))
                      .testTag("season_minus_${season.id}"),
                ) {
                  Icon(Icons.Filled.Remove, contentDescription = "Decrease episode", tint = FrostWhite)
                }
                IconButton(
                  onClick = { onSeasonDelta(season.id, +1) },
                  enabled = season.safeWatchedEpisodes < season.safeTotalEpisodes,
                  modifier =
                    Modifier.size(48.dp)
                      .background(accent.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                      .testTag("season_plus_${season.id}"),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = "Increase episode", tint = accent)
                }
                IconButton(
                  onClick = {
                    val target =
                      if (season.isCompleted) 0 else season.safeTotalEpisodes
                    onSeasonSetWatched(season.id, target)
                  },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(
                    Icons.Filled.DoneAll,
                    contentDescription = if (season.isCompleted) "Reset season" else "Complete season",
                    tint = if (season.isCompleted) NeonEmerald else MutedLavender,
                  )
                }
              }
            }

            GlowingProgressBar(
              progressFraction = season.completionPercent / 100f,
              accentColor = if (season.isCompleted) NeonEmerald else accent,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      // Personal Rating Interactive Card
      item(key = "rating_card") {
        Surface(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          shape = RoundedCornerShape(18.dp),
          color = PlumSurface,
          border = BorderStroke(1.dp, PlumBorder),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("My Personal Rating", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                Text(
                  text = formatRatingDisplay(effectiveRating, scaleMode, tierLabels),
                  style = MaterialTheme.typography.labelLarge,
                  color = accent,
                )
              }
              Switch(
                checked = isRated,
                onCheckedChange = { checked ->
                  isRated = checked
                  onSaveRating(
                    if (checked) directRating else -1f,
                    checked && useCriteria,
                    criteriaScores.toMap(),
                  )
                },
              )
            }

            if (isRated) {
              if (enabledCriteria.isNotEmpty()) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Score by custom criteria",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftLavender,
                  )
                  Switch(
                    checked = useCriteria,
                    onCheckedChange = { checked ->
                      useCriteria = checked
                      onSaveRating(directRating, checked, criteriaScores.toMap())
                    },
                  )
                }
              }

              if (useCriteria && enabledCriteria.isNotEmpty()) {
                enabledCriteria.forEach { criterion ->
                  val valNorm = criteriaScores[criterion.id] ?: 8.0f
                  Column {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = "${criterion.name} (${criterion.weight}x)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = FrostWhite,
                      )
                      Text(
                        text = formatRatingDisplay(valNorm, scaleMode, tierLabels),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                      )
                    }
                    Slider(
                      value = valNorm,
                      onValueChange = {
                        criteriaScores[criterion.id] = (it * 10f).roundToInt() / 10f
                      },
                      onValueChangeFinished = {
                        onSaveRating(directRating, true, criteriaScores.toMap())
                      },
                      valueRange = 0f..10f,
                      colors =
                        SliderDefaults.colors(
                          thumbColor = accent,
                          activeTrackColor = accent,
                          inactiveTrackColor = PlumSurfaceHigh,
                        ),
                    )
                  }
                }
              } else {
                Column {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text("Score", style = MaterialTheme.typography.bodyMedium, color = FrostWhite)
                    Text(
                      text = formatRatingDisplay(directRating, scaleMode, tierLabels),
                      style = MaterialTheme.typography.labelMedium,
                      color = accent,
                    )
                  }
                  Slider(
                    value = directRating,
                    onValueChange = { directRating = (it * 10f).roundToInt() / 10f },
                    onValueChangeFinished = {
                      onSaveRating(directRating, false, criteriaScores.toMap())
                    },
                    valueRange = 0f..10f,
                    colors =
                      SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        inactiveTrackColor = PlumSurfaceHigh,
                      ),
                  )
                }
              }
            }
          }
        }
      }

      // Notes Card
      if (entry.anime.notes.isNotBlank()) {
        item(key = "notes_card") {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = PlumSurface,
            border = BorderStroke(1.dp, PlumBorder),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Personal Notes", style = MaterialTheme.typography.titleSmall, color = SoftLavender)
              Text(entry.anime.notes, style = MaterialTheme.typography.bodyLarge, color = FrostWhite)
            }
          }
        }
      }
    }
  }

  // Direct Episode Input Dialog
  editingSeason?.let { season ->
    var episodeInput by remember(season.id) { mutableStateOf(season.safeWatchedEpisodes.toString()) }
    AlertDialog(
      onDismissRequest = { editingSeason = null },
      containerColor = PlumSurfaceElevated,
      titleContentColor = FrostWhite,
      textContentColor = SoftLavender,
      title = { Text("Set Watched Episodes") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("${season.name} (Max ${season.safeTotalEpisodes} episodes)")
          OutlinedTextField(
            value = episodeInput,
            onValueChange = { episodeInput = it.filter { c -> c.isDigit() } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = darkTextFieldColors(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val count = (episodeInput.toIntOrNull() ?: 0).coerceIn(0, season.safeTotalEpisodes)
            onSeasonSetWatched(season.id, count)
            editingSeason = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
        ) {
          Text("Apply", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { editingSeason = null }) {
          Text("Cancel", color = MutedLavender)
        }
      },
    )
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = PlumSurfaceElevated,
      titleContentColor = FrostWhite,
      textContentColor = SoftLavender,
      title = { Text("Remove ${entry.anime.title}?") },
      text = { Text("This deletes the anime and all of its season progress from your list.") },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDelete()
          },
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = VoidBlack,
            ),
        ) {
          Text("Delete", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("Cancel", color = MutedLavender)
        }
      },
    )
  }
}
