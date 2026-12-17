package moe.megurine.music.ui.screens

import kotlinx.coroutines.launch
import moe.megurine.music.ui.effects.rememberLoadingAlpha

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.takeOrElse
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.platform.LocalConfiguration
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import moe.megurine.music.ui.components.StableTopAppBarInset
import moe.megurine.music.ui.components.stableTopAppBarHorizontalInsets
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.player.ShuffleIcon
import moe.megurine.music.ui.components.SheetCardAlpha
import moe.megurine.music.ui.components.LocalSheetContentBottomInset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import moe.megurine.music.music.CoverResolver
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.PlaylistCoverStore
import moe.megurine.music.music.Song
import moe.megurine.music.music.WebDavApi
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.music.LocalFixedWallpaperBackdrop
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.LocalRailObstructionStart
import moe.megurine.music.music.SongText
import moe.megurine.music.music.StreamApi
import moe.megurine.music.ui.components.AlphabetSideBar
import moe.megurine.music.ui.components.AlphabetSideBarWidth
import moe.megurine.music.ui.components.GlassTopBarBandDefaults
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.TopBarSlotGlassButton
import moe.megurine.music.ui.components.TopBarSlotSwap
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.toTopBarVector
import moe.megurine.music.ui.components.rememberGlassTopBarBandStrength
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.GlassMenuOption
import moe.megurine.music.ui.components.GlassMenuSection
import moe.megurine.music.ui.components.GlassMenuSectionsPopup
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.rememberAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SelectionAction
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.LocalTrackNumberBadgeColors
import moe.megurine.music.ui.components.LocalTrackNumberBadgeStyle
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.components.rememberPlaylistCoverPick
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState
import top.yukonga.miuix.kmp.utils.overScrollVertical
import moe.megurine.music.ui.utils.AlphabetSections
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortTarget
import moe.megurine.music.ui.utils.hasAlphabetSections
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.songColumns
import moe.megurine.music.ui.utils.sortedForLibraryIndexed
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Cutout
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.FileDownloads
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateTo
import androidx.compose.ui.graphics.graphicsLayer
import moe.megurine.music.ui.player.BottomBarAreaHeight
import moe.megurine.music.ui.player.smoothstep
import moe.megurine.music.ui.effects.ContentFadeState
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.rememberContentFade

private val SecondaryBottomGap = 20.dp

internal fun secondaryBottomInset(): Dp = BottomBarAreaHeight + SecondaryBottomGap

val LocalTabRowCollapse = staticCompositionLocalOf { 0f }

internal class PullRefreshSpec(
    val isRefreshing: Boolean,
    val onRefresh: () -> Unit,
    val texts: List<String> = listOf("下拉刷新", "松手刷新", "正在刷新", "刷新成功"),

    val topInset: Dp = 0.dp,
)

private const val DetailLeadingItemCount = 1

private inline fun interpolateOverPages(
    pagerState: PagerState,
    lastIndex: Int,
    valueAt: (Int) -> Float,
): Float {
    if (lastIndex <= 0) return valueAt(0)
    val p = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, lastIndex.toFloat())
    val lo = floor(p).toInt().coerceIn(0, lastIndex)
    val hi = (lo + 1).coerceAtMost(lastIndex)
    val t = (p - lo).coerceIn(0f, 1f)
    val start = valueAt(lo)
    return if (t <= 0f) start else start + (valueAt(hi) - start) * t
}

private val LocalAlbumPullOffset = compositionLocalOf<() -> Float> { { 0f } }

