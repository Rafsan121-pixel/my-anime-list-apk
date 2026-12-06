package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.data.*
import com.example.ui.components.CoverArtPoster
import com.example.ui.components.GlowingProgressBar
import com.example.ui.theme.*
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val SuggestedGenres =
  listOf("Action", "Dark Fantasy", "Shonen", "Seinen", "Thriller", "Sci-Fi", "Isekai", "Romance")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditAnimeDialog(
  initialEntry: AnimeWithSeasons?,
  initialMediaType: MediaType = MediaType.ANIME,
  initialParentAnimeId: Long? = null,
  availableParentAnimes: List<AnimeWithSeasons> = emptyList(),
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
    mediaType: MediaType,
    parentAnimeId: Long?,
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
  var mediaType by remember {
    mutableStateOf(initialEntry?.mediaType ?: initialMediaType)
  }
  var parentAnimeId by remember {
    mutableStateOf(initialEntry?.anime?.parentAnimeId ?: initialParentAnimeId)
  }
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
    mutableStateOf(
      (initialEntry?.anime?.manualRatingNormalized ?: -1f) >= 0f ||
        initialEntry?.anime?.useCriteriaBreakdown == true
    )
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
              totalEpisodes = s.safeTotalEpisodes,
              watchedEpisodes = s.safeWatchedEpisodes,
              isComingSoon = s.isComingSoon,
              releaseNote = s.releaseNote,
            )
          )
        }
      } else if (initialMediaType == MediaType.MOVIE) {
        add(SeasonDraft(localKey = nextKey++, name = "Movie", totalEpisodes = 1, watchedEpisodes = 0))
      } else {
        add(SeasonDraft(localKey = nextKey++, name = "Season 1", totalEpisodes = 12, watchedEpisodes = 0))
      }
    }
  }

  val releasedSeasons = seasons.filter { !it.isComingSoon }
  val comingSoonCount = seasons.count { it.isComingSoon }
  val totalEps = releasedSeasons.sumOf { it.totalEpisodes.coerceAtLeast(1) }
  val watchedEps =
    releasedSeasons.sumOf { it.watchedEpisodes.coerceIn(0, it.totalEpisodes.coerceAtLeast(1)) }
  val previewPercent = if (totalEps > 0) ((watchedEps.toFloat() / totalEps) * 100f).roundToInt() else 0

  val enabledCriteria = ratingCriteria.filter { it.isEnabled }
  val computedEffectiveRating =
    if (!isRated) -1f
    else if (useCriteriaBreakdown && enabledCriteria.isNotEmpty()) {
      var sum = 0f
      var weights = 0f
      enabledCriteria.forEach { c ->
        val score = criteriaScores[c.id] ?: 8.0f
        sum += score * c.weight
        weights += c.weight
      }
      if (weights > 0f) (sum / weights).coerceIn(0f, 10f) else manualRating
    } else manualRating

  val selectableParents =
    remember(availableParentAnimes, initialEntry) {
      availableParentAnimes.filter { !it.isMovie && it.anime.id != initialEntry?.anime?.id }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(modifier = Modifier.fillMaxSize(), color = VoidBlack) {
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
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("editor_close_button")) {
              Icon(Icons.Filled.Close, contentDescription = "Close", tint = FrostWhite)
            }
            Text(
              text =
                if (initialEntry == null) {
                  if (mediaType == MediaType.MOVIE) "Add Anime Movie" else "Add Anime Entry"
                } else {
                  "Customize Entry"
                },
              style = MaterialTheme.typography.titleLarge,
              color = FrostWhite,
            )
          }

          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = { isPinned = !isPinned }, modifier = Modifier.testTag("editor_pin_button")) {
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
                    mediaType,
                    if (mediaType == MediaType.MOVIE) parentAnimeId else null,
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
          // Media Type Selector (Anime Series vs Movie)
          val accent = MaterialTheme.colorScheme.primary
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "Entry Type", style = MaterialTheme.typography.labelLarge, color = SoftLavender)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              MediaType.entries.forEach { type ->
                val selected = mediaType == type
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (selected) accent.copy(alpha = 0.2f) else PlumSurface,
                  border = BorderStroke(1.dp, if (selected) accent else PlumBorder),
                  modifier =
                    Modifier.weight(1f)
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(12.dp))
                      .clickable {
                        mediaType = type
                        if (initialEntry == null && seasons.size == 1) {
                          val first = seasons[0]
                          if (type == MediaType.MOVIE && first.name == "Season 1" && first.totalEpisodes == 12) {
                            seasons[0] = first.copy(name = "Movie", totalEpisodes = 1)
                          } else if (type == MediaType.ANIME && first.name == "Movie" && first.totalEpisodes == 1) {
                            seasons[0] = first.copy(name = "Season 1", totalEpisodes = 12)
                          }
                        }
                      }
                      .testTag("media_type_${type.name.lowercase()}"),
                ) {
                  Row(
                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = if (type == MediaType.MOVIE) Icons.Filled.LocalMovies else Icons.Filled.Movie,
                      contentDescription = null,
                      tint = if (selected) accent else MutedLavender,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = type.label,
                      style = MaterialTheme.typography.labelLarge,
                      color = if (selected) accent else MutedLavender,
                    )
                  }
                }
              }
            }
          }

          // Link Movie to Parent Anime Series
          if (mediaType == MediaType.MOVIE) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = PlumSurface,
              border = BorderStroke(1.dp, PlumBorder),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = "Link to Parent Anime Series",
                  style = MaterialTheme.typography.labelLarge,
                  color = SoftLavender,
                )
                if (selectableParents.isEmpty()) {
                  Text(
                    text = "Add an Anime Series first if you want to link this movie to a series.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedLavender,
                  )
                } else {
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    FilterChip(
                      selected = parentAnimeId == null,
                      onClick = { parentAnimeId = null },
                      label = { Text("Standalone Movie") },
                      colors =
                        FilterChipDefaults.filterChipColors(
                          selectedContainerColor = accent.copy(alpha = 0.2f),
                          selectedLabelColor = accent,
                          containerColor = PlumSurfaceElevated,
                          labelColor = MutedLavender,
                        ),
                      border =
                        FilterChipDefaults.filterChipBorder(
                          enabled = true,
                          selected = parentAnimeId == null,
                          borderColor = PlumBorder,
                          selectedBorderColor = accent,
                        ),
                    )
                    selectableParents.forEach { parent ->
                      val isSelected = parentAnimeId == parent.anime.id
                      FilterChip(
                        selected = isSelected,
                        onClick = { parentAnimeId = parent.anime.id },
                        label = { Text(parent.anime.title) },
                        colors =
                          FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent,
                            containerColor = PlumSurfaceElevated,
                            labelColor = MutedLavender,
                          ),
                        border =
                          FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = PlumBorder,
                            selectedBorderColor = accent,
                          ),
                      )
                    }
                  }
                }
              }
            }
          }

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
                label = { Text(if (mediaType == MediaType.MOVIE) "Movie Title *" else "Anime / Show Title *") },
                placeholder = {
                  Text(
                    if (mediaType == MediaType.MOVIE) "e.g. Mugen Train, The Last Attack"
                    else "e.g. Solo Leveling, Attack on Titan"
                  )
                },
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
                  border = BorderStroke(1.dp, accent),
                ) {
                  Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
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
            Text(text = "Poster Accent Tint", style = MaterialTheme.typography.labelLarge, color = SoftLavender)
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
                    Icon(Icons.Filled.Check, contentDescription = "Selected tint", tint = FrostWhite, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }

          // Watch Status Selector (includes Coming Soon)
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "Watch Status", style = MaterialTheme.typography.labelLarge, color = SoftLavender)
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
                  color = if (active) accent.copy(alpha = 0.22f) else PlumSurfaceElevated,
                  border = BorderStroke(1.dp, if (active) accent else PlumBorder),
                  modifier =
                    Modifier.clickable {
                      val list =
                        genreTags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
                      val existingIdx = list.indexOfFirst { it.equals(tag, ignoreCase = true) }
                      if (existingIdx >= 0) list.removeAt(existingIdx) else list.add(tag)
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

          // Multi-Season & Coming Soon Builder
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
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = if (mediaType == MediaType.MOVIE) "Parts / Releases" else "Seasons & Episodes",
                    style = MaterialTheme.typography.titleMedium,
                    color = FrostWhite,
                  )
                  val comingText = if (comingSoonCount > 0) " · $comingSoonCount Coming Soon" else ""
                  Text(
                    text = "${seasons.size} Entries · $watchedEps / $totalEps Eps ($previewPercent%)$comingText",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                  )
                }
                OutlinedButton(
                  onClick = {
                    seasons.add(
                      SeasonDraft(
                        localKey = nextKey++,
                        name = if (mediaType == MediaType.MOVIE) "Part ${seasons.size + 1}" else "Season ${seasons.size + 1}",
                        totalEpisodes = if (mediaType == MediaType.MOVIE) 1 else 12,
                        watchedEpisodes = 0,
                      )
                    )
                  },
                  modifier = Modifier.testTag("add_season_button"),
                  border = BorderStroke(1.dp, accent),
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(if (mediaType == MediaType.MOVIE) "Part" else "Season")
                }
              }

              GlowingProgressBar(
                progressFraction = if (totalEps > 0) watchedEps.toFloat() / totalEps else 0f,
                accentColor = accent,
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
                  Text(text = "Personal Rating", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                  Text(
                    text = formatRatingDisplay(computedEffectiveRating, scaleMode, tierLabels),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                  )
                }
                Switch(checked = isRated, onCheckedChange = { isRated = it })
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
                    Switch(checked = useCriteriaBreakdown, onCheckedChange = { useCriteriaBreakdown = it })
                  }
                }

                if (useCriteriaBreakdown && enabledCriteria.isNotEmpty()) {
                  enabledCriteria.forEach { criterion ->
                    val valNorm = criteriaScores[criterion.id] ?: 8.0f
                    Column {
                      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
                        onValueChange = { criteriaScores[criterion.id] = (it * 10f).roundToInt() / 10f },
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
                      Text("Direct Rating", style = MaterialTheme.typography.bodyMedium, color = FrostWhite)
                      Text(
                        text = formatRatingDisplay(manualRating, scaleMode, tierLabels),
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                      )
                    }
                    Slider(
                      value = manualRating,
                      onValueChange = { manualRating = (it * 10f).roundToInt() / 10f },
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
    if (!season.isComingSoon && season.totalEpisodes > 0) {
      ((season.watchedEpisodes.toFloat() / season.totalEpisodes) * 100f).roundToInt()
    } else 0

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = PlumSurfaceElevated,
    border =
      BorderStroke(
        1.dp,
        if (season.isComingSoon) NeonMagenta.copy(alpha = 0.6f) else PlumBorder.copy(alpha = 0.65f),
      ),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
          text = if (season.isComingSoon) "SOON" else "$pct%",
          style = MaterialTheme.typography.labelMedium,
          color = if (season.isComingSoon) NeonMagenta else MaterialTheme.colorScheme.primary,
        )
        if (canDelete) {
          IconButton(onClick = onDelete) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove season", tint = MaterialTheme.colorScheme.error)
          }
        }
      }

      // Coming Soon Toggle
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Coming Soon (not released yet)",
          style = MaterialTheme.typography.bodySmall,
          color = if (season.isComingSoon) NeonMagenta else SoftLavender,
        )
        Switch(
          checked = season.isComingSoon,
          onCheckedChange = { comingSoon ->
            if (comingSoon) {
              watchedText = "0"
              onUpdate(season.copy(isComingSoon = true, watchedEpisodes = 0))
            } else {
              val nextTot = if (season.totalEpisodes <= 0) 12 else season.totalEpisodes
              totalText = nextTot.toString()
              onUpdate(season.copy(isComingSoon = false, totalEpisodes = nextTot))
            }
          },
        )
      }

      if (season.isComingSoon) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = season.releaseNote,
            onValueChange = { onUpdate(season.copy(releaseNote = it)) },
            label = { Text("Release Window / Note") },
            placeholder = { Text("e.g. 2027, Spring 2026, TBA") },
            singleLine = true,
            modifier = Modifier.weight(1.4f),
            colors = darkTextFieldColors(),
          )
          OutlinedTextField(
            value = totalText,
            onValueChange = { input ->
              val digits = input.filter { it.isDigit() }
              totalText = digits
              val parsed = (digits.toIntOrNull() ?: 0).coerceAtLeast(0)
              onUpdate(season.copy(totalEpisodes = parsed))
            },
            label = { Text("Est. Eps") },
            placeholder = { Text("0 = TBA") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(0.8f),
            colors = darkTextFieldColors(),
          )
        }
      } else {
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

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = { watchedText = "0"; onUpdate(season.copy(watchedEpisodes = 0)) }) {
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
