package ru.chitatelsky.dnevnik.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import ru.chitatelsky.dnevnik.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ru.chitatelsky.dnevnik.data.model.ReadingStatus
import ru.chitatelsky.dnevnik.data.model.HomeBackgroundSchedule
import ru.chitatelsky.dnevnik.data.model.ThemeMode
import ru.chitatelsky.dnevnik.ui.screens.AddScreen
import ru.chitatelsky.dnevnik.ui.components.AppUpdateHost
import ru.chitatelsky.dnevnik.ui.screens.AuthorDetailScreen
import ru.chitatelsky.dnevnik.ui.components.ReaderBottomBar
import ru.chitatelsky.dnevnik.ui.components.rememberTodayDate
import ru.chitatelsky.dnevnik.ui.screens.BackupScreen
import ru.chitatelsky.dnevnik.ui.screens.BatchImportScreen
import ru.chitatelsky.dnevnik.ui.screens.BookDetailScreen
import ru.chitatelsky.dnevnik.ui.screens.BookEditScreen
import ru.chitatelsky.dnevnik.ui.screens.HomeScreen
import ru.chitatelsky.dnevnik.ui.screens.HelpScreen
import ru.chitatelsky.dnevnik.ui.screens.HomeBackgroundScreen
import ru.chitatelsky.dnevnik.ui.screens.ImportPreviewScreen
import ru.chitatelsky.dnevnik.ui.screens.ImportViewModel
import ru.chitatelsky.dnevnik.ui.screens.GoalsScreen
import ru.chitatelsky.dnevnik.ui.screens.LibraryScreen
import ru.chitatelsky.dnevnik.ui.screens.MetadataHistoryScreen
import ru.chitatelsky.dnevnik.ui.screens.NotesScreen
import ru.chitatelsky.dnevnik.ui.screens.OnlineSearchScreen
import ru.chitatelsky.dnevnik.ui.screens.ProfileScreen
import ru.chitatelsky.dnevnik.ui.screens.ProgressHistoryScreen
import ru.chitatelsky.dnevnik.ui.screens.QuotesScreen
import ru.chitatelsky.dnevnik.ui.screens.ReviewScreen
import ru.chitatelsky.dnevnik.ui.screens.SeriesDetailScreen
import ru.chitatelsky.dnevnik.ui.screens.SeriesListScreen
import ru.chitatelsky.dnevnik.ui.screens.SourcesScreen
import ru.chitatelsky.dnevnik.ui.screens.StatsScreen
import ru.chitatelsky.dnevnik.ui.screens.UpdateHistoryScreen
import ru.chitatelsky.dnevnik.ui.screens.WhatsNewDialog
import ru.chitatelsky.dnevnik.ui.theme.DiaryTheme
import ru.chitatelsky.dnevnik.ui.theme.ReaderDiaryTheme
import ru.chitatelsky.dnevnik.ui.viewmodels.AppViewModel
import ru.chitatelsky.dnevnik.ui.viewmodels.AppUpdateViewModel
import ru.chitatelsky.dnevnik.ui.viewmodels.HomeViewModel
import ru.chitatelsky.dnevnik.ui.viewmodels.LibraryViewModel
import ru.chitatelsky.dnevnik.ui.viewmodels.ShareDestination
import ru.chitatelsky.dnevnik.ui.viewmodels.ShareViewModel

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun ReaderDiaryApp() {
    val appViewModel: AppViewModel = hiltViewModel()
    val importViewModel: ImportViewModel = hiltViewModel()
    val libraryViewModel: LibraryViewModel = hiltViewModel()
    val shareViewModel: ShareViewModel = hiltViewModel()
    val updateViewModel: AppUpdateViewModel = hiltViewModel()
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val today by rememberTodayDate()
    val whatsNewVersion by appViewModel.whatsNewVersion.collectAsStateWithLifecycle()
    val shareEvent by shareViewModel.event.collectAsStateWithLifecycle()
    var shareMessage by remember { mutableStateOf<String?>(null) }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val rawRoute = backStackEntry?.destination?.route.orEmpty()
    val selectedTab = when {
        rawRoute.startsWith(Routes.LIBRARY) -> Routes.LIBRARY
        rawRoute.startsWith(Routes.ADD) -> Routes.ADD
        rawRoute.startsWith(Routes.STATS) -> Routes.STATS
        rawRoute.startsWith(Routes.PROFILE) -> Routes.PROFILE
        else -> Routes.HOME
    }
    val showBottomBar = rawRoute in listOf(Routes.HOME, Routes.ADD, Routes.STATS, Routes.PROFILE) || rawRoute.startsWith(Routes.LIBRARY)

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val singleFb2Launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importViewModel.prepareSingle(uri) { navController.navigate(Routes.IMPORT_PREVIEW) }
        }
    }
    val batchLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            importViewModel.startBatch(uris)
            navController.navigate(Routes.BATCH_IMPORT) { launchSingleTop = true }
        }
    }
    val openSearchFromHome = {
        navController.navigate("library?status=&openSearch=true") {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
        }
        Unit
    }

    LaunchedEffect(shareEvent?.id) {
        val event = shareEvent ?: return@LaunchedEffect
        when (val destination = event.destination) {
            is ShareDestination.Search -> navController.navigate("online_search/0?query=${Uri.encode(destination.query)}")
            ShareDestination.ImportPreview -> navController.navigate(Routes.IMPORT_PREVIEW)
            ShareDestination.BatchImport -> navController.navigate(Routes.BATCH_IMPORT)
            is ShareDestination.Message -> shareMessage = destination.text
        }
        shareViewModel.consume(event.id)
    }

    ReaderDiaryTheme(settings.themeMode) {
        val p = DiaryTheme.palette
        val dark = when (settings.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        val view = LocalView.current
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !dark
        }
        Scaffold(
            modifier = Modifier.fillMaxSize().background(p.background),
            containerColor = p.background,
            contentColor = p.ink,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBottomBar) {
                    ReaderBottomBar(selectedRoute = selectedTab, onNavigate = { route -> navigateTab(route) })
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize().padding(innerPadding),
            ) {
                composable(Routes.HOME) {
                    val homeViewModel: HomeViewModel = hiltViewModel()
                    val state by homeViewModel.state.collectAsStateWithLifecycle()
                    HomeScreen(
                        state = state,
                        background = HomeBackgroundSchedule.resolve(today, settings.homeBackgroundMode, settings.homeBackground),
                        onBookClick = { id -> navController.navigate("book/$id?openProgress=false") },
                        onProgressClick = { id -> navController.navigate("book/$id?openProgress=true") },
                        onSearch = openSearchFromHome,
                        onSettings = { navigateTab(Routes.PROFILE) },
                        onGoals = { navController.navigate(Routes.GOALS) },
                        onSummaryClick = { status ->
                            libraryViewModel.showStatus(status)
                            navigateTab(Routes.LIBRARY)
                        },
                    )
                }
                composable(
                    route = "library?status={status}&openSearch={openSearch}",
                    arguments = listOf(
                        navArgument("status") { type = NavType.StringType; defaultValue = "" },
                        navArgument("openSearch") { type = NavType.StringType; defaultValue = "false" },
                    ),
                ) { entry ->
                    val state by libraryViewModel.state.collectAsStateWithLifecycle()
                    val initialStatus = entry.arguments?.getString("status").orEmpty()
                    val openSearch = entry.arguments?.getString("openSearch") == "true"
                    androidx.compose.runtime.LaunchedEffect(initialStatus) {
                        if (initialStatus.isNotBlank()) runCatching { ReadingStatus.valueOf(initialStatus) }.getOrNull()?.let(libraryViewModel::setStatusFilter)
                    }
                    LibraryScreen(
                        state = state,
                        openSearchInitially = openSearch,
                        onQueryChange = libraryViewModel::setQuery,
                        onStatusFilter = libraryViewModel::setStatusFilter,
                        onApplyFilter = libraryViewModel::applyFilter,
                        onClearFilters = libraryViewModel::clearFilters,
                        onSort = libraryViewModel::setSort,
                        onViewMode = libraryViewModel::setViewMode,
                        onLoadMore = libraryViewModel::loadMore,
                        onBookClick = { id -> navController.navigate("book/$id?openProgress=false") },
                        onAdd = { navigateTab(Routes.ADD) },
                    )
                }
                composable(Routes.ADD) {
                    AddScreen(
                        onBack = { if (!navController.popBackStack()) navController.navigate(Routes.HOME) },
                        onImportFb2 = { singleFb2Launcher.launch(arrayOf("*/*")) },
                        onBatchImport = { batchLauncher.launch(arrayOf("*/*")) },
                        onOnlineSearch = { navController.navigate("online_search/0?query=") },
                        onAddByLink = { navController.navigate("online_search/0?query=") },
                        onManualAdd = { navController.navigate("edit_book/0") },
                    )
                }
                composable(Routes.STATS) {
                    StatsScreen(onGoals = { navController.navigate(Routes.GOALS) })
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(
                        appViewModel = appViewModel,
                        onGoals = { navController.navigate(Routes.GOALS) },
                        onSeries = { navController.navigate(Routes.SERIES) },
                        onSources = { navController.navigate(Routes.SOURCES) },
                        onBackup = { navController.navigate(Routes.BACKUP) },
                        onBackground = { navController.navigate(Routes.HOME_BACKGROUND) },
                        onFavorites = { libraryViewModel.showFavorites(); navigateTab(Routes.LIBRARY) },
                        onUpdateHistory = { navController.navigate(Routes.UPDATE_HISTORY) },
                        onHelp = { navController.navigate(Routes.HELP) },
                        updateViewModel = updateViewModel,
                    )
                }
                composable(
                    route = "book/{id}?openProgress={openProgress}",
                    arguments = listOf(
                        navArgument("id") { type = NavType.StringType },
                        navArgument("openProgress") { type = NavType.StringType; defaultValue = "false" },
                    ),
                ) { entry ->
                    val open = entry.arguments?.getString("openProgress") == "true"
                    BookDetailScreen(
                        openProgressInitially = open,
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate("edit_book/$id") },
                        onNotes = { id -> navController.navigate("notes/$id") },
                        onQuotes = { id -> navController.navigate("quotes/$id") },
                        onReview = { id -> navController.navigate("review/$id") },
                        onOnlineSearch = { id -> navController.navigate("online_search/$id?query=") },
                        onMetadataHistory = { id -> navController.navigate("metadata_history/$id") },
                        onProgressHistory = { id -> navController.navigate("progress_history/$id") },
                        onAuthor = { id -> navController.navigate("author_detail/$id") },
                        onSeries = { id -> navController.navigate("series_detail/$id") },
                    )
                }
                composable(
                    route = "edit_book/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.StringType; defaultValue = "0" }),
                ) { entry ->
                    val editingId = entry.arguments?.getString("id") ?: "0"
                    BookEditScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { id ->
                            if (editingId == "0") {
                                navController.navigate("book/$id?openProgress=false") {
                                    popUpTo(Routes.ADD) { inclusive = true }
                                }
                            } else navController.popBackStack()
                        },
                    )
                }
                composable(Routes.IMPORT_PREVIEW) {
                    ImportPreviewScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { id ->
                            importViewModel.clearPreview()
                            navController.navigate("book/$id?openProgress=false") {
                                popUpTo(Routes.HOME)
                            }
                        },
                    )
                }
                composable(Routes.BATCH_IMPORT) {
                    BatchImportScreen(
                        onBack = { navController.popBackStack() },
                        onPickFiles = { batchLauncher.launch(arrayOf("*/*")) },
                        onOpenLibrary = {
                            importViewModel.resetBatch()
                            navController.navigate("library?status=&openSearch=false") {
                                popUpTo(Routes.HOME)
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(
                    route = "online_search/{bookId}?query={query}",
                    arguments = listOf(
                        navArgument("bookId") { type = NavType.StringType; defaultValue = "0" },
                        navArgument("query") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) {
                    OnlineSearchScreen(
                        onBack = { navController.popBackStack() },
                        onPreviewReady = { navController.navigate(Routes.IMPORT_PREVIEW) },
                    )
                }
                composable("notes/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    NotesScreen(onBack = { navController.popBackStack() })
                }
                composable("quotes/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    QuotesScreen(onBack = { navController.popBackStack() })
                }
                composable("review/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    ReviewScreen(onBack = { navController.popBackStack() })
                }
                composable("progress_history/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    ProgressHistoryScreen(onBack = { navController.popBackStack() })
                }
                composable("metadata_history/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    MetadataHistoryScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.GOALS) { GoalsScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.SERIES) {
                    SeriesListScreen(
                        onBack = { navController.popBackStack() },
                        onSeriesClick = { id -> navController.navigate("series_detail/$id") },
                    )
                }
                composable("series_detail/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    SeriesDetailScreen(
                        onBack = { navController.popBackStack() },
                        onBookClick = { id -> navController.navigate("book/$id?openProgress=false") },
                        onSearchSeries = { name -> navController.navigate("online_search/0?query=${Uri.encode(name)}") },
                    )
                }
                composable("author_detail/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) {
                    AuthorDetailScreen(
                        onBack = { navController.popBackStack() },
                        onBookClick = { id -> navController.navigate("book/$id?openProgress=false") },
                    )
                }
                composable(Routes.SOURCES) {
                    SourcesScreen(onBack = { navController.popBackStack() }, appViewModel = appViewModel)
                }
                composable(Routes.BACKUP) { BackupScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.UPDATE_HISTORY) { UpdateHistoryScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.HELP) { HelpScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.HOME_BACKGROUND) {
                    HomeBackgroundScreen(appViewModel = appViewModel, onBack = { navController.popBackStack() })
                }
            }
        }
        whatsNewVersion?.let { version ->
            WhatsNewDialog(
                version = version,
                onDismiss = { appViewModel.markWhatsNewSeen() },
                onOpenHistory = {
                    appViewModel.markWhatsNewSeen()
                    navController.navigate(Routes.UPDATE_HISTORY)
                },
            )
        }
        shareMessage?.let { message ->
            AlertDialog(
                onDismissRequest = { shareMessage = null },
                containerColor = p.card,
                title = { Text("Поделиться с «Читательским дневником»", style = MaterialTheme.typography.headlineSmall, color = p.ink) },
                text = { Text(message, color = p.inkSoft, fontFamily = ru.chitatelsky.dnevnik.ui.theme.Manrope, fontSize = 13.sp) },
                confirmButton = {
                    TextButton(onClick = { shareMessage = null }) {
                        Text("Понятно", color = p.green, fontWeight = FontWeight.Bold)
                    }
                },
            )
        }
        AppUpdateHost(updateViewModel)
    }
}