@Composable
internal fun DetailPage(
    title: String,
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    header: @Composable () -> Unit,
    background: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    compactTitle: Boolean = false,
    bleedHeader: Boolean = false,

    autoHideTitle: Boolean = false,
    autoHideTitleInWideScreen: Boolean = false,
    subtitle: String? = null,
    listState: LazyListState = rememberLazyListState(),

    pagerState: PagerState? = null,
    pagerStates: List<LazyListState> = emptyList(),
    pagerList: (LazyListScope.(Int) -> Unit)? = null,

    pagerPageOverlay: (@Composable (Int) -> Unit)? = null,

    hideWallpaper: Boolean = false,
    activeBackdrop: LayerBackdrop? = null,

    listModifier: Modifier = Modifier,
    endAction: (@Composable () -> Unit)? = null,

    endActionSelecting: (@Composable () -> Unit)? = null,
    endActionWidth: Dp = 44.dp,
    multiSelect: Boolean = false,
    selectionCrossFade: Boolean = false,

    selectionCount: Int = 0,
    onExitMultiSelect: (() -> Unit)? = null,

    topBarBottomContent: @Composable () -> Unit = {},
    overlay: @Composable BoxScope.() -> Unit = {},
    pullRefresh: PullRefreshSpec? = null,

    glassTabBar: Boolean = false,

    body: (@Composable (topInset: Dp, scrollBehavior: ScrollBehavior) -> Unit)? = null,
    list: LazyListScope.() -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val scrollBehavior = MiuixScrollBehavior()
    val density = LocalDensity.current

    val isWideScreen = LocalIsWideScreen.current
    val railObstructionStart = LocalRailObstructionStart.current()
    val fixedWallpaperBackdrop = LocalFixedWallpaperBackdrop.current
    val wallpaperState by WallpaperManager.state.collectAsState()

    val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
    val cutoutStart = cutoutPadding.calculateStartPadding(LayoutDirection.Ltr)
    val cutoutEnd = cutoutPadding.calculateEndPadding(LayoutDirection.Ltr)

    val contentStartInset = LocalRailContentInset.current() + cutoutStart

    val wallpaperBackdrop = rememberLayerBackdrop()

    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }

    val pagerHeaderScroll = remember(pagerState, pagerStates) {
        if (pagerState == null || pagerStates.isEmpty()) {
            null
        } else {
            derivedStateOf {
                val height = headerHeightPx.toFloat()
                interpolateOverPages(pagerState, pagerStates.lastIndex) { index ->
                    val state = pagerStates.getOrNull(index) ?: return@interpolateOverPages 0f
                    val first = state.layoutInfo.visibleItemsInfo.firstOrNull()
                    val raw = if (first == null || first.index > 0) {
                        height
                    } else {
                        -first.offset.toFloat()
                    }
                    raw.coerceIn(0f, height)
                }
            }
        }
    }

    val selectionTitleAlpha = remember { Animatable(0f) }

    val collapsedTitleAlpha = remember(listState, autoHideTitle, multiSelect, pagerState, pagerStates, pagerHeaderScroll, selectionCrossFade) {
        derivedStateOf {
            val total = headerHeightPx.coerceAtLeast(1).toFloat()
            fun progressOf(state: LazyListState?): Float {
                if (state == null) return 0f
                val scrolled = if (state.firstVisibleItemIndex > 0) {
                    total
                } else {
                    state.firstVisibleItemScrollOffset.toFloat()
                }
                return (scrolled / (total * 0.7f)).coerceIn(0f, 1f)
            }
            when {
                !autoHideTitle -> 1f
                selectionCrossFade && multiSelect -> 1f
                multiSelect || selectionTitleAlpha.value > 0f -> selectionTitleAlpha.value
                pagerHeaderScroll != null ->
                    (pagerHeaderScroll.value / (total * 0.8f)).coerceIn(0f, 1f)
                else -> progressOf(listState)
            }
        }
    }

    val pagerHeaderAlpha = remember(pagerHeaderScroll) {
        if (pagerHeaderScroll == null) {
            null
        } else {
            derivedStateOf {
                val total = headerHeightPx.coerceAtLeast(1).toFloat()
                val t = (pagerHeaderScroll.value / total - 0.62f) / 0.24f
                (1f - t).coerceIn(0f, 1f)
            }
        }
    }

    val pageScrolled by remember(pagerState, pagerStates, listState) {
        derivedStateOf {
            val state = pagerStates.getOrNull(pagerState?.currentPage ?: 0) ?: listState
            state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0
        }
    }

    val barTitle = when {
        !multiSelect -> title
        selectionCount > 0 -> "已选择 $selectionCount 项"
        else -> "请选择项目"
    }
    var shownTitle by remember { mutableStateOf(barTitle) }
    val titleSwap = remember { Animatable(1f) }
    var prevSelecting by remember { mutableStateOf(multiSelect) }
    LaunchedEffect(barTitle, multiSelect) {
        val selectionChanged = multiSelect != prevSelecting
        prevSelecting = multiSelect
        if (selectionCrossFade) {
            if (!selectionChanged) {
                shownTitle = barTitle
                return@LaunchedEffect
            }
            titleSwap.animateTo(0f, tween(90, easing = FastOutSlowInEasing))
            shownTitle = barTitle
            titleSwap.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
            return@LaunchedEffect
        }
        if (shownTitle == barTitle && !selectionChanged) return@LaunchedEffect
        if (selectionChanged && multiSelect) {
            selectionTitleAlpha.snapTo(0f)
            titleSwap.snapTo(1f)
            shownTitle = barTitle
            selectionTitleAlpha.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
        } else if (selectionChanged) {
            val titleVisible = collapsedTitleAlpha.value > 0f || glassTabBar
            if (titleVisible) {
                titleSwap.animateTo(0f, tween(120, easing = FastOutSlowInEasing))
            }
            selectionTitleAlpha.snapTo(0f)

            shownTitle = barTitle
            if (titleVisible) {
                titleSwap.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
            } else {
                titleSwap.snapTo(1f)
            }
        } else {
            shownTitle = barTitle
        }
    }

    val navIcon: @Composable () -> Unit = {
        TopBarSlotSwap(
            selecting = multiSelect,
            align = Alignment.CenterStart,
            normal = {
                TopBarSlotGlassButton(onClick = onBack) {
                    TopBarIcon(
                        symbol = MiuixIcons.Symbol.ChevronBackward,
                        contentDescription = "返回",
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            },
            selectingContent = {
                TopBarSlotGlassButton(onClick = { (onExitMultiSelect ?: onBack)() }) {
                    TopBarIcon(
                        symbol = MiuixIcons.Symbol.Close1,
                        contentDescription = "退出多选",
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            },
        )
    }
    val barActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        if (endAction != null || endActionSelecting != null) {
            TopBarSlotSwap(
                selecting = multiSelect,
                align = Alignment.CenterEnd,
                normal = {
                    Box(
                        modifier = Modifier.widthIn(min = endActionWidth),
                        contentAlignment = Alignment.Center,
                    ) { endAction?.invoke() }
                },
                selectingContent = {
                    Box(
                        modifier = Modifier.widthIn(min = endActionWidth),
                        contentAlignment = Alignment.Center,
                    ) { endActionSelecting?.invoke() }
                },
            )
        }
    }

    val tabRowCollapse = remember(scrollBehavior, isWideScreen) {
        derivedStateOf {
            val state = scrollBehavior.state
            if (isWideScreen || state.heightOffsetLimit == 0f) {
                0f
            } else {
                state.collapsedFraction.coerceIn(0f, 1f)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout),
        containerColor = if (
            !hideWallpaper && wallpaperState.showing
        ) {
            Color.Transparent
        } else {
            MiuixTheme.colorScheme.surface
        },
        topBar = {
            val tabCollapsed = if (glassTabBar) tabRowCollapse.value else 0f
            val tabTopPadding = 12.dp * (1f - tabCollapsed) + 6.dp * tabCollapsed
            val tabBottomPadding = 24.dp * (1f - tabCollapsed) + 12.dp * tabCollapsed
            val rawBandStrength = rememberGlassTopBarBandStrength(
                scrollBehavior = scrollBehavior,
                expandable = !compactTitle && !isWideScreen,
                isContentScrolled = pageScrolled,
            )
            val overscrollRampPx = with(density) { 24.dp.toPx() }
            val bandStrength: () -> Float = if (bleedHeader) {
                {
                    val overscroll = scrollBehavior.state.overscrollOffset.coerceAtLeast(0f)
                    rawBandStrength() * (1f - (overscroll / overscrollRampPx).coerceIn(0f, 1f))
                }
            } else {
                rawBandStrength
            }
            GlassTopBarBandHost(
                backdrop = backdrop,
                advanced = advancedMaterial,
                strength = bandStrength,
                bottomContentHeight = if (glassTabBar) {
                    GlassTabRowDefaults.Height + tabTopPadding + tabBottomPadding
                } else {
                    null
                },
            ) {
                CompositionLocalProvider(LocalTabRowCollapse provides tabCollapsed) {
            if (glassTabBar) {
                StableTopAppBarInset {
                GlassTopAppBar(
                    title = shownTitle,
                    largeTitle = shownTitle,
                    contentModifier = Modifier
                        .stableTopAppBarHorizontalInsets()
                        .padding(start = LocalRailContentInset.current()),
                    subtitle = "",

                    expandable = !compactTitle && !isWideScreen,
                    defaultWindowInsetsPadding = false,
                    isContentScrolled = pageScrolled,
                    backdrop = backdrop,
                    progressiveBlur = false,
                    bandBrush = GlassTopBarBandDefaults.TransparentBrush,
                    bandOverhang = 0.dp,
                    scrollBehavior = scrollBehavior,
                    titleAlpha = {
                        titleSwap.value * if (multiSelect && !selectionCrossFade) selectionTitleAlpha.value else 1f
                    },
                    centerObstructionStart = railObstructionStart ?: Dp.Unspecified,
                    navigationIcon = navIcon,
                    actions = barActions,
                    bottomContent = topBarBottomContent,
                )
                }
            } else {
                StableTopAppBarInset {
                GlassTopAppBar(
                    title = shownTitle,
                    largeTitle = shownTitle,

                    contentModifier = Modifier
                        .stableTopAppBarHorizontalInsets()
                        .padding(start = LocalRailContentInset.current()),

                    subtitle = if (isWideScreen) "" else subtitle.orEmpty(),

                    expandable = !compactTitle && !isWideScreen,
                    defaultWindowInsetsPadding = false,
                    backdrop = backdrop,
                    progressiveBlur = false,
                    bandBrush = GlassTopBarBandDefaults.TransparentBrush,
                    bandOverhang = 0.dp,
                    scrollBehavior = scrollBehavior,

                    titleAlpha = {
                        titleSwap.value * if (isWideScreen && !autoHideTitleInWideScreen) {
                            1f
                        } else {
                            collapsedTitleAlpha.value
                        }
                    },

                    centerObstructionStart = railObstructionStart ?: Dp.Unspecified,
                    navigationIcon = navIcon,
                    actions = barActions,
                    bottomContent = topBarBottomContent,
                )
                }
            }
            }
            }
        },
    ) { contentPadding ->
        val topBarHeightDp = contentPadding.calculateTopPadding()
        CompositionLocalProvider(LocalActiveBackdrop provides (activeBackdrop ?: wallpaperBackdrop)) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()

                        .layerBackdrop(backdrop),
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(MiuixTheme.colorScheme.surface),
                    )
                    if (!hideWallpaper) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .layerBackdrop(wallpaperBackdrop),
                        ) {
                            WallpaperBackground(
                                fixedBackdrop = fixedWallpaperBackdrop,
                            )
                        }
                    }
                    CompositionLocalProvider(LocalAlbumPullOffset provides { scrollBehavior.state.overscrollOffset }) {
                        Box(Modifier.matchParentSize()) { background() }
                    }
                val listBody: @Composable () -> Unit = {
                    val pg = pagerState
                    val pages = pagerList
                    if (pg != null && pages != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            HorizontalPager(
                                state = pg,
                                modifier = Modifier.fillMaxSize(),

                                beyondViewportPageCount = 1,
                                userScrollEnabled = !multiSelect,
                            ) { page ->
                                val pageState = pagerStates.getOrNull(page) ?: listState
                                Box(modifier = Modifier.fillMaxSize()) {
                                    LazyColumn(
                                        state = pageState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .overScrollVertical(onOffsetChanged = { offset -> scrollBehavior.state.overscrollOffset = offset })

                                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                                            .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                                        contentPadding = PaddingValues(
                                            bottom = secondaryBottomInset(),
                                        ),
                                    ) {
                                        item(key = "detail-header-space") {
                                            Spacer(Modifier.height(topBarHeightDp + headerHeightDp))
                                        }
                                        pages(this, page)
                                    }
                                    if (pagerPageOverlay != null) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(
                                                    top = topBarHeightDp + headerHeightDp,
                                                    bottom = 96.dp,
                                                ),
                                        ) {
                                            pagerPageOverlay.invoke(page)
                                        }
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = topBarHeightDp)
                                    .graphicsLayer {
                                        translationY = -(pagerHeaderScroll?.value ?: 0f)
                                        alpha = pagerHeaderAlpha?.value ?: 1f
                                    },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { headerHeightPx = it.height },
                                ) {
                                    header()
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .overScrollVertical(onOffsetChanged = { offset -> scrollBehavior.state.overscrollOffset = offset })
                                .nestedScroll(scrollBehavior.nestedScrollConnection)
                                .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                            contentPadding = PaddingValues(
                                top = if (bleedHeader) 0.dp else topBarHeightDp,
                                bottom = secondaryBottomInset(),
                            ),
                        ) {
                            item {
                                Box(Modifier.fillMaxWidth().onSizeChanged { headerHeightPx = it.height }) {
                                    CompositionLocalProvider(LocalAlbumPullOffset provides { scrollBehavior.state.overscrollOffset }) {
                                        header()
                                    }
                                }
                            }
                            list()
                        }
                    }
                }

                val bodyContent = body
                val refresh = pullRefresh
                if (bodyContent != null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .padding(start = contentStartInset, end = cutoutEnd)
                            .then(listModifier),
                    ) {
                        bodyContent(topBarHeightDp + 12.dp, scrollBehavior)
                    }
                } else if (refresh != null) {
                    PullToRefresh(
                        isRefreshing = refresh.isRefreshing,
                        onRefresh = refresh.onRefresh,
                        contentPadding = PaddingValues(top = topBarHeightDp + refresh.topInset),
                        refreshTexts = refresh.texts,
                        modifier = Modifier.fillMaxSize().padding(start = contentStartInset, end = cutoutEnd),
                    ) {
                        Box(Modifier.fillMaxSize().then(listModifier)) {
                            listBody()
                        }
                    }
                } else {
                    Box(Modifier.fillMaxSize().padding(start = contentStartInset, end = cutoutEnd).then(listModifier)) {
                        listBody()
                    }
                }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = contentStartInset, end = cutoutEnd)
                        .padding(
                            top = if (bleedHeader) headerHeightDp else topBarHeightDp + headerHeightDp,
                            bottom = 96.dp,
                        ),
                ) {
                    overlay()
                }
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
    onOpenSearch: (List<Song>) -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song, Boolean) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onExport: (() -> Unit)? = null,
    onBatchAddToPlaylist: (List<Song>) -> Unit = {},
    onBatchAddToQueue: (List<Song>) -> Unit = {},
) {
    val playlists by MusicLibrary.playlists.collectAsState()
    val playlist = playlists.firstOrNull { it.id == playlistId }
    val hiddenSongIds by HiddenLibrary.songIds.collectAsState()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsState()

    val songs = remember(playlist?.songs, hiddenSongIds, hiddenFolderPaths) {
        HiddenLibrary.visibleSongs(playlist?.songs.orEmpty(), hiddenSongIds, hiddenFolderPaths)
    }

    val listFade = rememberContentFade(songs)
    val shownSongs = listFade.shown
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val pickCover = rememberPlaylistCoverPick()
    val columns = songColumns()
    val cover = remember(playlist?.cover, songs) {
        playlist?.cover?.ifBlank { null }
            ?: songs.firstOrNull()?.let { StreamApi.coverUrl(it, CoverSize.SMALL.request) }?.ifBlank { null }
    }

    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val multiSelect = selecting
    fun exitSelect() {
        selecting = false
        selectedIds = emptySet()
    }
    BackHandler(enabled = multiSelect) { exitSelect() }
    var confirmDelete by remember { mutableStateOf(false) }
    val allSelected = songs.isNotEmpty() && songs.all { it.id in selectedIds }
    fun toggleSelectAll() {
        selectedIds = if (allSelected) emptySet() else songs.map { it.id }.toSet()
    }
    LaunchedEffect(selectedIds, songs, selecting) {
        if (!selecting) {
            onSelectionChange(null)
            return@LaunchedEffect
        }
        val picked = songs.filter { it.id in selectedIds }
        val hasPicked = picked.isNotEmpty()
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = listOf(
                    SelectionAction(
                        label = "添加到",
                        icon = MiuixIcons.Symbol.AddCircle.toImageVector(),
                        enabled = hasPicked,
                    ) { onBatchAddToPlaylist(picked) },
                    SelectionAction(
                        label = "加入队列",
                        icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                        enabled = hasPicked,
                    ) {
                        onBatchAddToQueue(picked)
                        exitSelect()
                    },
                    SelectionAction(
                        label = "删除",
                        icon = MiuixIcons.Symbol.Delete.toImageVector(),
                        tint = scheme.error,
                        enabled = hasPicked,
                    ) { confirmDelete = true },
                ),
                selectAllAction = SelectionAction(
                    label = if (allSelected) "取消全选" else "全选",
                    icon = MiuixIcons.Symbol.SelectAll.toTopBarVector(),
                    tint = if (allSelected) scheme.primary else Color.Unspecified,
                ) { toggleSelectAll() },
                onExit = { exitSelect() },
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    val listState = rememberLazyListState()
    var dragOrder by remember(shownSongs) { mutableStateOf<List<Song>?>(null) }
    val displaySongs = dragOrder ?: shownSongs
    val reorderState = rememberReorderableLazyListState(lazyListState = listState, onMove = { from: LazyListItemInfo, to: LazyListItemInfo ->
        val base = dragOrder ?: songs
        val fromIndex = from.index - DetailLeadingItemCount
        val toIndex = to.index - DetailLeadingItemCount
        if (fromIndex in base.indices && toIndex in base.indices && fromIndex != toIndex) {
            val next = base.toMutableList()
            next.add(toIndex, next.removeAt(fromIndex))
            dragOrder = next
        }
    })

    var confirmRemoveCover by remember { mutableStateOf(false) }
    val hasCustomCover = !playlist?.cover.isNullOrBlank()

    val topSelectAllAction: @Composable () -> Unit = {
        TopBarSlotGlassButton(
            onClick = { toggleSelectAll() },
        ) {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.SelectAll,
                contentDescription = if (allSelected) "取消全选" else "全选",
                tint = (if (allSelected) scheme.primary else Color.Unspecified).takeOrElse { MiuixTheme.colorScheme.onSurface },
            )
        }
    }

    val endActionWidth = 44.dp

    val searchAction: @Composable () -> Unit = {
        TopBarSlotGlassButton(onClick = { onOpenSearch(songs) }) {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.Search,
                contentDescription = "搜索歌单歌曲",
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    DetailPage(
        title = playlist?.name ?: "歌单",
        onBack = onBack,
        backdrop = backdrop,
        compactTitle = true,
        autoHideTitle = true,
        autoHideTitleInWideScreen = true,
        listState = listState,

        listModifier = Modifier.contentFade(listFade),
        endAction = searchAction,
        endActionSelecting = topSelectAllAction,
        endActionWidth = endActionWidth,
        multiSelect = multiSelect,
        selectionCount = selectedIds.size,
        onExitMultiSelect = { exitSelect() },
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            pickCover(playlistId)
                        },
                    ),
                ) {
                    if (cover == null) {
                        EmptyCoverCard(
                            icon = MiuixIcons.Symbol.Item.toImageVector(),
                            iconAlpha = 0.35f,
                        )
                    } else {
                        NetCover(
                            url = cover,
                            modifier = Modifier.size(96.dp),
                            corner = 20.dp,
                            maxSize = CoverSize.SMALL.decode,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = playlist?.name ?: "歌单",
                        color = scheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${songs.size} 首歌曲",
                        color = scheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = { if (songs.isNotEmpty()) onPlay(songs, 0) },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                contentDescription = "播放全部",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (songs.isNotEmpty()) onShuffle(songs)
                            },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = ShuffleIcon,
                                contentDescription = "随机播放",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                        if (onExport != null) {
                            IconButton(
                                onClick = { onExport() },
                                minHeight = 35.dp,
                                minWidth = 35.dp,
                                backgroundColor = scheme.secondaryContainer,
                            ) {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    imageVector = MiuixIcons.Symbol.Forward.toImageVector(),
                                    contentDescription = "导出歌单",
                                    tint = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        if (hasCustomCover) {
                            IconButton(
                                onClick = { confirmRemoveCover = true },
                                minHeight = 35.dp,
                                minWidth = 35.dp,
                                backgroundColor = scheme.secondaryContainer,
                            ) {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    imageVector = MiuixIcons.Symbol.Cutout.toImageVector(),
                                    contentDescription = "清除封面",
                                    tint = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) {
        if (shownSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 100.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LibraryEmptyState(
                        icon = MiuixIcons.Symbol.Music2.toImageVector(),
                        text = "歌单还没有歌曲",
                    )
                }
            }
        } else {
            songRows(
                songs = displaySongs,
                columns = columns,
                multiSelect = multiSelect,
                selectedIds = selectedIds,
                onToggleSelect = { song ->
                    selectedIds = if (song.id in selectedIds) {
                        selectedIds - song.id
                    } else {
                        selectedIds + song.id
                    }
                },
                onPlayAt = { index -> onPlay(displaySongs, index) },
                onMore = { song -> onMore(song, true) },
                onLongPress = { song ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    selecting = true
                    selectedIds = selectedIds + song.id
                },
                reorderState = if (columns == 1) reorderState else null,
                onReorderSettled = {
                    dragOrder?.let { MusicLibrary.applyPlaylistOrder(playlistId, it) }
                },
            )
        }
    }

    }

    ConfirmDialog(
        show = confirmDelete,
        title = "删除歌曲",
        summary = "是否删除这些歌曲？",
        onConfirm = {
            confirmDelete = false
            val targets = songs.filter { it.id in selectedIds }
            targets.forEach { MusicLibrary.removeSongFromPlaylist(playlistId, it.id) }
            exitSelect()
        },
        onDismiss = { confirmDelete = false },
        backdrop = rememberPopupBackdrop(),
    )

    ConfirmDialog(
        show = confirmRemoveCover,
        title = "删除歌单封面",
        summary = "确认移除歌单封面吗？移除后歌单封面将显示第一首歌曲的专辑封面",
        confirmText = "确定",
        onConfirm = {
            confirmRemoveCover = false
            val old = MusicLibrary.playlist(playlistId)?.cover.orEmpty()
            MusicLibrary.setPlaylistCover(playlistId, "")
            PlaylistCoverStore.delete(old)
            Toast.makeText(context, "已移除歌单封面", Toast.LENGTH_SHORT).show()
        },
        onDismiss = { confirmRemoveCover = false },
        backdrop = rememberPopupBackdrop(),
    )
}

@Composable
fun FolderSongsScreen(
    folderPath: String,
    folderName: String,
    isCloud: Boolean = false,
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onBatchAddToPlaylist: (List<Song>) -> Unit = {},
    onBatchAddToQueue: (List<Song>) -> Unit = {},
    onRequestDelete: (List<Song>) -> Unit = {},
) {
    val localSongs by LocalLibrary.songs.collectAsState()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsState()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsState()
    var cloudFolderSongs by remember { mutableStateOf(emptyList<Song>()) }
    val folderSongs = remember(localSongs, cloudFolderSongs, folderPath, isCloud, hiddenSongIds, hiddenFolderPaths) {
        val target = folderPath.trimEnd('/')
        if (isCloud) {
            cloudFolderSongs.filter { it.folderPath.trimEnd('/').equals(target, ignoreCase = true) }
        } else {
            localSongs.filter {
                it.folderPath.trimEnd('/').equals(target, ignoreCase = true) &&
                    !HiddenLibrary.isHidden(it, hiddenSongIds, hiddenFolderPaths)
            }
        }
    }
    LaunchedEffect(isCloud) {
        if (isCloud) cloudFolderSongs = WebDavApi.listSongs().getOrNull().orEmpty()
    }
    val folderSort by MusicLibrary.librarySort.collectAsState()
    val sortKey = folderSort.folder.key
    val sortDescending = folderSort.folder.descending

    val indexedSongs = remember(folderSongs, sortKey, sortDescending) {
        folderSongs.sortedForLibraryIndexed(sortKey, sortDescending)
    }
    val songs = indexedSongs.songs
    val isDownload = isDownloadFolder(folderPath)

    val listFade = rememberContentFade(songs)
    val shownSongs = listFade.shown
    val columns = songColumns()
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val multiSelect = selecting
    fun exitSelect() {
        selecting = false
        selectedIds = emptySet()
    }
    BackHandler(enabled = multiSelect) { exitSelect() }
    var confirmHide by remember { mutableStateOf(false) }

    val allSelected = songs.isNotEmpty() && songs.all { it.id in selectedIds }
    fun toggleSelectAll() {
        selectedIds = if (allSelected) emptySet() else songs.map { it.id }.toSet()
    }

    LaunchedEffect(selectedIds, songs, selecting) {
        if (!selecting) {
            onSelectionChange(null)
            return@LaunchedEffect
        }
        val picked = songs.filter { it.id in selectedIds }
        val hasPicked = picked.isNotEmpty()
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = listOf(
                    SelectionAction(
                        label = "添加到",
                        icon = MiuixIcons.Symbol.AddCircle.toImageVector(),
                        enabled = hasPicked,
                    ) { onBatchAddToPlaylist(picked) },
                    SelectionAction(
                        label = "加入队列",
                        icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                        enabled = hasPicked,
                    ) {
                        onBatchAddToQueue(picked)
                        exitSelect()
                    },
                    *buildList {
                        if (!isCloud) {
                            add(
                                SelectionAction(
                                    label = "隐藏",
                                    icon = MiuixIcons.Symbol.Hide.toImageVector(),
                                    enabled = hasPicked,
                                ) {
                                    confirmHide = true
                                },
                            )
                            add(
                                SelectionAction(
                                    label = "删除",
                                    icon = MiuixIcons.Symbol.Delete.toImageVector(),
                                    tint = scheme.error,
                                    enabled = hasPicked,
                                ) {
                                    onRequestDelete(picked)
                                    exitSelect()
                                },
                            )
                        }
                    }.toTypedArray(),
                ),
                selectAllAction = SelectionAction(
                    label = if (allSelected) "取消全选" else "全选",
                    icon = MiuixIcons.Symbol.SelectAll.toTopBarVector(),
                    tint = if (allSelected) scheme.primary else Color.Unspecified,
                ) { toggleSelectAll() },
                onExit = { exitSelect() },
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    val listState = rememberLazyListState()
    val sortAnchor = rememberGlassPopupAnchor()
    var sortExpanded by remember { mutableStateOf(false) }

    val showAlphabetIndex = columns == 1 &&
        !multiSelect &&
        songs.isNotEmpty() &&
        sortKey.hasAlphabetSections
    val alphabetSections = remember(sortDescending) {
        if (sortDescending) AlphabetSections.asReversed() else AlphabetSections
    }

    ConfirmDialog(
        show = confirmHide,
        title = "隐藏歌曲",
        summary = "是否要隐藏${selectedIds.size}首歌曲？",
        confirmText = "隐藏",
        onConfirm = {
            val picked = songs.filter { it.id in selectedIds }
            confirmHide = false
            exitSelect()
            HiddenLibrary.hideSongs(picked)
        },
        onDismiss = { confirmHide = false },
        backdrop = rememberPopupBackdrop(),
    )

    val sortAction: (@Composable () -> Unit)? = if (songs.isEmpty()) {
        null
    } else {
        {
            TopBarSlotGlassButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    sortExpanded = !sortExpanded
                },
                modifier = Modifier.glassPopupAnchor(
                    anchor = sortAnchor,
                    cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                    floating = true,
                ),
            ) {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.Tune,
                    contentDescription = "排序方式",
                    modifier = Modifier.glassPopupAnchorContent(sortAnchor),
                    tint = scheme.onSurface,
                )
            }
        }
    }

    DetailPage(
        title = folderName,
        onBack = onBack,
        backdrop = backdrop,
        compactTitle = true,
        autoHideTitle = true,
        autoHideTitleInWideScreen = true,
        listState = listState,
        listModifier = Modifier.contentFade(listFade),
        multiSelect = multiSelect,
        selectionCount = selectedIds.size,
        onExitMultiSelect = { exitSelect() },
        endAction = sortAction,
        endActionSelecting = {
            TopBarSlotGlassButton(
                onClick = { toggleSelectAll() },
            ) {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.SelectAll,
                    contentDescription = if (allSelected) "取消全选" else "全选",
                    tint = (if (allSelected) scheme.primary else Color.Unspecified)
                        .takeOrElse { scheme.onSurface },
                )
            }
        },
        overlay = {
            if (showAlphabetIndex) {
                AlphabetSideBar(
                    sectionIndexMap = indexedSongs.sectionIndexMap,
                    itemCount = shownSongs.size,
                    scrollStateKey = listState,
                    isAtTarget = { target ->
                        listState.firstVisibleItemIndex == target &&
                            listState.firstVisibleItemScrollOffset == 0
                    },
                    scrollToItem = { target -> listState.scrollToItem(target) },
                    sections = alphabetSections,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 2.dp),
                )
            }
        },
        header = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyCoverCard(
                    icon = if (isDownload) {
                        MiuixIcons.Symbol.FileDownloads.toImageVector()
                    } else {
                        MiuixIcons.Symbol.FolderFill.toImageVector()
                    },
                    iconAlpha = 0.45f,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = folderName,
                    color = scheme.onSurface,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${songs.size} 首歌曲",
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = folderPath,
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote2,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(16.dp))
            }
        },
    ) {
        if (shownSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 100.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LibraryEmptyState(
                        icon = if (isDownload) {
                            MiuixIcons.Symbol.FileDownloads.toImageVector()
                        } else {
                            MiuixIcons.Symbol.FolderFill.toImageVector()
                        },
                        text = "文件夹里还没有歌曲",
                    )
                }
            }
        } else {
            songRows(
                songs = shownSongs,
                columns = columns,
                multiSelect = multiSelect,
                endInset = if (columns == 1) AlphabetSideBarWidth else 0.dp,
                selectedIds = selectedIds,
                onToggleSelect = { song ->
                    selectedIds = if (song.id in selectedIds) {
                        selectedIds - song.id
                    } else {
                        selectedIds + song.id
                    }
                },
                onPlayAt = { index -> onPlay(shownSongs, index) },
                onMore = { song -> onMore(song) },
                onLongPress = { song ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    selecting = true
                    selectedIds = selectedIds + song.id
                },
                showLocalBadge = false,
            )
        }
    }

    GlassMenuSectionsPopup(
        expanded = sortExpanded,
        anchor = sortAnchor,
        anchorContent = {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.Tune,
                contentDescription = null,
                tint = scheme.onSurface,
            )
        },
        backdrop = backdrop,
        onDismiss = { sortExpanded = false },
        sections = listOf(
            GlassMenuSection(
                options = LibrarySortKey.values().map { key ->
                    GlassMenuOption(
                        label = key.label,
                        selected = key == sortKey,
                    ) {
                        MusicLibrary.setLibrarySort(
                            target = LibrarySortTarget.FOLDER,
                            key = key,
                            descending = sortDescending,
                        )
                    }
                },
            ),
            GlassMenuSection(
                options = listOf(
                    GlassMenuOption(
                        label = "倒序",
                        selected = sortDescending,
                    ) {
                        MusicLibrary.setLibrarySort(
                            target = LibrarySortTarget.FOLDER,
                            key = sortKey,
                            descending = !sortDescending,
                        )
                    },
                ),
            ),
        ),
    )
}

