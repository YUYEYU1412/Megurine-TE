package moe.megurine.music.ui.activities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.takeOrElse
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.blur.LayerBackdrop

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.app.Activity
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import java.io.File
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import moe.megurine.music.ui.utils.AnimationBooster
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import moe.megurine.music.music.AudioQuality
import moe.megurine.music.music.Downloader
import moe.megurine.music.music.MiPlayAudioManager
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.PlaylistCoverStore
import moe.megurine.music.music.ListenMoeController
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.PlayMode
import moe.megurine.music.music.PlaybackService
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.PlaylistImporter
import moe.megurine.music.music.Song
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.music.CoverLoader
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.LocalSongs
import moe.megurine.music.music.MediaCache
import moe.megurine.music.music.WebDavApi
import moe.megurine.music.music.MeloxBridge
import moe.megurine.music.music.StreamApi
import moe.megurine.music.ui.components.StableTopAppBarInset
import moe.megurine.music.ui.components.stableTopAppBarHorizontalInsets
import moe.megurine.music.ui.components.AppPickerKind
import moe.megurine.music.ui.components.AppPickerSheet
import moe.megurine.music.ui.components.CommentsSheet
import moe.megurine.music.ui.components.ArtistPickerSheet
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.BottomScrim
import moe.megurine.music.ui.components.GlassDialog
import moe.megurine.music.ui.components.GlassTopBarBandDefaults
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.GlassMenuOption
import moe.megurine.music.ui.components.GlassMenuSection
import moe.megurine.music.ui.components.GlassMenuSectionsPopup
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.rememberGlassTopBarBandStrength
import moe.megurine.music.music.LocalFixedWallpaperBackdrop
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.LocalRailObstructionStart
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.components.PlaybackQueueSheet
import moe.megurine.music.ui.components.PlaylistPickerSheet
import moe.megurine.music.ui.components.SourceSwitchSheet
import moe.megurine.music.ui.components.PlaylistAddMenuPopup
import moe.megurine.music.ui.components.PlaylistJsonImportDialog
import moe.megurine.music.ui.components.PlaylistLinkImportDialog
import moe.megurine.music.ui.components.HyperBottomBar
import moe.megurine.music.ui.components.HyperNavigationRail
import moe.megurine.music.ui.components.SelectionActionBar
import moe.megurine.music.ui.components.TopBarSlotGlassButton
import moe.megurine.music.ui.components.TopBarSlotSwap
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SleepTimerSheet
import moe.megurine.music.ui.components.TrackMoreSheet
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.LocalPageBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberCardGlassStyleState
import moe.megurine.music.ui.oobe.OobeHost
import moe.megurine.music.ui.player.BottomBarAreaHeight
import moe.megurine.music.ui.player.HyperMiniPlayer
import moe.megurine.music.ui.player.HyperPlayerState
import moe.megurine.music.ui.player.HyperPlayerLayer
import moe.megurine.music.ui.player.PlayerArtwork
import moe.megurine.music.ui.player.MiniPlayerHeight
import moe.megurine.music.ui.player.MiniPlayerWidthFraction
import moe.megurine.music.ui.player.MiniPlayerToNavBarSpacing
import moe.megurine.music.ui.player.rememberHyperPlayerState
import moe.megurine.music.ui.screens.AlbumScreen
import moe.megurine.music.ui.screens.AboutAppScreen
import moe.megurine.music.ui.screens.CheckUpdateScreen
import moe.megurine.music.ui.screens.ArtistScreen
import moe.megurine.music.ui.screens.ArtistSearchScreen
import moe.megurine.music.ui.screens.DataSettingsScreen
import moe.megurine.music.ui.screens.ScanMusicScreen
import moe.megurine.music.ui.screens.DetailPage
import moe.megurine.music.ui.screens.LabSettingsScreen
import moe.megurine.music.ui.screens.LibraryScreen
import moe.megurine.music.ui.screens.LibrarySearchScreen
import moe.megurine.music.ui.screens.ProfileScreen
import moe.megurine.music.ui.screens.FollowedArtistsScreen
import moe.megurine.music.ui.screens.ExploreScreen
import moe.megurine.music.ui.screens.RankingScreen
import moe.megurine.music.ui.screens.FavoritesScreen
import moe.megurine.music.ui.screens.HiddenSongsScreen
import moe.megurine.music.ui.screens.HiddenFoldersScreen
import moe.megurine.music.ui.screens.FolderSongsScreen
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.ui.screens.HyperSearchScreen
import moe.megurine.music.ui.screens.PlaylistDetailScreen
import moe.megurine.music.ui.screens.OnlinePlaylistScreen
import moe.megurine.music.ui.search.GlassSearchOverlay
import moe.megurine.music.ui.search.PlaylistSearchScreen
import moe.megurine.music.ui.search.rememberGlassSearchProgress
import moe.megurine.music.ui.search.glassSearchBarTransition
import moe.megurine.music.ui.screens.PlaylistScreen
import moe.megurine.music.ui.screens.PlayInterfaceSettingsScreen
import moe.megurine.music.ui.screens.LyricsSettingsScreen
import moe.megurine.music.ui.screens.EqualizerScreen
import moe.megurine.music.ui.screens.PlayerSettingsScreen
import moe.megurine.music.ui.screens.SourceSettingsScreen
import moe.megurine.music.ui.screens.DownloadSettingsScreen
import moe.megurine.music.ui.screens.PlaybackSettingsScreen
import moe.megurine.music.ui.glass.localGlassTopAppBarContext
import moe.megurine.music.ui.screens.SettingsScreen
import moe.megurine.music.ui.screens.WallpaperScreen
import moe.megurine.music.ui.theme.HyperTheme
import moe.megurine.music.ui.utils.BottomDockInset
import moe.megurine.music.ui.utils.BottomFloatingHeight
import moe.megurine.music.ui.utils.BottomFloatingWidthFraction
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortTarget
import moe.megurine.music.ui.utils.applyThemeAwareSystemBars
import moe.megurine.music.ui.utils.globalTabRowWidth
import moe.megurine.music.ui.utils.isTabRowWidthLimited
import moe.megurine.music.ui.utils.isLargeScreen
import moe.megurine.music.ui.utils.rememberWindowSizeDp
import moe.megurine.music.ui.utils.WindowFocusState
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import moe.megurine.music.ui.basic.AutoFocusImeEffect
import moe.megurine.music.ui.basic.DialogTextField
import moe.megurine.music.ui.basic.rememberNativeTextFieldHandle
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.NotInterested
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.core.NavKey
import moe.megurine.music.ui.components.SheetCard
import top.yukonga.miuix.kmp.nav.core.navBackStackOf

