package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.components.CoverArtPoster
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.RatingChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.*
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimeDetailScreen(
  entry: AnimeWithSeasons,
  parentAnime: AnimeWithSeasons?,
  linkedMovies: List<AnimeWithSeasons>,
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
  onMarkSeasonReleased: (Long) -> Unit,
  onSaveRating: (Float, Boolean, Map<Long, Float>) -> Unit,
  onUpdatePoster: (String) -> Unit,
  onOpenEntry: (Long) -> Unit,
  onAddLinkedMovie: () -> Unit,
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
            if (savedPath != null) onUpdatePoster(savedPath)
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
              IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = FrostWhite)
              }
              Surface(
                shape = RoundedCornerShape(99.dp),
                color = PlumSurfaceElevated,
                border = BorderStroke(1.dp, PlumBorder),
              ) {
                Text(
                  text = entry.mediaType.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = SoftLavender,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
              }
              Row {
                IconButton(onClick = onTogglePin, modifier = Modifier.testTag("detail_pin_button")) {
                  Icon(
                    imageVector = if (entry.anime.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = "Pin",
                    tint = if (entry.anime.isPinned) accent else MutedLavender,
                  )
                }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("detail_edit_button")) {
                  Icon(Icons.Filled.Edit, contentDescription = "Edit entry", tint = FrostWhite)
                }
                IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("detail_delete_button")) {
                  Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error)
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
                Text(text = entry.anime.title, style = MaterialTheme.typography.headlineMedium, color = FrostWhite)
                if (entry.tagsList.isNotEmpty()) {
                  Text(text = entry.tagsList.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = SoftLavender)
                }
                Text(
                  text = "Score: ${formatRatingDisplay(effectiveRating, scaleMode, tierLabels)}",
                  style = MaterialTheme.typography.labelLarge,
                  color = accent,
                )
              }
            }

            // Quick Watch Status Picker (includes Coming Soon)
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

      // Movie -> Linked Parent Anime Card
      if (entry.isMovie) {
        item(key = "parent_anime_link_card") {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            color = PlumSurface,
            border = BorderStroke(1.dp, PlumBorder),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text("Parent Anime Series", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
              if (parentAnime != null) {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = PlumSurfaceElevated,
                  border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { onOpenEntry(parentAnime.anime.id) }
                      .testTag("linked_parent_anime_card"),
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    CoverArtPoster(
                      title = parentAnime.anime.title,
                      tintHex = parentAnime.anime.coverTintHex,
                      styleIndex = parentAnime.anime.coverStyleIndex,
                      posterUri = parentAnime.anime.posterUri,
                      modifier = Modifier.size(width = 44.dp, height = 58.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                      Text(
                        text = parentAnime.anime.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = FrostWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      StatusPill(
                        status = parentAnime.watchStatus,
                        label = statusLabelFor(parentAnime.watchStatus),
                      )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = "Open parent anime", tint = accent)
                  }
                }
              } else {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Standalone movie (not linked to a series)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedLavender,
                    modifier = Modifier.weight(1f),
                  )
                  TextButton(onClick = onEdit) { Text("Link Series", color = accent) }
                }
              }
            }
          }
        }
      } else {
        // Anime Series -> Linked Movies Section
        item(key = "linked_movies_card") {
          Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(18.dp),
            color = PlumSurface,
            border = BorderStroke(1.dp, PlumBorder),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Linked Movies (${linkedMovies.size})",
                  style = MaterialTheme.typography.titleMedium,
                  color = FrostWhite,
                )
                OutlinedButton(
                  onClick = onAddLinkedMovie,
                  modifier = Modifier.testTag("add_linked_movie_button"),
                  border = BorderStroke(1.dp, accent),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Add Movie")
                }
              }

              if (linkedMovies.isEmpty()) {
                Text(
                  text = "No movies linked to this anime yet. Add a spin-off or theatrical film here.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MutedLavender,
                )
              } else {
                linkedMovies.forEach { movie ->
                  val movieScore = movie.effectiveRatingNormalized(ratingCriteria)
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PlumSurfaceElevated,
                    border = BorderStroke(1.dp, PlumBorder.copy(alpha = 0.7f)),
                    modifier =
                      Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenEntry(movie.anime.id) }
                        .testTag("linked_movie_item_${movie.anime.id}"),
                  ) {
                    Row(
                      modifier = Modifier.padding(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      CoverArtPoster(
                        title = movie.anime.title,
                        tintHex = movie.anime.coverTintHex,
                        styleIndex = movie.anime.coverStyleIndex,
                        posterUri = movie.anime.posterUri,
                        modifier = Modifier.size(width = 42.dp, height = 54.dp),
                      )
                      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                          text = movie.anime.title,
                          style = MaterialTheme.typography.titleSmall,
                          color = FrostWhite,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        StatusPill(status = movie.watchStatus, label = statusLabelFor(movie.watchStatus))
                      }
                      RatingChip(
                        ratingText = formatShortRating(movieScore, scaleMode, tierLabels),
                        isRated = movieScore >= 0f,
                        accentColor = accent,
                      )
                      Icon(Icons.Filled.ChevronRight, contentDescription = "Open movie", tint = MutedLavender)
                    }
                  }
                }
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
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("Overall Watch Progress", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                val unit = if (entry.isMovie) "Parts" else "Seasons"
                Text(
                  text = "${entry.completedSeasons} of ${entry.totalSeasons} $unit Completed",
                  style = MaterialTheme.typography.bodySmall,
                  color = MutedLavender,
                )
              }
              Text(text = "$pct%", style = MaterialTheme.typography.headlineMedium, color = accent)
            }
            GlowingProgressBar(
              progressFraction = entry.completionPercent / 100f,
              accentColor = accent,
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text = "${entry.watchedEpisodes} / ${entry.totalEpisodes} released episodes watched",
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
            text = if (entry.isMovie) "Movie Parts & Releases" else "Seasons & Episode Breakdown",
            style = MaterialTheme.typography.titleLarge,
            color = FrostWhite,
          )
          TextButton(onClick = onEdit) { Text("Edit", color = accent) }
        }
      }

      // Per-Season Cards (with Coming Soon support)
      items(items = entry.sortedSeasons, key = { it.id }) { season ->
        val seasonPct = season.completionPercent.roundToInt()
        Surface(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          shape = RoundedCornerShape(16.dp),
          color = PlumSurfaceElevated,
          border =
            BorderStroke(
              1.dp,
              when {
                season.isComingSoon -> NeonMagenta.copy(alpha = 0.65f)
                season.isCompleted -> NeonEmerald.copy(alpha = 0.5f)
                else -> PlumBorder
              },
            ),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(text = season.name, style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                  if (season.isComingSoon) {
                    Surface(
                      shape = RoundedCornerShape(99.dp),
                      color = NeonMagenta.copy(alpha = 0.16f),
                      border = BorderStroke(1.dp, NeonMagenta.copy(alpha = 0.6f)),
                    ) {
                      Text(
                        text = "Coming Soon",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonMagenta,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
                if (season.isComingSoon) {
                  val releaseInfo =
                    buildString {
                      if (season.releaseNote.isNotBlank()) append("Release: ${season.releaseNote}")
                      else append("Release: TBA")
                      if (season.safeTotalEpisodes > 0) append(" · Est. ${season.safeTotalEpisodes} Eps")
                    }
                  Text(text = releaseInfo, style = MaterialTheme.typography.labelMedium, color = SoftLavender)
                } else {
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
              }

              if (season.isComingSoon) {
                OutlinedButton(
                  onClick = { onMarkSeasonReleased(season.id) },
                  modifier = Modifier.testTag("season_released_now_${season.id}"),
                  border = BorderStroke(1.dp, NeonMagenta),
                ) {
                  Text("Released Now", color = NeonMagenta, style = MaterialTheme.typography.labelSmall)
                }
              } else {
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
                      val target = if (season.isCompleted) 0 else season.safeTotalEpisodes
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
            }

            if (!season.isComingSoon) {
              GlowingProgressBar(
                progressFraction = season.completionPercent / 100f,
                accentColor = if (season.isCompleted) NeonEmerald else accent,
                modifier = Modifier.fillMaxWidth(),
              )
            }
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
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                  onSaveRating(if (checked) directRating else -1f, checked && useCriteria, criteriaScores.toMap())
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
                  Text("Score by custom criteria", style = MaterialTheme.typography.bodyMedium, color = SoftLavender)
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
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("${criterion.name} (${criterion.weight}x)", style = MaterialTheme.typography.bodyMedium, color = FrostWhite)
                      Text(
                        text = formatRatingDisplay(valNorm, scaleMode, tierLabels),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                      )
                    }
                    Slider(
                      value = valNorm,
                      onValueChange = { criteriaScores[criterion.id] = (it * 10f).roundToInt() / 10f },
                      onValueChangeFinished = { onSaveRating(directRating, true, criteriaScores.toMap()) },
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
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
                    onValueChangeFinished = { onSaveRating(directRating, false, criteriaScores.toMap()) },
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
        ) { Text("Apply", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { editingSeason = null }) { Text("Cancel", color = MutedLavender) }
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
      text = { Text("This deletes the entry and all of its season progress from your list.") },
      confirmButton = {
        Button(
          onClick = { showDeleteConfirm = false; onDelete() },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = VoidBlack),
        ) { Text("Delete", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = MutedLavender) }
      },
    )
  }
}
