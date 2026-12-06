package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.data.*
import com.example.ui.AnimeViewModel
import com.example.ui.MainUiState
import com.example.ui.screens.*
import com.example.ui.theme.*

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_MOVIES = "movies"
private const val ROUTE_STATS = "stats"
private const val ROUTE_COMMUNITY = "community"
private const val ROUTE_CUSTOMIZE = "customize"
private const val ROUTE_DETAIL = "detail/{animeId}"

private data class TopDestination(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val TopDestinations =
  listOf(
    TopDestination(
      route = ROUTE_LIBRARY,
      label = "My List",
      selectedIcon = Icons.Filled.Movie,
      unselectedIcon = Icons.Outlined.Movie,
      testTag = "nav_library",
    ),
    TopDestination(
      route = ROUTE_MOVIES,
      label = "Movies",
      selectedIcon = Icons.Filled.LocalMovies,
      unselectedIcon = Icons.Outlined.LocalMovies,
      testTag = "nav_movies",
    ),
    TopDestination(
      route = ROUTE_STATS,
      label = "Stats",
      selectedIcon = Icons.Filled.BarChart,
      unselectedIcon = Icons.Outlined.BarChart,
      testTag = "nav_stats",
    ),
    TopDestination(
      route = ROUTE_COMMUNITY,
      label = "Community",
      selectedIcon = Icons.Filled.Forum,
      unselectedIcon = Icons.Outlined.Forum,
      testTag = "nav_community",
    ),
    TopDestination(
      route = ROUTE_CUSTOMIZE,
      label = "Customize",
      selectedIcon = Icons.Filled.AutoAwesome,
      unselectedIcon = Icons.Outlined.AutoAwesome,
      testTag = "nav_customize",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(VoidBlack.toArgb()),
      navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
    )

    val database = AppDatabase.getInstance(applicationContext)
    val repository = AnimeRepository(database.animeDao())
    val networkMonitor = NetworkMonitor(applicationContext)

    setContent {
      val viewModel: AnimeViewModel = viewModel(factory = AnimeViewModel.Factory(repository))
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val isOnline by
        networkMonitor.isOnlineFlow.collectAsStateWithLifecycle(
          initialValue = networkMonitor.isCurrentlyOnline()
        )

      MyEnemyListTheme(accentColorHex = uiState.config.accentColorHex) {
        MyEnemyListApp(viewModel = viewModel, uiState = uiState, isOnline = isOnline)
      }
    }
  }
}

