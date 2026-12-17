package moe.megurine.music.ui.screens
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlinx.coroutines.launch
import moe.megurine.music.music.CoverResolver
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.music.LocalFixedWallpaperBackdrop
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.LocalRailObstructionStart
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.PlaylistCoverStore
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongText
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.music.WebDavApi
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.ui.components.AlphabetSideBar
import moe.megurine.music.ui.components.AlphabetSideBarWidth
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.components.GlassMenuOption
import moe.megurine.music.ui.components.GlassMenuSection
import moe.megurine.music.ui.components.GlassMenuSectionsPopup
import moe.megurine.music.ui.components.GlassTopBarBandDefaults
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.components.LocalSheetContentBottomInset
import moe.megurine.music.ui.components.LocalTrackNumberBadgeColors
import moe.megurine.music.ui.components.LocalTrackNumberBadgeStyle
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SelectionAction
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SheetCardAlpha
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.StableTopAppBarInset
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.TopBarSlotGlassButton
import moe.megurine.music.ui.components.TopBarSlotSwap
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.components.rememberGlassTopBarBandStrength
import moe.megurine.music.ui.components.rememberPlaylistCoverPick
import moe.megurine.music.ui.components.stableTopAppBarHorizontalInsets
import moe.megurine.music.ui.components.toTopBarVector
import moe.megurine.music.ui.effects.ContentFadeState
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.effects.rememberContentFade
import moe.megurine.music.ui.effects.rememberLoadingAlpha
import moe.megurine.music.ui.player.ShuffleIcon
import moe.megurine.music.ui.player.bottomBarAreaHeight
import moe.megurine.music.ui.player.smoothstep
import moe.megurine.music.ui.theme.miuixLocalColors
import moe.megurine.music.ui.utils.AlphabetSections
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortTarget
import moe.megurine.music.ui.utils.hasAlphabetSections
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.songColumns
import moe.megurine.music.ui.utils.sortedForLibraryIndexed
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Cutout
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.FileDownloads
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val SecondaryBottomGap = 20.dp

@Composable
internal fun secondaryBottomInset(): Dp = bottomBarAreaHeight() + SecondaryBottomGap

val LocalTabRowCollapse = staticCompositionLocalOf { 0f }

internal class PullRefreshSpec(
    val isRefreshing: Boolean,
    val onRefresh: () -> Unit,
    val texts: List<String> = listOf("下拉刷新", "松手刷新", "正在刷新", "刷新成功"),

    val topInset: Dp = 0.dp,
)

internal const val DetailLeadingItemCount = 1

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

internal val LocalAlbumPullOffset = compositionLocalOf<() -> Float> { { 0f } }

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
    val barActions: @Composable RowScope.() -> Unit = {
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
            Image(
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

