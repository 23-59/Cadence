package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.text.TextUtils
import android.view.View
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.ConfigurationCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.audio.GlobalPlaybackState
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ReaderThemeMode
import com.example.ui.components.BookCoverArt
import com.example.ui.components.FrostedGlassDefaults
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.LiquidGradientButtonBox
import com.example.ui.components.LiquidMeshBackdrop
import com.example.ui.components.LocalHazeState
import com.example.ui.components.MiniWaveformBars
import com.example.ui.components.formatLocalizedNumber
import com.example.ui.components.frostedGlass
import com.example.ui.screens.ImportScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.theme.CadenceTheme
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalIsPersianLocale
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.AppContainer
import com.example.viewmodel.ImportMode
import com.example.viewmodel.ImportViewModel
import com.example.viewmodel.InsightsViewModel
import com.example.viewmodel.LibraryViewModel
import com.example.viewmodel.ReaderViewModel
import com.example.viewmodel.SavedViewModel
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import java.util.Locale

object CadenceRoutes {
    const val LIBRARY = "library"
    const val IMPORT = "import"
    const val SAVED = "saved"
    const val INSIGHTS = "insights"
    const val READER_PATTERN = "reader/{bookId}?startWord={startWord}"

    fun reader(bookId: Long, startWord: Int? = null): String {
        return if (startWord != null) {
            "reader/$bookId?startWord=$startWord"
        } else {
            "reader/$bookId?startWord=-1"
        }
    }
}

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    TopDestination(
        route = CadenceRoutes.LIBRARY,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.AutoStories,
        unselectedIcon = Icons.Outlined.AutoStories,
        testTag = "nav_tab_library"
    ),
    TopDestination(
        route = CadenceRoutes.IMPORT,
        labelRes = R.string.nav_import,
        selectedIcon = Icons.Rounded.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_tab_import"
    ),
    TopDestination(
        route = CadenceRoutes.SAVED,
        labelRes = R.string.nav_saved,
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_tab_saved"
    )
)

