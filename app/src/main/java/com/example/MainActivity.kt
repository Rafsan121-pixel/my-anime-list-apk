package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AnimeRepository
import com.example.data.AnimeWithSeasons
import com.example.data.AppDatabase
import com.example.data.parseTierLabels
import com.example.ui.AnimeViewModel
import com.example.ui.screens.AddEditAnimeDialog
import com.example.ui.screens.AnimeDetailScreen
import com.example.ui.screens.CustomizeScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MutedLavender
import com.example.ui.theme.MyEnemyListTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlumSurfaceElevated
import com.example.ui.theme.VoidBlack

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_STATS = "stats"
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
      route = ROUTE_STATS,
      label = "Stats",
      selectedIcon = Icons.Filled.BarChart,
      unselectedIcon = Icons.Outlined.BarChart,
      testTag = "nav_stats",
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

    setContent {
      val viewModel: AnimeViewModel = viewModel(factory = AnimeViewModel.Factory(repository))
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      MyEnemyListTheme(accentColorHex = uiState.config.accentColorHex) {
        MyEnemyListApp(viewModel = viewModel, uiState = uiState)
      }
    }
  }
}

@Composable
private fun MyEnemyListApp(
  viewModel: AnimeViewModel,
  uiState: com.example.ui.MainUiState,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val isTopLevel = currentRoute in TopDestinations.map { it.route }

  var showEditor by remember { mutableStateOf(false) }
  var editingEntry by remember { mutableStateOf<AnimeWithSeasons?>(null) }

  val tierLabels = remember(uiState.config.tierLabels) { parseTierLabels(uiState.config.tierLabels) }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = VoidBlack,
      contentWindowInsets = WindowInsets.safeDrawing,
      floatingActionButton = {
        if (currentRoute == ROUTE_LIBRARY) {
          ExtendedFloatingActionButton(
            onClick = {
              editingEntry = null
              showEditor = true
            },
            icon = { Icon(Icons.Filled.Add, contentDescription = "Add anime") },
            text = { Text("Add Anime") },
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
                onSearchChange = viewModel::setSearchQuery,
                onStatusFilterChange = viewModel::setStatusFilter,
                onTagFilterChange = viewModel::setTagFilter,
                onSortOptionChange = viewModel::setSortOption,
                onAnimeClick = { animeId -> navController.navigate("detail/$animeId") },
                onIncrementEp = viewModel::incrementNextEpisode,
                onDecrementEp = viewModel::decrementLastEpisode,
                onMoveUp = viewModel::moveEntryUp,
                onMoveDown = viewModel::moveEntryDown,
                onOpenAddDialog = {
                  editingEntry = null
                  showEditor = true
                },
              )
            }

            composable(ROUTE_STATS) {
              StatsScreen(
                uiState = uiState,
                onAnimeClick = { animeId -> navController.navigate("detail/$animeId") },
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
                  ratingCriteria = uiState.ratingCriteria,
                  scaleMode = uiState.ratingScaleMode,
                  tierLabels = tierLabels,
                  statusLabelFor = uiState::labelForStatus,
                  onBack = { navController.popBackStack() },
                  onEdit = {
                    editingEntry = entry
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
                  onSaveRating = { manual, useCriteria, scores ->
                    viewModel.updateAnimeRating(entry.anime.id, manual, useCriteria, scores)
                  },
                  onUpdatePoster = { uri ->
                    viewModel.updatePosterUri(entry.anime.id, uri)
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
}