@Composable
fun FavoritesScreen(
    onBack: () -> Unit,
    onOpenSearch: (List<Song>) -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onBatchAddToPlaylist: (List<Song>) -> Unit = {},
    onBatchAddToQueue: (List<Song>) -> Unit = {},
) {
    val favorites by MusicLibrary.favorites.collectAsState()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsState()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsState()

    val songs = remember(favorites, hiddenSongIds, hiddenFolderPaths) {
        HiddenLibrary.visibleSongs(favorites, hiddenSongIds, hiddenFolderPaths)
    }

    val listFade = rememberContentFade(songs)
    val shownSongs = listFade.shown
    val favoriteColumns = songColumns()
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val multiSelect = selecting
    fun exitSelect() {
        selecting = false
        selectedIds = emptySet()
    }
    BackHandler(enabled = multiSelect) { exitSelect() }

    val allSelected = songs.isNotEmpty() && songs.all { it.id in selectedIds }
    fun toggleSelectAll() {
        selectedIds = if (allSelected) emptySet() else songs.map { it.id }.toSet()
    }

    var confirmUnfavorite by remember { mutableStateOf(false) }
    LaunchedEffect(selectedIds, songs, selecting) {
        if (!selecting) {
            onSelectionChange(null)
            return@LaunchedEffect
        }
        val picked = songs.filter { it.id in selectedIds }
        val hasPicked = picked.isNotEmpty()
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = listOf(
                    SelectionAction(
                        label = "添加到",
                        icon = MiuixIcons.Symbol.AddCircle.toImageVector(),
                        enabled = hasPicked,
                    ) { onBatchAddToPlaylist(picked) },
                    SelectionAction(
                        label = "加入队列",
                        icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                        enabled = hasPicked,
                    ) {
                        onBatchAddToQueue(picked)
                        exitSelect()
                    },
                    SelectionAction(
                        label = "删除",
                        icon = MiuixIcons.Symbol.Delete.toImageVector(),
                        tint = scheme.error,
                        enabled = hasPicked,
                    ) { confirmUnfavorite = true },
                ),
                selectAllAction = SelectionAction(
                    label = if (allSelected) "取消全选" else "全选",
                    icon = MiuixIcons.Symbol.SelectAll.toTopBarVector(),
                    tint = if (allSelected) scheme.primary else Color.Unspecified,
                ) { toggleSelectAll() },
                onExit = { exitSelect() },
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    val listState = rememberLazyListState()
    var dragOrder by remember(shownSongs) { mutableStateOf<List<Song>?>(null) }
    val displaySongs = dragOrder ?: shownSongs
    val reorderState = rememberReorderableLazyListState(lazyListState = listState, onMove = { from: LazyListItemInfo, to: LazyListItemInfo ->
        val base = dragOrder ?: songs
        val fromIndex = from.index - DetailLeadingItemCount
        val toIndex = to.index - DetailLeadingItemCount
        if (fromIndex in base.indices && toIndex in base.indices && fromIndex != toIndex) {
            val next = base.toMutableList()
            next.add(toIndex, next.removeAt(fromIndex))
            dragOrder = next
        }
    })

    val endActionWidth = 44.dp
    val searchAction: @Composable () -> Unit = {
        TopBarSlotGlassButton(onClick = { onOpenSearch(songs) }) {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.Search,
                contentDescription = "搜索收藏歌曲",
            )
        }
    }

    DetailPage(
        title = "我喜欢的歌曲",
        onBack = onBack,
        backdrop = backdrop,
        compactTitle = true,
        autoHideTitle = true,
        autoHideTitleInWideScreen = true,
        multiSelect = multiSelect,
        selectionCount = selectedIds.size,
        onExitMultiSelect = { exitSelect() },
        listState = listState,

        listModifier = Modifier.contentFade(listFade),
        endAction = searchAction,
        endActionWidth = endActionWidth,
        endActionSelecting = {
            TopBarSlotGlassButton(
                onClick = { toggleSelectAll() },
            ) {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.SelectAll,
                    contentDescription = if (allSelected) "取消全选" else "全选",
                    tint = (if (allSelected) scheme.primary else Color.Unspecified)
                        .takeOrElse { scheme.onSurface },
                )
            }
        },
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmptyCoverCard(
                    icon = MiuixIcons.Symbol.FavoritesFill.toImageVector(),
                    iconAlpha = 0.55f,
                )
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "我喜欢的歌曲",
                        color = scheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${songs.size} 首歌曲",
                        color = scheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (songs.isNotEmpty()) onPlay(songs, 0)
                            },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                contentDescription = "播放全部",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (songs.isNotEmpty()) onShuffle(songs)
                            },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = ShuffleIcon,
                                contentDescription = "随机播放",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        },
    ) {
        if (shownSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 100.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LibraryEmptyState(
                        icon = MiuixIcons.Symbol.FavoritesFill.toImageVector(),
                        text = "暂无收藏的歌曲",
                    )
                }
            }
        } else {
            songRows(
                songs = displaySongs,
                columns = favoriteColumns,
                multiSelect = multiSelect,
                selectedIds = selectedIds,
                onToggleSelect = { song ->
                    selectedIds = if (song.id in selectedIds) {
                        selectedIds - song.id
                    } else {
                        selectedIds + song.id
                    }
                },
                onPlayAt = { index -> onPlay(displaySongs, index) },
                onMore = { song -> onMore(song) },
                onLongPress = { song ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    selecting = true
                    selectedIds = selectedIds + song.id
                },
                reorderState = if (favoriteColumns == 1) reorderState else null,
                onReorderSettled = {
                    dragOrder?.let { MusicLibrary.applyFavoriteOrder(it) }
                },
            )
        }
    }

    ConfirmDialog(
        show = confirmUnfavorite,
        title = "取消收藏",
        summary = "是否取消收藏这些歌曲？",
        confirmText = "取消收藏",
        onConfirm = {
            confirmUnfavorite = false
            val targets = songs.filter { it.id in selectedIds }
            targets.forEach { MusicLibrary.removeFavorite(it.id) }
            exitSelect()
        },
        onDismiss = { confirmUnfavorite = false },
        backdrop = rememberPopupBackdrop(),
    )
}