@Composable
fun CadenceApp(container: AppContainer) {
    val libraryViewModel: LibraryViewModel = viewModel(factory = container.libraryViewModelFactory)
    val importViewModel: ImportViewModel = viewModel(factory = container.importViewModelFactory)
    val savedViewModel: SavedViewModel = viewModel(factory = container.savedViewModelFactory)

    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val importState by importViewModel.uiState.collectAsStateWithLifecycle()
    val savedState by savedViewModel.uiState.collectAsStateWithLifecycle()
    val globalPlayback by container.playbackController.state.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backdropHazeState = remember { HazeState() }
    val navHazeState = remember { HazeState() }

    ProvideAppLocaleAndDirection(appLanguage = libraryState.preferences.appLanguage) {
        val isPersian = LocalIsPersianLocale.current
        val systemInDark = isSystemInDarkTheme()
        val isDarkTheme = when (libraryState.preferences.appAppearanceMode) {
            AppAppearanceMode.DARK -> true
            AppAppearanceMode.LIGHT -> false
            AppAppearanceMode.SYSTEM -> systemInDark
        }
        LaunchedEffect(isPersian) {
            libraryViewModel.syncDemoIntroBookForLocale(isPersian)
        }
        CadenceTheme(
            themePalette = libraryState.preferences.appThemePalette,
            isDark = isDarkTheme,
            isPersian = isPersian
        ) {
            val themeSpec = LocalAppThemeSpec.current
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route
            val isTopLevel = currentRoute in setOf(
                CadenceRoutes.LIBRARY,
                CadenceRoutes.IMPORT,
                CadenceRoutes.SAVED
            )
            val isCurrentScreenDark = if (currentRoute == CadenceRoutes.READER_PATTERN) {
                libraryState.preferences.themeMode == ReaderThemeMode.DEEP_NIGHT
            } else {
                isDarkTheme
            }
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = view.context.findActivity()?.window ?: return@SideEffect
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !isCurrentScreenDark
                        isAppearanceLightNavigationBars = !isCurrentScreenDark
                    }
                }
            }

            val navigateTopLevel: (String) -> Unit = { targetRoute ->
                navController.navigate(targetRoute) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            val onQuickAddVolume: () -> Unit = {
                importViewModel.selectMode(ImportMode.PDF_TEXT)
                navigateTopLevel(CadenceRoutes.IMPORT)
            }

        // Dynamic cover-synced mesh accents harmonizing with the active user-selected theme palette
        val accentBook = globalPlayback.activeBook ?: libraryState.featuredBook
        val orb1 = accentBook?.let { parseHexColor(it.accentColorHex, themeSpec.meshOrb1) } ?: themeSpec.meshOrb1
        val orb2 = themeSpec.meshOrb2
        val orb3 = themeSpec.meshOrb3
        val orb4 = accentBook?.let { parseHexColor(it.secondaryColorHex, themeSpec.meshOrb4) } ?: themeSpec.meshOrb4

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 640.dp
            val showMiniPlayer = isTopLevel && globalPlayback.hasActiveAudioSession
            val showDockedFab = isTopLevel && currentRoute != CadenceRoutes.IMPORT

            Box(modifier = Modifier.fillMaxSize()) {
                // LAYER A: Haze Source for Bottom Navigation & Mini-Player (mesh + scrolling content)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = navHazeState)
                ) {
                    // Sublayer A1: Living Mesh Backdrop (Haze source for all in-screen cards)
                    LiquidMeshBackdrop(
                        baseColor = themeSpec.baseDark,
                        orb1Color = orb1,
                        orb2Color = orb2,
                        orb3Color = orb3,
                        orb4Color = orb4,
                        intensity = themeSpec.meshIntensity,
                        modifier = Modifier.hazeSource(state = backdropHazeState)
                    )

                    // Sublayer A2: Screen Content with LocalHazeState bound to backdropHazeState
                    CompositionLocalProvider(LocalHazeState provides backdropHazeState) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0)
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (isTopLevel && useNavigationRail) {
                                    FrostedHazeNavigationRail(
                                        currentRoute = currentRoute,
                                        savedCount = libraryState.savedCount,
                                        hazeState = backdropHazeState,
                                        showAddFab = showDockedFab,
                                        onAddVolume = onQuickAddVolume,
                                        onSelectRoute = navigateTopLevel
                                    )
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    NavHost(
                                        navController = navController,
                                        startDestination = CadenceRoutes.LIBRARY
                                    ) {
                                        composable(CadenceRoutes.LIBRARY) {
                                            LibraryScreen(
                                                uiState = libraryState,
                                                hasMiniPlayer = showMiniPlayer,
                                                onOpenBook = { bookId ->
                                                    navController.navigate(CadenceRoutes.reader(bookId))
                                                },
                                                onOpenInsights = {
                                                    navController.navigate(CadenceRoutes.INSIGHTS)
                                                },
                                                onSelectFilter = libraryViewModel::selectFilter,
                                                onSelectThemePalette = libraryViewModel::setAppThemePalette,
                                                onToggleAppearanceMode = {
                                                    libraryViewModel.setAppAppearanceMode(
                                                        if (isDarkTheme) AppAppearanceMode.LIGHT else AppAppearanceMode.DARK
                                                    )
                                                },
                                                onSelectAppearanceMode = libraryViewModel::setAppAppearanceMode,
                                                onSelectLanguage = libraryViewModel::setAppLanguage,
                                                onStartImport = { mode ->
                                                    importViewModel.selectMode(mode)
                                                    navigateTopLevel(CadenceRoutes.IMPORT)
                                                },
                                                onOpenDemoGuide = {
                                                    libraryViewModel.restoreDemoIntroBook(isPersian) { bookId ->
                                                        navController.navigate(CadenceRoutes.reader(bookId))
                                                    }
                                                },
                                                onDeleteBook = libraryViewModel::deleteBook
                                            )
                                        }

                                        composable(CadenceRoutes.INSIGHTS) {
                                            val insightsViewModel: InsightsViewModel = viewModel(
                                                factory = container.insightsViewModelFactory
                                            )
                                            val insightsState by insightsViewModel.uiState.collectAsStateWithLifecycle()
                                            InsightsScreen(
                                                uiState = insightsState,
                                                onBack = { navController.popBackStack() },
                                                onOpenBook = { bookId ->
                                                    navController.navigate(CadenceRoutes.reader(bookId))
                                                },
                                                onClearAll = insightsViewModel::clearAllInsights
                                            )
                                        }

                                        composable(CadenceRoutes.IMPORT) {
                                            ImportScreen(
                                                uiState = importState,
                                                hasMiniPlayer = showMiniPlayer,
                                                viewModel = importViewModel,
                                                onBookCreated = { bookId ->
                                                    navController.navigate(CadenceRoutes.reader(bookId))
                                                }
                                            )
                                        }

                                        composable(CadenceRoutes.SAVED) {
                                            SavedScreen(
                                                uiState = savedState,
                                                hasMiniPlayer = showMiniPlayer,
                                                onSelectFilter = savedViewModel::selectFilter,
                                                onOpenInReader = { bookId, wordIndex ->
                                                    navController.navigate(CadenceRoutes.reader(bookId, wordIndex))
                                                },
                                                onDeletePassage = savedViewModel::deletePassage,
                                                onGoToLibrary = { navigateTopLevel(CadenceRoutes.LIBRARY) }
                                            )
                                        }

                                        composable(
                                            route = CadenceRoutes.READER_PATTERN,
                                            arguments = listOf(
                                                navArgument("bookId") { type = NavType.LongType },
                                                navArgument("startWord") {
                                                    type = NavType.IntType
                                                    defaultValue = -1
                                                }
                                            )
                                        ) { entry ->
                                            val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                                            val rawStartWord = entry.arguments?.getInt("startWord") ?: -1
                                            val startWord = rawStartWord.takeIf { it >= 0 }

                                            val readerViewModel: ReaderViewModel = viewModel(
                                                key = "reader_${bookId}_${startWord ?: "resume"}",
                                                factory = container.readerViewModelFactory(bookId, startWord)
                                            )
                                            val readerState by readerViewModel.uiState.collectAsStateWithLifecycle()

                                            ReaderScreen(
                                                uiState = readerState,
                                                viewModel = readerViewModel,
                                                onBack = { navController.popBackStack() }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // LAYER B: Sibling Haze-Blurred Persistent Mini-Player + Redesigned Bottom Navigation + Relocated Docked FAB
                if (isTopLevel) {
                    // Progressive Haze edge softening veil along the bottom safe zone
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(if (showMiniPlayer) 204.dp else 128.dp)
                            .hazeEffect(
                                state = navHazeState,
                                style = HazeStyle(
                                    backgroundColor = themeSpec.baseDark,
                                    tints = listOf(
                                        HazeTint(
                                            themeSpec.baseDark.copy(
                                                alpha = if (isDarkTheme) 0.28f else 0.56f
                                            )
                                        )
                                    ),
                                    blurRadius = 22.dp,
                                    noiseFactor = if (isDarkTheme) 0.04f else 0.02f
                                )
                            ) {
                                progressive = HazeProgressive.verticalGradient(
                                    startIntensity = 0f,
                                    endIntensity = 0.90f
                                )
                            }
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(
                            visible = showMiniPlayer,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 }
                        ) {
                            FrostedMiniPlayer(
                                playbackState = globalPlayback,
                                hazeState = navHazeState,
                                onOpenReader = {
                                    globalPlayback.activeBook?.let { book ->
                                        navController.navigate(CadenceRoutes.reader(book.id))
                                    }
                                },
                                onTogglePlayPause = container.playbackController::togglePlayPause,
                                onDismissSession = container.playbackController::stopAndClearSession,
                                modifier = Modifier.widthIn(max = 460.dp)
                            )
                        }

                        if (!useNavigationRail) {
                            Row(
                                modifier = Modifier.widthIn(max = 460.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HazeGlassBottomNavigation(
                                    currentRoute = currentRoute,
                                    savedCount = libraryState.savedCount,
                                    hazeState = navHazeState,
                                    onSelectRoute = navigateTopLevel,
                                    modifier = Modifier.weight(1f)
                                )

                                // Relocated FAB: Docked cleanly beside the Haze Bottom Navigation pill
                                // for natural thumb reach with zero occlusion of Shelf cards or Mini-Player
                                AnimatedVisibility(
                                    visible = showDockedFab,
                                    enter = fadeIn() + scaleIn(initialScale = 0.82f),
                                    exit = fadeOut() + scaleOut(targetScale = 0.82f)
                                ) {
                                    LiquidGradientButtonBox(
                                        onClick = onQuickAddVolume,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .minimumInteractiveComponentSize()
                                            .testTag("library_add_book_fab")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = stringResource(R.string.library_add_book_fab),
                                            tint = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(28.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * Provides instant, zero-lag in-Compose locale, Configuration, Context, and LayoutDirection
 * (LTR <-> RTL) overrides without recreating the Activity, preserving audio playback,
 * Haze blur layers, scroll offsets, and navigation backstack.
 */
@Composable
private fun ProvideAppLocaleAndDirection(
    appLanguage: AppLanguage,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val onBackPressedDispatcherOwner = LocalOnBackPressedDispatcherOwner.current

    val targetLocale = remember(appLanguage, baseConfig) {
        when (appLanguage) {
            AppLanguage.ENGLISH -> Locale("en")
            AppLanguage.PERSIAN -> Locale("fa")
            AppLanguage.SYSTEM -> {
                ConfigurationCompat.getLocales(baseConfig).get(0) ?: Locale.getDefault()
            }
        }
    }

    val isPersian = targetLocale.language.equals("fa", ignoreCase = true)
    val isRtl = isPersian ||
        TextUtils.getLayoutDirectionFromLocale(targetLocale) == View.LAYOUT_DIRECTION_RTL
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val localizedResourcesContext = remember(baseContext, baseConfig, targetLocale) {
        val newConfig = Configuration(baseConfig).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        val configContext = baseContext.createConfigurationContext(newConfig)
        // Wrap baseContext (Activity) so Activity/Context unwrappers keep finding MainActivity
        // while Compose stringResource() reads the updated locale's Resources.
        object : ContextWrapper(baseContext) {
            override fun getResources(): Resources = configContext.resources
            override fun getAssets(): AssetManager = configContext.assets
            override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
                configContext.createConfigurationContext(overrideConfiguration)
        }
    }

    val baseProviders = buildList {
        add(LocalContext provides localizedResourcesContext)
        add(LocalConfiguration provides localizedResourcesContext.resources.configuration)
        add(LocalLayoutDirection provides layoutDirection)
        add(LocalActiveLocale provides targetLocale)
        add(LocalIsPersianLocale provides isPersian)
        activityResultRegistryOwner?.let { add(LocalActivityResultRegistryOwner provides it) }
        onBackPressedDispatcherOwner?.let { add(LocalOnBackPressedDispatcherOwner provides it) }
    }.toTypedArray()

    CompositionLocalProvider(*baseProviders, content = content)
}

@Composable
private fun FrostedHazeNavigationRail(
    currentRoute: String?,
    savedCount: Int,
    hazeState: HazeState,
    showAddFab: Boolean,
    onAddVolume: () -> Unit,
    onSelectRoute: (String) -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    NavigationRail(
        containerColor = Color.Transparent,
        modifier = Modifier
            .fillMaxHeight()
            .frostedGlass(
                shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                style = FrostedGlassDefaults.navigationDock(),
                hazeState = hazeState
            )
            .statusBarsPadding()
    ) {
        Spacer(Modifier.height(18.dp))
        if (showAddFab) {
            LiquidGradientButtonBox(
                onClick = onAddVolume,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .size(52.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("library_add_book_fab")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.library_add_book_fab),
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(24.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
        }
        TopDestinations.forEach { dest ->
            val selected = currentRoute == dest.route
            val isDark = LocalIsDarkTheme.current
            val unselectedTint = MaterialTheme.colorScheme.onSurfaceVariant
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectRoute(dest.route) },
                icon = {
                    DestinationIcon(
                        dest = dest,
                        selected = selected,
                        savedCount = savedCount,
                        tint = if (selected) Color.White else unselectedTint
                    )
                },
                label = {
                    Text(
                        text = stringResource(dest.labelRes),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = Color.White,
                    selectedTextColor = if (isDark) Color.White else themeSpec.primary,
                    unselectedIconColor = unselectedTint,
                    unselectedTextColor = unselectedTint,
                    indicatorColor = themeSpec.primary.copy(alpha = if (isDark) 0.48f else 0.88f)
                ),
                modifier = Modifier.testTag(dest.testTag)
            )
        }
    }
}

@Composable
private fun FrostedMiniPlayer(
    playbackState: GlobalPlaybackState,
    hazeState: HazeState,
    onOpenReader: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDismissSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val book = playbackState.activeBook ?: return
    val snap = playbackState.playback
    val progress = if (snap.durationMs > 0L) {
        (snap.currentPositionMs.toFloat() / snap.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        style = FrostedGlassDefaults.miniPlayer(
            accentBorderTint = parseHexColor(book.accentColorHex, themeSpec.primary)
        ),
        hazeState = hazeState,
        onClick = onOpenReader,
        modifier = modifier
            .fillMaxWidth()
            .testTag("persistent_frosted_mini_player")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BookCoverArt(
                    title = book.title,
                    author = book.author,
                    coverDrawableName = book.coverDrawableName,
                    customCoverPath = book.customCoverPath,
                    accentColorHex = book.accentColorHex,
                    secondaryColorHex = book.secondaryColorHex,
                    showTextOverlay = false,
                    modifier = Modifier
                        .width(38.dp)
                        .height(48.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniWaveformBars(
                            isPlaying = snap.isPlaying,
                            barColor = themeSpec.primary,
                            secondaryBarColor = themeSpec.secondary,
                            modifier = Modifier
                                .width(24.dp)
                                .height(12.dp)
                        )
                        Text(
                            text = if (playbackState.activeWordText.isNotBlank()) {
                                "“${playbackState.activeWordText}”"
                            } else {
                                if (snap.isPlaying) {
                                    stringResource(R.string.mini_player_playing)
                                } else {
                                    stringResource(R.string.mini_player_paused)
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = themeSpec.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LiquidGradientButtonBox(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (snap.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (snap.isPlaying) {
                            stringResource(R.string.reader_pause)
                        } else {
                            stringResource(R.string.reader_play)
                        },
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(22.dp)
                    )
                }

                IconButton(
                    onClick = onDismissSession,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("mini_player_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = themeSpec.primary,
                trackColor = themeSpec.innerSurface,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }
    }
}

/**
 * Floating Liquid Glass Bottom Navigation powered by Chris Banes' Haze library.
 */
@Composable
private fun HazeGlassBottomNavigation(
    currentRoute: String?,
    savedCount: Int,
    hazeState: HazeState,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val selectedIndex = TopDestinations.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .height(64.dp)
            .frostedGlass(
                shape = RoundedCornerShape(32.dp),
                style = FrostedGlassDefaults.navigationDock(),
                hazeState = hazeState
            )
            .padding(5.dp)
            .testTag("haze_bottom_navigation_dock")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val slotCount = TopDestinations.size
            val slotWidth = maxWidth / slotCount
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "nav_pill_glide"
            )

            // Gliding Luminous Liquid Glass Active Capsule
            val isDark = LocalIsDarkTheme.current
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(27.dp))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                if (isDark) themeSpec.meshOrb2.copy(alpha = 0.84f) else themeSpec.tertiary.copy(alpha = 0.92f),
                                themeSpec.primary.copy(alpha = if (isDark) 0.88f else 0.94f),
                                themeSpec.secondary.copy(alpha = if (isDark) 0.80f else 0.90f)
                            )
                        ),
                        shape = RoundedCornerShape(27.dp)
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.56f else 0.72f),
                                Color.White.copy(alpha = if (isDark) 0.12f else 0.22f)
                            )
                        ),
                        shape = RoundedCornerShape(27.dp)
                    )
            )

            // Interactive Destination Tabs
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                TopDestinations.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val contentTint by animateColorAsState(
                        targetValue = if (selected) Color.White else unselectedColor,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "nav_tab_tint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 0.96f,
                        animationSpec = spring(
                            dampingRatio = 0.65f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nav_icon_scale"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(27.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab
                            ) { onSelectRoute(dest.route) }
                            .testTag(dest.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(modifier = Modifier.scale(iconScale)) {
                            DestinationIcon(
                                dest = dest,
                                selected = selected,
                                savedCount = savedCount,
                                tint = contentTint
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        val isPersian = LocalIsPersianLocale.current
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                letterSpacing = if (isPersian) 0.sp else 0.35.sp
                            ),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentTint,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(
    dest: TopDestination,
    selected: Boolean,
    savedCount: Int,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.route == CadenceRoutes.SAVED && savedCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = if (selected) Color.White else themeSpec.primary
                ) {
                    Text(
                        text = if (savedCount > 99) {
                            "${formatLocalizedNumber(99, activeLocale)}+"
                        } else {
                            formatLocalizedNumber(savedCount, activeLocale)
                        },
                        color = if (selected) themeSpec.primary else Color.White
                    )
                }
            }
        ) {
            Icon(
                imageVector = icon,
                contentDescription = stringResource(dest.labelRes),
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
    } else {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(dest.labelRes),
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
