package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.designsystem.LocalReduceMotion
import com.example.core.designsystem.LocalWidthClass
import com.example.core.designsystem.OrionMessage
import com.example.core.designsystem.RamaTheme
import com.example.core.designsystem.Sym
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.widthClassOf
import com.example.domain.model.SearchQuery
import com.example.ui.AccountAndSettingsScreen
import com.example.ui.BrowseAndSearchScreen
import com.example.ui.HomeScreen
import com.example.ui.ItemDetailScreen
import com.example.ui.LoginBottomSheet
import com.example.ui.PdfReaderScreen
import com.example.ui.RamaViewModel
import com.example.ui.SavedLibraryScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object BrowseRoute
@Serializable data object SavedRoute
@Serializable data object AccountRoute
@Serializable data class DetailRoute(val eprintId: Int)
@Serializable data class PdfReaderRoute(
    val eprintId: Int,
    val docId: Int,
    val itemTitle: String,
    val filename: String,
    val filePath: String,
    val isRestricted: Boolean = false,
    val initialPage: Int = 0
)

private data class TopTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RamaAppRoot()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RamaAppRoot(
    viewModel: RamaViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val browseState by viewModel.browseState.collectAsStateWithLifecycle()
    val detailState by viewModel.detailState.collectAsStateWithLifecycle()
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val downloadedPdfs by viewModel.downloadedPdfs.collectAsStateWithLifecycle()
    val readHistory by viewModel.readHistory.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val showLoginSheet by viewModel.showLoginSheet.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.openPdfEvents.collect { req ->
            navController.navigate(
                PdfReaderRoute(
                    eprintId = req.eprintId,
                    docId = req.docId,
                    itemTitle = req.itemTitle,
                    filename = req.filename,
                    filePath = req.filePath,
                    isRestricted = req.isRestricted,
                    initialPage = req.initialPage
                )
            ) {
                launchSingleTop = true
            }
        }
    }

    val topTabs = remember {
        listOf(
            TopTab(HomeRoute, "Beranda", Sym.HomeFilled, Sym.Home, "nav_home"),
            TopTab(BrowseRoute, "Jelajah", Sym.ExploreFilled, Sym.Explore, "nav_browse"),
            TopTab(SavedRoute, "Tersimpan", Sym.FolderFilled, Sym.Folder, "nav_saved"),
            TopTab(AccountRoute, "Akun", Sym.PersonFilled, Sym.Person, "nav_account")
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val isTopLevel = currentDest == null ||
        currentDest.hasRoute<HomeRoute>() ||
        currentDest.hasRoute<BrowseRoute>() ||
        currentDest.hasRoute<SavedRoute>() ||
        currentDest.hasRoute<AccountRoute>()

    var navShown by remember { mutableStateOf(true) }
    var scrollToTopSeq by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentDest) {
        navShown = true
    }

    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -10f) navShown = false
                else if (available.y > 10f) navShown = true
                return Offset.Zero
            }
        }
    }

    fun isTabSelected(tab: TopTab): Boolean = when (tab.route) {
        HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true || currentDest == null
        BrowseRoute -> currentDest?.hasRoute<BrowseRoute>() == true
        SavedRoute -> currentDest?.hasRoute<SavedRoute>() == true
        AccountRoute -> currentDest?.hasRoute<AccountRoute>() == true
        else -> false
    }

    fun navigateTopTab(route: Any, alreadySelected: Boolean = false) {
        navShown = true
        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        if (alreadySelected) {
            scrollToTopSeq++
            return
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openDetail(eprintId: Int) {
        navController.navigate(DetailRoute(eprintId))
    }

    RamaTheme(
        themeMode = settings.themeMode,
        dynamicColor = settings.dynamicColor,
        reduceMotion = settings.reduceMotion
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val widthClass = widthClassOf(maxWidth)
            val useRail = isTopLevel && widthClass.wide
            val showFloatingDock = isTopLevel && !useRail
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val dockBottomPadding = if (showFloatingDock) navBarBottom + 86.dp else navBarBottom + 16.dp
            val savedBadgeCount = downloadedPdfs.size

            CompositionLocalProvider(LocalWidthClass provides widthClass) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (showFloatingDock) Modifier.nestedScroll(hideOnScroll) else Modifier),
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            containerColor = Color.Transparent
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail(
                                        containerColor = if (settings.themeMode == ThemeMode.OLED) {
                                            Color.Black
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                        windowInsets = NavigationRailDefaults.windowInsets
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .verticalScroll(rememberScrollState()),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            topTabs.forEach { tab ->
                                                val selected = isTabSelected(tab)
                                                NavigationRailItem(
                                                    selected = selected,
                                                    onClick = { navigateTopTab(tab.route, selected) },
                                                    icon = {
                                                        DockNavIcon(
                                                            tab = tab,
                                                            selected = selected,
                                                            badgeCount = if (tab.route == SavedRoute) savedBadgeCount else 0
                                                        )
                                                    },
                                                    label = { Text(tab.label, maxLines = 1) },
                                                    modifier = Modifier.testTag(tab.testTag)
                                                )
                                            }
                                        }
                                    }
                                }

                                NavHost(
                                    navController = navController,
                                    startDestination = HomeRoute,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    composable<HomeRoute> {
                                        HomeScreen(
                                            state = homeState,
                                            settings = settings,
                                            scrollToTopTrigger = scrollToTopSeq,
                                            bottomPadding = dockBottomPadding,
                                            onSearchClick = { navigateTopTab(BrowseRoute) },
                                            onRefresh = { viewModel.refreshHome(force = true) },
                                            onRetryMyProgram = { viewModel.retryMyProgramLatest() },
                                            onSeeAllMyProgram = {
                                                if (settings.myDepartmentFilter.isNotBlank()) {
                                                    viewModel.runSearch(
                                                        SearchQuery(departmentFilterValue = settings.myDepartmentFilter)
                                                    )
                                                    navigateTopTab(BrowseRoute)
                                                }
                                            },
                                            onOpenItem = ::openDetail,
                                            onOpenGuide = { num -> viewModel.openGuidePdf(num) },
                                            onSelectProgram = { prog -> viewModel.setMyProgram(prog) },
                                            onOpenAuthorSearch = { author ->
                                                viewModel.runSearch(SearchQuery(author = author))
                                                navigateTopTab(BrowseRoute)
                                            },
                                            modifier = Modifier.statusBarsPadding()
                                        )
                                    }

                                    composable<BrowseRoute> {
                                        BrowseAndSearchScreen(
                                            state = browseState,
                                            searchHistory = searchHistory,
                                            scrollToTopTrigger = scrollToTopSeq,
                                            bottomPadding = dockBottomPadding,
                                            onSelectPillar = { viewModel.selectBrowsePillar(it) },
                                            onRunSearch = { viewModel.runSearch(it) },
                                            onExitSearch = { viewModel.exitSearchMode() },
                                            onDeleteHistory = { viewModel.deleteSearchHistory(it) },
                                            onClearHistory = { viewModel.clearSearchHistory() },
                                            onOpenDivision = { prog, yr, offset -> viewModel.openDivision(prog, yr, offset) },
                                            onOpenYear = { yr, offset -> viewModel.openYear(yr, offset) },
                                            onOpenSubject = { subj, offset -> viewModel.openSubject(subj, offset) },
                                            onSelectAuthorLetter = { href, label -> viewModel.loadCreators(href, label) },
                                            onOpenAuthor = { viewModel.openAuthor(it) },
                                            onPaginateDrill = { viewModel.paginateActiveDrill(it) },
                                            onRetryDrill = { viewModel.retryActiveDrill() },
                                            onCloseDrill = { viewModel.closeDrillDown() },
                                            onOpenItem = ::openDetail,
                                            modifier = Modifier.statusBarsPadding()
                                        )
                                    }

                                    composable<SavedRoute> {
                                        SavedLibraryScreen(
                                            bookmarks = bookmarks,
                                            downloadedPdfs = downloadedPdfs,
                                            readHistory = readHistory,
                                            offlineVaultBytes = accountState.offlineVaultBytes,
                                            scrollToTopTrigger = scrollToTopSeq,
                                            bottomPadding = dockBottomPadding,
                                            onOpenItem = ::openDetail,
                                            onRemoveBookmark = { viewModel.removeBookmark(it) },
                                            onOpenOfflinePdf = { viewModel.openOfflineEntity(it) },
                                            onDeleteOfflinePdf = { viewModel.deleteOfflinePdf(it) },
                                            onClearReadHistory = { viewModel.clearReadHistory() },
                                            modifier = Modifier.statusBarsPadding()
                                        )
                                    }

                                    composable<AccountRoute> {
                                        AccountAndSettingsScreen(
                                            authState = authState,
                                            accountState = accountState,
                                            settings = settings,
                                            scrollToTopTrigger = scrollToTopSeq,
                                            bottomPadding = dockBottomPadding,
                                            onOpenLogin = { viewModel.openLoginSheet() },
                                            onLogout = { viewModel.logout() },
                                            onRefreshDashboard = { viewModel.loadAccountDashboard() },
                                            onOpenItem = ::openDetail,
                                            onThemeModeChange = { viewModel.setThemeMode(it) },
                                            onDynamicColorChange = { viewModel.setDynamicColor(it) },
                                            onReduceMotionChange = { viewModel.setReduceMotion(it) },
                                            onSelectProgram = { viewModel.setMyProgram(it) },
                                            onCacheLimitChange = { viewModel.setMaxPdfCacheMb(it) },
                                            onClearTempCache = { viewModel.clearTempCache() },
                                            modifier = Modifier.statusBarsPadding()
                                        )
                                    }

                                    composable<DetailRoute> { entry ->
                                        val route = entry.toRoute<DetailRoute>()
                                        LaunchedEffect(route.eprintId) {
                                            viewModel.loadItemDetail(route.eprintId)
                                        }
                                        val isBookmarked by viewModel.observeIsBookmarked(route.eprintId)
                                            .collectAsStateWithLifecycle(initialValue = false)
                                        val downloadedDocs by viewModel.observeDownloadedForItem(route.eprintId)
                                            .collectAsStateWithLifecycle(initialValue = emptyList())

                                        ItemDetailScreen(
                                            eprintId = route.eprintId,
                                            state = detailState,
                                            isBookmarked = isBookmarked,
                                            downloadedDocs = downloadedDocs,
                                            onBack = { navController.popBackStack() },
                                            onRetry = { viewModel.loadItemDetail(route.eprintId) },
                                            onToggleBookmark = { viewModel.toggleBookmark(it) },
                                            onOpenDocument = { item, doc, pinOffline ->
                                                viewModel.openOrDownloadDocument(
                                                    eprintId = item.eprintId,
                                                    itemTitle = item.title,
                                                    doc = doc,
                                                    pinOffline = pinOffline
                                                )
                                            },
                                            onAuthorClick = { author ->
                                                viewModel.runSearch(SearchQuery(author = author))
                                                navigateTopTab(BrowseRoute)
                                            },
                                            onKeywordClick = { kw ->
                                                viewModel.runSearch(SearchQuery(keyword = kw))
                                                navigateTopTab(BrowseRoute)
                                            },
                                            onCitationCopied = { msg -> viewModel.showToast(msg) }
                                        )
                                    }

                                    composable<PdfReaderRoute> { entry ->
                                        val route = entry.toRoute<PdfReaderRoute>()
                                        val isPinned = downloadedPdfs.any {
                                            it.eprintId == route.eprintId && it.docId == route.docId
                                        }
                                        PdfReaderScreen(
                                            eprintId = route.eprintId,
                                            docId = route.docId,
                                            itemTitle = route.itemTitle,
                                            filename = route.filename,
                                            filePath = route.filePath,
                                            initialPage = route.initialPage,
                                            isPinnedOffline = isPinned,
                                            onBack = { navController.popBackStack() },
                                            onPinOffline = {
                                                viewModel.pinPdfFromReader(
                                                    eprintId = route.eprintId,
                                                    docId = route.docId,
                                                    itemTitle = route.itemTitle,
                                                    filename = route.filename,
                                                    currentPath = route.filePath,
                                                    isRestricted = route.isRestricted
                                                )
                                            },
                                            onPageChanged = { page, total ->
                                                viewModel.updateReadingPage(route.eprintId, route.itemTitle, page, total)
                                            },
                                            onShareError = { msg -> viewModel.showToast(msg) }
                                        )
                                    }
                                }
                            }
                        }

                        // Orion Store Floating Pill Bottom Dock
                        if (showFloatingDock) {
                            OrionFloatingDock(
                                tabs = topTabs,
                                isSelected = ::isTabSelected,
                                onSelect = { tab -> navigateTopTab(tab.route, isTabSelected(tab)) },
                                shown = navShown,
                                isOled = settings.themeMode == ThemeMode.OLED,
                                savedBadgeCount = savedBadgeCount,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }

                        // Orion Store Expressive Floating Toast Pill
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    bottom = if (showFloatingDock && navShown) 88.dp else 20.dp
                                )
                        ) { data ->
                            OrionMessage(data = data)
                        }

                        if (showLoginSheet) {
                            LoginBottomSheet(
                                isLoggingIn = accountState.isLoggingIn,
                                errorMessage = accountState.loginError,
                                onLogin = { user, pass -> viewModel.login(user, pass) },
                                onDismiss = { viewModel.dismissLoginSheet() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OrionFloatingDock(
    tabs: List<TopTab>,
    isSelected: (TopTab) -> Boolean,
    onSelect: (TopTab) -> Unit,
    shown: Boolean,
    isOled: Boolean,
    savedBadgeCount: Int,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val drop by animateFloatAsState(
        targetValue = if (shown) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dock_drop"
    )

    val cardColor = if (isOled) Color.Black else cs.surfaceContainerHigh
    val border = if (isOled) BorderStroke(1.dp, cs.outline.copy(alpha = 0.5f)) else null

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
            .graphicsLayer {
                translationY = drop * (size.height + navBottomPx + 32.dp.toPx())
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = CircleShape,
            color = cardColor,
            shadowElevation = if (reduceMotion) 2.dp else 8.dp,
            border = border
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val on = isSelected(tab)
                    val fx = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
                    val sp = MaterialTheme.motionScheme.defaultSpatialSpec<IntSize>()
                    val bg by animateColorAsState(
                        if (on) cs.secondaryContainer else Color.Transparent,
                        fx,
                        label = "tab_bg"
                    )
                    val fg by animateColorAsState(
                        if (on) cs.onSecondaryContainer else cs.onSurfaceVariant,
                        fx,
                        label = "tab_fg"
                    )
                    val src = remember(tab.testTag) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .height(50.dp)
                            .selectable(
                                selected = on,
                                interactionSource = src,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(tab) }
                            )
                            .testTag(tab.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .clip(CircleShape)
                                .background(bg)
                                .indication(src, ripple())
                        )
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompositionLocalProvider(LocalContentColor provides fg) {
                                DockNavIcon(
                                    tab = tab,
                                    selected = on,
                                    badgeCount = if (tab.route == SavedRoute) savedBadgeCount else 0
                                )
                            }
                            AnimatedVisibility(
                                visible = on,
                                enter = expandHorizontally(sp) + fadeIn(),
                                exit = shrinkHorizontally(sp) + fadeOut()
                            ) {
                                Text(
                                    text = tab.label,
                                    modifier = Modifier.padding(start = 8.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DockNavIcon(
    tab: TopTab,
    selected: Boolean,
    badgeCount: Int
) {
    val reduceMotion = LocalReduceMotion.current
    val k = remember { Animatable(1f) }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(selected, reduceMotion) {
        if (selected && !reduceMotion) {
            k.snapTo(0.75f)
            k.animateTo(1f, spec)
        } else {
            k.snapTo(1f)
        }
    }
    val icon: @Composable () -> Unit = {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
            modifier = Modifier.graphicsLayer {
                scaleX = k.value
                scaleY = k.value
            }
        )
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (badgeCount > 99) "99+" else "$badgeCount")
                }
            }
        ) {
            icon()
        }
    } else {
        icon()
    }
}