private fun LazyListScope.songRows(
    songs: List<Song>,
    columns: Int,
    multiSelect: Boolean,

    endInset: Dp = 0.dp,
    selectedIds: Set<String>,
    onToggleSelect: (Song) -> Unit,
    onPlayAt: (Int) -> Unit,
    onMore: (Song) -> Unit,
    onLongPress: (Song) -> Unit,

    reorderState: ReorderableLazyListState? = null,
    onReorderSettled: () -> Unit = {},

    showLocalBadge: Boolean = true,
) {
    if (columns > 1) {
        itemsIndexed(
            songs.chunked(columns),
            key = { _, group -> group.first().id },
        ) { groupIndex, group ->
            SongPairRow(
                pair = group,
                startIndex = groupIndex * columns,
                columns = columns,
            ) { index, song ->
                TrackRow(
                    song = song,
                    highlightCurrentSong = true,
                    onClick = { if (multiSelect) onToggleSelect(song) else onPlayAt(index) },
                    onMore = { onMore(song) },
                    selectionMode = multiSelect,
                    selected = song.id in selectedIds,
                    contentPadding = PaddingValues(vertical = 8.dp),
                    onLongPress = if (multiSelect) null else ({ onLongPress(song) }),
                    showLocalBadge = showLocalBadge,
                )
            }
        }
    } else {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            val row: @Composable (Modifier) -> Unit = { rowModifier ->
                TrackRow(
                    song = song,
                    modifier = rowModifier,
                    highlightCurrentSong = true,
                    onClick = { if (multiSelect) onToggleSelect(song) else onPlayAt(index) },
                    onMore = { onMore(song) },
                    selectionMode = multiSelect,
                    selected = song.id in selectedIds,
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = endInset, bottom = 8.dp),
                    onLongPress = if (multiSelect) null else ({ onLongPress(song) }),
                    showLocalBadge = showLocalBadge,
                )
            }
            if (reorderState != null) {
                ReorderableItem(state = reorderState, key = song.id) {
                    row(
                        Modifier.longPressDraggableHandle(
                            enabled = multiSelect,
                            onDragStopped = onReorderSettled,
                        ),
                    )
                }
            } else {
                row(Modifier)
            }
        }
    }
}

