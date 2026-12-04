package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.AnimeWithSeasons
import com.example.data.CardTintPresets
import com.example.data.PosterStorage
import com.example.data.RatingCriterionEntity
import com.example.data.RatingScaleMode
import com.example.data.SeasonDraft
import com.example.data.WatchStatus
import com.example.data.formatRatingDisplay
import com.example.data.parseCriteriaScores
import com.example.ui.components.CoverArtPoster
import com.example.ui.components.GlowingProgressBar
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.PlumSurface
import com.example.ui.theme.PlumSurfaceElevated
import com.example.ui.theme.PlumSurfaceHigh
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val SuggestedGenres =
  listOf("Action", "Dark Fantasy", "Shonen", "Seinen", "Thriller", "Sci-Fi", "Isekai", "Romance")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditAnimeDialog(
  initialEntry: AnimeWithSeasons?,
  ratingCriteria: List<RatingCriterionEntity>,
  scaleMode: RatingScaleMode,
  tierLabels: List<String>,
  statusLabelFor: (WatchStatus) -> String,
  onDismiss: () -> Unit,
  onSave: (
    existingId: Long,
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
  ) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var title by remember { mutableStateOf(initialEntry?.anime?.title ?: "") }
  var genreTags by remember { mutableStateOf(initialEntry?.anime?.genreTags ?: "") }
  var selectedStatus by remember {
    mutableStateOf(initialEntry?.watchStatus ?: WatchStatus.WATCHING)
  }
  var selectedTint by remember {
    mutableLongStateOf(initialEntry?.anime?.coverTintHex ?: CardTintPresets.first())
  }
  var coverStyleIndex by remember {
    mutableIntStateOf(initialEntry?.anime?.coverStyleIndex ?: 0)
  }
  var posterUri by remember {
    mutableStateOf(initialEntry?.anime?.posterUri ?: "")
  }
  var showUrlInput by remember { mutableStateOf(false) }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri ->
        if (uri != null) {
          scope.launch {
            val savedPath = PosterStorage.copyUriToInternalStorage(context, uri)
            if (savedPath != null) {
              posterUri = savedPath
            }
          }
        }
      },
    )
  var isPinned by remember { mutableStateOf(initialEntry?.anime?.isPinned ?: false) }
  var notes by remember { mutableStateOf(initialEntry?.anime?.notes ?: "") }

  var isRated by remember {
    mutableStateOf((initialEntry?.anime?.manualRatingNormalized ?: -1f) >= 0f || initialEntry?.anime?.useCriteriaBreakdown == true)
  }
  var manualRating by remember {
    mutableFloatStateOf(
      if ((initialEntry?.anime?.manualRatingNormalized ?: -1f) >= 0f) {
        initialEntry!!.anime.manualRatingNormalized
      } else {
        8.0f
      }
    )
  }
  var useCriteriaBreakdown by remember {
    mutableStateOf(initialEntry?.anime?.useCriteriaBreakdown ?: false)
  }
  val criteriaScores = remember {
    mutableStateMapOf<Long, Float>().apply {
      val existing = parseCriteriaScores(initialEntry?.anime?.criteriaScoresJson ?: "")
      putAll(existing)
      ratingCriteria.filter { it.isEnabled }.forEach { criterion ->
        if (!containsKey(criterion.id)) {
          put(criterion.id, 8.0f)
        }
      }
    }
  }

  var nextKey by remember { mutableLongStateOf(100L) }
  val seasons = remember {
    mutableStateListOf<SeasonDraft>().apply {
      if (initialEntry != null && initialEntry.sortedSeasons.isNotEmpty()) {
        initialEntry.sortedSeasons.forEach { s ->
          add(
            SeasonDraft(
              localKey = nextKey++,
              name = s.name,
              totalEpisodes = s.safeTotalEpisodes.coerceAtLeast(1),
              watchedEpisodes = s.safeWatchedEpisodes,
            )
          )
        }
      } else {
        add(SeasonDraft(localKey = nextKey++, name = "Season 1", totalEpisodes = 12, watchedEpisodes = 0))
      }
    }
  }

  val totalEps = seasons.sumOf { it.totalEpisodes.coerceAtLeast(1) }
  val watchedEps = seasons.sumOf { it.watchedEpisodes.coerceIn(0, it.totalEpisodes.coerceAtLeast(1)) }
  val previewPercent = if (totalEps > 0) ((watchedEps.toFloat() / totalEps) * 100f).roundToInt() else 0

  val enabledCriteria = ratingCriteria.filter { it.isEnabled }
  val computedEffectiveRating =
    if (!isRated) {
      -1f
    } else if (useCriteriaBreakdown && enabledCriteria.isNotEmpty()) {
      var sum = 0f
      var weights = 0f
      enabledCriteria.forEach { c ->
        val score = criteriaScores[c.id] ?: 8.0f
        sum += score * c.weight
        weights += c.weight
      }
      if (weights > 0f) (sum / weights).coerceIn(0f, 10f) else manualRating
    } else {
      manualRating
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize(),
      color = VoidBlack,
    ) {
      Column(
        modifier =
          Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
      ) {
        // Top Header Bar
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(ObsidianBg)
              .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("editor_close_button"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "Close", tint = FrostWhite)
            }
            Text(
              text = if (initialEntry == null) "Add Anime Entry" else "Customize Entry",
              style = MaterialTheme.typography.titleLarge,
              color = FrostWhite,
            )
          }

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
              onClick = { isPinned = !isPinned },
              modifier = Modifier.testTag("editor_pin_button"),
            ) {
              Icon(
                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                contentDescription = "Pin to top",
                tint = if (isPinned) MaterialTheme.colorScheme.primary else MutedLavender,
              )
            }
            Button(
              onClick = {
                if (title.isNotBlank()) {
                  onSave(
                    initialEntry?.anime?.id ?: 0L,
                    title,
                    genreTags,
                    selectedStatus,
                    selectedTint,
                    coverStyleIndex,
                    posterUri,
                    manualRating.takeIf { isRated } ?: -1f,
                    isRated && useCriteriaBreakdown,
                    criteriaScores.toMap(),
                    notes,
                    isPinned,
                    seasons.toList(),
                  )
                }
              },
              enabled = title.isNotBlank(),
              modifier = Modifier.testTag("editor_save_button"),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.primary,
                  contentColor = VoidBlack,
                ),
            ) {
              Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Save", fontWeight = FontWeight.Bold)
            }
          }
        }

        HorizontalDivider(color = PlumBorder.copy(alpha = 0.45f))

        Column(
          modifier =
            Modifier.weight(1f)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
          // Poster Preview + Title + Official Poster Photo Controls
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CoverArtPoster(
              title = title.ifBlank { "Anime" },
              tintHex = selectedTint,
              styleIndex = coverStyleIndex,
              posterUri = posterUri,
              modifier =
                Modifier.size(width = 76.dp, height = 100.dp).clickable {
                  if (posterUri.isBlank()) {
                    coverStyleIndex = (coverStyleIndex + 1) % 6
                  } else {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  }
                },
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Anime / Show Title *") },
                placeholder = { Text("e.g. Solo Leveling, Attack on Titan") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("editor_title_input"),
                colors = darkTextFieldColors(),
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedButton(
                  onClick = {
                    photoPickerLauncher.launch(
                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                  },
                  modifier = Modifier.testTag("pick_poster_photo_button"),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                ) {
                  Icon(
                    Icons.Filled.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text(if (posterUri.isBlank()) "Poster Photo" else "Change")
                }
                TextButton(onClick = { showUrlInput = !showUrlInput }) {
                  Text(if (showUrlInput) "Hide URL" else "Image URL", color = SoftLavender)
                }
                if (posterUri.isNotBlank()) {
                  TextButton(onClick = { posterUri = "" }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }

          if (showUrlInput) {
            OutlinedTextField(
              value = posterUri,
              onValueChange = { posterUri = it },
              label = { Text("Official Poster Image URL") },
              placeholder = { Text("https://...") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("poster_url_input"),
              colors = darkTextFieldColors(),
            )
          }

          // Card Tint Picker
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Poster Accent Tint",
              style = MaterialTheme.typography.labelLarge,
              color = SoftLavender,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              CardTintPresets.forEach { hex ->
                val isSelected = selectedTint == hex
                Box(
                  modifier =
                    Modifier.size(34.dp)
                      .clip(CircleShape)
                      .background(Color(hex))
                      .border(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) FrostWhite else PlumBorder,
                        shape = CircleShape,
                      )
                      .clickable { selectedTint = hex },
                  contentAlignment = Alignment.Center,
                ) {
                  if (isSelected) {
                    Icon(
                      Icons.Filled.Check,
                      contentDescription = "Selected tint",
                      tint = FrostWhite,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }

          // Watch Status Selector
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Watch Status",
              style = MaterialTheme.typography.labelLarge,
              color = SoftLavender,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              WatchStatus.entries.forEach { status ->
                val selected = selectedStatus == status
                FilterChip(
                  selected = selected,
                  onClick = { selectedStatus = status },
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

          // Genres / Tags
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = genreTags,
              onValueChange = { genreTags = it },
              label = { Text("Tags / Genres (comma separated)") },
              placeholder = { Text("Action, Dark Fantasy, Psychological") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              colors = darkTextFieldColors(),
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              SuggestedGenres.forEach { tag ->
                val active =
                  genreTags.split(",").map { it.trim().lowercase() }.contains(tag.lowercase())
                Surface(
                  shape = RoundedCornerShape(99.dp),
                  color =
                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    else PlumSurfaceElevated,
                  border =
                    BorderStroke(
                      1.dp,
                      if (active) MaterialTheme.colorScheme.primary else PlumBorder,
                    ),
                  modifier =
                    Modifier.clickable {
                      val list =
                        genreTags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                      val existingIdx = list.indexOfFirst { it.equals(tag, ignoreCase = true) }
                      if (existingIdx >= 0) {
                        list.removeAt(existingIdx)
                      } else {
                        list.add(tag)
                      }
                      genreTags = list.joinToString(", ")
                    },
                ) {
                  Text(
                    text = if (active) "✓ $tag" else "+ $tag",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active) SoftLavender else MutedLavender,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  )
                }
              }
            }
          }

          // Multi-Season & Episode Builder
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = PlumSurface,
            border = BorderStroke(1.dp, PlumBorder),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = "Seasons & Episodes",
                    style = MaterialTheme.typography.titleMedium,
                    color = FrostWhite,
                  )
                  Text(
                    text = "${seasons.size} Seasons · $watchedEps / $totalEps Eps ($previewPercent%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                OutlinedButton(
                  onClick = {
                    seasons.add(
                      SeasonDraft(
                        localKey = nextKey++,
                        name = "Season ${seasons.size + 1}",
                        totalEpisodes = 12,
                        watchedEpisodes = 0,
                      )
                    )
                  },
                  modifier = Modifier.testTag("add_season_button"),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Season")
                }
              }

              GlowingProgressBar(
                progressFraction = if (totalEps > 0) watchedEps.toFloat() / totalEps else 0f,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
              )

              seasons.forEachIndexed { index, season ->
                SeasonDraftEditorCard(
                  index = index,
                  season = season,
                  canDelete = seasons.size > 1,
                  onUpdate = { updated -> seasons[index] = updated },
                  onDelete = { seasons.removeAt(index) },
                )
              }
            }
          }

          // Personal Rating Section
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = PlumSurface,
            border = BorderStroke(1.dp, PlumBorder),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(
                    text = "Personal Rating",
                    style = MaterialTheme.typography.titleMedium,
                    color = FrostWhite,
                  )
                  Text(
                    text = formatRatingDisplay(computedEffectiveRating, scaleMode, tierLabels),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Switch(
                  checked = isRated,
                  onCheckedChange = { isRated = it },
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
                      text = "Score using my custom criteria",
                      style = MaterialTheme.typography.bodyMedium,
                      color = SoftLavender,
                    )
                    Switch(
                      checked = useCriteriaBreakdown,
                      onCheckedChange = { useCriteriaBreakdown = it },
                    )
                  }
                }

                if (useCriteriaBreakdown && enabledCriteria.isNotEmpty()) {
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
                          color = MaterialTheme.colorScheme.primary,
                        )
                      }
                      Slider(
                        value = valNorm,
                        onValueChange = {
                          criteriaScores[criterion.id] = (it * 10f).roundToInt() / 10f
                        },
                        valueRange = 0f..10f,
                        colors =
                          SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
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
                      Text("Direct Rating", style = MaterialTheme.typography.bodyMedium, color = FrostWhite)
                      Text(
                        text = formatRatingDisplay(manualRating, scaleMode, tierLabels),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                    Slider(
                      value = manualRating,
                      onValueChange = { manualRating = (it * 10f).roundToInt() / 10f },
                      valueRange = 0f..10f,
                      colors =
                        SliderDefaults.colors(
                          thumbColor = MaterialTheme.colorScheme.primary,
                          activeTrackColor = MaterialTheme.colorScheme.primary,
                          inactiveTrackColor = PlumSurfaceHigh,
                        ),
                    )
                  }
                }
              }
            }
          }

          // Notes
          OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Personal Notes / Review") },
            placeholder = { Text("Favorite arc, watch order, thoughts...") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
            colors = darkTextFieldColors(),
          )

          Spacer(Modifier.height(24.dp))
        }
      }
    }
  }
}

