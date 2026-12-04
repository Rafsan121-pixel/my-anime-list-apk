package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AnimeWithSeasons
import com.example.data.SortOption
import com.example.data.WatchStatus
import com.example.data.formatShortRating
import com.example.data.parseTierLabels
import com.example.ui.MainUiState
import com.example.ui.components.CoverArtPoster
import com.example.ui.components.GlowingProgressBar
import com.example.ui.components.RatingChip
import com.example.ui.components.StatusPill
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlumBorder
import com.example.ui.theme.PlumSurface
import com.example.ui.theme.PlumSurfaceElevated
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

@Composable
fun WatchlistScreen(
  uiState: MainUiState,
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
  modifier: Modifier = Modifier,
) {
  val tierLabels = remember(uiState.config.tierLabels) { parseTierLabels(uiState.config.tierLabels) }
  var sortMenuExpanded by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(bottom = 104.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Hero Banner Header
      item(key = "hero_header") {
        Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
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
          Column(
            modifier =
              Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.Bottom,
          ) {
            Text(
              text = uiState.config.collectionTitle,
              style = MaterialTheme.typography.displaySmall,
              color = FrostWhite,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = uiState.config.collectionSubtitle,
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
                label = "Titles",
                value = uiState.totalAnimeCount.toString(),
                modifier = Modifier.weight(1f),
              )
              HeroStatPill(
                label = "Eps Watched",
                value = uiState.totalEpisodesWatched.toString(),
                modifier = Modifier.weight(1f),
              )
              HeroStatPill(
                label = "Overall",
                value = "${uiState.overallProgressPercent.roundToInt()}%",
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
            placeholder = { Text("Search anime, tags, notes...") },
            leadingIcon = {
              Icon(Icons.Filled.Search, contentDescription = null, tint = MutedLavender)
            },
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
                Text(
                  text = "Sort",
                  style = MaterialTheme.typography.labelLarge,
                  color = FrostWhite,
                )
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
                      Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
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

      // Status Filter Chips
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
            label = { Text("All (${uiState.totalAnimeCount})") },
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
            val count = uiState.allEntries.count { it.watchStatus == status }
            val selected = uiState.selectedStatusFilter == status
            FilterChip(
              selected = selected,
              onClick = { onStatusFilterChange(if (selected) null else status) },
              label = { Text("${uiState.labelForStatus(status)} ($count)") },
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

      // Tag Filter Row (only when tags exist)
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
            Text(
              text = "Tags:",
              style = MaterialTheme.typography.labelSmall,
              color = MutedLavender,
            )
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

      // Empty State or Watchlist Items
      if (uiState.isLoaded && uiState.filteredEntries.isEmpty()) {
        item(key = "empty_state") {
          EmptyWatchlistCard(
            hasAnyEntries = uiState.allEntries.isNotEmpty(),
            onAddClick = onOpenAddDialog,
            onClearFilters = {
              onSearchChange("")
              onStatusFilterChange(null)
              onTagFilterChange(null)
            },
          )
        }
      } else {
        itemsIndexed(
          items = uiState.filteredEntries,
          key = { _, item -> item.anime.id },
        ) { index, item ->
          val ratingNorm = item.effectiveRatingNormalized(uiState.ratingCriteria)
          val ratingText =
            formatShortRating(ratingNorm, uiState.ratingScaleMode, tierLabels)
          AnimeEntryCard(
            entry = item,
            statusLabel = uiState.labelForStatus(item.watchStatus),
            ratingText = ratingText,
            isRated = ratingNorm >= 0f,
            compact = uiState.config.compactCards,
            showCustomReorder = uiState.sortOption == SortOption.CUSTOM_ORDER,
            canMoveUp =
              index > 0 && uiState.filteredEntries[index - 1].anime.isPinned == item.anime.isPinned,
            canMoveDown =
              index < uiState.filteredEntries.lastIndex &&
                uiState.filteredEntries[index + 1].anime.isPinned == item.anime.isPinned,
            onClick = { onAnimeClick(item.anime.id) },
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
private fun HeroStatPill(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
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
  statusLabel: String,
  ratingText: String,
  isRated: Boolean,
  compact: Boolean,
  showCustomReorder: Boolean,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onClick: () -> Unit,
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
          modifier = Modifier.size(width = if (compact) 52.dp else 62.dp, height = if (compact) 68.dp else 80.dp),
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
                Icon(
                  Icons.Filled.PushPin,
                  contentDescription = "Pinned",
                  tint = accent,
                  modifier = Modifier.size(14.dp),
                )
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
            RatingChip(
              ratingText = ratingText,
              isRated = isRated,
              accentColor = accent,
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            StatusPill(status = entry.watchStatus, label = statusLabel)
            if (!compact && entry.tagsList.isNotEmpty()) {
              Text(
                text = entry.tagsList.take(2).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MutedLavender,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          // Season & Episode Summary
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text =
                "${entry.completedSeasons}/${entry.totalSeasons} Seasons · ${entry.watchedEpisodes}/${entry.totalEpisodes} Eps",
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

      // Quick Controls Row (-1 / +1 Ep and Custom Reorder)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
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
                tint = if (entry.watchedEpisodes < entry.totalEpisodes) accent else MutedLavender.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(3.dp))
              Text(
                text = "1 Ep",
                style = MaterialTheme.typography.labelSmall,
                color = if (entry.watchedEpisodes < entry.totalEpisodes) FrostWhite else MutedLavender.copy(alpha = 0.4f),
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
          Text(
            text = "Details →",
            style = MaterialTheme.typography.labelSmall,
            color = MutedLavender,
          )
        }
      }
    }
  }
}

@Composable
private fun EmptyWatchlistCard(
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
        text = if (hasAnyEntries) "No Matching Entries" else "Your Watchlist Awaits",
        style = MaterialTheme.typography.headlineSmall,
        color = FrostWhite,
      )
      Text(
        text =
          if (hasAnyEntries) {
            "Try clearing your search or status filters to see your full collection."
          } else {
            "Add any anime or series, customize its seasons, episodes, and rate it with your own personal rating system."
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
          Text("Add First Anime", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