@Composable
fun AlbumScreen(
    albumName: String,
    artistName: String,
    albumId: String = "",
    pluginId: String = "",
    albumMid: String = "",
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song) -> Unit,
) {
    val columns = songColumns()
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var cover by remember { mutableStateOf<String?>(null) }
    var albumTitle by remember { mutableStateOf(albumName) }
    var albumArtist by remember { mutableStateOf(artistName) }
    var publishDate by remember { mutableStateOf("") }
    var albumWiki by remember { mutableStateOf("") }
    var showWiki by remember { mutableStateOf(false) }
    var albumPlatform by remember { mutableStateOf("") }
    var resolvedAlbumId by remember(albumId, albumMid) { mutableStateOf(albumId) }
    var rawCover by remember(albumId, albumMid) { mutableStateOf("") }
    val favoriteAlbums by MusicLibrary.favoriteAlbums.collectAsState()
    val haptic = LocalHapticFeedback.current

    val contentFade = remember { ContentFadeState(emptyList<Unit>(), initialAlpha = 0f) }
    LaunchedEffect(loading) { if (!loading) contentFade.blink() }

    val darkTheme = isAppDarkTheme()
    val albumArtwork = rememberAlbumArtwork(cover)
    val albumScheme = remember(albumArtwork?.palette, darkTheme) {
        albumControlColors(albumArtwork?.palette, darkTheme)
    }
    val albumCardStyle = rememberUpdatedState(
        remember(darkTheme) { albumControlCardStyle(darkTheme) },
    )
    val albumListScheme = remember(albumArtwork?.palette) {
        albumControlColors(albumArtwork?.palette, dark = true)
    }
    val albumListCardStyle = rememberUpdatedState(
        remember { albumControlCardStyle(dark = true) },
    )
    val albumBackdrop = rememberLayerBackdrop()

    LaunchedEffect(albumId, albumMid, pluginId, albumName, artistName) {
        loading = true
        albumPlatform = StreamApi.platformOfPlugin(pluginId)
        resolvedAlbumId = albumId
        rawCover = ""
        val info = if (albumId.isNotBlank() || albumMid.isNotBlank() || albumName.isNotBlank()) {
            runCatching {
                StreamApi.albumInfo(albumId, pluginId, albumMid, albumName, artistName)
            }.getOrNull()
        } else {
            null
        }
        if (info != null) {
            songs = info.songs
            albumTitle = info.name.ifBlank { albumName }
            rawCover = info.cover
            cover = CoverResolver.forUrl(info.cover, CoverResolver.DETAIL).ifBlank { null }
            albumArtist = info.artist.ifBlank { artistName }
            publishDate = info.publishDate
            albumWiki = info.description
            resolvedAlbumId = info.id.ifBlank { albumId }
        }
        loading = false
    }

    val isAlbumFavorite = remember(
        favoriteAlbums,
        resolvedAlbumId,
        albumMid,
        albumTitle,
        albumArtist,
        pluginId,
    ) {
        favoriteAlbums.any {
            it.matchesAlbum(
                albumId = resolvedAlbumId,
                albumMid = albumMid,
                albumName = albumTitle,
                albumArtist = albumArtist,
                albumPluginId = pluginId,
            )
        }
    }
    val toggleAlbumFavorite = {
        if (!loading) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            MusicLibrary.toggleFavoriteAlbum(
                FavoriteAlbum(
                    id = resolvedAlbumId.ifBlank { albumId }.ifBlank { albumMid },
                    name = albumTitle,
                    artist = albumArtist,
                    cover = rawCover.ifBlank { cover.orEmpty() },
                    mid = albumMid,
                    pluginId = pluginId,
                ),
            )
        }
        Unit
    }

    val albumArtistLabel = remember(albumArtist, songs, albumPlatform) {
        val split = SongText.splitArtists(albumArtist, albumPlatform)
        when {
            split.isNotEmpty() -> split.joinToString(" / ")
            albumArtist.isNotBlank() -> albumArtist
            else -> {
                val mainArtists = songs.mapNotNull {
                    it.artists.firstOrNull()?.trim()?.takeIf { n -> n.isNotEmpty() }
                }.distinct()
                when {
                    mainArtists.size > 1 -> "Various Artists"
                    mainArtists.size == 1 -> mainArtists.first()
                    else -> "未知专辑艺术家"
                }
            }
        }
    }

    CompositionLocalProvider(
        moe.megurine.music.ui.theme.miuixLocalColors provides albumScheme,
        LocalCardGlassStyle provides albumCardStyle,
        LocalTrackNumberBadgeColors provides albumScheme,
        LocalTrackNumberBadgeStyle provides albumCardStyle,
        LocalActiveBackdrop provides albumBackdrop,
        LocalAdvancedMaterialEnabled provides true,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(albumScheme.surface),
        ) {
            DetailPage(
            title = albumTitle,
            onBack = onBack,
            backdrop = backdrop,
            compactTitle = true,
            bleedHeader = true,
            autoHideTitle = true,
            autoHideTitleInWideScreen = true,
            hideWallpaper = true,
            activeBackdrop = albumBackdrop,
            background = {
                val heroHeight = albumHeroHeight()
                val pullOffset = LocalAlbumPullOffset.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(albumBackdrop),
                ) {
                    AlbumBlurBackdrop(
                        artwork = albumArtwork,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroHeight)
                            .graphicsLayer {
                                val pull = pullOffset().coerceAtLeast(0f)
                                val scale = 1f + pull / heroHeight.toPx()
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                alpha = if (pull > 0.5f) 1f else 0f
                            },
                    ) {
                        AlbumHeroCover(
                            cover = cover,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            },
            listModifier = Modifier.contentFade(contentFade),
            header = {
                AlbumHeroHeader(
                    cover = cover,
                    title = albumTitle,
                    artist = albumArtistLabel,
                    summary = "${songs.size} 首歌曲" + if (publishDate.isNotBlank()) " · $publishDate" else "",
                    hasWiki = albumWiki.isNotBlank(),
                    isFavorite = isAlbumFavorite,
                    onWiki = {
                        showWiki = true
                    },
                    onPlayAll = {
                        if (songs.isEmpty()) return@AlbumHeroHeader
                        onPlay(songs, 0)
                    },
                    onShuffle = {
                        if (songs.isEmpty()) return@AlbumHeroHeader
                        onShuffle(songs)
                    },
                    onToggleFavorite = toggleAlbumFavorite,
                )
            },
            overlay = {
                val loadingAlpha = rememberLoadingAlpha(loading, label = "albumLoadingAlpha")
                if (loadingAlpha > 0.001f) {
                    CompositionLocalProvider(
                        moe.megurine.music.ui.theme.miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer { alpha = loadingAlpha },
                        ) {
                            RefreshIndicator(text = "正在加载", size = 22.dp, strokeWidth = 2.dp)
                        }
                    }
                }
            },
        ) {
            if (!loading) when {
                songs.isEmpty() -> item {
                    CompositionLocalProvider(
                        moe.megurine.music.ui.theme.miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        EmptyHint("暂无歌曲")
                    }
                }
                else -> itemsIndexed(songs.chunked(columns), key = { _, group -> group.first().id }) { groupIndex, group ->
                    CompositionLocalProvider(
                        moe.megurine.music.ui.theme.miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        SongPairRow(
                            pair = group,
                            startIndex = groupIndex * columns,
                            columns = columns,
                        ) { index, song ->
                            TrackRow(
                                song = song,
                                onClick = { onPlay(songs, index) },
                                onMore = { onMore(song) },
                                highlightCurrentSong = true,
                                showCover = false,
                                showAlbum = false,
                                forceSourceTag = true,
                                trackNumber = index + 1,
                                contentPadding = if (columns == 2) {
                                    PaddingValues(vertical = 8.dp)
                                } else {
                                    PaddingValues(start = 16.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                                },
                            )
                        }
                    }
                }
            }
        }
        AlbumWikiSheet(
            visible = showWiki,
            onDismiss = { showWiki = false },
            text = albumWiki,
        )
        }
    }
}