@Composable
private fun SeasonDraftEditorCard(
  index: Int,
  season: SeasonDraft,
  canDelete: Boolean,
  onUpdate: (SeasonDraft) -> Unit,
  onDelete: () -> Unit,
) {
  var totalText by remember(season.localKey) { mutableStateOf(season.totalEpisodes.toString()) }
  var watchedText by remember(season.localKey) { mutableStateOf(season.watchedEpisodes.toString()) }
  val pct =
    if (season.totalEpisodes > 0) {
      ((season.watchedEpisodes.toFloat() / season.totalEpisodes) * 100f).roundToInt()
    } else 0

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = PlumSurfaceElevated,
    border = BorderStroke(1.dp, PlumBorder.copy(alpha = 0.65f)),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = season.name,
          onValueChange = { onUpdate(season.copy(name = it)) },
          label = { Text("Season ${index + 1} Name") },
          singleLine = true,
          modifier = Modifier.weight(1f),
          colors = darkTextFieldColors(),
        )
        Text(
          text = "$pct%",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        if (canDelete) {
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Filled.DeleteOutline,
              contentDescription = "Remove season",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = watchedText,
          onValueChange = { input ->
            val digits = input.filter { it.isDigit() }
            watchedText = digits
            val parsed = digits.toIntOrNull() ?: 0
            onUpdate(season.copy(watchedEpisodes = parsed.coerceIn(0, season.totalEpisodes.coerceAtLeast(1))))
          },
          label = { Text("Watched Eps") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
          colors = darkTextFieldColors(),
        )
        OutlinedTextField(
          value = totalText,
          onValueChange = { input ->
            val digits = input.filter { it.isDigit() }
            totalText = digits
            val parsed = (digits.toIntOrNull() ?: 1).coerceAtLeast(1)
            val clampedWatched = season.watchedEpisodes.coerceIn(0, parsed)
            watchedText = clampedWatched.toString()
            onUpdate(season.copy(totalEpisodes = parsed, watchedEpisodes = clampedWatched))
          },
          label = { Text("Total Eps") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
          colors = darkTextFieldColors(),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(
          onClick = {
            watchedText = "0"
            onUpdate(season.copy(watchedEpisodes = 0))
          }
        ) {
          Text("0%", color = MutedLavender)
        }
        TextButton(
          onClick = {
            val half = season.totalEpisodes / 2
            watchedText = half.toString()
            onUpdate(season.copy(watchedEpisodes = half))
          }
        ) {
          Text("50%", color = MutedLavender)
        }
        TextButton(
          onClick = {
            val full = season.totalEpisodes.coerceAtLeast(1)
            watchedText = full.toString()
            onUpdate(season.copy(watchedEpisodes = full))
          }
        ) {
          Text("100% Done", color = MaterialTheme.colorScheme.primary)
        }
      }
    }
  }
}

@Composable
fun darkTextFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = PlumBorder,
    focusedTextColor = FrostWhite,
    unfocusedTextColor = FrostWhite,
    focusedLabelColor = SoftLavender,
    unfocusedLabelColor = MutedLavender,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedContainerColor = VoidBlack.copy(alpha = 0.5f),
    unfocusedContainerColor = VoidBlack.copy(alpha = 0.35f),
  )
