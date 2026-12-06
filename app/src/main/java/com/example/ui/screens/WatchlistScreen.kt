package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.*
import com.example.ui.MainUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlin.math.roundToInt

@Composable
fun WatchlistScreen(
  uiState: MainUiState,
  showMoviesOnly: Boolean = false,
  onSearchChange: (String) -> Unit,
  onStatusFilterChange: (WatchStatus?) -> Unit,
  onTagFilterChange: (String?) -> Unit,
  onSortOptionChange: (SortOption) -> Unit,
  onAnimeClick: (Long) -> Unit,
  onIncrementEp: (AnimeWithSeasons) -> Unit,
  onDecrementEp: (AnimeWithSeasons) -> Unit,
  onMoveUp: (Long) -> Unit,
  onMoveDown: (Long) -> Unit,
  onOpenAddDialog: () -> Unit,
  onOpenPhoneClone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tierLabels = remember(uiState.config.tierLabels) { parseTierLabels(uiState.config.tierLabels) }
  var sortMenuExpanded by remember { mutableStateOf(false) }

  val baseEntries = if (showMoviesOnly) uiState.movieEntries else uiState.animeSeriesEntries
  val visibleEntries = if (showMoviesOnly) uiState.filteredMovieEntries else uiState.filteredAnimeEntries

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Hero Banner Header
      item(key = "hero_header") {
        Box(modifier = Modifier.fillMaxWidth().height(196.dp)) {
          Image(
            painter = painterResource(id = R.drawable.img_hero_banner_1796352837365),
            contentDescription = "Dark purple horizon banner",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        VoidBlack.copy(alpha = 0.25f),
                        VoidBlack.copy(alpha = 0.65f),
                        VoidBlack,
                      )
                  )
                )
          )

          // Top-right Phone Clone quick trigger
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = PlumSurface.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            modifier =
              Modifier.align(Alignment.TopEnd)
                .padding(14.dp)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenPhoneClone)
                .testTag("hero_phone_clone_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.QrCode2,
                contentDescription = "Phone Clone QR Transfer",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Clone",
                style = MaterialTheme.typography.labelSmall,
                color = FrostWhite,
              )
            }
          }

          Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Bottom,
          ) {
            Text(
              text = if (showMoviesOnly) "Anime Movies" else uiState.config.collectionTitle,
              style = MaterialTheme.typography.displaySmall,
              color = FrostWhite,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (showMoviesOnly) "Standalone films & movies linked to your anime series"
                else uiState.config.collectionSubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = SoftLavender.copy(alpha = 0.85f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              HeroStatPill(
                label = if (showMoviesOnly) "Movies" else "Series",
                value = baseEntries.size.toString(),
                modifier = Modifier.weight(1f),
              )
              HeroStatPill(
                label = if (showMoviesOnly) "Linked" else "Movies",
                value =
                  if (showMoviesOnly) {
                    baseEntries.count { it.anime.parentAnimeId != null }.toString()
                  } else {
                    uiState.totalMovieCount.toString()
                  },
                modifier = Modifier.weight(1f),
              )
              HeroStatPill(
                label = "Coming Soon",
                value = baseEntries.count { it.hasComingSoon }.toString(),
                modifier = Modifier.weight(1f),
              )
              HeroStatPill(
                label = "Avg Score",
                value =
                  uiState.averagePersonalRating?.let {
                    formatShortRating(it, uiState.ratingScaleMode, tierLabels)
                  } ?: "—",
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      // Search & Sort Row
      item(key = "search_and_sort") {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
              Text(
                if (showMoviesOnly) "Search movies or linked anime..."
                else "Search anime, tags, notes..."
              )
            },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MutedLavender) },
            trailingIcon = {
              if (uiState.searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Clear search", tint = MutedLavender)
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("watchlist_search_input"),
            colors = darkTextFieldColors(),
          )

          Box {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = PlumSurfaceElevated,
              border = BorderStroke(1.dp, PlumBorder),
              modifier =
                Modifier.height(54.dp)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { sortMenuExpanded = true }
                  .testTag("sort_menu_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.AutoMirrored.Filled.Sort,
                  contentDescription = "Sort options",
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(text = "Sort", style = MaterialTheme.typography.labelLarge, color = FrostWhite)
              }
            }

            DropdownMenu(
              expanded = sortMenuExpanded,
              onDismissRequest = { sortMenuExpanded = false },
              modifier = Modifier.background(PlumSurfaceElevated),
            ) {
              SortOption.entries.forEach { option ->
                val selected = uiState.sortOption == option
                DropdownMenuItem(
                  text = {
                    Text(
                      text = option.label,
                      color = if (selected) MaterialTheme.colorScheme.primary else FrostWhite,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                  },
                  trailingIcon = {
                    if (selected) {
                      Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                  },
                  onClick = {
                    sortMenuExpanded = false
                    onSortOptionChange(option)
                  },
                )
              }
            }
          }
        }
      }

      // Status Filter Chips (including Coming Soon)
      item(key = "status_filters") {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val allSelected = uiState.selectedStatusFilter == null
          FilterChip(
            selected = allSelected,
            onClick = { onStatusFilterChange(null) },
            label = { Text("All (${baseEntries.size})") },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                selectedLabelColor = MaterialTheme.colorScheme.primary,
                containerColor = PlumSurface,
                labelColor = MutedLavender,
              ),
            border =
              FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = allSelected,
                borderColor = PlumBorder,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
              ),
          )
          WatchStatus.entries.forEach { status ->
            val count = uiState.countForStatus(status, baseEntries)
            val selected = uiState.selectedStatusFilter == status
            FilterChip(
              selected = selected,
              onClick = { onStatusFilterChange(if (selected) null else status) },
              label = { Text("${uiState.labelForStatus(status)} ($count)") },
              modifier = Modifier.testTag("filter_status_${status.name.lowercase()}"),
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = status.accentColor.copy(alpha = 0.2f),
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

      // Tag Filter Row
      if (uiState.availableTags.isNotEmpty()) {
        item(key = "tag_filters") {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = "Tags:", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
            uiState.availableTags.forEach { tag ->
              val active = uiState.selectedTagFilter.equals(tag, ignoreCase = true)
              Surface(
                shape = RoundedCornerShape(99.dp),
                color =
                  if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                  else ObsidianBg,
                border =
                  BorderStroke(
                    1.dp,
                    if (active) MaterialTheme.colorScheme.primary else PlumBorder.copy(alpha = 0.6f),
                  ),
                modifier =
                  Modifier.clip(RoundedCornerShape(99.dp))
                    .clickable { onTagFilterChange(if (active) null else tag) },
              ) {
                Text(
                  text = tag,
                  style = MaterialTheme.typography.bodySmall,
                  color = if (active) SoftLavender else MutedLavender,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }
            }
          }
        }
      }

      // Empty State or Cards
      if (uiState.isLoaded && visibleEntries.isEmpty()) {
        item(key = "empty_state") {
          EmptyWatchlistCard(
            showMoviesOnly = showMoviesOnly,
            hasAnyEntries = baseEntries.isNotEmpty(),
            onAddClick = onOpenAddDialog,
            onClearFilters = {
              onSearchChange("")
              onStatusFilterChange(null)
              onTagFilterChange(null)
            },
          )
        }
      } else {
        itemsIndexed(items = visibleEntries, key = { _, item -> item.anime.id }) { index, item ->
          val ratingNorm = item.effectiveRatingNormalized(uiState.ratingCriteria)
          val ratingText = formatShortRating(ratingNorm, uiState.ratingScaleMode, tierLabels)
          val parentAnime = uiState.parentAnimeFor(item)
          val linkedMovies = uiState.linkedMoviesFor(item.anime.id)

          AnimeEntryCard(
            entry = item,
            parentAnimeTitle = parentAnime?.anime?.title,
            linkedMoviesCount = linkedMovies.size,
            statusLabel = uiState.labelForStatus(item.watchStatus),
            ratingText = ratingText,
            isRated = ratingNorm >= 0f,
            compact = uiState.config.compactCards,
            showCustomReorder = uiState.sortOption == SortOption.CUSTOM_ORDER,
            canMoveUp =
              index > 0 && visibleEntries[index - 1].anime.isPinned == item.anime.isPinned,
            canMoveDown =
              index < visibleEntries.lastIndex &&
                visibleEntries[index + 1].anime.isPinned == item.anime.isPinned,
            onClick = { onAnimeClick(item.anime.id) },
            onParentClick = { parentAnime?.let { onAnimeClick(it.anime.id) } },
            onIncrementEp = { onIncrementEp(item) },
            onDecrementEp = { onDecrementEp(item) },
            onMoveUp = { onMoveUp(item.anime.id) },
            onMoveDown = { onMoveDown(item.anime.id) },
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun HeroStatPill(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = PlumSurface.copy(alpha = 0.85f),
    border = BorderStroke(1.dp, PlumBorder.copy(alpha = 0.7f)),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = FrostWhite,
        maxLines = 1,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MutedLavender,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun AnimeEntryCard(
  entry: AnimeWithSeasons,
  parentAnimeTitle: String?,
  linkedMoviesCount: Int,
  statusLabel: String,
  ratingText: String,
  isRated: Boolean,
  compact: Boolean,
  showCustomReorder: Boolean,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onClick: () -> Unit,
  onParentClick: () -> Unit,
  onIncrementEp: () -> Unit,
  onDecrementEp: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = MaterialTheme.colorScheme.primary
  val pctInt = entry.completionPercent.roundToInt()

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .testTag("anime_card_${entry.anime.id}"),
    shape = RoundedCornerShape(18.dp),
    color = PlumSurface,
    border =
      BorderStroke(
        width = if (entry.anime.isPinned) 1.3.dp else 1.dp,
        color = if (entry.anime.isPinned) accent.copy(alpha = 0.65f) else PlumBorder.copy(alpha = 0.7f),
      ),
    tonalElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.padding(if (compact) 11.dp else 14.dp),
      verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
      ) {
        CoverArtPoster(
          title = entry.anime.title,
          tintHex = entry.anime.coverTintHex,
          styleIndex = entry.anime.coverStyleIndex,
          posterUri = entry.anime.posterUri,
          modifier =
            Modifier.size(
              width = if (compact) 52.dp else 62.dp,
              height = if (compact) 68.dp else 80.dp,
            ),
        )

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              if (entry.anime.isPinned) {
                Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = accent, modifier = Modifier.size(14.dp))
              }
              Text(
                text = entry.anime.title,
                style = MaterialTheme.typography.titleMedium,
                color = FrostWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Spacer(Modifier.width(8.dp))
            RatingChip(ratingText = ratingText, isRated = isRated, accentColor = accent)
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            StatusPill(status = entry.watchStatus, label = statusLabel)
            if (entry.isMovie && parentAnimeTitle != null) {
              Surface(
                shape = RoundedCornerShape(99.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable(onClick = onParentClick),
              ) {
                Text(
                  text = "↗ $parentAnimeTitle",
                  style = MaterialTheme.typography.labelSmall,
                  color = SoftLavender,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            } else if (!entry.isMovie && linkedMoviesCount > 0) {
              Surface(
                shape = RoundedCornerShape(99.dp),
                color = PlumSurfaceElevated,
                border = BorderStroke(1.dp, PlumBorder),
              ) {
                Text(
                  text = "$linkedMoviesCount Movie${if (linkedMoviesCount > 1) "s" else ""}",
                  style = MaterialTheme.typography.labelSmall,
                  color = SoftLavender,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            } else if (!compact && entry.tagsList.isNotEmpty()) {
              Text(
                text = entry.tagsList.take(2).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MutedLavender,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          // Coming Soon season highlight pill (if an anime has unreleased seasons)
          if (entry.comingSoonSeasons.isNotEmpty()) {
            val soonNames =
              entry.comingSoonSeasons.take(2).joinToString(", ") { s ->
                if (s.releaseNote.isNotBlank()) "${s.name} (${s.releaseNote})" else s.name
              }
            Text(
              text = "Coming Soon: $soonNames",
              style = MaterialTheme.typography.labelSmall,
              color = NeonMagenta,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          // Season & Episode Summary
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val unitLabel = if (entry.isMovie) "Parts" else "Seasons"
            Text(
              text =
                "${entry.completedSeasons}/${entry.totalSeasons} $unitLabel · ${entry.watchedEpisodes}/${entry.totalEpisodes} Eps",
              style = MaterialTheme.typography.labelMedium,
              color = SoftLavender,
            )
            Text(
              text = "$pctInt%",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = accent,
            )
          }
        }
      }

      GlowingProgressBar(
        progressFraction = entry.completionPercent / 100f,
        accentColor = accent,
        modifier = Modifier.fillMaxWidth(),
      )

      // Quick Controls Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = PlumSurfaceElevated,
            border = BorderStroke(1.dp, PlumBorder),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = entry.watchedEpisodes > 0, onClick = onDecrementEp)
                .testTag("card_minus_ep_${entry.anime.id}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Filled.Remove,
                contentDescription = "Decrease watched episode",
                tint = if (entry.watchedEpisodes > 0) FrostWhite else MutedLavender.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(3.dp))
              Text(
                text = "1 Ep",
                style = MaterialTheme.typography.labelSmall,
                color = if (entry.watchedEpisodes > 0) FrostWhite else MutedLavender.copy(alpha = 0.4f),
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = accent.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                  enabled = entry.watchedEpisodes < entry.totalEpisodes,
                  onClick = onIncrementEp,
                )
                .testTag("card_plus_ep_${entry.anime.id}"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Filled.Add,
                contentDescription = "Watch next episode",
                tint =
                  if (entry.watchedEpisodes < entry.totalEpisodes) accent
                  else MutedLavender.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(3.dp))
              Text(
                text = "1 Ep",
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (entry.watchedEpisodes < entry.totalEpisodes) FrostWhite
                  else MutedLavender.copy(alpha = 0.4f),
              )
            }
          }
        }

        if (showCustomReorder && (canMoveUp || canMoveDown)) {
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(
              onClick = onMoveUp,
              enabled = canMoveUp,
              modifier = Modifier.testTag("move_up_${entry.anime.id}"),
            ) {
              Icon(
                Icons.Filled.ArrowUpward,
                contentDescription = "Move up",
                tint = if (canMoveUp) SoftLavender else MutedLavender.copy(alpha = 0.3f),
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = onMoveDown,
              enabled = canMoveDown,
              modifier = Modifier.testTag("move_down_${entry.anime.id}"),
            ) {
              Icon(
                Icons.Filled.ArrowDownward,
                contentDescription = "Move down",
                tint = if (canMoveDown) SoftLavender else MutedLavender.copy(alpha = 0.3f),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        } else {
          Text(text = "Details →", style = MaterialTheme.typography.labelSmall, color = MutedLavender)
        }
      }
    }
  }
}

@Composable
private fun EmptyWatchlistCard(
  showMoviesOnly: Boolean,
  hasAnyEntries: Boolean,
  onAddClick: () -> Unit,
  onClearFilters: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    shape = RoundedCornerShape(24.dp),
    color = PlumSurface,
    border = BorderStroke(1.dp, PlumBorder),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_watchlist_1796352838133),
        contentDescription = "Empty watchlist artwork",
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(150.dp).clip(CircleShape),
      )
      Text(
        text =
          if (hasAnyEntries) "No Matching Entries"
          else if (showMoviesOnly) "No Anime Movies Yet"
          else "Your Watchlist Awaits",
        style = MaterialTheme.typography.headlineSmall,
        color = FrostWhite,
      )
      Text(
        text =
          if (hasAnyEntries) {
            "Try clearing your search or status filters to see your full collection."
          } else if (showMoviesOnly) {
            "Add standalone anime movies or link movies directly to your anime series."
          } else {
            "Add any anime or series, customize its seasons, episodes, Coming Soon releases, and personal rating."
          },
        style = MaterialTheme.typography.bodyMedium,
        color = MutedLavender,
      )
      if (hasAnyEntries) {
        TextButton(onClick = onClearFilters) {
          Text("Reset Filters", color = MaterialTheme.colorScheme.primary)
        }
      } else {
        Button(
          onClick = onAddClick,
          modifier = Modifier.testTag("empty_add_button"),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = VoidBlack,
            ),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text(if (showMoviesOnly) "Add First Movie" else "Add First Anime", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