@Composable
private fun AlbumWikiSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    text: String,
) {
    val scheme = MiuixTheme.colorScheme
    val advancedMaterial = rememberAdvancedMaterialEnabled()
    CompositionLocalProvider(LocalAdvancedMaterialEnabled provides advancedMaterial) {
        HyperSheet(visible = visible, onDismiss = onDismiss, innerScroll = true) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val bottomInset = LocalSheetContentBottomInset.current
                val sheetMaxHeight = (maxHeight - 58.dp - bottomInset).coerceAtLeast(180.dp)
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = bottomInset)) {
                    Box(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp)) {
                        Text(
                            text = "专辑百科",
                            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
                            color = scheme.onSurface,
                            fontSize = MiuixTheme.textStyles.title4.fontSize,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha), RoundedCornerShape(20.dp))
                            .heightIn(max = sheetMaxHeight)
                            .overScrollVertical()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                    ) {
                        Text(
                            text = text,
                            color = scheme.onSurfaceSecondary,
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                        )
                    }
                }
            }
        }
    }
}

private const val HeroFeatherStops = 13
private const val HeroFeatherStart = 0.55f

@Composable
private fun albumHeroHeight(): Dp {
    val screenHeight = LocalConfiguration.current.screenHeightDp
    return (screenHeight * 0.56f).coerceIn(340f, 620f).dp
}

