package moe.megurine.music.ui.activities
import moe.megurine.music.ui.actions.AppActions
import moe.megurine.music.ui.actions.LocalAppActions
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import moe.megurine.music.music.playback.MiPlayAudioManager
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.HiddenLibrary
import moe.megurine.music.music.store.LocalIsWideScreen
import moe.megurine.music.music.store.LocalRailContentInset
import moe.megurine.music.music.store.LocalRailObstructionStart
import moe.megurine.music.music.store.LocalSongs
import moe.megurine.music.music.store.PlaylistCoverStore
import moe.megurine.music.music.tag.BottomSecondTab
import moe.megurine.music.music.tag.TagSettings
import moe.megurine.music.ui.components.ArtistPickerSheet
import moe.megurine.music.ui.components.BottomScrim
import moe.megurine.music.ui.components.CommentsSheet
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.DockMotion
import moe.megurine.music.ui.components.dockPresenceLayer
import moe.megurine.music.ui.components.GlassMenuOption
import moe.megurine.music.ui.components.GlassMenuSection
import moe.megurine.music.ui.components.GlassMenuSectionsPopup
import moe.megurine.music.ui.components.GlassTopBarBandDefaults
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.OpenWithSheet
import moe.megurine.music.ui.components.PlaybackQueueSheet
import moe.megurine.music.ui.components.PlaylistAddMenuPopup
import moe.megurine.music.ui.components.PlaylistJsonImportDialog
import moe.megurine.music.ui.components.PlaylistLinkImportDialog
import moe.megurine.music.ui.components.PlaylistPickerSheet
import moe.megurine.music.ui.components.PlayerStyleSheet
import moe.megurine.music.ui.components.ProfileLayoutSheet
import moe.megurine.music.ui.components.SelectionActionBar
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.rememberActionBarMotion
import moe.megurine.music.ui.components.rememberDockPresence
import moe.megurine.music.ui.components.SleepTimerSheet
import moe.megurine.music.ui.components.SourceSwitchSheet
import moe.megurine.music.ui.components.StableTopAppBarInset
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.TopBarSlotGlassButton
import moe.megurine.music.ui.components.TopBarSlotSwap
import moe.megurine.music.ui.components.SongDetailsSheet
import moe.megurine.music.ui.components.TrackMoreSheet
import moe.megurine.music.ui.components.rememberGlassTopBarBandStrength
import moe.megurine.music.ui.components.stableTopAppBarHorizontalInsets
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.LocalPageBackdrop
import moe.megurine.music.ui.effects.miuix.rememberAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberCardGlassStyleState
import moe.megurine.music.ui.glass.localGlassTopAppBarContext
import moe.megurine.music.ui.oobe.OobeHost
import moe.megurine.music.ui.player.ModernStandbyEffect
import moe.megurine.music.ui.player.MiniPlayer
import moe.megurine.music.ui.player.MiniPlayerHeight
import moe.megurine.music.ui.player.MiniPlayerToNavBarSpacing
import moe.megurine.music.ui.player.MiniPlayerWidthFraction
import moe.megurine.music.ui.player.PlayerLayer
import moe.megurine.music.ui.player.bottomBarAreaHeight
import moe.megurine.music.ui.player.rememberPlayerState
import moe.megurine.music.ui.screens.AboutAppScreen
import moe.megurine.music.ui.screens.AlbumScreen
import moe.megurine.music.ui.screens.ArtistScreen
import moe.megurine.music.ui.screens.ArtistSearchScreen
import moe.megurine.music.ui.screens.CheckUpdateScreen
import moe.megurine.music.ui.screens.DataSettingsScreen
import moe.megurine.music.ui.screens.DetailPage
import moe.megurine.music.ui.screens.DownloadSettingsScreen
import moe.megurine.music.ui.screens.EqualizerScreen
import moe.megurine.music.ui.screens.FavoritesScreen
import moe.megurine.music.ui.screens.FolderSongsScreen
import moe.megurine.music.ui.screens.FollowedArtistsScreen
import moe.megurine.music.ui.screens.HiddenFoldersScreen
import moe.megurine.music.ui.screens.HiddenSongsScreen
import moe.megurine.music.ui.screens.HomeScreen
import moe.megurine.music.ui.screens.WallpaperScreen
import moe.megurine.music.ui.screens.LabSettingsScreen
import moe.megurine.music.ui.screens.LibraryScreen
import moe.megurine.music.ui.screens.LocalAlbumDetailScreen
import moe.megurine.music.ui.screens.LocalAlbumsScreen
import moe.megurine.music.ui.screens.LibrarySearchScreen
import moe.megurine.music.ui.screens.LyricsSettingsScreen
import moe.megurine.music.ui.screens.DesktopLyricSettingsScreen
import moe.megurine.music.ui.screens.OnlinePlaylistScreen
import moe.megurine.music.ui.screens.OnlineSearchScreen
import moe.megurine.music.ui.screens.PlaybackSettingsScreen
import moe.megurine.music.ui.screens.PlayerSettingsScreen
import moe.megurine.music.ui.screens.PlaylistDetailScreen
import moe.megurine.music.ui.screens.PlaylistScreen
import moe.megurine.music.ui.screens.ProfileScreen
import moe.megurine.music.ui.screens.RankingScreen
import moe.megurine.music.ui.screens.ScanMusicScreen
import moe.megurine.music.ui.screens.SettingsScreen
import moe.megurine.music.ui.screens.SourceSettingsScreen
import moe.megurine.music.ui.search.GlassSearchOverlay
import moe.megurine.music.ui.search.PlaylistSearchScreen
import moe.megurine.music.ui.search.glassSearchBarTransition
import moe.megurine.music.ui.search.rememberGlassSearchProgress
import moe.megurine.music.music.store.WallpaperManager

import moe.megurine.music.ui.theme.MegurineTheme
import moe.megurine.music.ui.utils.WindowFocusState
import moe.megurine.music.ui.utils.applyThemeAwareSystemBars
import moe.megurine.music.ui.utils.globalTabRowWidth
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.isLargeScreen
import moe.megurine.music.ui.utils.isTabRowWidthLimited
import moe.megurine.music.ui.utils.rememberWindowSizeDp
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.NotInterested
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitionScope
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import moe.megurine.music.ui.utils.displayCutoutPadding
import moe.megurine.music.ui.theme.AppColors

import android.graphics.Color as AndroidColor
import android.app.Activity
import android.content.ComponentName
import android.provider.MediaStore
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.result.IntentSenderRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.PlayStats
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.Downloader
import moe.megurine.music.music.api.ListenMoeController
import moe.megurine.music.music.api.PlaylistImporter
import moe.megurine.music.music.api.WebDavApi
import moe.megurine.music.music.playback.MediaCache
import moe.megurine.music.music.playback.PlayMode
import moe.megurine.music.music.playback.PlaybackService
import moe.megurine.music.ui.utils.AnimationBooster
import moe.megurine.music.ui.utils.BottomFloatingHeight
import moe.megurine.music.ui.utils.BottomFloatingWidthFraction
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortTarget

private const val LaunchPrefs = "launch"
private const val KeyNotificationRequested = "notification_requested"

private fun Context.shouldRequestNotificationPermission(): Boolean {
    val prefs = applicationContext.getSharedPreferences(LaunchPrefs, Context.MODE_PRIVATE)
    if (prefs.getBoolean(KeyNotificationRequested, false)) return false
    prefs.edit().putBoolean(KeyNotificationRequested, true).apply()
    val granted = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
    if (granted) return false
    return runCatching {
        val info = packageManager.getPackageInfo(packageName, 0)
        info.firstInstallTime == info.lastUpdateTime
    }.getOrDefault(false)
}


class MainActivity : ComponentActivity() {
    private lateinit var appActions: AppActions
    companion object {
        val pendingOpenUris = MutableStateFlow<List<String>>(emptyList())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        applyThemeAwareSystemBars()
        WallpaperManager.init(this)
        captureOpenIntent(intent)
        setContent {
            MegurineTheme {
                appActions = LocalAppActions.current
                val context = LocalContext.current
                val notifLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { }
                OobeHost(
                    onEntered = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                ) {
                    MegurineApp()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureOpenIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        WindowFocusState.focused = hasFocus
        super.onWindowFocusChanged(hasFocus)
    }

    @Suppress("DEPRECATION")
    private fun captureOpenIntent(intent: Intent?) {
        if (intent == null) return
        val uris = buildList {
            when (intent.action) {
                Intent.ACTION_VIEW -> intent.data?.let { add(it.toString()) }
                Intent.ACTION_SEND ->
                    intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { add(it.toString()) }
                Intent.ACTION_SEND_MULTIPLE ->
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
                        ?.forEach { add(it.toString()) }
            }
        }
        if (uris.isNotEmpty()) pendingOpenUris.value = uris
    }

    override fun onStop() {
        appActions.playback.saveSession()
        super.onStop()
    }

    override fun onDestroy() {
        MiPlayAudioManager.releaseShared()
        CoverLoader.clearPinned()
        super.onDestroy()
    }
}
@Composable
fun MegurineApp() {
    val appActions = LocalAppActions.current
    val context = LocalContext.current
    PerfProbe.enabled = context.packageName.endsWith(".diag")
    PerfProbe.mark("MegurineApp")
    val screenView = LocalView.current
    LaunchedEffect(Unit) {
        val window = (screenView.context as? Activity)?.window
        AnimationBooster.initialize(context, window)
        launch(Dispatchers.IO) {
            val _ = runCatching { appActions.stream.rankingBoards() }
        }
    }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val libraryPermissionKey = "library_audio_permission_requested"
    val libraryPermissionPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("library_permission", Context.MODE_PRIVATE)
    }
    val libraryPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scope.launch {
                val settings = appActions.library.settings.value
                val customFolders = (settings.scanFolders + settings.downloadTreeUri)
                    .filter { it.isNotBlank() }
                    .distinct()
                appActions.local.scan(
                    context = context,
                    skipShortAudio = settings.skipShortAudio,
                    customFolders = customFolders,
                    shortAudioMinSeconds = settings.shortAudioMinSeconds,
                )
            }
        }
    }
    val selectedTab = remember { mutableIntStateOf(appActions.library.defaultHomeTab.value.coerceIn(0, 3)) }

    val windowSize = rememberWindowSizeDp()
    val wideScreen = isLargeScreen(windowSize)
    val expandRail = windowSize.width >= 1200.dp
    val railState = rememberGlassNavigationRailState(initialExpanded = expandRail)
    LaunchedEffect(expandRail) {
        railState.expanded = expandRail
    }

    val railInset: () -> Dp = remember(wideScreen, railState) {
        {
            if (wideScreen) {
                (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) *
                    railState.progress
            } else {
                0.dp
            }
        }
    }

    val railNavInsets = remember(railInset) {
        object : WindowInsets {
            override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int =
                with(density) { railInset().roundToPx() }

            override fun getRight(density: Density, layoutDirection: LayoutDirection): Int = 0
            override fun getTop(density: Density): Int = 0
            override fun getBottom(density: Density): Int = 0
        }
    }

    val cutoutPadding = displayCutoutPadding()
    val cutoutStart = cutoutPadding.calculateStartPadding(LayoutDirection.Ltr)

    val cutoutEnd = cutoutPadding.calculateEndPadding(LayoutDirection.Ltr)
    val navCornerRadius = rememberNavSystemCornerRadius()