private val TAB_TITLES = listOf("首页", "榜单", "曲库", "我的")
private val LIBRARY_TAB_TITLES = listOf("本地", "云端", "文件夹")

private const val PlayerPageShrink = 0.15f
private const val PlayerPageMaxBlurPx = 36f

private sealed interface MusicRoute : NavKey {
    val navId: Long
    data class Artist(
        val name: String,
        val id: String = "",
        val pluginId: String = "",
        override val navId: Long = 0L,
    ) : MusicRoute
    data class Album(
        val name: String,
        val artist: String,
        val albumId: String = "",
        val pluginId: String = "",
        val albumMid: String = "",
        override val navId: Long = 0L,
    ) : MusicRoute
    data class PlaylistDetail(val playlistId: String, override val navId: Long = 0L) : MusicRoute

    data class FolderSongs(
        val path: String,
        val name: String,
        val isCloud: Boolean = false,
        override val navId: Long = 0L,
    ) : MusicRoute
    data class Playlists(override val navId: Long = 0L) : MusicRoute
    data class SettingsHome(override val navId: Long = 0L) : MusicRoute
    data class OnlinePlaylist(
        val playlistId: String,
        val playlistName: String,
        override val navId: Long = 0L,
    ) : MusicRoute
    data class Favorites(override val navId: Long = 0L) : MusicRoute
    data class FollowedArtists(override val navId: Long = 0L) : MusicRoute

    data class HiddenSongs(override val navId: Long = 0L) : MusicRoute
    data class HiddenFolders(override val navId: Long = 0L) : MusicRoute
    data class Wallpaper(override val navId: Long = 0L) : MusicRoute
    data class PlayerSettings(override val navId: Long = 0L) : MusicRoute
    data class PlayInterfaceSettings(override val navId: Long = 0L) : MusicRoute
    data class LyricsSettings(override val navId: Long = 0L) : MusicRoute
    data class PlaybackSettings(override val navId: Long = 0L) : MusicRoute
    data class Equalizer(override val navId: Long = 0L) : MusicRoute
    data class SourceSettings(override val navId: Long = 0L) : MusicRoute
    data class DownloadSettings(override val navId: Long = 0L) : MusicRoute
    data class DataSettings(override val navId: Long = 0L) : MusicRoute
    data class LabSettings(override val navId: Long = 0L) : MusicRoute
    data class ScanMusic(override val navId: Long = 0L) : MusicRoute
    data class CloudServerSettings(override val navId: Long = 0L) : MusicRoute
    data class AboutApp(override val navId: Long = 0L) : MusicRoute
    data class CheckUpdate(override val navId: Long = 0L) : MusicRoute
}

private data object RootRoute : NavKey