@Composable
private fun AlbumHeroCover(
    cover: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(color = Color.Black.copy(alpha = 0.15f))
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = Array(HeroFeatherStops) { index ->
                            val t = index / (HeroFeatherStops - 1f)
                            val fall = smoothstep(
                                ((t - HeroFeatherStart) / (1f - HeroFeatherStart)).coerceIn(0f, 1f),
                            )
                            t to Color.White.copy(alpha = 1f - fall)
                        },
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        if (cover != null) {
            NetCover(
                url = cover,
                modifier = Modifier.fillMaxSize(),
                corner = 0.dp,
                maxSize = CoverSize.LARGE.decode,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.secondaryContainer),
            )
        }
    }
}

@Composable
private fun AlbumHeroHeader(
    cover: String?,
    title: String,
    artist: String,
    summary: String,
    hasWiki: Boolean,
    isFavorite: Boolean,
    onWiki: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val heroHeight = albumHeroHeight()
    val pullOffset = LocalAlbumPullOffset.current
    Box(modifier = Modifier.fillMaxWidth().height(heroHeight)) {
        AlbumHeroCover(
            cover = cover,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pull = pullOffset().coerceAtLeast(0f)
                    alpha = if (pull > 0.5f) 0f else 1f
                },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                modifier = Modifier.offset(x = (-2).dp),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist.isNotBlank()) {
                Text(
                    text = artist,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = summary,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasWiki) {
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onWiki,
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "百科",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AlbumPlayAllPill(onClick = onPlayAll)
                AlbumShuffleButton(onClick = onShuffle)
                AlbumFavoriteButton(
                    isFavorite = isFavorite,
                    onClick = onToggleFavorite,
                )
            }
        }
    }
}