    val pagerState = rememberPagerState(
        initialPage = appActions.library.defaultHomeTab.value.coerceIn(0, 3),
        pageCount = { 4 },
    )
    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )
    val navJob = remember { mutableStateOf<Job?>(null) }
    val isNavigating = remember { mutableStateOf(false) }

    val selectTab: (Int) -> Unit = { index ->
        if (index == 2 && !libraryPermissionPrefs.getBoolean(libraryPermissionKey, false)) {
            libraryPermissionPrefs.edit().putBoolean(libraryPermissionKey, true).apply()
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_AUDIO,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                libraryPermissionLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
            }
        }
        if (index != selectedTab.intValue) {
            AnimationBooster.standard()
            navJob.value?.cancel()
            selectedTab.intValue = index
            isNavigating.value = true
            navJob.value = scope.launch {
                val myJob = coroutineContext.job
                try {
                    pagerState.springAnimateToPage(index)
                } finally {
                    if (navJob.value == myJob) {
                        isNavigating.value = false
                        if (pagerState.currentPage != index) selectedTab.intValue = pagerState.currentPage
                    }
                }
            }
        }
    }

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMode by remember {
        mutableStateOf(
            if (TagSettings.state.value.onlinePlaybackEnabled) SearchMode.Online else SearchMode.Library,
        )
    }
    var playlistSearchSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var favoritesSearchSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searchArtistName by remember { mutableStateOf("") }
    var searchArtistPluginId by remember { mutableStateOf("") }

    val searchScrollStrength = remember { mutableStateOf(0f) }

    val searchOverlayProgress = rememberGlassSearchProgress(searchExpanded)
    val homeScrollBehavior = MiuixScrollBehavior()
    val rankingScrollBehavior = MiuixScrollBehavior()
    // 曲库三个页签各自独立折叠状态，避免切换时顶栏错位/抽搐。
    val libraryBehavior0 = MiuixScrollBehavior()
    val libraryBehavior1 = MiuixScrollBehavior()
    val libraryBehavior2 = MiuixScrollBehavior()
    val libraryPageBehaviors = listOf(libraryBehavior0, libraryBehavior1, libraryBehavior2)
    // 顶栏专用 behavior：其 heightOffset 由 LibraryScreen 按 pager 连续位置插值驱动，
    // 让"本地/文件夹"切换栏随手指/翻页动画连续上下移动，而不是瞬间跳变或二次回弹。
    val libraryTopBarBehavior = MiuixScrollBehavior()
    val libraryScrollBehavior = MiuixScrollBehavior()
    val profileScrollBehavior = MiuixScrollBehavior()

    val playerState = rememberPlayerState()
    ModernStandbyEffect(playerState)
    val rootDark = isAppDarkTheme()
    LaunchedEffect(rootDark, playerState.isExpanded) {
        if (!playerState.isExpanded) (context as? Activity)?.applyThemeAwareSystemBars(rootDark)
    }

    PlayerCoverPrefetch(playerState)

    val appState = remember(context, haptic, scope) { MainAppState(context, haptic, scope, appActions) }
    val route = appState.route
    val pushRoute: (MusicRoute) -> Unit = appState::pushRoute

    fun popRoute() = appState.popRoute()

    val navigateFromPlayer: (MusicRoute) -> Unit = { nextRoute ->
        playerState.collapse()
        appState.pushRoute(nextRoute)
    }

    var homeDockCollapsed by remember { mutableStateOf(false) }

    val miniPlayerShift by animateDpAsState(
        targetValue = if (wideScreen || homeDockCollapsed) {
            0.dp
        } else if (route == null && !searchExpanded) 0.dp else MiniPlayerHeight + MiniPlayerToNavBarSpacing,
        animationSpec = tween(durationMillis = 380),
        label = "miniPlayerShift",
    )

    var moreSong by remember { mutableStateOf<Song?>(null) }
    var moreDelete by remember { mutableStateOf<((Song) -> Unit)?>(null) }
    var moreDeleteLabel by remember { mutableStateOf("删除歌曲") }
    var moreDeleteIcon by remember { mutableStateOf<ImageVector>(MiuixIcons.Symbol.Delete.toImageVector()) }
    var moreFromFavorites by remember { mutableStateOf(false) }
    var moreFromPlayer by remember { mutableStateOf(false) }
    var commentsSong by remember { mutableStateOf<Song?>(null) }
    var detailSong by remember { mutableStateOf<Song?>(null) }
    var sourceSwitchSong by remember { mutableStateOf<Song?>(null) }
    var openWithSong by remember { mutableStateOf<Song?>(null) }
    var artistPickerSong by remember { mutableStateOf<Song?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createForSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showProfileLayoutSheet by remember { mutableStateOf(false) }
    var showPlayerStyleSheet by remember { mutableStateOf(false) }
    var selectionBar by remember { mutableStateOf<SelectionBarState?>(null) }
    val selectionActive = selectionBar != null
    val selectionDock = rememberDockPresence(!selectionActive)
    val dockFullyShown by remember(selectionDock) { derivedStateOf { selectionDock.value >= 0.999f } }

    val dockBarVisible = route == null && !searchExpanded && !wideScreen
    val homeDockActive = dockBarVisible && !selectionActive
    val dockTracking = homeDockActive && !playerState.isExpanded

    var libraryTab by rememberSaveable { mutableIntStateOf(0) }
    // 曲库切页进行中标志：pager 翻页动画期间 contentOffset 会镜像突变，
    // dock 检测需跳过，否则底部播放条会跳一下。
    var librarySwitching by remember { mutableStateOf(false) }
    LaunchedEffect(libraryTab) {
        librarySwitching = true
        kotlinx.coroutines.delay(420L)
        librarySwitching = false
    }

    val dockScrollThreshold = with(LocalDensity.current) { 28.dp.toPx() }
    LaunchedEffect(
        selectedTab.intValue,
        dockTracking,
        homeScrollBehavior,
        rankingScrollBehavior,
        libraryScrollBehavior,
        profileScrollBehavior,
    ) {
        if (!dockTracking) return@LaunchedEffect
        val behavior = when (selectedTab.intValue) {
            0 -> homeScrollBehavior
            1 -> rankingScrollBehavior
            2 -> libraryScrollBehavior
            else -> profileScrollBehavior
        }
        var lastOffset = behavior.state.contentOffset
        var accumulated = 0f
        snapshotFlow { behavior.state.contentOffset }.collect { offset ->
            val delta = offset - lastOffset
            lastOffset = offset
            // 曲库左右切页签动画期间，contentOffset 会因镜像到不同页而突变，
            // 这不是用户滚动；跳过以免 dock 折叠翻转导致底部播放条跳一下。
            if (selectedTab.intValue == 2 && librarySwitching) return@collect
            if (delta == 0f) return@collect

            if ((accumulated > 0f && delta < 0f) || (accumulated < 0f && delta > 0f)) {
                accumulated = 0f
            }
            accumulated += delta
            if (accumulated <= -dockScrollThreshold) {
                homeDockCollapsed = true
                accumulated = 0f
            } else if (accumulated >= dockScrollThreshold) {
                homeDockCollapsed = false
                accumulated = 0f
            }
        }
    }

    val dockTarget = if (homeDockCollapsed) 1f else 0f
    val dockProgress by animateFloatAsState(
        targetValue = dockTarget,

        animationSpec = tween(
            durationMillis = if (homeDockCollapsed) 440 else 340,
            easing = FastOutSlowInEasing,
        ),
        label = "homeDockCollapse",
    )

    val dockBarTarget = if (homeDockCollapsed && homeDockActive) 1f else 0f
    val dockBarProgress by animateFloatAsState(
        targetValue = dockBarTarget,
        animationSpec = tween(
            durationMillis = if (homeDockActive && homeDockCollapsed) 440 else 340,
            easing = FastOutSlowInEasing,
        ),
        label = "homeDockBarCollapse",
    )
    val dockShrink = dockCollapseShrink(progress = dockProgress)

    val dockBarShrink = dockCollapseShrink(progress = dockBarProgress)

    val dockDrop = dockProgress * dockProgress

    val dockTransitioning = dockProgress != dockTarget || dockBarProgress != dockBarTarget

    val dockPresence by animateFloatAsState(
        targetValue = if (dockBarVisible) 1f else 0f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "homeDockPresence",
    )
    val dockSearchSize = BottomFloatingHeight
    val dockGap = 8.dp

    fun exitSelection() {
        selectionBar?.onExit?.invoke()
        selectionBar = null
    }
    var pickerSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var exportJson by remember { mutableStateOf<String?>(null) }

    var addMenuExpanded by remember { mutableStateOf(false) }
    val addMenuAnchor = rememberGlassPopupAnchor()

    val playStats by PlayStats.state.collectAsStateWithLifecycle()
    val libraryPlayCounts = remember(playStats) { playStats.mapValues { it.value.count } }
    val librarySort by appActions.library.librarySort.collectAsStateWithLifecycle()
    val libraryLocalSortKey = librarySort.local.key
    val libraryLocalSortDescending = librarySort.local.descending
    val libraryCloudSortKey = librarySort.cloud.key
    val libraryCloudSortDescending = librarySort.cloud.descending
    val librarySortAnchor = rememberGlassPopupAnchor()
    var librarySortMenuExpanded by remember { mutableStateOf(false) }
    // 顶栏「多选」按钮点击令牌：递增后 LibraryScreen 进入多选态。
    var libraryEnterSelection by remember { mutableIntStateOf(0) }
    LaunchedEffect(selectedTab.intValue, selectionActive) {
        if (selectedTab.intValue != 2 || selectionActive) librarySortMenuExpanded = false
    }
    var showLinkImport by remember { mutableStateOf(false) }
    var linkImportBusy by remember { mutableStateOf(false) }
    var linkImportStatus by remember { mutableStateOf<String?>(null) }
    var linkImportJob by remember { mutableStateOf<Job?>(null) }
    var showJsonImport by remember { mutableStateOf(false) }
    var jsonImportBusy by remember { mutableStateOf(false) }
    var jsonImportStatus by remember { mutableStateOf<String?>(null) }
    var jsonImportJob by remember { mutableStateOf<Job?>(null) }

    var confirmDeletePlaylists by remember { mutableStateOf<List<Playlist>>(emptyList()) }

    var hideSongsConfirm by remember { mutableStateOf(emptyList<Song>()) }
    val rootView = LocalView.current
    val focusManager = LocalFocusManager.current
    val imm = remember {
        context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    }

    fun hideKeyboard() {
        focusManager.clearFocus()
        rootView.clearFocus()
        imm?.hideSoftInputFromWindow(rootView.windowToken, 0)
    }

    val overlayVisible = route != null || moreSong != null || pickerSongs.isNotEmpty() ||
        showCreateDialog || renameTarget != null ||
        showQueueSheet || showSleepTimer || showProfileLayoutSheet || showPlayerStyleSheet || confirmDeletePlaylists.isNotEmpty() ||
        appState.downloadDeleteConfirm != null ||
        appState.rematchRequest != null ||
        showLinkImport || showJsonImport || addMenuExpanded

    TabSwitchEffects(
        selectedTab = selectedTab,
        isNavigating = isNavigating,
        pagerState = pagerState,
        overlayVisible = overlayVisible,
        onHideKeyboard = { hideKeyboard() },
    )

    DisposableEffect(context) {
        val owner = context as? LifecycleOwner
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (playerState.isExpanded) hideKeyboard()
            }
        }
        owner?.lifecycle?.addObserver(obs)
        onDispose { owner?.lifecycle?.removeObserver(obs) }
    }

    fun openMore(
        song: Song,
        delete: ((Song) -> Unit)?,
        label: String,
        fromFavorites: Boolean = false,
        fromPlayer: Boolean = false,
        deleteIcon: ImageVector = MiuixIcons.Symbol.Delete.toImageVector(),
    ) {
        hideKeyboard()
        if (song.isCloud) {
            moreDelete = { target ->
                scope.launch {
                    val message = WebDavApi.delete(target).fold(
                        onSuccess = { "已从云端删除" },
                        onFailure = { it.message ?: "删除失败" },
                    )
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
            moreDeleteLabel = "从云端删除歌曲"
        } else {
            moreDelete = delete
            moreDeleteLabel = label
        }
        moreDeleteIcon = deleteIcon
        moreFromFavorites = fromFavorites
        moreFromPlayer = fromPlayer
        moreSong = song
    }

    fun finishDownloadDelete(mediaSongs: List<Song>, mediaOk: Boolean) =
        appState.finishDownloadDelete(mediaSongs, mediaOk)

    val delLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val mediaOk = result.resultCode == Activity.RESULT_OK
        appState.finishDownloadDelete(appState.pendingMediaDelete, mediaOk)
    }

    fun startDownloadDelete(targets: List<Song>) = appState.startDownloadDelete(targets) { sender ->
        delLauncher.launch(IntentSenderRequest.Builder(sender).build())
    }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {  },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            runCatching { if (future.isDone) future.get().release() }.let {}
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        showJsonImport = true
        jsonImportBusy = true
        jsonImportStatus = "读取文件中…"
        jsonImportJob = scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                } ?: throw IllegalStateException("无法读取该文件")
                val res = PlaylistImporter.importFromJson(
                    text = text,
                    localSongs = appActions.local.songs.value,
                    onlineEnabled = TagSettings.state.value.onlinePlaybackEnabled,
                ) { done, total ->
                    jsonImportStatus = "匹配歌曲 $done/$total"
                }
                val playlist = appActions.library.createPlaylist(res.name)
                var added = 0
                res.songs.forEach { if (appActions.library.addSongToPlaylist(playlist.id, it)) added++ }
                Toast.makeText(context, "已添加歌单，共${added}首歌曲", Toast.LENGTH_LONG).show()
                jsonImportBusy = false
                jsonImportStatus = null
                showJsonImport = false
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                jsonImportBusy = false
                jsonImportStatus = null
                Toast.makeText(context, e.message ?: "导入失败", Toast.LENGTH_LONG).show()
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val payload = exportJson
        exportJson = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                } ?: error("无法写入文件")
            }.onSuccess {
                Toast.makeText(context, "歌单已导出", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "导出失败：${it.message ?: "未知错误"}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val backgroundColor = MiuixTheme.colorScheme.surface

    val animatedWallpaperBgColor = backgroundColor

    val backdrop = rememberLayerBackdrop(backgroundColor = backgroundColor)

    val navDisplayBackdrop = rememberLayerBackdrop(backgroundColor = backgroundColor)

    val searchPageBackdrop = key(backgroundColor) {
        rememberLayerBackdrop(
            backgroundColor = backgroundColor,
            onDrawUnderlay = {},
        )
    }

    val searchPageBackdropState = rememberUpdatedState<Backdrop?>(searchPageBackdrop)

    val activeBackdrop: Backdrop = navDisplayBackdrop

    fun contentPlayable(uri: Uri): Boolean = appState.contentPlayable(uri)

    fun localSongPlayable(raw: String): Boolean = appState.localSongPlayable(raw)

    fun clearOverlays() {
        moreSong = null
        artistPickerSong = null
        commentsSong = null
        sourceSwitchSong = null
        showSleepTimer = false
        showQueueSheet = false
        showProfileLayoutSheet = false
        playerState.collapse()
        searchExpanded = false
    }

    fun openMatchedArtist(name: String, fallbackId: String = "", pluginId: String = "") =
        appState.openMatchedArtist(name, fallbackId, pluginId, ::clearOverlays)

    fun openMatchedAlbum(
        name: String,
        artist: String,
        fallbackId: String = "",
        pluginId: String = "",
        albumMid: String = "",
    ) = appState.openMatchedAlbum(name, artist, fallbackId, pluginId, albumMid, ::clearOverlays)

    /** 播放页标题/歌手点击与更多菜单共用同一套跳转逻辑。 */
    fun openAlbumForSong(song: Song) {
        val entry = appActions.stream.entrySong(song)
        openMatchedAlbum(
            name = entry.albumText,
            artist = entry.artists.firstOrNull().orEmpty(),
            fallbackId = entry.albumId,
            pluginId = appActions.stream.entryPluginId(song),
            albumMid = entry.albumMid,
        )
    }

    fun openArtistForSong(song: Song) {
        val entry = appActions.stream.entrySong(song)
        val plugin = appActions.stream.entryPluginId(song)
        when {
            entry.artists.size > 1 -> artistPickerSong = entry
            entry.artists.isEmpty() -> openMatchedArtist(
                name = entry.artistText,
                pluginId = plugin,
            )
            else -> openMatchedArtist(
                name = entry.artists.first(),
                fallbackId = entry.artistIds.firstOrNull().orEmpty(),
                pluginId = plugin,
            )
        }
    }

    playerState.onOpenAlbum = ::openAlbumForSong
    playerState.onOpenArtist = ::openArtistForSong

    fun playList(
        songs: List<Song>,
        index: Int,
        hapticFeedback: Boolean = true,
        preferFirstSource: Boolean = false,
        onUnavailableSource: ((Song) -> Unit)? = null,
    ) = appState.playList(songs, index, hapticFeedback, preferFirstSource, onUnavailableSource)

    fun shuffleList(
        songs: List<Song>,
        preferFirstSource: Boolean = false,
        onUnavailableSource: ((Song) -> Unit)? = null,
    ) = appState.shuffleList(songs, preferFirstSource, onUnavailableSource)

    val openUris by MainActivity.pendingOpenUris.collectAsStateWithLifecycle()
    LaunchedEffect(openUris) {
        if (openUris.isEmpty()) return@LaunchedEffect
        val incoming = withContext(Dispatchers.IO) {
            openUris.mapNotNull { raw ->
                runCatching { appActions.local.songFromUri(context, Uri.parse(raw)) }.getOrNull()
            }
        }
        MainActivity.pendingOpenUris.value = emptyList()
        if (incoming.isNotEmpty()) playList(incoming, 0, hapticFeedback = false)
    }

    val predictiveBack = appActions.library.settings.collectAsStateWithLifecycle().value.predictiveBack
    val librarySettings by appActions.library.settings.collectAsStateWithLifecycle()
    val tagSettings by TagSettings.state.collectAsStateWithLifecycle()
    val onlineEnabled = tagSettings.onlinePlaybackEnabled
    val effectiveSecondTab = TagSettings.effectiveSecondTab()
    val libraryTabTitles = if (librarySettings.showCloudTab) {
        LIBRARY_TAB_TITLES
    } else {
        listOf("本地", "文件夹")
    }
    // showCloudTab 关闭（默认）时只有 2 个页签；rememberSaveable 可能残留旧的 libraryTab=2
    // （云端页），会导致 selectedIndex 越界、状态错位。云端页签数变化时夹紧到有效范围。
    LaunchedEffect(librarySettings.showCloudTab) {
        if (libraryTab >= libraryTabTitles.size) {
            libraryTab = libraryTabTitles.lastIndex
        }
    }
    fun libraryPageOf(tabIndex: Int): Int =
        if (librarySettings.showCloudTab || tabIndex == 0) tabIndex else 2

    // 顶栏的 heightOffsetLimit 由 GlassTopAppBar 测量大标题得出。同步给各页 behavior，
    // 否则列表页 behavior 的 limit 为 0，滚动会被 clamp 到 0（文件夹页划不动）。
    LaunchedEffect(libraryTopBarBehavior.state.heightOffsetLimit) {
        val limit = libraryTopBarBehavior.state.heightOffsetLimit
        if (limit != 0f) libraryPageBehaviors.forEach { it.state.heightOffsetLimit = limit }
    }
    // 顶栏折叠量改由 LibraryScreen 内部按 pager 连续滑动位置插值驱动（见其
    // topBarScrollBehavior 参数），这里不再用独立 Animatable 做二次动画，避免
    // 与翻页/拖拽打架造成切换栏回弹抽搐。

    BackHandler(enabled = selectionActive) { exitSelection() }

    BackHandler(enabled = !predictiveBack && appState.navBackStack.size > 1 && !selectionActive) { popRoute() }

    BackHandler(enabled = searchExpanded && !selectionActive && !playerState.isExpanded) {
        searchExpanded = false
    }

    val advancedMaterial = rememberAdvancedMaterialEnabled()

    val navDimAmount = if (appState.suppressDimNavId >= 0 && route?.navId == appState.suppressDimNavId) 0f else 0.5f

    val activePageLayer = remember { mutableStateOf<Backdrop?>(navDisplayBackdrop) }

    val playerPageLayer = rememberLayerBackdrop()
    var pageLayerBeforePlayer by remember { mutableStateOf<Backdrop?>(null) }
    LaunchedEffect(playerState.isExpanded) {
        AnimationBooster.critical()
        if (playerState.isExpanded) {
            pageLayerBeforePlayer = activePageLayer.value
            activePageLayer.value = playerPageLayer
        } else if (activePageLayer.value === playerPageLayer) {
            activePageLayer.value = pageLayerBeforePlayer ?: navDisplayBackdrop
        }
    }

    val sheetBackdrop: Backdrop? = when {
        playerState.isExpanded -> playerPageLayer
        searchExpanded -> searchPageBackdrop
        else -> null
    }

    val cardGlassStyle = rememberCardGlassStyleState()

    CompositionLocalProvider(
        LocalAdvancedMaterialEnabled provides advancedMaterial,
        LocalActiveBackdrop provides navDisplayBackdrop,
        LocalCardGlassStyle provides cardGlassStyle,
        LocalPageBackdrop provides activePageLayer,
        LocalIsWideScreen provides wideScreen,
        LocalRailContentInset provides railInset,

        LocalRailObstructionStart provides {
            if (wideScreen && !railState.expanded && railState.collapsedWidth > 0.dp) {
                railState.collapsedStart
            } else {
                null
            }
        },
    ) {
    Scaffold(
        containerColor = AppColors.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        popupHost = { ThemedPopupHost() },
    ) { _ ->
    Box(modifier = Modifier.fillMaxSize().background(backgroundColor)) {
        val noPredictiveBackOwner = remember {
            object : NavigationEventDispatcherOwner {
                override val navigationEventDispatcher =
                    NavigationEventDispatcher().also { it.isEnabled = false }
            }
        }

        val withinPageBack = selectionActive || searchExpanded || playerState.isExpanded
        val systemNavEventOwner = LocalNavigationEventDispatcherOwner.current
        val navEventOwner = systemNavEventOwner
            ?.takeIf { predictiveBack && !withinPageBack }
            ?: noPredictiveBackOwner

        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(navDisplayBackdrop),
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = playerState.sheet.progress }
                .background(MiuixTheme.colorScheme.surface),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - PlayerPageShrink * playerState.sheet.progress
                    scaleX = scale
                    scaleY = scale
                    clip = scale < 1f
                    shape = RoundedCornerShape(if (clip) navCornerRadius / scale else 0.dp)
                },
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val blur = if (advancedMaterial) PlayerPageMaxBlurPx * playerState.sheet.progress else 0f
                    renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Clamp) else null
                },
        ) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides navEventOwner) {
        val navDisplay: @Composable (Modifier) -> Unit = { navModifier ->
        NavDisplay(
            backStack = appState.navBackStack,

            modifier = navModifier
                .graphicsLayer {
                    alpha = if (searchExpanded || searchOverlayProgress.value > 0f) {
                        (1f - searchOverlayProgress.value).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                },

            onBack = {
                if (selectionActive) exitSelection() else popRoute()
            },
            transition = NavTransitions.MiuixDefault,
            effects = NavDisplayEffects(
                enableCornerClip = true,

                cornerClipRadius = if (wideScreen) 0.dp else navCornerRadius,
                dimAmount = navDimAmount,
                backdropColor = animatedWallpaperBgColor,
            ),
        ) {
            entry<RootRoute>(transition = RootKeepAliveTransition) {
    DisposableEffect(Unit) {
        if (!playerState.isExpanded) activePageLayer.value = navDisplayBackdrop
        onDispose { }
    }

    var actionsSnapshot by remember { mutableStateOf<SelectionBarState?>(null) }
    LaunchedEffect(selectionBar) {
        if (selectionBar != null) actionsSnapshot = selectionBar
    }

    val topActionsContent: (@Composable (Int) -> Unit) = { pageTab ->
        TopBarSlotSwap(
            selecting = selectionActive,
            align = Alignment.CenterEnd,
            selectingContent = {
                val bar = selectionBar ?: actionsSnapshot
                val extra = bar?.singleAction
                val selectAll = bar?.selectAllAction
                Row {
                    if (selectAll != null) {
                        TopBarSlotGlassButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                selectAll.onClick()
                            },
                        ) {
                            TopBarIcon(
                                imageVector = selectAll.icon,
                                contentDescription = selectAll.label,
                                tint = (selectAll.tint).takeOrElse { MiuixTheme.colorScheme.onSurface },
                            )
                        }

                        if (extra != null) Spacer(Modifier.width(10.dp))
                    }

                    if (extra != null) {
                        TopBarSlotGlassButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                extra.onClick()
                            },
                        ) {
                            TopBarIcon(
                                imageVector = extra.icon,
                                contentDescription = extra.label,
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            normal = {
                when (pageTab) {
                    0 -> Unit

                    1 -> Unit

                    2 -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TopBarSlotGlassButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                searchQuery = ""
                                searchMode = SearchMode.Library
                                searchExpanded = true
                            },
                        ) {
                            TopBarIcon(
                                symbol = MiuixIcons.Symbol.Search,
                                contentDescription = "搜索",
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        // 多选入口：进入批量选择（本地/云端歌曲页；文件夹页无此能力）。
                        // 用映射后的页序号判断：隐藏云端页签时 libraryTab=1 实际是文件夹页(2)。
                        if (libraryPageOf(libraryTab) != 2) {
                            TopBarSlotGlassButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    libraryEnterSelection++
                                },
                            ) {
                                TopBarIcon(
                                    imageVector = MiuixIcons.Symbol.SelectAll.toImageVector(),
                                    contentDescription = "多选",
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (libraryPageOf(libraryTab) != 2) {
                            TopBarSlotGlassButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    librarySortMenuExpanded = !librarySortMenuExpanded
                                },
                                modifier = Modifier.glassPopupAnchor(
                                    anchor = librarySortAnchor,
                                    cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                    floating = true,
                                ),
                            ) {
                                TopBarIcon(
                                    symbol = MiuixIcons.Symbol.Tune,
                                    contentDescription = "排序方式",
                                    modifier = Modifier.glassPopupAnchorContent(librarySortAnchor),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    3 -> TopBarSlotGlassButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            navigateFromPlayer(MusicRoute.SettingsHome())
                        },
                    ) {
                        TopBarIcon(
                            symbol = MiuixIcons.Symbol.Settings,
                            contentDescription = "设置",
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
        )
    }

    @Composable
    fun HomeTopBar(tab: Int, glassBackdrop: Backdrop) {
        val selectedHere by remember(tab) { derivedStateOf { selectedTab.intValue == tab } }
        val selectionHere = selectionActive && selectedHere
        val title = if (selectionHere) {
            "已选择 ${selectionBar?.count ?: 0} 项"
        } else if (tab == 1) {
            // 第二页标题跟随实际页签（榜单/专辑），与底部导航 secondTabLabel 保持一致。
            effectiveSecondTab.label
        } else {
            TAB_TITLES[tab]
        }

        var shownTitle by remember { mutableStateOf(title) }
        val titleFade = remember { Animatable(1f) }
        var lastSelectionHere by remember { mutableStateOf(selectionHere) }
        LaunchedEffect(selectionHere, title) {
            val modeChanged = selectionHere != lastSelectionHere
            lastSelectionHere = selectionHere
            if (!modeChanged) {
                shownTitle = title
                return@LaunchedEffect
            }
            titleFade.animateTo(0f, tween(90, easing = FastOutSlowInEasing))
            shownTitle = title
            titleFade.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
        }
        val pageScrollBehavior = when (tab) {
            0 -> homeScrollBehavior
            1 -> rankingScrollBehavior
            // 曲库顶栏始终用同一个专用 behavior，切换页签时通过动画平滑过渡其
            // heightOffset，让切换栏随动画连续上下移动（见下方 libraryTopBar 同步逻辑）。
            2 -> libraryTopBarBehavior
            else -> profileScrollBehavior
        }

        val bottomContentCollapse = remember(pageScrollBehavior, wideScreen) {
            derivedStateOf {
                val state = pageScrollBehavior.state
                if (wideScreen || state.heightOffsetLimit == 0f) {
                    0f
                } else {
                    state.collapsedFraction.coerceIn(0f, 1f)
                }
            }
        }
        val collapsed = bottomContentCollapse.value
        val rankingTabTopPadding = 12.dp * (1f - collapsed) + 6.dp * collapsed
        val rankingTabBottomPadding = 24.dp * (1f - collapsed) + 12.dp * collapsed

        val libraryTabTopPadding = rankingTabTopPadding
        val libraryTabBottomPadding = 12.dp
        val rawBandStrength = rememberGlassTopBarBandStrength(
            scrollBehavior = pageScrollBehavior,
            expandable = !wideScreen,
        )

        val pageInViewport by remember(tab) {
            derivedStateOf {
                abs(
                    pagerState.currentPage + pagerState.currentPageOffsetFraction - tab,
                ) < 0.99f
            }
        }
        val pageBandFade = animateFloatAsState(
            targetValue = if (pageInViewport) 1f else 0f,
            animationSpec = tween(200),
            label = "homeTopBarBandFade",
        )
        val bandStrength: () -> Float = {
            rawBandStrength() * pageBandFade.value
        }
        val tabRowWidthLimited = isTabRowWidthLimited()
        GlassTopBarBandHost(
            backdrop = glassBackdrop,
            advanced = advancedMaterial,
            strength = bandStrength,
            bottomContentHeight = when (tab) {
                1 -> GlassTabRowDefaults.Height + rankingTabTopPadding + rankingTabBottomPadding
                2 -> GlassSegmentedTabRowDefaults.Height + libraryTabTopPadding + libraryTabBottomPadding
                3 -> 12.dp
                else -> 0.dp
            },
        ) {
        StableTopAppBarInset {
        GlassTopAppBar(
            title = shownTitle,
            largeTitle = shownTitle,
            contentModifier = Modifier
                .stableTopAppBarHorizontalInsets()
                .windowInsetsPadding(railNavInsets)
                .glassSearchBarTransition(searchExpanded) { 1f },
            expandable = !wideScreen,
            subtitle = "",
            backdrop = if (advancedMaterial) glassBackdrop else null,
            progressiveBlur = false,
            defaultWindowInsetsPadding = false,
            bandBrush = GlassTopBarBandDefaults.TransparentBrush,
            bandOverhang = 0.dp,
            scrollBehavior = pageScrollBehavior,
            titleAlpha = { (if (wideScreen) railState.progress else 1f) * titleFade.value },
            navigationIcon = {
                TopBarSlotSwap(
                    selecting = selectionHere,
                    align = Alignment.CenterStart,
                    normal = {},
                    selectingContent = {
                        TopBarSlotGlassButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            exitSelection()
                        }) {
                            TopBarIcon(
                                symbol = MiuixIcons.Symbol.Close1,
                                contentDescription = "取消多选",
                                tint = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                    },
                )
            },
            actions = {
                if (!selectionActive || selectedHere) topActionsContent(tab)
            },
            bottomContent = {
                if (tab == 2) {
                    @Suppress("UNCHECKED_CAST")
                    val barContext = localGlassTopAppBarContext
                            as ProvidableCompositionLocal<Any?>
                    CompositionLocalProvider(barContext provides null) {
                        GlassSegmentedTabRow(
                            tabs = libraryTabTitles,
                            selectedIndex = libraryTab,
                            onSelect = { index ->
                                if (index != libraryTab) {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    libraryTab = index
                                }
                            },
                            backdrop = glassBackdrop,
                            surfaceAlpha = if (advancedMaterial) 1f else 0f,
                            trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .padding(
                                    top = libraryTabTopPadding,
                                    bottom = libraryTabBottomPadding,
                                )
                                .globalTabRowWidth(tabRowWidthLimited),
                        )
                    }
                }
            },
        )
        }
        }
    }

                Scaffold(
                    modifier = Modifier
                        .then(if (searchExpanded) Modifier.clearAndSetSemantics { } else Modifier),
                    containerColor = animatedWallpaperBgColor,
                    popupHost = { ThemedPopupHost() },
                ) { _ ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(backdrop),
                    ) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(animatedWallpaperBgColor),
                        )

                        CompositionLocalProvider(LocalOverscrollFactory provides null) {
                        HorizontalPager(
                            state = pagerState,

                            modifier = Modifier.fillMaxSize(),

                            flingBehavior = pagerFlingBehavior,

                            beyondViewportPageCount = 3,
                            userScrollEnabled = !selectionActive,
                        ) { tab ->

                            val pageGlassBackdrop = key(tab, wideScreen) {
                                rememberLayerBackdrop()
                            }
                            Scaffold(
                                modifier = Modifier.then(
                                    if (searchExpanded) Modifier.clearAndSetSemantics { } else Modifier,
                                ),
                                containerColor = AppColors.Transparent,
                                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                popupHost = { ThemedPopupHost() },

                                topBar = { key(tab) { HomeTopBar(tab, pageGlassBackdrop) } },
                                bottomBar = {
                                    Spacer(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(
                                                MiniPlayerHeight + MiniPlayerToNavBarSpacing +
                                                    (if (wideScreen) 0.dp else bottomBarAreaHeight()),
                                            ),
                                    )
                                },
                            ) { pagePadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()

                                    .layerBackdrop(pageGlassBackdrop),
                            ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(animatedWallpaperBgColor),
                            )

                            val contentStartInset = cutoutStart + railInset()
                            when (tab) {
                            0 -> key(wideScreen) {
                                HomeScreen(
                                    onPlaySongs = { list, index ->
                                        playList(list, index, hapticFeedback = false)
                                    },
                                    onOpenPlaylist = { item ->
                                        navigateFromPlayer(
                                            MusicRoute.OnlinePlaylist(
                                                playlistId = item.id,
                                                playlistName = item.name,
                                                initialCover = item.cover,
                                            )
                                        )
                                    },
                                    onOpenRadio = {
                                        ListenMoeController.enter()
                                        playerState.expand()
                                    },
                                    onOpenSearch = {
                    searchMode = if (onlineEnabled) SearchMode.Online else SearchMode.Library
                    searchExpanded = true
                },
                                    onOpenLocalLibrary = { pushRoute(MusicRoute.ScanMusic()) },
                                    onOpenCloudServers = { pushRoute(MusicRoute.CloudServerSettings()) },
                                    onOpenSettings = { pushRoute(MusicRoute.SettingsHome()) },
                                    onOpenSourceSettings = { pushRoute(MusicRoute.SourceSettings()) },
                                    onOpenArtist = { name -> navigateFromPlayer(MusicRoute.Artist(name)) },
                                    topInset = pagePadding.calculateTopPadding(),
                                    active = selectedTab.intValue == 0 && !overlayVisible && !playerState.isExpanded,
                                    scrollBehavior = homeScrollBehavior,
                                    contentStartInset = contentStartInset,
                                    contentEndInset = cutoutEnd,
                                )
                            }

                                1 -> if (effectiveSecondTab == BottomSecondTab.RANKING) {
                                RankingScreen(
                                onOpenBoard = { item ->
                                    navigateFromPlayer(
                                        MusicRoute.OnlinePlaylist(
                                            playlistId = item.id,
                                            playlistName = item.name,
                                            initialCover = item.cover,
                                        )
                                    )
                                },
                                topInset = pagePadding.calculateTopPadding(),
                                bottomInset = pagePadding.calculateBottomPadding(),
                                active = selectedTab.intValue == 1 && !overlayVisible && !playerState.isExpanded,
                                scrollBehavior = rankingScrollBehavior,
                                contentStartInset = contentStartInset,
                                contentEndInset = cutoutEnd,
                            )
                                } else {
                                    LocalAlbumsScreen(
                                        onOpenAlbum = { album, artist ->
                                            navigateFromPlayer(
                                                MusicRoute.Album(
                                                    name = album,
                                                    artist = artist,
                                                    albumId = "local:$album",
                                                ),
                                            )
                                        },
                                        onPlay = { songs, index ->
                                            playList(songs, index, hapticFeedback = false)
                                        },
                                        onMore = { song ->
                                            openMore(song, { s -> appState.downloadDeleteConfirm = listOf(s) }, "删除歌曲")
                                        },
                                        topInset = pagePadding.calculateTopPadding(),
                                        bottomInset = pagePadding.calculateBottomPadding(),
                                        active = selectedTab.intValue == 1 && !overlayVisible && !playerState.isExpanded,
                                        scrollBehavior = rankingScrollBehavior,
                                        contentStartInset = contentStartInset,
                                        contentEndInset = cutoutEnd,
                                    )
                                }

                            2 -> LibraryScreen(
                                selectedTab = libraryPageOf(libraryTab),
                                localSortKey = libraryLocalSortKey,
                                localSortDescending = libraryLocalSortDescending,
                                cloudSortKey = libraryCloudSortKey,
                                cloudSortDescending = libraryCloudSortDescending,
                                playCounts = libraryPlayCounts,
                                topInset = pagePadding.calculateTopPadding(),
                                onPlay = { list, index -> playList(list, index, hapticFeedback = false) },
                                onMore = { song ->
                                    openMore(song, { s -> appState.downloadDeleteConfirm = listOf(s) }, "删除歌曲")
                                },
                                scrollBehavior = libraryScrollBehavior,
                                pageScrollBehaviors = libraryPageBehaviors,
                                topBarScrollBehavior = libraryTopBarBehavior,
                                enterSelectionRequest = libraryEnterSelection,
                                onSelectionChange = { selectionBar = it },
                                onBatchAddToPlaylist = { songs -> pickerSongs = songs },
                                onBatchAddToQueue = { songs ->
                                    songs.forEach { appActions.playback.addToQueue(it) }
                                    Toast.makeText(
                                        context,
                                        "已添加 ${songs.size} 首到播放队列",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                onRequestDelete = { startDownloadDelete(it) },
                                onCloudDelete = { songs ->
                                    scope.launch {
                                        var deleted = 0
                                        songs.forEach { song ->
                                            if (WebDavApi.delete(song).isSuccess) deleted++
                                        }
                                        Toast.makeText(
                                            context,
                                            if (deleted > 0) "已从云端删除 $deleted 首歌曲" else "云端删除失败",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                                        }
                                },
                                onOpenFolder = { folder ->
                                    navigateFromPlayer(
                                        MusicRoute.FolderSongs(
                                            path = folder.path,
                                            name = folder.displayName,
                                            isCloud = folder.isCloud,
                                        )
                                    )
                                },
                                bottomInset = pagePadding.calculateBottomPadding(),
                                contentStartInset = contentStartInset,
                                contentEndInset = cutoutEnd,
                            )

                            3 -> ProfileScreen(
                                modifier = Modifier
                                    .fillMaxSize(),
                                onOpenFavorites = { navigateFromPlayer(MusicRoute.Favorites()) },
                                onOpenAlbum = { album ->
                                    navigateFromPlayer(
                                        MusicRoute.Album(
                                            name = album.name,
                                            artist = album.artist,
                                            albumId = album.id,
                                            pluginId = album.pluginId,
                                            albumMid = album.mid,
                                            initialCover = album.cover,
                                        ),
                                    )
                                },
                                onOpenPlaylists = { navigateFromPlayer(MusicRoute.Playlists()) },
                                onOpenPlaylist = { playlist ->
                                    navigateFromPlayer(MusicRoute.PlaylistDetail(playlistId = playlist.id))
                                },
                                onOpenArtist = { artist ->
                                    navigateFromPlayer(
                                        MusicRoute.Artist(
                                            name = artist.name,
                                            id = artist.id,
                                            pluginId = artist.pluginId,
                                            initialCover = artist.avatar,
                                        ),
                                    )
                                },
                                onOpenFollowedArtists = {
                                    navigateFromPlayer(MusicRoute.FollowedArtists())
                                },

                                onImportPlaylist = {
                                    linkImportBusy = false
                                    linkImportStatus = null
                                    showLinkImport = true
                                },
                                onCreatePlaylist = {
                                    createForSongs = emptyList()
                                    showCreateDialog = true
                                },
                                onOpenCustomLayout = { showProfileLayoutSheet = true },
                                topInset = pagePadding.calculateTopPadding(),
                                scrollBehavior = profileScrollBehavior,
                                contentStartInset = contentStartInset,
                                contentEndInset = cutoutEnd,
                                active = selectedTab.intValue == 3 && !overlayVisible && !playerState.isExpanded,
                            )

                            else -> Unit
                            }
                            BottomScrim(modifier = Modifier.align(Alignment.BottomCenter))
                            }
                            }
                        }
                        }
                    }
                }
            }
            entry<MusicRoute.Playlists> {
                NavPage { pageBackdrop ->
                    DetailPage(
                        title = "歌单",
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        header = {},
                        multiSelect = selectionBar != null,
                        selectionCount = selectionBar?.count ?: 0,
                        selectionCrossFade = true,
                        onExitMultiSelect = { selectionBar?.onExit?.invoke() },
                        endActionSelecting = {
                            val selectAll = selectionBar?.selectAllAction
                            if (selectAll != null) {
                                TopBarSlotGlassButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        selectAll.onClick()
                                    },
                                ) {
                                    TopBarIcon(
                                        imageVector = selectAll.icon,
                                        contentDescription = selectAll.label,
                                        tint = selectAll.tint.takeOrElse { MiuixTheme.colorScheme.onSurface },
                                    )
                                }
                            }
                        },
                        endAction = {
                            TopBarSlotGlassButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    addMenuExpanded = !addMenuExpanded
                                },
                                modifier = Modifier.glassPopupAnchor(
                                    anchor = addMenuAnchor,
                                    cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                                    floating = true,
                                ),
                            ) {
                                TopBarIcon(
                                    symbol = MiuixIcons.Symbol.Add,
                                    contentDescription = "添加歌单",
                                    modifier = Modifier.glassPopupAnchorContent(addMenuAnchor),
                                    tint = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        body = { topInset, playlistScrollBehavior ->
                        PlaylistScreen(
                            modifier = Modifier.fillMaxSize(),
                            onOpen = { playlist -> pushRoute(MusicRoute.PlaylistDetail(playlistId = playlist.id)) },
                            onCreate = {
                                createForSongs = emptyList()
                                showCreateDialog = true
                            },
                            topInset = topInset,
                            scrollBehavior = playlistScrollBehavior,
                            onRename = { playlist -> renameTarget = playlist },
                            onSelectionChange = { selectionBar = it },
                            onBatchDelete = { list -> confirmDeletePlaylists = list },
                        )
                    },
                )
                }
            }
            entry<MusicRoute.SettingsHome> {
                PerfProbe.mark("SettingsHome.compose")
                NavPage { pageBackdrop ->
                    DetailPage(
                        title = "设置",
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        header = {},
                        body = { topInset, settingsRouteScrollBehavior ->
                        SettingsScreen(
                            modifier = Modifier.fillMaxSize(),
                            topInset = topInset,
                            scrollBehavior = settingsRouteScrollBehavior,
                            onOpenPlayerSettings = { navigateFromPlayer(MusicRoute.PlayerSettings()) },
                            onOpenWallpaper = { navigateFromPlayer(MusicRoute.Wallpaper()) },
                            onOpenLyricsSettings = { navigateFromPlayer(MusicRoute.LyricsSettings()) },
                            onOpenPlaybackSettings = { navigateFromPlayer(MusicRoute.PlaybackSettings()) },
                            onOpenSourceSettings = { navigateFromPlayer(MusicRoute.SourceSettings()) },
                            onOpenDownloadSettings = { navigateFromPlayer(MusicRoute.DownloadSettings()) },
                            onOpenDataSettings = { navigateFromPlayer(MusicRoute.DataSettings()) },
                            onOpenLabSettings = { navigateFromPlayer(MusicRoute.LabSettings()) },
                            onOpenScanMusic = { navigateFromPlayer(MusicRoute.ScanMusic()) },
                            onOpenCloudServerSettings = { navigateFromPlayer(MusicRoute.CloudServerSettings()) },
                            onOpenAbout = { navigateFromPlayer(MusicRoute.AboutApp()) },
                            onOpenCheckUpdate = { navigateFromPlayer(MusicRoute.CheckUpdate()) },
                        )
                    },
                )
                }
            }
            entry<MusicRoute.Artist> { current ->
                NavPage { pageBackdrop ->
                    ArtistScreen(
                        artistName = current.name,
                        artistId = current.id,
                        pluginId = current.pluginId,
                        initialCover = current.initialCover,
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        onPlay = { list, index -> playList(list, index, preferFirstSource = true) },
                        onMore = { song -> openMore(song, null, "删除歌曲") },
                        onOpenAlbum = { album, id, mid ->
                            pushRoute(
                                MusicRoute.Album(
                                    name = album,
                                    artist = current.name,
                                    albumId = id,
                                    pluginId = current.pluginId,
                                    albumMid = mid,
                                ),
                            )
                        },
                        onSearch = {
                            searchQuery = ""
                            searchArtistName = current.name
                            searchArtistPluginId = current.pluginId
                            searchMode = SearchMode.Artist
                            searchExpanded = true
                        },
                    )
                }
            }
            entry<MusicRoute.Album> { current ->
                NavPage(scrim = false) { pageBackdrop ->
                    AlbumScreen(
                        albumName = current.name,
                        artistName = current.artist,
                        albumId = current.albumId,
                        pluginId = current.pluginId,
                        albumMid = current.albumMid,
                        initialCover = current.initialCover,
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        onPlay = { list, index -> playList(list, index, preferFirstSource = true) },
                        onShuffle = { list -> shuffleList(list, preferFirstSource = true) },
                        onMore = { song -> openMore(song, null, "删除歌曲") },
                        onOpenArtist = { name -> openMatchedArtist(name, pluginId = current.pluginId) },
                    )
                }
            }
            entry<MusicRoute.PlaylistDetail> { current ->
                NavPage { pageBackdrop ->
                    PlaylistDetailScreen(
                        playlistId = current.playlistId,
                        onBack = { popRoute() },
                        onOpenSearch = { songs ->
                            playlistSearchSongs = songs
                            searchMode = SearchMode.Playlist
                            searchExpanded = true
                        },
                        backdrop = pageBackdrop,
                        onPlay = { list, index ->
                            playList(
                                list,
                                index,
                                onUnavailableSource = { song ->
                                    appActions.library.removeSongFromPlaylist(current.playlistId, song.id)
                                },
                            )
                        },
                        onShuffle = { list ->
                            shuffleList(
                                list,
                                onUnavailableSource = { song ->
                                    appActions.library.removeSongFromPlaylist(current.playlistId, song.id)
                                },
                            )
                        },
                        onMore = { song, removable ->
                            openMore(
                                song,
                                if (removable) {
                                    { s -> appActions.library.removeSongFromPlaylist(current.playlistId, s.id) }
                                } else null,
                                "从歌单移除",
                            )
                        },
                        onSelectionChange = { selectionBar = it },
                        onBatchAddToPlaylist = { songs -> pickerSongs = songs },
                        onBatchAddToQueue = { songs ->
                            songs.forEach { appActions.playback.addToQueue(it) }
                            Toast.makeText(
                                context,
                                "已添加 ${songs.size} 首到播放队列",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onExport = {
                            val p = appActions.library.playlist(current.playlistId)
                            if (p == null || p.songs.isEmpty()) {
                                Toast.makeText(context, "歌单为空，无法导出", Toast.LENGTH_SHORT).show()
                            } else {
                                exportJson = PlaylistImporter.exportJson(p)
                                val safeName = p.name
                                    .replace(Regex("""[\\/:*?"<>|]"""), "_")
                                    .ifBlank { "playlist" }
                                exportLauncher.launch("$safeName.json")
                            }
                        },
                    )
                }
            }
            entry<MusicRoute.FolderSongs> { current ->
                NavPage { pageBackdrop ->
                    FolderSongsScreen(
                        folderPath = current.path,
                        folderName = current.name,
                        isCloud = current.isCloud,
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        onPlay = { list, index -> playList(list, index) },
                        onMore = { song ->
                            openMore(song, { s -> appState.downloadDeleteConfirm = listOf(s) }, "删除歌曲")
                        },
                        onSelectionChange = { selectionBar = it },
                        onBatchAddToPlaylist = { songs -> pickerSongs = songs },
                        onBatchAddToQueue = { songs ->
                            songs.forEach { appActions.playback.addToQueue(it) }
                            Toast.makeText(
                                context,
                                "已添加 ${songs.size} 首到播放队列",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onRequestDelete = { startDownloadDelete(it) },
                    )
                }
            }
            entry<MusicRoute.OnlinePlaylist> { current ->
                NavPage { pageBackdrop ->
                    OnlinePlaylistScreen(
                        playlistId = current.playlistId,
                        playlistName = current.playlistName,
                        initialCover = current.initialCover,
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        onPlay = { list, index -> playList(list, index, preferFirstSource = true) },
                        onShuffle = { list -> shuffleList(list, preferFirstSource = true) },
                        onMore = { song -> openMore(song, null, "删除歌曲") },
                    )
                }
            }
            entry<MusicRoute.Wallpaper> {
                NavPage(scrim = false) { pageBackdrop ->
                    WallpaperScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.PlayerSettings> {
                NavPage { pageBackdrop ->
                    PlayerSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.LyricsSettings> {
                NavPage { pageBackdrop ->
                    LyricsSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        onOpenDesktopLyricSettings = {
                            if (!moe.megurine.music.music.lyrics.desktop.DesktopLyricService.canDrawOverlays(context)) {
                                moe.megurine.music.music.lyrics.desktop.DesktopLyricService.requestPermission(context)
                            }
                            pushRoute(MusicRoute.DesktopLyricSettings())
                        },
                    )
                }
            }
            entry<MusicRoute.DesktopLyricSettings> {
                NavPage { pageBackdrop ->
                    DesktopLyricSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.PlaybackSettings> {
                NavPage { pageBackdrop ->
                    PlaybackSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        onOpenEqualizer = { pushRoute(MusicRoute.Equalizer()) },
                    )
                }
            }
            entry<MusicRoute.Equalizer> {
                NavPage { pageBackdrop ->
                    EqualizerScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.SourceSettings> {
                NavPage { pageBackdrop ->
                    SourceSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.LocalAlbumDetail> { entry ->
                NavPage { pageBackdrop ->
                    LocalAlbumDetailScreen(
                        albumName = entry.album,
                        onBack = { popRoute() },
                        onPlay = { songs, index -> playList(songs, index, hapticFeedback = false) },
                        onMore = { song -> openMore(song, { s -> appState.downloadDeleteConfirm = listOf(s) }, "删除歌曲") },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.DownloadSettings> {
                NavPage { pageBackdrop ->
                    DownloadSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.LabSettings> {
                NavPage { pageBackdrop ->
                    LabSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.ScanMusic> {
                NavPage { pageBackdrop ->
                    ScanMusicScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        onOpenHiddenSongs = { pushRoute(MusicRoute.HiddenSongs()) },
                        onOpenHiddenFolders = { pushRoute(MusicRoute.HiddenFolders()) },
                    )
                }
            }
            entry<MusicRoute.HiddenSongs> {
                NavPage { pageBackdrop ->
                    HiddenSongsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.HiddenFolders> {
                NavPage { pageBackdrop ->
                    HiddenFoldersScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.DataSettings> {
                NavPage { pageBackdrop ->
                    DataSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.CloudServerSettings> {
                NavPage { pageBackdrop ->
                    DataSettingsScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        cloudOnly = true,
                    )
                }
            }
            entry<MusicRoute.FollowedArtists> {
                NavPage { pageBackdrop ->
                    FollowedArtistsScreen(
                        onOpenArtist = { artist ->
                            pushRoute(
                                MusicRoute.Artist(
                                    name = artist.name,
                                    id = artist.id,
                                    pluginId = artist.pluginId,
                                    initialCover = artist.avatar,
                                ),
                            )
                        },
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.Favorites> {
                NavPage { pageBackdrop ->
                    FavoritesScreen(
                        onBack = { popRoute() },
                        onOpenSearch = { songs ->
                            favoritesSearchSongs = songs
                            searchMode = SearchMode.Favorites
                            searchExpanded = true
                        },
                        backdrop = pageBackdrop,
                        onPlay = { list, index ->
                            playList(
                                list,
                                index,
                                onUnavailableSource = { song -> appActions.library.removeFavorite(song.id) },
                            )
                        },
                        onShuffle = { list ->
                            shuffleList(
                                list,
                                onUnavailableSource = { song -> appActions.library.removeFavorite(song.id) },
                            )
                        },
                        onMore = { song ->
                            openMore(
                                song,
                                { s -> appActions.library.removeFavorite(s.id) },
                                "取消收藏",
                                fromFavorites = true,
                                deleteIcon = MiuixIcons.Symbol.NotInterested.toImageVector(),
                            )
                        },
                        onSelectionChange = { selectionBar = it },
                        onBatchAddToPlaylist = { songs -> pickerSongs = songs },
                        onBatchAddToQueue = { songs ->
                            songs.forEach { appActions.playback.addToQueue(it) }
                            Toast.makeText(
                                context,
                                "已添加 ${songs.size} 首到播放队列",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                }
            }
            entry<MusicRoute.AboutApp> {
                NavPage(scrim = false) { pageBackdrop ->
                    AboutAppScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
            entry<MusicRoute.CheckUpdate> {
                NavPage(scrim = false) { pageBackdrop ->
                    CheckUpdateScreen(
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                    )
                }
            }
        }
        }

        key(isAppDarkTheme()) {
            navDisplay(Modifier.fillMaxSize())
        }
        }
        }
        }
        }

        GlassSearchOverlay(
            expanded = searchExpanded,
            onDismissRequest = { searchExpanded = false },
            progressState = searchOverlayProgress,
            scrollStrength = { searchScrollStrength.value },
            label = when (searchMode) {
                SearchMode.Library -> if (librarySettings.showCloudTab) "搜索本地和云端歌曲..." else "搜索本地歌曲..."
                SearchMode.Artist -> "搜索歌曲和专辑..."
                SearchMode.Playlist -> "搜索歌单内的歌曲..."
                SearchMode.Favorites -> "搜索收藏歌曲..."
                else -> "搜索歌曲、歌手、专辑和歌单..."
            },
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            backEnabled = !playerState.isExpanded,
            searchTopPadding = {
                if (wideScreen) {
                    (GlassNavigationRailDefaults.CollapsedTop + GlassNavigationRailDefaults.CollapsedHeight + 4.dp) *
                        (1f - railState.progress)
                } else {
                    0.dp
                }
            },
            contentStartInset = if (wideScreen) railInset() else 0.dp,
            modifier = Modifier,
        ) { q ->
            if (searchMode == SearchMode.Artist) {
                ArtistSearchScreen(
                    artistName = searchArtistName,
                    pluginId = searchArtistPluginId,
                    query = q,
                    active = searchExpanded,
                    onPlaySongs = { list, index ->
                        playList(list, index, preferFirstSource = true)
                        searchExpanded = false
                    },
                    onMore = { song -> openMore(song, null, "删除歌曲") },
                    onOpenAlbum = { name, artist, id, mid ->
                        searchExpanded = false
                        navigateFromPlayer(
                            MusicRoute.Album(
                                name = name,
                                artist = artist,
                                albumId = id,
                                pluginId = searchArtistPluginId,
                                albumMid = mid,
                            ),
                        )
                    },
                    onScrollStrengthChange = { searchScrollStrength.value = it },
                )
            } else if (searchMode == SearchMode.Library) {
                LibrarySearchScreen(
                    query = q,
                    active = searchExpanded,
                    onQueryText = { searchQuery = it },
                    onPlaySongs = { list, index ->
                        playList(list, index)
                        searchExpanded = false
                    },
                    onMore = { song -> openMore(song, null, "删除歌曲") },
                    onScrollStrengthChange = { searchScrollStrength.value = it },
                )
            } else if (searchMode == SearchMode.Playlist || searchMode == SearchMode.Favorites) {
                val fromFavorites = searchMode == SearchMode.Favorites
                PlaylistSearchScreen(
                    songs = if (fromFavorites) favoritesSearchSongs else playlistSearchSongs,
                    query = q,
                    active = searchExpanded,
                    onPlaySongs = { list, index ->
                        playList(
                            list,
                            index,
                            onUnavailableSource = if (fromFavorites) {
                                { song -> appActions.library.removeFavorite(song.id) }
                            } else {
                                null
                            },
                        )
                        searchExpanded = false
                    },
                    onMore = { song ->
                        if (fromFavorites) {
                            openMore(
                                song,
                                { s -> appActions.library.removeFavorite(s.id) },
                                "取消收藏",
                                fromFavorites = true,
                                deleteIcon = MiuixIcons.Symbol.NotInterested.toImageVector(),
                            )
                        } else {
                            openMore(song, null, "删除歌曲")
                        }
                    },
                    onScrollStrengthChange = { searchScrollStrength.value = it },
                )
            } else {
            CompositionLocalProvider(
                LocalPageBackdrop provides searchPageBackdropState,
                LocalRailContentInset provides railInset,
                LocalIsWideScreen provides wideScreen,
            ) {
            OnlineSearchScreen(
                query = q,
                onQueryText = { searchQuery = it },
                active = searchExpanded,
                onScrollStrengthChange = { searchScrollStrength.value = it },
                onPlaySongs = { list, index ->
                    playList(list, index)
                    searchExpanded = false
                },
                onMore = { song -> openMore(song, null, "删除歌曲") },
                onOpenArtist = { name, id ->
                    searchExpanded = false
                    navigateFromPlayer(
                        MusicRoute.Artist(
                            name,
                            id,
                            appActions.stream.selectedSearchPlugin()?.id.orEmpty(),
                        ),
                    )
                },
                onOpenAlbum = { name, artist, id, mid ->
                    searchExpanded = false
                    navigateFromPlayer(
                        MusicRoute.Album(
                            name = name,
                            artist = artist,
                            albumId = id,
                            pluginId = appActions.stream.selectedSearchPlugin()?.id.orEmpty(),
                            albumMid = mid,
                        ),
                    )
                },
                onOpenPlaylist = { playlist ->
                    searchExpanded = false
                    navigateFromPlayer(
                        MusicRoute.OnlinePlaylist(
                            playlistId = playlist.id,
                            playlistName = playlist.name,
                            initialCover = playlist.cover,
                        )
                    )
                },
            )
            }
            }
        }

        if (wideScreen) {
            RailSlot(
                selectedTab = selectedTab,
                onTabSelected = { index ->
                    while (appState.navBackStack.size > 1) appState.navBackStack.removeLastOrNull()
                    selectTab(index)
                },
                onOpenFavorites = { pushRoute(MusicRoute.Favorites()) },
                onOpenPlaylist = { pushRoute(MusicRoute.Playlists()) },
                onOpenSettings = { pushRoute(MusicRoute.SettingsHome()) },
                onOpenSearch = {
                    searchMode = if (onlineEnabled) SearchMode.Online else SearchMode.Library
                    searchExpanded = true
                },
                state = railState,
                backdrop = navDisplayBackdrop.takeIf { advancedMaterial },
                secondTabLabel = effectiveSecondTab.label,
                secondTabIsAlbum = effectiveSecondTab == BottomSecondTab.ALBUM,
            )
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val dockFraction = BottomFloatingWidthFraction

            val dockWidth = (maxWidth * BottomFloatingWidthFraction).coerceAtLeast(0.dp)

            val dockNavCollapsedWidth = dockSearchSize

            val dockSearchTarget = if (selectedTab.intValue <= 1) 1f else 0f
            val dockSearchSlotFraction by animateFloatAsState(
                targetValue = dockSearchTarget,
                animationSpec = GlassMotion.navShowHide(),
                label = "homeDockSearchSlot",
            )
            val dockSearchFraction = dockSearchSlotFraction.coerceIn(0f, 1f) * dockPresence
            val dockSearchSlot = (dockSearchSize + dockGap) * dockSearchFraction
            val dockMiniFinalWidth = dockWidth - dockNavCollapsedWidth - dockGap - dockSearchSlot
            val dockMiniWidth =
                dockWidth - (dockWidth - dockMiniFinalWidth).coerceAtLeast(0.dp) * dockBarShrink
            val dockInset = (maxWidth - dockWidth) / 2
            val dockMiniOffsetX =
                (dockNavCollapsedWidth + dockGap - dockSearchSlot) / 2 * dockBarShrink

            AnimatedVisibility(
                visible = route !is MusicRoute.CheckUpdate && route !is MusicRoute.AboutApp,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220)),
                exit = slideOutVertically(tween(240)) { it / 2 } + fadeOut(tween(160)),
            ) {
                if (selectionDock.visible) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()

                            .padding(start = cutoutStart, end = cutoutEnd)

                            .windowInsetsPadding(railNavInsets),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        MiniPlayer(
                            state = playerState,
                            backdrop = activeBackdrop,
                            touchEnabled = !dockTransitioning && !selectionActive && dockFullyShown,
                            onExpand = {
                                if (playerState.track.hasSong) {
                                    playerState.expand()
                                } else {
                                    Toast.makeText(context, "当前播放列表为空", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onOpenQueue = { showQueueSheet = true },
                            widthFraction = MiniPlayerWidthFraction,
                            width = if (!wideScreen) dockMiniWidth else null,
                            queueExpand = { 1f - dockBarShrink },
                            modifier = Modifier
                                .offset(
                                    x = if (!wideScreen) dockMiniOffsetX else 0.dp,
                                    y = miniPlayerShift,
                                )
                                .padding(
                                    bottom = if (wideScreen) {
                                        MiniPlayerToNavBarSpacing + 12.dp
                                    } else {
                                        bottomBarAreaHeight() + MiniPlayerToNavBarSpacing -
                                            (BottomFloatingHeight + MiniPlayerToNavBarSpacing) * dockDrop
                                    },
                                )
                                .dockPresenceLayer { selectionDock.value },
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.align(Alignment.BottomCenter),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visible = dockBarVisible,

                    enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 2 } +
                        fadeIn(tween(220)),
                    exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } +
                        fadeOut(tween(160)),
                ) {
                    if (selectionDock.visible) {
                            DockSlot(
                                selectedTab = selectedTab,
                                onTabSelected = selectTab,
                                secondTabLabel = effectiveSecondTab.label,
                                secondTabIsAlbum = effectiveSecondTab == BottomSecondTab.ALBUM,
                                onExpandCollapsed = { homeDockCollapsed = false },
                            backdrop = activeBackdrop,
                            widthFraction = dockFraction,
                            width = if (!wideScreen) dockWidth else null,
                            dockInset = dockInset,
                            shrink = dockShrink,
                            searchFraction = dockSearchFraction,
                            searchSize = dockSearchSize,
                            gap = dockGap,
                            navCollapsedWidth = dockNavCollapsedWidth,
                            presence = { selectionDock.value },
                            offsetY = {
                                val sheet = playerState.sheet
                                val bounds = sheet.barBounds
                                if (bounds.height > 0f) {
                                    sheet.containerRect(sheet.progress).bottom - bounds.bottom
                                } else {
                                    0f
                                }
                            },
                            onSearch = {
                                searchMode = if (onlineEnabled) SearchMode.Online else SearchMode.Library
                                searchExpanded = true
                            },
                            searchBackdrop = if (advancedMaterial) activeBackdrop else null,
                        )
                    }
                }

                var barCache by remember { mutableStateOf<SelectionBarState?>(null) }
                LaunchedEffect(selectionBar) {
                    if (selectionBar != null) barCache = selectionBar
                }
                val barSnapshot = selectionBar ?: barCache
                val barVisible = selectionActive && barSnapshot != null
                val barMotion = rememberActionBarMotion(barVisible)
                val sinkPx = with(LocalDensity.current) { DockMotion.ActionSinkDp.dp.toPx() }
                if (barMotion.rendered && barSnapshot != null) {
                    SelectionActionBar(
                        state = barSnapshot,
                        backdrop = activeBackdrop,

                        modifier = Modifier
                            .padding(
                                start = if (wideScreen) {
                                    railInset() + 30.dp * railState.progress
                                } else {
                                    0.dp
                                },
                            )
                            .graphicsLayer {
                                val o = barMotion.offset
                                val f = barMotion.fade.coerceIn(0f, 1f)
                                translationY = (1f - o) * sinkPx
                                alpha = f
                                val blur = (1f - f) * DockMotion.MaxBlurPx
                                renderEffect = if (blur > 0.5f) {
                                    BlurEffect(blur, blur, TileMode.Decal)
                                } else {
                                    null
                                }
                            },
                        widthFraction = BottomFloatingWidthFraction,
                    )
                }
            }
        }

            CreatePlaylistDialog(
                show = showCreateDialog,
                onDismiss = { showCreateDialog = false },
                onConfirm = { name ->
                    if (name.isNotBlank()) {
                        val playlist: Playlist = appActions.library.createPlaylist(name.trim())
                        createForSongs.forEach { appActions.library.addSongToPlaylist(playlist.id, it) }
                        createForSongs = emptyList()
                        showCreateDialog = false
                        Toast.makeText(context, "已创建「${playlist.name}」", Toast.LENGTH_SHORT).show()
                    }
                },

                backdrop = sheetBackdrop ?: activePageLayer.value ?: activeBackdrop,
            )

            CreatePlaylistDialog(
                show = renameTarget != null,
                title = "重命名歌单",
                initialName = renameTarget?.name.orEmpty(),
                confirmText = "保存",
                onDismiss = { renameTarget = null },
                onConfirm = { name ->
                    val target = renameTarget
                    if (target != null && name.isNotBlank()) {
                        appActions.library.renamePlaylist(target.id, name.trim())
                        renameTarget = null
                        Toast.makeText(context, "已重命名", Toast.LENGTH_SHORT).show()
                    }
                },
                backdrop = activeBackdrop,
            )

            TrackMoreSheet(
                song = moreSong,
                onDismiss = { moreSong = null },
                backdrop = sheetBackdrop,
                showFavoriteOption = !moreFromFavorites,
                showSleepTimerEntry = moreFromPlayer,
                showPlayerStyleOption = moreFromPlayer,
                onOpenPlayerStyle = { showPlayerStyleSheet = true },
                onShowSongDetails = { detailSong = it },
                onOpenSleepTimer = {
                    scope.launch {
                        delay(120)
                        showSleepTimer = true
                    }
                },
                onPlayNext = {
                    appActions.playback.playNext(it)
                    Toast.makeText(context, "下一首将播放该歌曲", Toast.LENGTH_SHORT).show()
                },
                onAddToQueue = {
                    appActions.playback.addToQueue(it)
                    Toast.makeText(context, "已添加到队列", Toast.LENGTH_SHORT).show()
                },
                onAddToPlaylist = { song ->
                    scope.launch {
                        delay(120)
                        pickerSongs = listOf(song)
                    }
                },
                onAddToFavorite = { song ->

                    appActions.library.toggleFavorite(song)
                },
                onOpenAlbum = { song -> openAlbumForSong(song) },
                onOpenArtist = { song ->
                    moreSong = null
                    searchExpanded = false
                    openArtistForSong(song)
                },
                onOpenComments = { song -> commentsSong = song },
                onOpenSourceSwitch = { song ->
                    scope.launch {
                        delay(120)
                        sourceSwitchSong = song
                    }
                },
                onDownload = { song ->
                    Toast.makeText(context, "开始下载…", Toast.LENGTH_SHORT).show()
                    scope.launch {
                        val result = Downloader.download(context, song)
                        val message = when (result) {
                            is Downloader.Result.Success -> "下载完成"
                            is Downloader.Result.Failure -> result.message
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                },
                onShare = { song ->
                    scope.launch {
                        val link = appActions.stream.warmShareUrl(song)
                        if (link.isNullOrBlank()) {
                            Toast.makeText(context, "未找到可分享的歌曲链接", Toast.LENGTH_SHORT).show()
                            return@launch
                        }
                        val text = "${song.name} - ${song.artistText}\n$link"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, song.name)
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "分享歌曲"))
                    }
                },
                onOpenWith = { song ->
                    openWithSong = song
                },
                onDelete = moreDelete,
                onHide = if (moreFromPlayer) null else { song -> hideSongsConfirm = listOf(song) },
                deleteLabel = moreDeleteLabel,
                deleteIcon = moreDeleteIcon,
                onUploadToCloud = { song ->
                    if (!WebDavApi.configured()) {
                        Toast.makeText(context, "请先配置 WebDAV 服务器", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "正在上传到云端…", Toast.LENGTH_SHORT).show()
                        scope.launch {
                            val result = WebDavApi.upload(context, song)
                            val message = result.fold(
                                onSuccess = { "已上传到云端" },
                                onFailure = { it.message ?: "上传失败" },
                            )
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                }
                    }
                },
            )

            SongDetailsSheet(
                song = detailSong,
                onDismiss = { detailSong = null },
                backdrop = sheetBackdrop,
            )

            PlaylistPickerSheet(
                songs = pickerSongs,
                onDismiss = { pickerSongs = emptyList() },
                onPick = { songs, playlist ->
                    var added = 0
                    songs.forEach { if (appActions.library.addSongToPlaylist(playlist.id, it)) added++ }
                    val message = when {
                        added == 0 -> "该歌单已有这首歌"
                        songs.size == 1 -> "已添加到「${playlist.name}」"
                        added == songs.size -> "已添加 ${added} 首到「${playlist.name}」"
                        else -> "已添加 ${added} 首，其余已在「${playlist.name}」"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    pickerSongs = emptyList()
                },
                onCreateNew = { songs ->
                    pickerSongs = emptyList()
                    createForSongs = songs
                    showCreateDialog = true
                },
            )

            PlaylistAddMenuPopup(
                expanded = addMenuExpanded,
                anchor = addMenuAnchor,
                anchorContent = {
                    TopBarIcon(
                        symbol = MiuixIcons.Symbol.Add,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                },
                backdrop = activeBackdrop,
                onDismiss = { addMenuExpanded = false },
                onImportLink = {
                    linkImportBusy = false
                    linkImportStatus = null
                    showLinkImport = true
                },
                onImportJson = {
                    jsonLauncher.launch(
                        arrayOf(
                            "application/json",
                            "text/plain",
                            "application/octet-stream",
                            "*/*",
                        ),
                    )
                },
                onCreate = {
                    createForSongs = emptyList()
                    showCreateDialog = true
                },
            )

            val libraryCurrentSortKey = if (libraryTab == 0) libraryLocalSortKey else libraryCloudSortKey
            val libraryCurrentSortDescending =
                if (libraryTab == 0) libraryLocalSortDescending else libraryCloudSortDescending
            val librarySortKeys = if (libraryTab == 0) {
                LibrarySortKey.values().toList()
            } else {
                LibrarySortKey.values().filter { it != LibrarySortKey.DURATION }
            }
            GlassMenuSectionsPopup(
                expanded = librarySortMenuExpanded,
                anchor = librarySortAnchor,
                anchorContent = {
                    TopBarIcon(
                        symbol = MiuixIcons.Symbol.Tune,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                },
                backdrop = activeBackdrop,
                onDismiss = { librarySortMenuExpanded = false },
                sections = listOf(
                    GlassMenuSection(
                        options = librarySortKeys.map { key ->
                            GlassMenuOption(
                                label = key.label,
                                selected = key == libraryCurrentSortKey,
                            ) {
                                val target = if (libraryTab == 0) {
                                    LibrarySortTarget.LOCAL
                                } else {
                                    LibrarySortTarget.CLOUD
                                }
                                appActions.library.setLibrarySort(
                                    target = target,
                                    key = key,
                                    descending = libraryCurrentSortDescending,
                                )
                            }
                        },
                    ),
                    GlassMenuSection(
                        options = listOf(
                            GlassMenuOption(
                                label = "倒序",
                                selected = libraryCurrentSortDescending,
                            ) {
                                val target = if (libraryTab == 0) {
                                    LibrarySortTarget.LOCAL
                                } else {
                                    LibrarySortTarget.CLOUD
                                }
                                appActions.library.setLibrarySort(
                                    target = target,
                                    key = libraryCurrentSortKey,
                                    descending = !libraryCurrentSortDescending,
                                )
                            },
                        ),
                    ),
                ),
            )

            PlaylistLinkImportDialog(
                show = showLinkImport,
                busy = linkImportBusy,
                status = linkImportStatus,
                backdrop = activeBackdrop,
                onDismiss = {
                    linkImportJob?.cancel()
                    linkImportJob = null
                    linkImportBusy = false
                    showLinkImport = false
                    linkImportStatus = null
                },
                onImport = { link ->
                    linkImportJob?.cancel()
                    linkImportJob = scope.launch {
                        linkImportBusy = true
                        linkImportStatus = "正在导入"
                        try {
                            val res = PlaylistImporter.importFromLink(
                                raw = link,
                                localSongs = appActions.local.songs.value,
                                onlineEnabled = TagSettings.state.value.onlinePlaybackEnabled,
                            )
                            val playlist = appActions.library.createPlaylist(res.name)
                            var added = 0
                            res.songs.forEach { if (appActions.library.addSongToPlaylist(playlist.id, it)) added++ }
                            if (res.cover.isNotBlank()) {
                                PlaylistCoverStore.importFromUrl(playlist.id, res.cover)?.let { path ->
                                    appActions.library.setPlaylistCover(playlist.id, path)
                                }
                            }
                            Toast.makeText(context, "已添加歌单，共${added}首歌曲", Toast.LENGTH_LONG).show()
                            linkImportBusy = false
                            linkImportStatus = null
                            showLinkImport = false
                        } catch (e: Throwable) {
                            if (e is CancellationException) throw e
                            linkImportBusy = false
                            linkImportStatus = null
                            Toast.makeText(context, e.message ?: "导入失败", Toast.LENGTH_LONG).show()
                        } finally {
                            linkImportJob = null
                        }
                    }
                },
            )

            PlaylistJsonImportDialog(
                show = showJsonImport,
                busy = jsonImportBusy,
                status = jsonImportStatus,
                backdrop = activeBackdrop,
                onDismiss = {
                    jsonImportJob?.cancel()
                    jsonImportJob = null
                    jsonImportBusy = false
                    jsonImportStatus = null
                    showJsonImport = false
                },
            )

            CommentsSheet(
                song = commentsSong,
                backdrop = sheetBackdrop,
                onDismiss = { commentsSong = null },
            )

            SourceSwitchSheet(
                visible = sourceSwitchSong != null,
                song = sourceSwitchSong,
                onDismiss = { sourceSwitchSong = null },
            )

            OpenWithSheet(
                visible = openWithSong != null,
                song = openWithSong,
                onDismiss = { openWithSong = null },
                backdrop = sheetBackdrop,
            )

            ArtistPickerSheet(
                song = artistPickerSong,
                onDismiss = { artistPickerSong = null },
                backdrop = sheetBackdrop,
                onPick = { name, id ->
                    openMatchedArtist(
                        name,
                        id,
                        artistPickerSong?.let { appActions.stream.entryPluginId(it) }.orEmpty(),
                    )
                },
            )

            PlaybackQueueSheet(
                visible = showQueueSheet,
                onDismiss = { showQueueSheet = false },

                backdrop = sheetBackdrop ?: activePageLayer.value ?: activeBackdrop,
            )

            var deleteDialogTargets by remember { mutableStateOf<List<Playlist>>(emptyList()) }
            if (confirmDeletePlaylists.isNotEmpty()) deleteDialogTargets = confirmDeletePlaylists
            ConfirmDialog(
                show = confirmDeletePlaylists.isNotEmpty(),
                title = "删除歌单",
                summary = if (deleteDialogTargets.size == 1) {
                    "确定要删除「${deleteDialogTargets.first().name}」吗？此操作不可恢复"
                } else {
                    "确定要删除选中的 ${deleteDialogTargets.size} 个歌单吗？此操作不可恢复"
                },
                confirmText = "删除",
                onConfirm = {
                    val targets = confirmDeletePlaylists
                    confirmDeletePlaylists = emptyList()
                    val deleteAll = targets.size > 1 && targets.size >= appActions.library.playlists.value.size
                    when {
                        targets.isEmpty() -> Unit
                        targets.size == 1 -> appActions.library.deletePlaylist(targets.first().id)
                        deleteAll -> appActions.library.deletePlaylists(targets.map { it.id })
                        else -> scope.launch {
                            targets.forEachIndexed { i, playlist ->
                                if (i > 0) delay(90)
                                appActions.library.deletePlaylist(playlist.id)
                            }
                        }
                    }
                    Toast.makeText(
                        context,
                        if (targets.size == 1) "已删除「${targets.first().name}」"
                        else "已删除 ${targets.size} 个歌单",
                        Toast.LENGTH_SHORT,
                    ).show()
                },
                onDismiss = { confirmDeletePlaylists = emptyList() },
                backdrop = activeBackdrop,
            )

            ConfirmDialog(
                show = appState.downloadDeleteConfirm != null,
                title = "删除歌曲",
                summary = if ((appState.downloadDeleteConfirm?.size ?: 0) == 1) {
                    "确认从下载文件夹中删除这首歌吗？"
                } else {
                    "确认从下载文件夹中删除 ${appState.downloadDeleteConfirm?.size ?: 0} 首歌曲吗？"
                },
                confirmText = "删除",
                onConfirm = {
                    val targets = appState.downloadDeleteConfirm ?: emptyList()
                    appState.downloadDeleteConfirm = null
                    startDownloadDelete(targets)
                },
                onDismiss = { appState.downloadDeleteConfirm = null },
                backdrop = activeBackdrop,
            )

            ConfirmDialog(
                show = hideSongsConfirm.isNotEmpty(),
                title = "隐藏歌曲",
                summary = "是否要隐藏${hideSongsConfirm.size}首歌曲？",
                confirmText = "隐藏",
                onConfirm = {
                    val targets = hideSongsConfirm
                    hideSongsConfirm = emptyList()
                    HiddenLibrary.hideSongs(targets)
                },
                onDismiss = { hideSongsConfirm = emptyList() },
                backdrop = activeBackdrop,
            )

            ConfirmDialog(
                show = appState.rematchRequest != null,
                title = "重新匹配",
                summary = "当前歌曲对应音源可能已经被移除，是否为该歌曲重新匹配音源？",
                confirmText = "重新匹配",
                cancelText = "取消并移除",
                cancelDestructive = true,
                onConfirm = {
                    val request = appState.rematchRequest ?: return@ConfirmDialog
                    appState.rematchRequest = null
                    scope.launch {
                        val matched = withContext(Dispatchers.IO) {
                            runCatching { appActions.stream.rematchSong(request.song) }.getOrNull()
                        }
                        if (matched == null) {
                            Toast.makeText(context, "未找到可用的音源", Toast.LENGTH_SHORT).show()
                        } else {
                            val replaced = request.songs.toMutableList()
                                .also { it[request.index] = matched }
                            playList(replaced, request.index)
                        }
                    }
                },
                onCancel = {
                    val request = appState.rematchRequest ?: return@ConfirmDialog
                    appState.rematchRequest = null
                    request.onUnavailableSource(request.song)
                },
                onDismiss = { appState.rematchRequest = null },
                backdrop = activeBackdrop,
            )

            SleepTimerSheet(
                visible = showSleepTimer,
                onDismiss = { showSleepTimer = false },
            )

            ProfileLayoutSheet(
                visible = showProfileLayoutSheet,
                onDismiss = { showProfileLayoutSheet = false },
                backdrop = sheetBackdrop ?: activePageLayer.value ?: activeBackdrop,
            )

            PlayerStyleSheet(
                visible = showPlayerStyleSheet,
                onDismiss = { showPlayerStyleSheet = false },
                backdrop = sheetBackdrop ?: activePageLayer.value ?: activeBackdrop,
            )

        }

        PlayerLayer(
            state = playerState,
            contentBackdrop = playerPageLayer,
            glassBackdrop = activeBackdrop,
            queueExpand = { 1f - dockBarShrink },
            onOpenQueue = { showQueueSheet = true },
            onOpenSleepTimer = { showSleepTimer = true },
            onMore = {
                val current = appActions.playback.currentSong()
                if (current != null) openMore(current, null, "删除歌曲", fromPlayer = true)
            },
        )
    }
    }
}

/**
 * 与 MiuixDefault 完全一致的画面/动画效果，仅把「不透明深度」调大：
 * MIUIX 只组合相对栈顶 opaqueDepth 以内的页面；三级页面（设置子页、专辑→歌手等）
 * 入栈时会把根页面 RootRoute 移出组合，返回时再在转场结束那一帧整页重建
 * （首页/曲库/专辑/我的 四页 + 顶栏底栏），造成明显掉帧。
 * 只给 RootRoute 单独挂这个过渡，让它作为最底层页面始终留在组合里。
 */
private object RootKeepAliveTransition : NavTransition {
    private val delegate: NavTransition = NavTransitions.MiuixDefault

    override val opaqueDepth: Float = 8f

    override val dismissDirection: NavSwipeDirection
        get() = delegate.dismissDirection

    override val motion: NavMotion
        get() = delegate.motion

    override fun Modifier.transformEntry(scope: NavTransitionScope): Modifier {
        val base = this
        return with(delegate) { base.transformEntry(scope) }
    }

    override fun Modifier.transformContent(scope: NavTransitionScope): Modifier {
        val base = this
        return with(delegate) { base.transformContent(scope) }
    }

    override fun handlesCornerClip(scope: NavTransitionScope): Boolean =
        delegate.handlesCornerClip(scope)

    override fun scrimFraction(scope: NavTransitionScope): Float =
        delegate.scrimFraction(scope)
}