@Composable
private fun MyEnemyListApp(
  viewModel: AnimeViewModel,
  uiState: MainUiState,
  isOnline: Boolean,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val isTopLevel = currentRoute in TopDestinations.map { it.route }

  var showEditor by remember { mutableStateOf(false) }
  var editingEntry by remember { mutableStateOf<AnimeWithSeasons?>(null) }
  var editorInitialMediaType by remember { mutableStateOf(MediaType.ANIME) }
  var editorInitialParentId by remember { mutableStateOf<Long?>(null) }

  var showPhoneClone by remember { mutableStateOf(false) }
  val cloneState by viewModel.cloneState.collectAsStateWithLifecycle()

  val tierLabels = remember(uiState.config.tierLabels) { parseTierLabels(uiState.config.tierLabels) }

  fun openNewEditor(mediaType: MediaType, parentAnimeId: Long? = null) {
    editingEntry = null
    editorInitialMediaType = mediaType
    editorInitialParentId = parentAnimeId
    showEditor = true
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = VoidBlack,
      contentWindowInsets = WindowInsets.safeDrawing,
      floatingActionButton = {
        if (currentRoute == ROUTE_LIBRARY || currentRoute == ROUTE_MOVIES) {
          val isMovies = currentRoute == ROUTE_MOVIES
          ExtendedFloatingActionButton(
            onClick = {
              openNewEditor(mediaType = if (isMovies) MediaType.MOVIE else MediaType.ANIME)
            },
            icon = { Icon(Icons.Filled.Add, contentDescription = "Add entry") },
            text = { Text(if (isMovies) "Add Movie" else "Add Anime") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = VoidBlack,
            modifier = Modifier.testTag("fab_add_anime"),
          )
        }
      },
      bottomBar = {
        if (isTopLevel && !useNavRail) {
          NavigationBar(
            containerColor = ObsidianBg,
            contentColor = FrostWhite,
            modifier = Modifier.navigationBarsPadding(),
          ) {
            TopDestinations.forEach { dest ->
              val selected = currentRoute == dest.route
              NavigationBarItem(
                selected = selected,
                onClick = {
                  navController.navigate(dest.route) {
                    popUpTo(ROUTE_LIBRARY) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label,
                  )
                },
                label = { Text(dest.label) },
                modifier = Modifier.testTag(dest.testTag),
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = PlumSurfaceElevated,
                    unselectedIconColor = MutedLavender,
                    unselectedTextColor = MutedLavender,
                  ),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (isTopLevel && useNavRail) {
          NavigationRail(
            containerColor = ObsidianBg,
            contentColor = FrostWhite,
          ) {
            TopDestinations.forEach { dest ->
              val selected = currentRoute == dest.route
              NavigationRailItem(
                selected = selected,
                onClick = {
                  navController.navigate(dest.route) {
                    popUpTo(ROUTE_LIBRARY) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label,
                  )
                },
                label = { Text(dest.label) },
                modifier = Modifier.testTag(dest.testTag),
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = PlumSurfaceElevated,
                    unselectedIconColor = MutedLavender,
                    unselectedTextColor = MutedLavender,
                  ),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = ROUTE_LIBRARY,
          ) {
            composable(ROUTE_LIBRARY) {
              WatchlistScreen(
                uiState = uiState,
                showMoviesOnly = false,
                onSearchChange = viewModel::setSearchQuery,
                onStatusFilterChange = viewModel::setStatusFilter,
                onTagFilterChange = viewModel::setTagFilter,
                onSortOptionChange = viewModel::setSortOption,
                onAnimeClick = { animeId -> navController.navigate("detail/$animeId") },
                onIncrementEp = viewModel::incrementNextEpisode,
                onDecrementEp = viewModel::decrementLastEpisode,
                onMoveUp = { id -> viewModel.moveEntryUp(id, inMoviesTab = false) },
                onMoveDown = { id -> viewModel.moveEntryDown(id, inMoviesTab = false) },
                onOpenAddDialog = { openNewEditor(MediaType.ANIME) },
                onOpenPhoneClone = { showPhoneClone = true },
              )
            }

            composable(ROUTE_MOVIES) {
              WatchlistScreen(
                uiState = uiState,
                showMoviesOnly = true,
                onSearchChange = viewModel::setSearchQuery,
                onStatusFilterChange = viewModel::setStatusFilter,
                onTagFilterChange = viewModel::setTagFilter,
                onSortOptionChange = viewModel::setSortOption,
                onAnimeClick = { animeId -> navController.navigate("detail/$animeId") },
                onIncrementEp = viewModel::incrementNextEpisode,
                onDecrementEp = viewModel::decrementLastEpisode,
                onMoveUp = { id -> viewModel.moveEntryUp(id, inMoviesTab = true) },
                onMoveDown = { id -> viewModel.moveEntryDown(id, inMoviesTab = true) },
                onOpenAddDialog = { openNewEditor(MediaType.MOVIE) },
                onOpenPhoneClone = { showPhoneClone = true },
              )
            }

            composable(ROUTE_STATS) {
              StatsScreen(
                uiState = uiState,
                onAnimeClick = { animeId -> navController.navigate("detail/$animeId") },
              )
            }

            composable(ROUTE_COMMUNITY) {
              val localTitles =
                remember(uiState.allEntries) { uiState.allEntries.map { it.anime.title } }
              CommunityScreen(
                isOnline = isOnline,
                localWatchlistTitles = localTitles,
                onAddSuggestionToWatchlist = { suggestion ->
                  val mediaType = suggestion.resolvedMediaType()
                  val hintLower = suggestion.releaseHint.lowercase()
                  val isComingSoon =
                    hintLower.contains("coming") ||
                      hintLower.contains("soon") ||
                      hintLower.contains("tba")
                  val tintIdx = kotlin.math.abs(suggestion.title.hashCode()) % CardTintPresets.size
                  viewModel.saveAnime(
                    title = suggestion.title,
                    genreTags = suggestion.genreTags,
                    status =
                      if (isComingSoon) WatchStatus.COMING_SOON else WatchStatus.PLAN_TO_WATCH,
                    mediaType = mediaType,
                    parentAnimeId = null,
                    coverTintHex = CardTintPresets[tintIdx],
                    coverStyleIndex = tintIdx % 6,
                    posterUri = "",
                    manualRatingNormalized = -1f,
                    useCriteriaBreakdown = false,
                    criteriaScores = emptyMap(),
                    notes = "Community pick by ${suggestion.authorName}: ${suggestion.pitch}",
                    isPinned = false,
                    seasons =
                      listOf(
                        SeasonDraft(
                          localKey = 1L,
                          name = if (mediaType == MediaType.MOVIE) "Movie" else "Season 1",
                          totalEpisodes = if (mediaType == MediaType.MOVIE) 1 else 12,
                          watchedEpisodes = 0,
                          isComingSoon = isComingSoon,
                          releaseNote = suggestion.releaseHint,
                        )
                      ),
                  )
                },
              )
            }

            composable(ROUTE_CUSTOMIZE) {
              CustomizeScreen(
                uiState = uiState,
                onUpdateHeader = viewModel::updateCollectionHeader,
                onSelectRatingScale = viewModel::setRatingScaleMode,
                onUpdateTierLabels = viewModel::setTierLabels,
                onAddCriterion = viewModel::addRatingCriterion,
                onUpdateCriterion = viewModel::updateRatingCriterion,
                onDeleteCriterion = viewModel::deleteRatingCriterion,
                onUpdateStatusLabel = viewModel::updateCustomStatusLabel,
                onSelectAccentColor = viewModel::setAccentColor,
                onSetCompactCards = viewModel::setCompactCards,
                onSetAutoComplete = viewModel::setAutoCompleteWhenAllWatched,
                onOpenPhoneClone = { showPhoneClone = true },
              )
            }

            composable(
              route = ROUTE_DETAIL,
              arguments = listOf(navArgument("animeId") { type = NavType.LongType }),
            ) { backStack ->
              val animeId = backStack.arguments?.getLong("animeId") ?: 0L
              val detailEntry by
                viewModel.observeAnime(animeId).collectAsStateWithLifecycle(initialValue = null)

              detailEntry?.let { entry ->
                AnimeDetailScreen(
                  entry = entry,
                  parentAnime = uiState.parentAnimeFor(entry),
                  linkedMovies = uiState.linkedMoviesFor(entry.anime.id),
                  ratingCriteria = uiState.ratingCriteria,
                  scaleMode = uiState.ratingScaleMode,
                  tierLabels = tierLabels,
                  statusLabelFor = uiState::labelForStatus,
                  onBack = { navController.popBackStack() },
                  onEdit = {
                    editingEntry = entry
                    editorInitialMediaType = entry.mediaType
                    editorInitialParentId = entry.anime.parentAnimeId
                    showEditor = true
                  },
                  onDelete = {
                    viewModel.deleteAnime(entry.anime.id)
                    navController.popBackStack()
                  },
                  onTogglePin = { viewModel.togglePin(entry.anime.id) },
                  onStatusChange = { status -> viewModel.updateStatus(entry.anime.id, status) },
                  onSeasonDelta = { seasonId, delta ->
                    viewModel.updateSeasonDelta(entry.anime.id, seasonId, delta)
                  },
                  onSeasonSetWatched = { seasonId, count ->
                    viewModel.setSeasonWatched(entry.anime.id, seasonId, count)
                  },
                  onMarkSeasonReleased = { seasonId ->
                    viewModel.markSeasonReleased(entry.anime.id, seasonId)
                  },
                  onSaveRating = { manual, useCriteria, scores ->
                    viewModel.updateAnimeRating(entry.anime.id, manual, useCriteria, scores)
                  },
                  onUpdatePoster = { uri ->
                    viewModel.updatePosterUri(entry.anime.id, uri)
                  },
                  onOpenEntry = { targetId ->
                    navController.navigate("detail/$targetId")
                  },
                  onAddLinkedMovie = {
                    openNewEditor(mediaType = MediaType.MOVIE, parentAnimeId = entry.anime.id)
                  },
                )
              }
            }
          }
        }
      }
    }
  }

  if (showEditor) {
    AddEditAnimeDialog(
      initialEntry = editingEntry,
      initialMediaType = editorInitialMediaType,
      initialParentAnimeId = editorInitialParentId,
      availableParentAnimes = uiState.animeSeriesEntries,
      ratingCriteria = uiState.ratingCriteria,
      scaleMode = uiState.ratingScaleMode,
      tierLabels = tierLabels,
      statusLabelFor = uiState::labelForStatus,
      onDismiss = { showEditor = false },
      onSave = {
        existingId,
        title,
        genreTags,
        status,
        mediaType,
        parentAnimeId,
        coverTintHex,
        coverStyleIndex,
        posterUri,
        manualRatingNormalized,
        useCriteriaBreakdown,
        criteriaScores,
        notes,
        isPinned,
        seasons ->
        viewModel.saveAnime(
          existingId = existingId,
          title = title,
          genreTags = genreTags,
          status = status,
          mediaType = mediaType,
          parentAnimeId = parentAnimeId,
          coverTintHex = coverTintHex,
          coverStyleIndex = coverStyleIndex,
          posterUri = posterUri,
          manualRatingNormalized = manualRatingNormalized,
          useCriteriaBreakdown = useCriteriaBreakdown,
          criteriaScores = criteriaScores,
          notes = notes,
          isPinned = isPinned,
          seasons = seasons,
        )
        showEditor = false
      },
    )
  }

  if (showPhoneClone) {
    PhoneCloneDialog(
      cloneState = cloneState,
      onPrepareExport = viewModel::preparePhoneCloneExport,
      onPayloadScannedOrLoaded = viewModel::parseIncomingClonePayload,
      onConfirmImport = viewModel::confirmCloneImport,
      onDismissPendingImport = viewModel::dismissPendingImport,
      onClearFeedback = viewModel::clearCloneFeedback,
      onDismiss = { showPhoneClone = false },
    )
  }
}