@Composable
private fun AlbumPlayAllPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Row(
        modifier = modifier
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Play.toImageVector(),
            contentDescription = null,
            tint = scheme.onSurfaceContainer,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "播放全部",
            color = scheme.onSurfaceContainer,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
private fun AlbumShuffleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Box(
        modifier = modifier
            .size(38.dp)
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = ShuffleIcon,
            contentDescription = "随机播放",
            tint = scheme.onSurfaceContainer,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun AlbumFavoriteButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Box(
        modifier = modifier
            .size(38.dp)
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        FavoriteHeartIcon(
            liked = isFavorite,
            contentDescription = if (isFavorite) "取消收藏专辑" else "收藏专辑",
            iconSize = 18.dp,
            unselectedTint = scheme.onSurfaceContainer,
            label = "albumFavoriteHeart",
        )
    }
}

@Composable
internal fun EmptyCoverCard(
    icon: ImageVector,
    iconAlpha: Float,
) {
    val shape = rememberSquircleShape(18.dp)
    Card(
        cornerRadius = 18.dp,
        modifier = Modifier.size(96.dp).cardGlass(shape),
        insideMargin = PaddingValues(0.dp),
        colors = cardGlassColors(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.foundation.Image(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(46.dp),
                colorFilter = ColorFilter.tint(
                    MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = iconAlpha)
                ),
            )
        }
    }
}

internal suspend fun saveOnlinePlaylistToLibrary(
    name: String,
    songs: List<Song>,
    coverUrl: String = "",
): Boolean {
    if (songs.isEmpty()) return false
    val playlist = MusicLibrary.createPlaylist(name.ifBlank { "在线歌单" })
    MusicLibrary.addSongsToPlaylist(playlist.id, songs)
    if (coverUrl.isNotBlank()) {
        PlaylistCoverStore.importFromUrl(playlist.id, coverUrl)?.let { path ->
            MusicLibrary.setPlaylistCover(playlist.id, path)
        }
    }
    return true
}

internal suspend fun addOnlinePlaylistToLibrary(
    playlistId: String,
    fallbackName: String,
    fallbackCover: String = "",
): Boolean {
    val info = runCatching { StreamApi.playlistTracks(playlistId) }
        .getOrDefault(StreamApi.OnlinePlaylistInfo("", "", emptyList()))
    return saveOnlinePlaylistToLibrary(
        name = info.name.ifBlank { fallbackName },
        songs = info.songs,
        coverUrl = info.cover.ifBlank { fallbackCover },
    )
}

@Composable
fun OnlinePlaylistScreen(
    playlistId: String,
    playlistName: String,
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    var name by remember(playlistId) { mutableStateOf(playlistName) }
    var songs by remember(playlistId) { mutableStateOf<List<Song>>(emptyList()) }
    var cover by remember(playlistId) { mutableStateOf("") }
    var loading by remember(playlistId) { mutableStateOf(true) }
    var adding by remember(playlistId) { mutableStateOf(false) }
    val columns = songColumns()

    LaunchedEffect(playlistId) {
        loading = true
        val info = runCatching { StreamApi.playlistTracks(playlistId) }
            .getOrDefault(StreamApi.OnlinePlaylistInfo("", "", emptyList()))
        if (info.name.isNotBlank()) name = info.name
        cover = info.cover
        songs = info.songs
        loading = false
    }

    val coverUrl = remember(cover) {
        StreamApi.sizedCover(cover, CoverSize.MEDIUM.request).ifBlank { null }
    }

    fun addToLibrary() {
        if (adding) return
        adding = true
        scope.launch {
            val ok = if (songs.isNotEmpty()) {
                saveOnlinePlaylistToLibrary(name, songs, cover)
            } else {
                addOnlinePlaylistToLibrary(playlistId, name, cover)
            }
            adding = false
            Toast.makeText(
                context,
                if (ok) "已添加该歌单" else "添加失败，请重试",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    DetailPage(
        title = name,
        onBack = onBack,
        backdrop = backdrop,
        compactTitle = true,
        autoHideTitle = true,
        autoHideTitleInWideScreen = true,
        listState = listState,
        endAction = null,
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NetCover(
                    url = coverUrl,
                    modifier = Modifier.size(96.dp),
                    corner = 18.dp,
                    maxSize = CoverSize.MEDIUM.decode,
                )
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = name,
                        color = scheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (loading) "正在加载" else "${songs.size} 首歌曲",
                        color = scheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = { if (songs.isNotEmpty()) onPlay(songs, 0) },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                contentDescription = "播放全部",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (songs.isNotEmpty()) onShuffle(songs)
                            },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = ShuffleIcon,
                                contentDescription = "随机播放",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                        IconButton(
                            onClick = { addToLibrary() },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                                contentDescription = "添加歌单",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        },
        overlay = {
            val loadingAlpha = rememberLoadingAlpha(loading, label = "playlistLoadingAlpha")
            if (loadingAlpha > 0.001f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer { alpha = loadingAlpha },
                ) {
                    RefreshIndicator(text = "正在加载")
                }
            }
        },
    ) {
        if (songs.isEmpty()) {
            if (!loading) item { EmptyHint("歌单没有歌曲") }
        } else {
            itemsIndexed(
                songs.chunked(columns),
                key = { _, group -> group.first().id },
            ) { groupIndex, group ->
                SongPairRow(
                    pair = group,
                    startIndex = groupIndex * columns,
                    columns = columns,
                ) { index, song ->
                    TrackRow(
                        song = song,
                        onClick = { onPlay(songs, index) },
                        onMore = { onMore(song) },
                        highlightCurrentSong = true,
                        forceSourceTag = true,
                        contentPadding = if (columns == 2) {
                            PaddingValues(vertical = 8.dp)
                        } else {
                            PaddingValues(start = 16.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                        },
                    )
                }
            }
        }
    }
}