class MainActivity : ComponentActivity() {
    companion object {
        val pendingOpenUris = MutableStateFlow<List<String>>(emptyList())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        applyThemeAwareSystemBars()
        WallpaperManager.init(this)
        captureOpenIntent(intent)
        setContent {
            HyperTheme {
                val context = LocalContext.current
                val notifLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { }
                OobeHost(
                    onEntered = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    },
                ) {
                    HyperApp()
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
        PlaybackController.saveSession()
        super.onStop()
    }

    override fun onDestroy() {
        MiPlayAudioManager.releaseShared()
        CoverLoader.clearPinned()
        super.onDestroy()
    }
}

@Composable
fun HyperApp() {
    val context = LocalContext.current
    val screenView = LocalView.current
    LaunchedEffect(Unit) {
        val window = (screenView.context as? android.app.Activity)?.window
        AnimationBooster.initialize(context, window)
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
                val settings = MusicLibrary.settings.value
                val customFolders = (settings.scanFolders + settings.downloadTreeUri)
                    .filter { it.isNotBlank() }
                    .distinct()
                LocalLibrary.scan(
                    context = context,
                    skipShortAudio = settings.skipShortAudio,
                    customFolders = customFolders,
                    shortAudioMinSeconds = settings.shortAudioMinSeconds,
                )
            }
        }
    }
    val keepScreenOn = MusicLibrary.settings.collectAsState().value.keepScreenOn &&
        PlaybackController.state.collectAsState().value.isPlaying
    DisposableEffect(screenView, keepScreenOn) {
        val window = (screenView.context as? Activity)?.window
        window?.let {
            if (keepScreenOn) {
                it.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                it.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val selectedTab = remember { mutableIntStateOf(MusicLibrary.defaultHomeTab.value.coerceIn(0, 2)) }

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

    val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
    val cutoutStart = cutoutPadding.calculateStartPadding(LayoutDirection.Ltr)

    val cutoutEnd = cutoutPadding.calculateEndPadding(LayoutDirection.Ltr)
    val navCornerRadius = rememberNavSystemCornerRadius()

    val pagerState = rememberPagerState(
        initialPage = MusicLibrary.defaultHomeTab.value.coerceIn(0, 2),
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
    var searchMode by remember { mutableStateOf(SearchMode.Online) }
    var playlistSearchSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var favoritesSearchSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var searchArtistName by remember { mutableStateOf("") }
    var searchArtistPluginId by remember { mutableStateOf("") }

    val searchScrollStrength = remember { mutableStateOf(0f) }

    val searchOverlayProgress = rememberGlassSearchProgress(searchExpanded)
    val exploreScrollBehavior = MiuixScrollBehavior()
    val trendScrollBehavior = MiuixScrollBehavior()
    val libraryScrollBehavior = MiuixScrollBehavior()
    val profileScrollBehavior = MiuixScrollBehavior()

    val playerState = rememberHyperPlayerState()

    PlayerCoverPrefetch(playerState)

    val navBackStack = remember { navBackStackOf(RootRoute) }
    var routeSeq by remember { mutableStateOf(0L) }
    var suppressDimNavId by remember { mutableStateOf(-1L) }

    val route = navBackStack.lastOrNull() as? MusicRoute
    fun pushRoute(target: MusicRoute) {
        val stamped = when (target) {
            is MusicRoute.Artist -> target.copy(navId = ++routeSeq)
            is MusicRoute.Album -> target.copy(navId = ++routeSeq)
            is MusicRoute.PlaylistDetail -> target.copy(navId = ++routeSeq)
            is MusicRoute.FolderSongs -> target.copy(navId = ++routeSeq)
            is MusicRoute.Playlists -> target.copy(navId = ++routeSeq)
            is MusicRoute.SettingsHome -> target.copy(navId = ++routeSeq)
            is MusicRoute.OnlinePlaylist -> target.copy(navId = ++routeSeq)
            is MusicRoute.Favorites -> target.copy(navId = ++routeSeq)
            is MusicRoute.FollowedArtists -> target.copy(navId = ++routeSeq)
            is MusicRoute.HiddenSongs -> target.copy(navId = ++routeSeq)
            is MusicRoute.HiddenFolders -> target.copy(navId = ++routeSeq)
            is MusicRoute.Wallpaper -> target.copy(navId = ++routeSeq)
            is MusicRoute.PlayerSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.PlayInterfaceSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.LyricsSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.PlaybackSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.Equalizer -> target.copy(navId = ++routeSeq)
            is MusicRoute.SourceSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.DownloadSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.DataSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.LabSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.ScanMusic -> target.copy(navId = ++routeSeq)
            is MusicRoute.CloudServerSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.AboutApp -> target.copy(navId = ++routeSeq)
            is MusicRoute.CheckUpdate -> target.copy(navId = ++routeSeq)
        }
        AnimationBooster.elevated()
        navBackStack.add(stamped)
    }

    val navigateFromPlayer: (MusicRoute) -> Unit = { route ->
        playerState.collapse()
        pushRoute(route)
    }
    fun popRoute() {
        if (navBackStack.size > 1) {
            AnimationBooster.elevated()
            navBackStack.removeLastOrNull()
        }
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
    var sourceSwitchSong by remember { mutableStateOf<Song?>(null) }
    var artistPickerSong by remember { mutableStateOf<Song?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createForSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var appPickerSong by remember { mutableStateOf<Song?>(null) }
    var appPickerKind by remember { mutableStateOf(AppPickerKind.OpenWith) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var selectionBar by remember { mutableStateOf<SelectionBarState?>(null) }
    val selectionActive = selectionBar != null

    val homeDockActive = route == null && !searchExpanded && !selectionActive && !wideScreen
    val dockTracking = homeDockActive && !playerState.isExpanded

    val dockScrollThreshold = with(LocalDensity.current) { 28.dp.toPx() }
    LaunchedEffect(
        selectedTab.intValue,
        dockTracking,
        exploreScrollBehavior,
        trendScrollBehavior,
        libraryScrollBehavior,
        profileScrollBehavior,
    ) {
        if (!dockTracking) return@LaunchedEffect
        val behavior = when (selectedTab.intValue) {
            0 -> exploreScrollBehavior
            1 -> trendScrollBehavior
            2 -> libraryScrollBehavior
            else -> profileScrollBehavior
        }
        var lastOffset = behavior.state.contentOffset
        var accumulated = 0f
        snapshotFlow { behavior.state.contentOffset }.collect { offset ->
            val delta = offset - lastOffset
            lastOffset = offset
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
        targetValue = if (homeDockActive) 1f else 0f,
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

    var libraryTab by rememberSaveable { mutableIntStateOf(0) }
    val librarySort by MusicLibrary.librarySort.collectAsState()
    val libraryLocalSortKey = librarySort.local.key
    val libraryLocalSortDescending = librarySort.local.descending
    val libraryCloudSortKey = librarySort.cloud.key
    val libraryCloudSortDescending = librarySort.cloud.descending
    val librarySortAnchor = rememberGlassPopupAnchor()
    var librarySortMenuExpanded by remember { mutableStateOf(false) }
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

    var downloadDeleteConfirm by remember { mutableStateOf<List<Song>?>(null) }

    var hideSongsConfirm by remember { mutableStateOf(emptyList<Song>()) }
    var pendingDirectDelete by remember { mutableStateOf(emptyList<Song>()) }
    var pendingMediaDelete by remember { mutableStateOf(emptyList<Song>()) }

    var rematchRequest by remember { mutableStateOf<SourceRematchRequest?>(null) }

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
        showCreateDialog || renameTarget != null || showQualitySheet || appPickerSong != null ||
        showQueueSheet || showSleepTimer || confirmDeletePlaylists.isNotEmpty() ||
        downloadDeleteConfirm != null ||
        rematchRequest != null ||
        showLinkImport || showJsonImport || addMenuExpanded

    TabSwitchEffects(
        selectedTab = selectedTab,
        isNavigating = isNavigating,
        pagerState = pagerState,
        overlayVisible = overlayVisible,
        onHideKeyboard = { hideKeyboard() },
    )

    DisposableEffect(context) {
        val owner = context as? androidx.lifecycle.LifecycleOwner
        val obs = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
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

    fun finishDownloadDelete(mediaSongs: List<Song>, mediaOk: Boolean) {
        scope.launch {
            val directDeleted = withContext(Dispatchers.IO) {
                LocalSongs.deleteDirect(context, pendingDirectDelete)
            }
            val actuallyDeleted = directDeleted.toMutableList()
            if (mediaOk) actuallyDeleted.addAll(mediaSongs)
            val uris = actuallyDeleted.mapNotNull { it.localUri.ifBlank { null } }.toSet()
            if (uris.isNotEmpty()) {
                MusicLibrary.removeByLocalUri(uris)
                PlaybackController.removeByLocalUri(uris)
                MediaCache.removeByLocalUris(context, uris)
                LocalSongs.notifyChanged()
                LocalLibrary.removeByUris(context, uris)
            }
            pendingDirectDelete = emptyList()
            pendingMediaDelete = emptyList()
            downloadDeleteConfirm = null
            val total = actuallyDeleted.size
            Toast.makeText(
                context,
                if (total > 0) "已删除 $total 首歌曲" else "删除失败",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val delLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->

        val mediaOk = result.resultCode == Activity.RESULT_OK
        finishDownloadDelete(pendingMediaDelete, mediaOk)
    }

    fun startDownloadDelete(targets: List<Song>) {
        val plan = LocalSongs.deletePlan(targets)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && plan.mediaStoreSongs.isNotEmpty()) {
            pendingDirectDelete = plan.directSongs
            pendingMediaDelete = plan.mediaStoreSongs
            try {
                val req = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    plan.mediaStoreSongs.map { Uri.parse(it.localUri) },
                )
                delLauncher.launch(IntentSenderRequest.Builder(req.intentSender).build())
            } catch (_: Throwable) {
                pendingDirectDelete = plan.directSongs + plan.mediaStoreSongs
                pendingMediaDelete = emptyList()
                finishDownloadDelete(emptyList(), false)
            }
        } else {
            pendingDirectDelete = plan.directSongs + plan.mediaStoreSongs
            pendingMediaDelete = emptyList()
            finishDownloadDelete(emptyList(), false)
        }
    }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {  },
            ContextCompat.getMainExecutor(context),
        )
        onDispose {
            val _ = runCatching { if (future.isDone) future.get().release() }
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
                val res = PlaylistImporter.importFromJson(text) { done, total ->
                    jsonImportStatus = "匹配歌曲 $done/$total"
                }
                val playlist = MusicLibrary.createPlaylist(res.name)
                var added = 0
                res.songs.forEach { if (MusicLibrary.addSongToPlaylist(playlist.id, it)) added++ }
                Toast.makeText(context, "已添加歌单，共${added}首歌曲", Toast.LENGTH_LONG).show()
                jsonImportBusy = false
                jsonImportStatus = null
                showJsonImport = false
            } catch (e: Throwable) {
                if (e is kotlinx.coroutines.CancellationException) throw e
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

    val wallpaperDisplay by WallpaperManager.displayFlow.collectAsState(
        initial = WallpaperManager.display(),
    )

    val animatedWallpaperBgColor by animateColorAsState(
        targetValue = if (wallpaperDisplay.hasImage) Color.Transparent else backgroundColor,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "wallpaperBgColor",
    )

    val wallpaperBackdrop = key(wideScreen) {
        rememberLayerBackdrop(backgroundColor = backgroundColor)
    }

    val backdrop = rememberLayerBackdrop(backgroundColor = backgroundColor)

    val navDisplayBackdrop = rememberLayerBackdrop(backgroundColor = backgroundColor)

    val wallpaperDisplayState = rememberUpdatedState(wallpaperDisplay)
    val searchPageBackdrop = key(backgroundColor) {
        rememberLayerBackdrop(
            backgroundColor = backgroundColor,
            onDrawUnderlay = underlay@{
                if (!wallpaperDisplayState.value.hasImage) return@underlay
                with(wallpaperBackdrop) { drawLayer(graphicsLayer) }
            },
        )
    }

    val searchPageBackdropState = rememberUpdatedState<Backdrop?>(wallpaperBackdrop)

    val activeBackdrop: Backdrop = navDisplayBackdrop

    fun contentPlayable(uri: Uri): Boolean {
        uri.getQueryParameter("path")?.let { path ->
            val file = File(path)
            return file.isFile && file.canRead()
        }
        MeloxBridge.resolveFile(context, uri)?.let { return true }
        val fd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
        if (fd != null) {
            fd.close()
            return true
        }
        return false
    }

    fun localSongPlayable(raw: String): Boolean = runCatching {
        val uri = Uri.parse(raw)
        when (uri?.scheme?.lowercase()) {
            "file" -> uri.path?.let { File(it) }?.let { it.isFile && it.canRead() } == true
            "content" -> contentPlayable(uri)
            else -> false
        }
    }.getOrDefault(false)

    fun openMatchedArtist(name: String, fallbackId: String = "", pluginId: String = "") {
        if (name.isBlank()) return

        moreSong = null
        artistPickerSong = null
        commentsSong = null
        sourceSwitchSong = null
        appPickerSong = null
        showQualitySheet = false
        showSleepTimer = false
        showQueueSheet = false
        playerState.collapse()
        searchExpanded = false
        pushRoute(MusicRoute.Artist(name, fallbackId, pluginId))
        suppressDimNavId = (navBackStack.lastOrNull() as? MusicRoute)?.navId ?: -1L
    }

    fun openMatchedAlbum(
        name: String,
        artist: String,
        fallbackId: String = "",
        pluginId: String = "",
        albumMid: String = "",
    ) {
        if (name.isBlank()) return

        moreSong = null
        artistPickerSong = null
        commentsSong = null
        sourceSwitchSong = null
        appPickerSong = null
        showQualitySheet = false
        showSleepTimer = false
        showQueueSheet = false
        playerState.collapse()
        searchExpanded = false
        pushRoute(
            MusicRoute.Album(
                name = name,
                artist = artist,
                albumId = fallbackId,
                pluginId = pluginId,
                albumMid = albumMid,
            ),
        )
        suppressDimNavId = (navBackStack.lastOrNull() as? MusicRoute)?.navId ?: -1L
    }

    fun playList(
        songs: List<Song>,
        index: Int,
        hapticFeedback: Boolean = true,
        preferFirstSource: Boolean = false,

        onUnavailableSource: ((Song) -> Unit)? = null,
    ) {
        if (songs.isEmpty()) return
        val target = songs.getOrNull(index) ?: return
        if (onUnavailableSource != null && StreamApi.needsSourceRematch(target)) {
            rematchRequest = SourceRematchRequest(songs, index, target, onUnavailableSource)
            return
        }
        if (preferFirstSource && target.isAutoSource) {
            StreamApi.preferFirstAutoSource(
                target.id,
                MusicLibrary.settings.value.quality.br,
            )
        }
        if (target.isLocal && !localSongPlayable(target.localUri)) {
            Toast.makeText(context, "无法播放该歌曲", Toast.LENGTH_SHORT).show()
            return
        }
        PlaybackController.playSongs(songs, index)
        if (hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    fun shuffleList(
        songs: List<Song>,
        preferFirstSource: Boolean = false,
        onUnavailableSource: ((Song) -> Unit)? = null,
    ) {
        if (songs.isEmpty()) return
        PlaybackController.setPlayMode(PlayMode.SHUFFLE)
        playList(
            songs = songs,
            index = songs.indices.random(),
            preferFirstSource = preferFirstSource,
            onUnavailableSource = onUnavailableSource,
        )
    }

    val openUris by MainActivity.pendingOpenUris.collectAsState()
    LaunchedEffect(openUris) {
        if (openUris.isEmpty()) return@LaunchedEffect
        val incoming = withContext(Dispatchers.IO) {
            openUris.mapNotNull { raw ->
                runCatching { LocalLibrary.songFromUri(context, Uri.parse(raw)) }.getOrNull()
            }
        }
        MainActivity.pendingOpenUris.value = emptyList()
        if (incoming.isNotEmpty()) playList(incoming, 0, hapticFeedback = false)
    }

    val predictiveBack = MusicLibrary.settings.collectAsState().value.predictiveBack

    BackHandler(enabled = selectionActive) { exitSelection() }

    BackHandler(enabled = !predictiveBack && navBackStack.size > 1 && !selectionActive) { popRoute() }

    BackHandler(enabled = searchExpanded && !selectionActive && !playerState.isExpanded) {
        searchExpanded = false
    }

    val advancedMaterial = rememberAdvancedMaterialEnabled()

    val navDimAmount = if (suppressDimNavId >= 0 && route?.navId == suppressDimNavId) 0f else 0.5f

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
        LocalActiveBackdrop provides wallpaperBackdrop,
        LocalCardGlassStyle provides cardGlassStyle,
        LocalPageBackdrop provides activePageLayer,
        LocalFixedWallpaperBackdrop provides wallpaperBackdrop,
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
    @Composable
    fun NavPage(
        scrim: Boolean = true,
        content: @Composable (LayerBackdrop) -> Unit,
    ) {
        val pageSurface = MiuixTheme.colorScheme.surface
        val pageLayer = rememberLayerBackdrop(backgroundColor = pageSurface)
        Box(modifier = Modifier.fillMaxSize()) {
            content(pageLayer)
            if (scrim) {
                BottomScrim(modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(wallpaperBackdrop),
        ) {
            WallpaperBackground()
        }
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides navEventOwner) {
        val navDisplay: @Composable (Modifier) -> Unit = { navModifier ->
        NavDisplay(
            backStack = navBackStack,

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
            entry<RootRoute> {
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
                        if (libraryTab != 2) {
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
            0 -> exploreScrollBehavior
            1 -> trendScrollBehavior
            2 -> libraryScrollBehavior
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
        val trendTabTopPadding = 12.dp * (1f - collapsed) + 6.dp * collapsed
        val trendTabBottomPadding = 24.dp * (1f - collapsed) + 12.dp * collapsed

        val libraryTabTopPadding = trendTabTopPadding
        val libraryTabBottomPadding = 12.dp
        val rawBandStrength = rememberGlassTopBarBandStrength(
            scrollBehavior = pageScrollBehavior,
            expandable = !wideScreen,
        )

        val pageInViewport by remember(tab) {
            derivedStateOf {
                kotlin.math.abs(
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
                1 -> GlassTabRowDefaults.Height + trendTabTopPadding + trendTabBottomPadding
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
                            tabs = LIBRARY_TAB_TITLES,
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
                                containerColor = Color.Transparent,
                                contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),

                                topBar = { key(tab) { HomeTopBar(tab, pageGlassBackdrop) } },
                                bottomBar = {
                                    Spacer(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(
                                                MiniPlayerHeight + MiniPlayerToNavBarSpacing +
                                                    (if (wideScreen) 0.dp else BottomBarAreaHeight),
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
                            Box(modifier = Modifier.matchParentSize()) {
                                WallpaperBackground(
                                    fixedBackdrop = wallpaperBackdrop,
                                    refresh = {
                                        pagerState.currentPage + pagerState.currentPageOffsetFraction
                                    },
                                )
                            }

                            val contentStartInset = cutoutStart + railInset()
                            when (tab) {
                            0 -> key(wideScreen) {
                                ExploreScreen(
                                    onPlaySongs = { list, index ->
                                        playList(list, index, hapticFeedback = false)
                                    },
                                    onMore = { song -> openMore(song, null, "删除歌曲") },
                                    onOpenPlaylist = { item ->
                                        navigateFromPlayer(
                                            MusicRoute.OnlinePlaylist(
                                                playlistId = item.id,
                                                playlistName = item.name,
                                            )
                                        )
                                    },
                                    onOpenRadio = {
                                        ListenMoeController.enter()
                                        playerState.expand()
                                    },
                                    onOpenSearch = {
                    searchMode = SearchMode.Online
                    searchExpanded = true
                },
                                    onOpenLocalLibrary = { pushRoute(MusicRoute.ScanMusic()) },
                                    onOpenCloudServers = { pushRoute(MusicRoute.CloudServerSettings()) },
                                    onOpenSettings = { pushRoute(MusicRoute.SettingsHome()) },
                                    onOpenSourceSettings = { pushRoute(MusicRoute.SourceSettings()) },
                                    topInset = pagePadding.calculateTopPadding(),
                                    active = selectedTab.intValue == 0 && !overlayVisible && !playerState.isExpanded,
                                    scrollBehavior = exploreScrollBehavior,
                                    contentStartInset = contentStartInset,
                                    contentEndInset = cutoutEnd,
                                )
                            }

                            1 -> RankingScreen(
                                onOpenBoard = { item ->
                                    navigateFromPlayer(
                                        MusicRoute.OnlinePlaylist(
                                            playlistId = item.id,
                                            playlistName = item.name,
                                        )
                                    )
                                },
                                topInset = pagePadding.calculateTopPadding(),
                                bottomInset = pagePadding.calculateBottomPadding(),
                                active = selectedTab.intValue == 1 && !overlayVisible && !playerState.isExpanded,
                                scrollBehavior = trendScrollBehavior,
                                contentStartInset = contentStartInset,
                                contentEndInset = cutoutEnd,
                            )

                            2 -> LibraryScreen(
                                selectedTab = libraryTab,
                                active = selectedTab.intValue == 2 && !overlayVisible && !playerState.isExpanded,
                                localSortKey = libraryLocalSortKey,
                                localSortDescending = libraryLocalSortDescending,
                                cloudSortKey = libraryCloudSortKey,
                                cloudSortDescending = libraryCloudSortDescending,
                                topInset = pagePadding.calculateTopPadding(),
                                onPlay = { list, index -> playList(list, index, hapticFeedback = false) },
                                onMore = { song ->
                                    openMore(song, { s -> downloadDeleteConfirm = listOf(s) }, "删除歌曲")
                                },
                                scrollBehavior = libraryScrollBehavior,
                                onSelectionChange = { selectionBar = it },
                                onBatchAddToPlaylist = { songs -> pickerSongs = songs },
                                onBatchAddToQueue = { songs ->
                                    songs.forEach { PlaybackController.addToQueue(it) }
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
                            onOpenWallpaper = { navigateFromPlayer(MusicRoute.Wallpaper()) },
                            onOpenPlayerSettings = { navigateFromPlayer(MusicRoute.PlayerSettings()) },
                            onOpenPlayInterfaceSettings = { navigateFromPlayer(MusicRoute.PlayInterfaceSettings()) },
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
                        onBack = { popRoute() },
                        backdrop = pageBackdrop,
                        onPlay = { list, index -> playList(list, index, preferFirstSource = true) },
                        onShuffle = { list -> shuffleList(list, preferFirstSource = true) },
                        onMore = { song -> openMore(song, null, "删除歌曲") },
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
                                    MusicLibrary.removeSongFromPlaylist(current.playlistId, song.id)
                                },
                            )
                        },
                        onShuffle = { list ->
                            shuffleList(
                                list,
                                onUnavailableSource = { song ->
                                    MusicLibrary.removeSongFromPlaylist(current.playlistId, song.id)
                                },
                            )
                        },
                        onMore = { song, removable ->
                            openMore(
                                song,
                                if (removable) {
                                    { s -> MusicLibrary.removeSongFromPlaylist(current.playlistId, s.id) }
                                } else null,
                                "从歌单移除",
                            )
                        },
                        onSelectionChange = { selectionBar = it },
                        onBatchAddToPlaylist = { songs -> pickerSongs = songs },
                        onBatchAddToQueue = { songs ->
                            songs.forEach { PlaybackController.addToQueue(it) }
                            Toast.makeText(
                                context,
                                "已添加 ${songs.size} 首到播放队列",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onExport = {
                            val p = MusicLibrary.playlist(current.playlistId)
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
                            openMore(song, { s -> downloadDeleteConfirm = listOf(s) }, "删除歌曲")
                        },
                        onSelectionChange = { selectionBar = it },
                        onBatchAddToPlaylist = { songs -> pickerSongs = songs },
                        onBatchAddToQueue = { songs ->
                            songs.forEach { PlaybackController.addToQueue(it) }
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
            entry<MusicRoute.PlayInterfaceSettings> {
                NavPage { pageBackdrop ->
                    PlayInterfaceSettingsScreen(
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
                                onUnavailableSource = { song -> MusicLibrary.removeFavorite(song.id) },
                            )
                        },
                        onShuffle = { list ->
                            shuffleList(
                                list,
                                onUnavailableSource = { song -> MusicLibrary.removeFavorite(song.id) },
                            )
                        },
                        onMore = { song ->
                            openMore(
                                song,
                                { s -> MusicLibrary.removeFavorite(s.id) },
                                "取消收藏",
                                fromFavorites = true,
                                deleteIcon = MiuixIcons.Symbol.NotInterested.toImageVector(),
                            )
                        },
                        onSelectionChange = { selectionBar = it },
                        onBatchAddToPlaylist = { songs -> pickerSongs = songs },
                        onBatchAddToQueue = { songs ->
                            songs.forEach { PlaybackController.addToQueue(it) }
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

        key(moe.megurine.music.ui.utils.isAppDarkTheme()) {
            navDisplay(Modifier.fillMaxSize())
        }
        }
        }
        }
        }

        GlassSearchOverlay(
            expanded = searchExpanded,
            onDismissRequest = { searchExpanded = false },
            backdrop = searchPageBackdrop,
            progressState = searchOverlayProgress,
            scrollStrength = { searchScrollStrength.value },
            label = when (searchMode) {
                SearchMode.Library -> "搜索本地和云端歌曲..."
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
                                { song -> MusicLibrary.removeFavorite(song.id) }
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
                                { s -> MusicLibrary.removeFavorite(s.id) },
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
            HyperSearchScreen(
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
                            StreamApi.selectedSearchPlugin()?.id.orEmpty(),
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
                            pluginId = StreamApi.selectedSearchPlugin()?.id.orEmpty(),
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
                    while (navBackStack.size > 1) navBackStack.removeLastOrNull()
                    selectTab(index)
                },
                onOpenFavorites = { pushRoute(MusicRoute.Favorites()) },
                onOpenPlaylist = { pushRoute(MusicRoute.Playlists()) },
                onOpenSettings = { pushRoute(MusicRoute.SettingsHome()) },
                onOpenSearch = {
                    searchMode = SearchMode.Online
                    searchExpanded = true
                },
                state = railState,
                backdrop = navDisplayBackdrop.takeIf { advancedMaterial },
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
                visible = !selectionActive && route !is MusicRoute.Wallpaper && route !is MusicRoute.CheckUpdate && route !is MusicRoute.AboutApp,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(260)) { it / 2 } + fadeIn(tween(220)),
                exit = slideOutVertically(tween(240)) { it / 2 } + fadeOut(tween(160)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()

                        .padding(start = cutoutStart, end = cutoutEnd)

                        .windowInsetsPadding(railNavInsets),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    HyperMiniPlayer(
                        state = playerState,
                        backdrop = activeBackdrop,
                        touchEnabled = !dockTransitioning,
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
                                    BottomBarAreaHeight + MiniPlayerToNavBarSpacing -
                                        (BottomFloatingHeight + MiniPlayerToNavBarSpacing) * dockDrop
                                },
                            ),
                    )
                }
            }

            Box(
                modifier = Modifier.align(Alignment.BottomCenter),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedVisibility(
                    visible = route == null && !selectionActive && !searchExpanded && !wideScreen,

                    enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 2 } +
                        fadeIn(tween(220)),
                    exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 } +
                        fadeOut(tween(160)),
                ) {
                    DockSlot(
                        selectedTab = selectedTab,
                        onTabSelected = selectTab,
                        onExpandCollapsed = { homeDockCollapsed = false },
                        hyperBackdrop = activeBackdrop,
                        widthFraction = dockFraction,
                        width = if (!wideScreen) dockWidth else null,
                        dockInset = dockInset,
                        shrink = dockShrink,
                        searchFraction = dockSearchFraction,
                        searchSize = dockSearchSize,
                        gap = dockGap,
                        navCollapsedWidth = dockNavCollapsedWidth,
                        presence = dockPresence,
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
                            searchMode = SearchMode.Online
                            searchExpanded = true
                        },
                        searchBackdrop = if (advancedMaterial) activeBackdrop else null,
                    )
                }

                var barCache by remember { mutableStateOf<SelectionBarState?>(null) }
                LaunchedEffect(selectionBar) {
                    if (selectionBar != null) barCache = selectionBar
                }
                val barSnapshot = selectionBar ?: barCache
                val barVisible = selectionActive && barSnapshot != null
                var barRendered by remember { mutableStateOf(false) }
                val barAnim = remember { Animatable(0f) }
                LaunchedEffect(barVisible) {
                    if (barVisible) {
                        barRendered = true
                        barAnim.snapTo(0f)
                        barAnim.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
                    } else if (barRendered) {
                        barAnim.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
                        barRendered = false
                    }
                }
                if (barRendered && barSnapshot != null) {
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
                                val p = barAnim.value
                                val s = 0.88f + 0.12f * p
                                scaleX = s
                                scaleY = s
                                alpha = p
                                transformOrigin = TransformOrigin.Center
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
                        val playlist: Playlist = MusicLibrary.createPlaylist(name.trim())
                        createForSongs.forEach { MusicLibrary.addSongToPlaylist(playlist.id, it) }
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
                        MusicLibrary.renamePlaylist(target.id, name.trim())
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
                onOpenSleepTimer = {
                    scope.launch {
                        kotlinx.coroutines.delay(120)
                        showSleepTimer = true
                    }
                },
                onPlayNext = {
                    PlaybackController.playNext(it)
                    Toast.makeText(context, "下一首将播放该歌曲", Toast.LENGTH_SHORT).show()
                },
                onAddToQueue = {
                    PlaybackController.addToQueue(it)
                    Toast.makeText(context, "已添加到队列", Toast.LENGTH_SHORT).show()
                },
                onAddToPlaylist = { song ->
                    scope.launch {
                        kotlinx.coroutines.delay(120)
                        pickerSongs = listOf(song)
                    }
                },
                onAddToFavorite = { song ->

                    MusicLibrary.toggleFavorite(song)
                },
                onOpenAlbum = { song ->
                    val entry = StreamApi.entrySong(song)
                    openMatchedAlbum(
                        name = entry.albumText,
                        artist = entry.artists.firstOrNull().orEmpty(),
                        fallbackId = entry.albumId,
                        pluginId = StreamApi.entryPluginId(song),
                        albumMid = entry.albumMid,
                    )
                },
                onOpenArtist = { song ->
                    val entry = StreamApi.entrySong(song)
                    val plugin = StreamApi.entryPluginId(song)
                    moreSong = null
                    searchExpanded = false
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
                },
                onOpenComments = { song -> commentsSong = song },
                onOpenSourceSwitch = { song ->
                    scope.launch {
                        kotlinx.coroutines.delay(120)
                        sourceSwitchSong = song
                    }
                },
                onChangeQuality = { showQualitySheet = true },
                onOpenWith = { song ->
                    appPickerKind = AppPickerKind.OpenWith
                    appPickerSong = song
                },
                onEditMetadata = { song ->
                    appPickerKind = AppPickerKind.Metadata
                    appPickerSong = song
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
                        val link = StreamApi.warmShareUrl(song)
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

            PlaylistPickerSheet(
                songs = pickerSongs,
                onDismiss = { pickerSongs = emptyList() },
                onPick = { songs, playlist ->
                    var added = 0
                    songs.forEach { if (MusicLibrary.addSongToPlaylist(playlist.id, it)) added++ }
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
                                MusicLibrary.setLibrarySort(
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
                                MusicLibrary.setLibrarySort(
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
                            val res = PlaylistImporter.importFromLink(link)
                            val playlist = MusicLibrary.createPlaylist(res.name)
                            var added = 0
                            res.songs.forEach { if (MusicLibrary.addSongToPlaylist(playlist.id, it)) added++ }
                            if (res.cover.isNotBlank()) {
                                PlaylistCoverStore.importFromUrl(playlist.id, res.cover)?.let { path ->
                                    MusicLibrary.setPlaylistCover(playlist.id, path)
                                }
                            }
                            Toast.makeText(context, "已添加歌单，共${added}首歌曲", Toast.LENGTH_LONG).show()
                            linkImportBusy = false
                            linkImportStatus = null
                            showLinkImport = false
                        } catch (e: Throwable) {
                            if (e is kotlinx.coroutines.CancellationException) throw e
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

            ArtistPickerSheet(
                song = artistPickerSong,
                onDismiss = { artistPickerSong = null },
                backdrop = sheetBackdrop,
                onPick = { name, id ->
                    openMatchedArtist(
                        name,
                        id,
                        artistPickerSong?.let { StreamApi.entryPluginId(it) }.orEmpty(),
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
                    val deleteAll = targets.size > 1 && targets.size >= MusicLibrary.playlists.value.size
                    when {
                        targets.isEmpty() -> Unit
                        targets.size == 1 -> MusicLibrary.deletePlaylist(targets.first().id)
                        deleteAll -> MusicLibrary.deletePlaylists(targets.map { it.id })
                        else -> scope.launch {
                            targets.forEachIndexed { i, playlist ->
                                if (i > 0) delay(90)
                                MusicLibrary.deletePlaylist(playlist.id)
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
                show = downloadDeleteConfirm != null,
                title = "删除歌曲",
                summary = if ((downloadDeleteConfirm?.size ?: 0) == 1) {
                    "确认从下载文件夹中删除这首歌吗？"
                } else {
                    "确认从下载文件夹中删除 ${downloadDeleteConfirm?.size ?: 0} 首歌曲吗？"
                },
                confirmText = "删除",
                onConfirm = {
                    val targets = downloadDeleteConfirm ?: emptyList()
                    downloadDeleteConfirm = null
                    startDownloadDelete(targets)
                },
                onDismiss = { downloadDeleteConfirm = null },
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
                show = rematchRequest != null,
                title = "重新匹配",
                summary = "当前歌曲对应音源可能已经被移除，是否为该歌曲重新匹配音源？",
                confirmText = "重新匹配",
                cancelText = "取消并移除",
                cancelDestructive = true,
                onConfirm = {
                    val request = rematchRequest ?: return@ConfirmDialog
                    rematchRequest = null
                    scope.launch {
                        val matched = withContext(Dispatchers.IO) {
                            runCatching { StreamApi.rematchSong(request.song) }.getOrNull()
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
                    val request = rematchRequest ?: return@ConfirmDialog
                    rematchRequest = null
                    request.onUnavailableSource(request.song)
                },
                onDismiss = { rematchRequest = null },
                backdrop = activeBackdrop,
            )

            AppPickerSheet(
                visible = appPickerSong != null,
                kind = appPickerKind,
                song = appPickerSong,
                onDismiss = { appPickerSong = null },
            )

            QualitySheet(
                visible = showQualitySheet,
                onDismiss = { showQualitySheet = false },
                onPick = { quality ->
                    MusicLibrary.setQuality(quality)
                    PlaybackController.reloadCurrent()
                    showQualitySheet = false
                },
            )

            SleepTimerSheet(
                visible = showSleepTimer,
                onDismiss = { showSleepTimer = false },
            )

        }

        HyperPlayerLayer(
            state = playerState,
            contentBackdrop = playerPageLayer,
            glassBackdrop = activeBackdrop,
            queueExpand = { 1f - dockBarShrink },
            onOpenQueue = { showQueueSheet = true },
            onOpenSleepTimer = { showSleepTimer = true },
            onMore = {
                val current = PlaybackController.currentSong()
                if (current != null) openMore(current, null, "删除歌曲", fromPlayer = true)
            },
        )
    }
    }
}

@Composable
private fun TabSwitchEffects(
    selectedTab: MutableIntState,
    isNavigating: State<Boolean>,
    pagerState: PagerState,
    overlayVisible: Boolean,
    onHideKeyboard: () -> Unit,
) {
    LaunchedEffect(pagerState.currentPage, isNavigating.value) {
        if (!isNavigating.value && selectedTab.intValue != pagerState.currentPage) {
            selectedTab.intValue = pagerState.currentPage
        }
    }
    LaunchedEffect(selectedTab.intValue, overlayVisible) {
        if (selectedTab.intValue != 0 || overlayVisible) onHideKeyboard()
    }
}

@Composable
private fun RailSlot(
    selectedTab: MutableIntState,
    onTabSelected: (Int) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenPlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    state: GlassNavigationRailState,
    backdrop: Backdrop?,
) {
    HyperNavigationRail(
        selectedTab = selectedTab.intValue,
        onTabSelected = onTabSelected,
        onOpenFavorites = onOpenFavorites,
        onOpenPlaylist = onOpenPlaylist,
        onOpenSettings = onOpenSettings,
        onOpenSearch = onOpenSearch,
        state = state,
        backdrop = backdrop,
    )
}

private fun dockCollapseShrink(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val tail = 1f - p
    return 1f - tail * tail * tail * tail * tail
}

private fun Density.dockShadowOutsets(shadow: GlassShadow): LayerOutsets {
    val sourceScale = density / GlassDefaults.SourceDensity
    val reach = (shadow.radius * sourceScale).coerceAtLeast(1f)
    return LayerOutsets(all = reach.toDp())
}

@Composable
private fun DockSlot(
    selectedTab: MutableIntState,
    onTabSelected: (Int) -> Unit,
    onExpandCollapsed: () -> Unit,
    hyperBackdrop: Backdrop,
    widthFraction: Float,
    width: Dp?,
    dockInset: Dp,
    shrink: Float,
    searchFraction: Float,
    searchSize: Dp,
    gap: Dp,
    navCollapsedWidth: Dp,
    presence: Float,
    offsetY: () -> Float,
    onSearch: () -> Unit,
    searchBackdrop: Backdrop?,
) {
    val tab = selectedTab.intValue

    val searchSlot = (searchSize + gap) * searchFraction
    val navExpandedWidth = width?.let { w ->
        (w - searchSlot).coerceAtLeast(navCollapsedWidth)
    }
    val navWidth = if (navExpandedWidth != null) {
        navExpandedWidth - (navExpandedWidth - navCollapsedWidth).coerceAtLeast(0.dp) * shrink
    } else {
        null
    }

    val navOffsetX = if (width != null && navWidth != null) {
        (navWidth - width) / 2
    } else {
        0.dp
    }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        HyperBottomBar(
            selectedTab = tab,
            onTabSelected = onTabSelected,
            onExpandCollapsed = onExpandCollapsed,
            hyperBackdrop = hyperBackdrop,
            widthFraction = widthFraction,
            width = navWidth,
            expandedWidth = navExpandedWidth,
            collapse = shrink,
            offsetX = navOffsetX,
            offsetY = offsetY,
            collapsed = shrink > 0.96f,
            presence = presence,
            trailingAction = null,
        )
        if (searchFraction > 0.001f) {
            val searchPresence = searchFraction.coerceIn(0f, 1f)
            val density = LocalDensity.current

            val shadowOutsets = remember(density) { density.dockShadowOutsets(GlassShadows.Regular) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = dockInset, bottom = BottomDockInset)
                    .size(searchSize)
                    .graphicsLayer {
                        outsets = shadowOutsets
                        translationY = offsetY()
                        scaleX = searchPresence
                        scaleY = searchPresence
                        alpha = searchPresence
                    },
                contentAlignment = Alignment.Center,
            ) {
                val haptic = LocalHapticFeedback.current
                GlassIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onSearch()
                    },
                    size = searchSize,
                    backdrop = searchBackdrop,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Search.toImageVector(SymbolWeights.Demibold),
                        contentDescription = "搜索",
                        modifier = Modifier.size(26.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerCoverPrefetch(state: HyperPlayerState) {
    val url = state.track.coverUrl
    LaunchedEffect(url) {
        if (!url.isNullOrBlank()) PlayerArtwork.prefetch(url)
    }
}

@Composable
private fun CreatePlaylistDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    backdrop: Backdrop? = null,
    title: String = "新建歌单",
    initialName: String = "",
    confirmText: String = "创建",
) {
    var name by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val fieldHandle = rememberNativeTextFieldHandle()

    LaunchedEffect(show) {
        if (show) name = initialName
    }

    AutoFocusImeEffect(fieldHandle, show)

    val dismiss: () -> Unit = {
        fieldHandle.hideIme()
        keyboard?.hide()
        focusManager.clearFocus()
        onDismiss()
    }
    val confirm: (String) -> Unit = { value ->
        fieldHandle.hideIme()
        keyboard?.hide()
        focusManager.clearFocus()
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        onConfirm(value)
    }

    GlassDialog(
        title = title,
        show = show,
        onDismissRequest = dismiss,
        backdrop = backdrop?.takeIf { LocalAdvancedMaterialEnabled.current },
        material = glassSurfaceMaterial(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DialogTextField(
                value = name,
                onValueChange = { name = it },
                hint = "歌单名称",
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                ),
                handle = fieldHandle,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        dismiss()
                    },
                    modifier = Modifier.weight(1f),
                    role = GlassDialogButtonRole.Normal,
                ) {
                    Text("取消", style = MiuixTheme.textStyles.button)
                }
                TextButton(
                    text = confirmText,
                    onClick = { confirm(name.trim()) },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QualitySheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onPick: (AudioQuality) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val current = MusicLibrary.settings.value.quality

    HyperSheet(visible = visible, onDismiss = onDismiss, title = "音质", bodyScroll = true) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetCard {
                AudioQuality.entries.forEach { quality ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onPick(quality) }
                            .padding(horizontal = 14.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = quality.label,
                            color = if (quality == current) scheme.primary else scheme.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = quality.bitrateText,
                            color = if (quality == current) scheme.primary else scheme.onSurfaceSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}

private enum class SearchMode { Online, Library, Artist, Playlist, Favorites }

private data class SourceRematchRequest(
    val songs: List<Song>,
    val index: Int,
    val song: Song,
    val onUnavailableSource: (Song) -> Unit,
)
