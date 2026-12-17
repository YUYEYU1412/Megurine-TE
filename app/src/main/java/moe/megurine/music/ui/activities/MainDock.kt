package moe.megurine.music.ui.activities
import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.AudioQuality
import moe.megurine.music.music.CoverLoader
import moe.megurine.music.music.Downloader
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.music.ListenMoeController
import moe.megurine.music.music.LocalFixedWallpaperBackdrop
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.LocalRailObstructionStart
import moe.megurine.music.music.LocalSongs
import moe.megurine.music.music.MediaCache
import moe.megurine.music.music.MeloxBridge
import moe.megurine.music.music.MiPlayAudioManager
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.PlayMode
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.PlaybackService
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.PlaylistCoverStore
import moe.megurine.music.music.PlaylistImporter
import moe.megurine.music.music.Song
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.music.WebDavApi
import moe.megurine.music.ui.basic.AutoFocusImeEffect
import moe.megurine.music.ui.basic.DialogTextField
import moe.megurine.music.ui.basic.rememberNativeTextFieldHandle
import moe.megurine.music.ui.components.AppPickerKind
import moe.megurine.music.ui.components.AppPickerSheet
import moe.megurine.music.ui.components.ArtistPickerSheet
import moe.megurine.music.ui.components.BottomScrim
import moe.megurine.music.ui.components.CommentsSheet
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.GlassDialog
import moe.megurine.music.ui.components.GlassMenuOption
import moe.megurine.music.ui.components.GlassMenuSection
import moe.megurine.music.ui.components.GlassMenuSectionsPopup
import moe.megurine.music.ui.components.GlassTopBarBandDefaults
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.HyperBottomBar
import moe.megurine.music.ui.components.HyperNavigationRail
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.components.PlaybackQueueSheet
import moe.megurine.music.ui.components.PlaylistAddMenuPopup
import moe.megurine.music.ui.components.PlaylistJsonImportDialog
import moe.megurine.music.ui.components.PlaylistLinkImportDialog
import moe.megurine.music.ui.components.PlaylistPickerSheet
import moe.megurine.music.ui.components.SelectionActionBar
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SheetCard
import moe.megurine.music.ui.components.SleepTimerSheet
import moe.megurine.music.ui.components.SourceSwitchSheet
import moe.megurine.music.ui.components.StableTopAppBarInset
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.TopBarSlotGlassButton
import moe.megurine.music.ui.components.TopBarSlotSwap
import moe.megurine.music.ui.components.TrackMoreSheet
import moe.megurine.music.ui.components.rememberGlassTopBarBandStrength
import moe.megurine.music.ui.components.stableTopAppBarHorizontalInsets
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.LocalPageBackdrop
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import moe.megurine.music.ui.effects.miuix.rememberAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberCardGlassStyleState
import moe.megurine.music.ui.glass.localGlassTopAppBarContext
import moe.megurine.music.ui.oobe.OobeHost
import moe.megurine.music.ui.player.HyperMiniPlayer
import moe.megurine.music.ui.player.HyperPlayerLayer
import moe.megurine.music.ui.player.HyperPlayerState
import moe.megurine.music.ui.player.MiniPlayerHeight
import moe.megurine.music.ui.player.MiniPlayerToNavBarSpacing
import moe.megurine.music.ui.player.MiniPlayerWidthFraction
import moe.megurine.music.ui.player.PlayerArtwork
import moe.megurine.music.ui.player.bottomBarAreaHeight
import moe.megurine.music.ui.player.rememberHyperPlayerState
import moe.megurine.music.ui.screens.AboutAppScreen
import moe.megurine.music.ui.screens.AlbumScreen
import moe.megurine.music.ui.screens.ArtistScreen
import moe.megurine.music.ui.screens.ArtistSearchScreen
import moe.megurine.music.ui.screens.CheckUpdateScreen
import moe.megurine.music.ui.screens.DataSettingsScreen
import moe.megurine.music.ui.screens.DetailPage
import moe.megurine.music.ui.screens.DownloadSettingsScreen
import moe.megurine.music.ui.screens.EqualizerScreen
import moe.megurine.music.ui.screens.ExploreScreen
import moe.megurine.music.ui.screens.FavoritesScreen
import moe.megurine.music.ui.screens.FolderSongsScreen
import moe.megurine.music.ui.screens.FollowedArtistsScreen
import moe.megurine.music.ui.screens.HiddenFoldersScreen
import moe.megurine.music.ui.screens.HiddenSongsScreen
import moe.megurine.music.ui.screens.HyperSearchScreen
import moe.megurine.music.ui.screens.LabSettingsScreen
import moe.megurine.music.ui.screens.LibraryScreen
import moe.megurine.music.ui.screens.LibrarySearchScreen
import moe.megurine.music.ui.screens.LyricsSettingsScreen
import moe.megurine.music.ui.screens.OnlinePlaylistScreen
import moe.megurine.music.ui.screens.PlayInterfaceSettingsScreen
import moe.megurine.music.ui.screens.PlaybackSettingsScreen
import moe.megurine.music.ui.screens.PlayerSettingsScreen
import moe.megurine.music.ui.screens.PlaylistDetailScreen
import moe.megurine.music.ui.screens.PlaylistScreen
import moe.megurine.music.ui.screens.ProfileScreen
import moe.megurine.music.ui.screens.RankingScreen
import moe.megurine.music.ui.screens.ScanMusicScreen
import moe.megurine.music.ui.screens.SettingsScreen
import moe.megurine.music.ui.screens.SourceSettingsScreen
import moe.megurine.music.ui.screens.WallpaperScreen
import moe.megurine.music.ui.search.GlassSearchOverlay
import moe.megurine.music.ui.search.PlaylistSearchScreen
import moe.megurine.music.ui.search.glassSearchBarTransition
import moe.megurine.music.ui.search.rememberGlassSearchProgress
import moe.megurine.music.ui.theme.HyperTheme
import moe.megurine.music.ui.utils.AnimationBooster
import moe.megurine.music.ui.utils.BottomFloatingHeight
import moe.megurine.music.ui.utils.BottomFloatingWidthFraction
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortTarget
import moe.megurine.music.ui.utils.WindowFocusState
import moe.megurine.music.ui.utils.applyThemeAwareSystemBars
import moe.megurine.music.ui.utils.globalTabRowWidth
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.isLargeScreen
import moe.megurine.music.ui.utils.isTabRowWidthLimited
import moe.megurine.music.ui.utils.rememberBottomDockInset
import moe.megurine.music.ui.utils.rememberWindowSizeDp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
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
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Composable
internal fun TabSwitchEffects(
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
internal fun RailSlot(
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

internal fun dockCollapseShrink(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val tail = 1f - p
    return 1f - tail * tail * tail * tail * tail
}

internal fun Density.dockShadowOutsets(shadow: GlassShadow): LayerOutsets {
    val sourceScale = density / GlassDefaults.SourceDensity
    val reach = (shadow.radius * sourceScale).coerceAtLeast(1f)
    return LayerOutsets(all = reach.toDp())
}

@Composable
internal fun DockSlot(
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
    val bottomDockInset = rememberBottomDockInset()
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
                    .padding(end = dockInset, bottom = bottomDockInset)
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
