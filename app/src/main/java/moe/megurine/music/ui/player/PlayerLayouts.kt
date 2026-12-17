package moe.megurine.music.ui.player
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.LruCache
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility as ComposeAnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.R
import moe.megurine.music.music.CloudTags
import moe.megurine.music.music.ListenMoeController
import moe.megurine.music.music.LocalLyrics
import moe.megurine.music.music.LyricLine
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.PlayMode
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.buildLyrics
import moe.megurine.music.music.currentLineIndex
import moe.megurine.music.ui.components.CoverPickerSheet
import moe.megurine.music.ui.components.FavoriteHeartRed
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.components.LyricPickerSheet
import moe.megurine.music.ui.components.SheetCardAlpha
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.screens.LyricsFontRows
import moe.megurine.music.ui.screens.LyricsPositionRows
import moe.megurine.music.ui.screens.TitlePositionRow
import moe.megurine.music.ui.utils.WindowFocusState
import moe.megurine.music.ui.utils.applyThemeAwareSystemBars
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.isCompactWindow
import moe.megurine.music.ui.utils.rememberImmersiveCoverAllowed
import moe.megurine.music.ui.utils.rememberWindowSizeDp
import moe.megurine.music.ui.utils.saveCoverOnLongPress
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.MoreCircle
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec

@Composable
internal fun TabletPlayerUi(
    state: HyperPlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    circular: Boolean,
    pageCorner: Dp,
    coverScale: Float,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    radioMode: Boolean,
    onFetchOnline: () -> Unit,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    onToggleImmersive: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    coverFlipEnabled: Boolean = false,
    coverFlipDirection: Int = 1,
) {
    val trackChangeDirection by remember {
        derivedStateOf { state.playback.trackChangeDirection }
    }
    val layoutDirection = LocalLayoutDirection.current
    val safePadding = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout).asPaddingValues()
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeEnd = safePadding.calculateEndPadding(layoutDirection)
    val statusTop = safePadding.calculateTopPadding().coerceAtLeast(26.dp)
    val navBottom = safePadding.calculateBottomPadding().coerceAtLeast(16.dp)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = PlayerSideMargin + safeStart,
                end = PlayerSideMargin + safeEnd,
                top = statusTop,
                bottom = navBottom,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            val infoWidth = maxWidth * 0.8f
            val coverSide = minOf(
                (infoWidth - PlayerSpacing.ProgressSideInset * 2).coerceAtLeast(0.dp),
                (maxHeight - 240.dp).coerceAtLeast(120.dp),
            )

            Column(
                modifier = Modifier
                    .width(infoWidth)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val titleAlpha by playerChromeAlpha(chromeVisible)
                Box(modifier = Modifier.graphicsLayer { alpha = titleAlpha }) {
                    PlayerTitle(
                        track = track,
                        revealHeader = reveal.header,
                        centered = settings.titleCentered,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        sheet = state.sheet,
                        direction = trackChangeDirection,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayerCoverLayer(
                        state = state,
                        track = track,
                        circular = circular,
                        pageCorner = pageCorner,
                        coverFraction = 1f,
                        coverScale = coverScale,
                        contentInset = 0.dp,
                        alignment = Alignment.Center,
                        offsetY = 0.dp,
                        onTap = null,
                        modifier = Modifier.size(coverSide),
                        flipEnabled = coverFlipEnabled,
                        flipDirection = coverFlipDirection,
                    )
                }

                Spacer(Modifier.height(10.dp))

                PlayerTransport(
                    state = state,
                    track = track,
                    onOpenPlaybackSettings = onOpenPlaybackSettings,
                    onOpenQueue = onOpenQueue,
                    onMore = onMore,
                    onOpenSleepTimer = onOpenSleepTimer,
                    haptic = haptic,
                    modifier = Modifier.fillMaxWidth(),
                    scale = 0.95f,
                    chromeVisible = chromeVisible,
                    radioMode = radioMode,
                    onFetchOnline = onFetchOnline,
                    fetchingOnline = fetchingOnline,
                    onToggleImmersive = onToggleImmersive,
                    lyricSlide = 1f,
                    lyricsActionsPersistent = true,
                    onOpenLyricsSettings = onOpenLyricsSettings,
                    sheet = state.sheet,
                )
            }
        }

        Spacer(Modifier.width(32.dp))

        PlayerLyricLayer(
            state = state,
            lines = lyrics,
            currentIndex = lyricIndex,
            lyricsLoading = lyricsLoading,
            showTranslation = settings.showLyricsTranslation,
            lyricCentered = settings.lyricCentered,
            lyricInset = 0.dp,
            onDismiss = null,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

internal val ImmersiveCoverTitleGap = 4.dp
internal val ImmersiveCoverAnchorLift = 42.dp
internal const val ImmersivePagerSnapThreshold = 0.15f

@Composable
internal fun ImmersivePortraitPlayerUi(
    state: HyperPlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    circular: Boolean,
    pageCorner: Dp,
    palette: AlbumPalette?,
    coverBitmap: ImageBitmap?,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    scale: Float,
    navBarPadding: Dp,
    statusTop: Dp,
    radioMode: Boolean,
    onFetchOnline: () -> Unit,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    onToggleImmersive: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
) {
    val trackChangeDirection by remember {
        derivedStateOf { state.playback.trackChangeDirection }
    }
    val canPickCover by remember {
        derivedStateOf { state.canPickCover }
    }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val glowAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(
            durationMillis = 640,
            delayMillis = 90,
            easing = FastOutSlowInEasing,
        ),
        label = "immersiveCoverGlowAlpha",
    )

    var lyricProgress by remember {
        mutableFloatStateOf(if (showLyrics) 1f else 0f)
    }

    val scope = rememberCoroutineScope()
    val sheet = state.sheet
    val density = LocalDensity.current
    val titleAlpha by playerChromeAlpha(chromeVisible)

    var transportHeightPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidthPx = constraints.maxWidth.toFloat()
        val screenHeightPx = constraints.maxHeight.toFloat()

        val screenHeight = maxHeight
        val coverSide = maxOf(maxWidth, screenHeight * 0.5f)
        val coverSidePx = with(density) { coverSide.toPx() }

        val itemInset = PageSideInset + PlayerSpacing.ProgressSideInset
        val thumbSize = 48.dp
        val thumbTop = statusTop + 28.dp
        val thumbCorner = CoverRoundedCorner
        val titleGap = 14.dp
        val itemInsetPx = with(density) { itemInset.toPx() }
        val thumbSizePx = with(density) { thumbSize.toPx() }
        val thumbTopPx = with(density) { thumbTop.toPx() }
        val thumbCornerPx = with(density) { thumbCorner.toPx() }
        val thumbRect = Rect(
            itemInsetPx,
            thumbTopPx,
            itemInsetPx + thumbSizePx,
            thumbTopPx + thumbSizePx,
        )

        val pagerState = rememberPagerState(
            initialPage = if (showLyrics) 1 else 0,
            pageCount = { if (radioMode) 1 else 2 },
        )
        val flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            snapAnimationSpec = PagerNavigationSpringSpec,
            snapPositionalThreshold = ImmersivePagerSnapThreshold,
        )
        val onLyricsPage by remember {
            derivedStateOf { lyricProgress >= 0.5f }
        }
        LaunchedEffect(pagerState.settledPage) {
            val lyricsPage = pagerState.settledPage == 1
            if (lyricsPage != showLyrics) onShowLyricsChange(lyricsPage)
        }
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
                .collect { lyricProgress = it }
        }
        LaunchedEffect(radioMode) {
            if (radioMode && pagerState.currentPage != 0) {
                pagerState.scrollToPage(0)
            }
        }
        val coverTap: (() -> Unit)? = if (radioMode) {
            null
        } else {
            {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                scope.launch {
                    pagerState.animateScrollToPage(if (pagerState.currentPage == 0) 1 else 0)
                }
            }
        }

        val titleGapPx = with(density) { ImmersiveCoverTitleGap.toPx() }
        val anchorLiftPx = with(density) { ImmersiveCoverAnchorLift.toPx() }
        val titleTopPx = if (transportHeightPx > 0f) {
            screenHeightPx -
                with(density) { (navBarPadding + 8.dp).toPx() } -
                transportHeightPx
        } else {
            0f
        }
        val coverTopPx = if (titleTopPx > 0f) {
            (titleTopPx - titleGapPx - coverSidePx - anchorLiftPx).coerceAtLeast(0f)
        } else {
            0f
        }
        val coverLeftPx = (screenWidthPx - coverSidePx) / 2f
        val headerReserve = thumbTop + thumbSize + 8.dp
        val lyricsBottomReserve = navBarPadding + 8.dp + 44.dp * scale + 8.dp

        fun coverRect(driftY: Float): Rect {
            val top = coverTopPx + driftY
            return Rect(coverLeftPx, top, coverLeftPx + coverSidePx, top + coverSidePx)
        }

        fun artworkRectAt(progress: Float): Rect {
            val p = progress.coerceIn(0f, 1f)
            val start = coverRect(0f)
            return Rect(
                lerpF(start.left, thumbRect.left, p),
                lerpF(start.top, thumbRect.top, p),
                lerpF(start.right, thumbRect.right, p),
                lerpF(start.bottom, thumbRect.bottom, p),
            )
        }

        fun flyingArtworkRect(p: Float, pageRect: Rect): Rect? {
            val bar = sheet.barArtworkBounds
            if (bar.width <= 0f || bar.height <= 0f) return null

            val target = sheet.pageArtworkBounds.takeIf { it.width > 0f } ?: pageRect
            val bounded = p.coerceIn(0f, 1f)
            val centerX = lerpF(bar.center.x, target.center.x, easeOutCubic(bounded))
            val centerY = lerpF(
                bar.center.y,
                target.center.y,
                lerpF(easeInCubic(bounded), bounded, 0.4f),
            )
            val side = lerpF(bar.width, target.width, bounded)
            return Rect(
                centerX - side / 2f,
                centerY - side / 2f,
                centerX + side / 2f,
                centerY + side / 2f,
            )
        }

        LaunchedEffect(radioMode, coverTopPx) {
            if (radioMode) {
                sheet.pageArtworkAnchored = false
                sheet.pageProgress = 0f
                sheet.pageArtworkBounds = artworkRectAt(0f)
                sheet.pageArtworkCorner = 0f
            }
        }

        LaunchedEffect(radioMode, screenWidthPx, coverSidePx, coverTopPx) {
            if (radioMode) return@LaunchedEffect
            snapshotFlow { lyricProgress to sheet.progress }.collect { (page, _) ->
                val p = page.coerceIn(0f, 1f)
                sheet.pageProgress = p
                sheet.pageArtworkAnchored = p >= 0.5f
                sheet.pageArtworkBounds = artworkRectAt(p)
                sheet.pageArtworkCorner = thumbCornerPx * p
            }
        }

        DisposableEffect(sheet) {
            onDispose {
                sheet.pageArtworkAnchored = false
                sheet.pageArtworkBounds = Rect.Zero
                sheet.pageArtworkCorner = 0f
                sheet.pageProgress = 0f
            }
        }

        val trackSwitching = rememberTrackSwitchFreeze(track)
        val glowAnimate by remember {
            derivedStateOf {
                state.isPlaying && !sheet.isTransitionActive && !trackSwitching
            }
        }
        ImmersiveCoverGlow(
            palette = palette,
            playing = glowAnimate,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = glowAlpha },
        )

        ImmersiveCoverBleed(
            bitmap = coverBitmap,
            bounds = {
                val p = sheet.progress.coerceIn(0f, 1f)
                val rect = coverRect(sheet.contentDriftY(p))
                val flying = if (sheet.isTransitionActive && !sheet.pageArtworkAnchored) {
                    flyingArtworkRect(p, rect)
                } else {
                    null
                }
                flying ?: rect
            },
            alpha = {
                val p = sheet.progress.coerceIn(0f, 1f)
                val base = if (p < 0.02f) 0f else 1f
                base * (1f - lyricProgress.coerceIn(0f, 1f))
            },
        )

        Box(
            modifier = Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredSize(coverSide)
                .graphicsLayer {
                    val p = lyricProgress.coerceIn(0f, 1f)
                    val rect = artworkRectAt(p)
                    val s = (rect.width / coverSidePx).coerceAtLeast(0.001f)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = s
                    scaleY = s
                    translationX = rect.left
                    translationY = rect.top
                    alpha = 1f - p * (1f - titleAlpha)
                }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    val p = lyricProgress.coerceIn(0f, 1f)
                    val s = lerpF(1f, thumbSizePx / coverSidePx, p).coerceAtLeast(0.001f)
                    val radius = thumbCornerPx * p / s
                    if (radius > 0.05f) {
                        val path = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    Rect(Offset.Zero, size),
                                    CornerRadius(radius),
                                ),
                            )
                        }
                        clipPath(path) { this@drawWithContent.drawContent() }
                    } else {
                        drawContent()
                    }
                    val feather = ImmersiveCoverFeather * (1f - p)
                    if (feather > 0.001f) {
                        drawRect(
                            brush = immersiveFeatherBrush(feather),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
        ) {
            PlayerCoverLayer(
                state = state,
                track = track,
                circular = false,
                pageCorner = 0.dp,
                coverFraction = 1f,
                coverScale = 1f,
                contentInset = 0.dp,
                alignment = Alignment.Center,
                fixedSize = coverSide,
                modifier = Modifier.fillMaxSize(),
                onTap = null,
                boundsOverride = {
                    val p = lyricProgress.coerceIn(0f, 1f)
                    ArtworkOverride(artworkRectAt(p), thumbCornerPx * p)
                },
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
            flingBehavior = flingBehavior,
            beyondViewportPageCount = 1,
            userScrollEnabled = track.hasSong && !radioMode,
            key = { it },
        ) { page ->
            if (page == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .saveCoverOnLongPress(
                            url = track.coverUrl,
                            name = track.title,
                            onTap = coverTap,
                            onLongPress = state.onPickCover?.takeIf { canPickCover },
                        ),
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(headerReserve))
                    PlayerLyricLayer(
                        state = state,
                        lines = lyrics,
                        currentIndex = lyricIndex,
                        lyricsLoading = lyricsLoading,
                        showTranslation = settings.showLyricsTranslation,
                        lyricCentered = settings.lyricCentered,
                        lyricInset = PageSideInset + PlayerSpacing.ProgressSideInset,
                        bottomReserve = lyricsBottomReserve,
                        onDismiss = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            }
        }

        ImmersiveLyricsHeader(
            track = track,
            topInset = thumbTop,
            inset = itemInset,
            thumbSize = thumbSize,
            titleGap = titleGap,
            alpha = titleAlpha,
            progress = { lyricProgress },
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(if (onLyricsPage) -1f else 2f)
                .padding(bottom = navBarPadding + 8.dp)
                .graphicsLayer {
                    alpha = 1f - lyricProgress.coerceIn(0f, 1f)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PlayerTransport(
                state = state,
                track = track,
                onOpenPlaybackSettings = onOpenPlaybackSettings,
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                haptic = haptic,
                scale = scale,
                reveal = reveal.controls,
                chromeVisible = chromeVisible,
                topSpacer = 0.dp,
                modifier = Modifier
                    .padding(horizontal = PageSideInset)
                    .onSizeChanged { transportHeightPx = it.height.toFloat() },
                radioMode = radioMode,
                onFetchOnline = onFetchOnline,
                fetchingOnline = fetchingOnline,
                onToggleImmersive = onToggleImmersive,
                lyricsActionsPersistent = false,
                lyricsActionsInFlow = false,
                onOpenLyricsSettings = onOpenLyricsSettings,
                sheet = state.sheet,
                title = {
                    Column(
                        modifier = Modifier
                            .graphicsLayer {
                                alpha = titleAlpha * (1f - lyricProgress.coerceIn(0f, 1f))
                            },
                    ) {
                        PlayerTitle(
                            track = track,
                            revealHeader = reveal.header,
                            centered = settings.titleCentered,
                            sheet = null,
                            direction = trackChangeDirection,
                            onLongPress = rememberTrackCopyAction(track, radioMode),
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                },
            )
        }

        if (!radioMode) {
            val fnBox = 44.dp * scale
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .zIndex(if (onLyricsPage) 2f else -1f)
                    .padding(bottom = navBarPadding + 8.dp)
                    .graphicsLayer {
                        alpha = titleAlpha * reveal.controls.coerceIn(0f, 1f) *
                            lyricProgress.coerceIn(0f, 1f)
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerSideMargin),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PageIconButton(
                        imageVector = MiuixIcons.Symbol.EditSubtitle.toImageVector(SymbolWeights.Demibold),
                        description = "歌词设置",
                        iconSize = 26.dp,
                        tint = ControlTintDim,
                        boxSize = fnBox,
                        enabled = chromeVisible && onLyricsPage,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onOpenLyricsSettings()
                        },
                    )
                    PageIconButton(
                        description = "歌词翻译",
                        content = {
                            AnimatedContent(
                                targetState = settings.showLyricsTranslation,
                                transitionSpec = { playerControlIconTransition() },
                                label = "lyricsTranslationFeedback",
                            ) { translationOn ->
                                Image(
                                    imageVector = MiuixIcons.Symbol.Translate.toImageVector(SymbolWeights.Demibold),
                                    contentDescription = "歌词翻译",
                                    modifier = Modifier.size(26.dp),
                                    colorFilter = ColorFilter.tint(
                                        if (translationOn) ControlTint else ControlTint.copy(alpha = 0.45f),
                                    ),
                                )
                            }
                        },
                        iconSize = 26.dp,
                        boxSize = fnBox,
                        enabled = chromeVisible && onLyricsPage,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setShowLyricsTranslation(!settings.showLyricsTranslation)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ImmersiveLyricsHeader(
    track: PlayerTrack,
    topInset: Dp,
    inset: Dp,
    thumbSize: Dp,
    titleGap: Dp,
    alpha: Float,
    progress: () -> Float,
) {
    val density = LocalDensity.current
    val titleFontSize = with(density) { (18.sp.toPx() + 4f).toSp() }
    val titleOffsetPx = with(density) { (thumbSize + titleGap).toPx() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(2f)
            .graphicsLayer {
                this.alpha = alpha * progress().coerceIn(0f, 1f)
            }
            .padding(start = inset, end = inset, top = topInset, bottom = 8.dp)
            .heightIn(min = thumbSize),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(thumbSize))
        Spacer(Modifier.width(titleGap))
        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    translationX = -titleOffsetPx * (1f - progress().coerceIn(0f, 1f))
                },
        ) {
            Text(
                text = track.title,
                color = PageTextPrimary,
                fontSize = titleFontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.artist,
                color = PageTextSecondary,
                style = MiuixTheme.textStyles.footnote1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun ImmersiveCoverGlow(
    palette: AlbumPalette?,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = palette?.accent ?: MiuixTheme.colorScheme.primary
    val base = palette?.middle ?: Color(0xFF6E6E73)

    val playingState = rememberUpdatedState(playing)
    var phase by remember { mutableFloatStateOf(0.9f) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val delta = (now - last) / 1_000_000_000f
            last = now
            if (playingState.value) {
                phase += delta * (2f * PI.toFloat() / GlowCycleSeconds)
            }
        }
    }

    Canvas(modifier = modifier.clipToBounds()) {
        drawRect(
            brush = Brush.verticalGradient(
                0f to base.copy(alpha = 0.50f),
                0.34f to base.copy(alpha = 0.34f),
                0.62f to base.copy(alpha = 0.14f),
                0.88f to Color.Transparent,
                1f to Color.Transparent,
            ),
        )
        val w = size.width
        val h = size.height
        val firstRadius = w * 0.72f
        val firstCenter = Offset(
            x = w * (0.50f + 0.34f * sin(phase)),
            y = h * (0.13f + 0.07f * cos(phase * 0.7f + 1.1f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                center = firstCenter,
                radius = firstRadius,
            ),
            radius = firstRadius,
            center = firstCenter,
        )
        val secondRadius = w * 0.60f
        val secondCenter = Offset(
            x = w * (0.55f + 0.29f * sin(phase * 1.3f + 0.6f)),
            y = h * (0.15f + 0.03f * cos(phase * 1.1f + 2.3f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(base.copy(alpha = 0.18f), Color.Transparent),
                center = secondCenter,
                radius = secondRadius,
            ),
            radius = secondRadius,
            center = secondCenter,
        )
    }
}

internal const val GlowCycleSeconds = 22f

@Composable
internal fun PortraitPlayerUi(
    state: HyperPlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    circular: Boolean,
    pageCorner: Dp,
    coverScale: Float,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    compact: Boolean,
    scale: Float,
    contentTopPadding: Dp,
    navBarPadding: Dp,
    radioMode: Boolean,
    onFetchOnline: () -> Unit,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    onToggleImmersive: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    coverFlipEnabled: Boolean = false,
    coverFlipDirection: Int = 1,
) {
    val trackChangeDirection by remember {
        derivedStateOf { state.playback.trackChangeDirection }
    }
    var lyricSlide by remember { mutableFloatStateOf(if (showLyrics) 1f else 0f) }

    SideEffect { state.sheet.pageOnLyricsPage = showLyrics }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val frameHeight = maxHeight
        val density = LocalDensity.current
        val chromeAlphaState = playerChromeAlpha(chromeVisible)
        val chromeAlpha by chromeAlphaState
        val immersiveAlpha = remember(chromeAlphaState) {
            derivedStateOf { 1f - chromeAlphaState.value }
        }
        var titleHeightPx by remember { mutableIntStateOf(0) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = contentTopPadding,
                    bottom = navBarPadding + 12.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .onSizeChanged { titleHeightPx = it.height },
            ) {
                PlayerTitle(
                    track = track,
                    revealHeader = reveal.header,
                    centered = settings.titleCentered,
                    modifier = Modifier.padding(horizontal = PageSideInset),
                    sheet = state.sheet,
                    direction = trackChangeDirection,
                    onLongPress = rememberTrackCopyAction(track, radioMode),
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val stageHeight = maxHeight
                val titleHeight = with(density) { titleHeightPx.toDp() }
                val lyricViewportTop = contentTopPadding + titleHeight
                val lyricViewportBottom = (
                    frameHeight - contentTopPadding - titleHeight - stageHeight
                    ).coerceAtLeast(0.dp)
                val coverOffset = if (compact) 12.dp else 6.dp
                val lyricCenterOffset =
                    lyricViewportTop + stageHeight / 2 + coverOffset - frameHeight / 2
                val stageInset = if (compact) 4.dp else PageSideInset
                val stageFraction = if (compact) 0.88f else CoverSizeFraction
                val stageContentWidth = (maxWidth - stageInset * 2).coerceAtLeast(0.dp)
                val stageExtend = if (compact) 0.dp else LyricsActionsHeight + 20.dp
                var chromeSettling by remember { mutableStateOf(false) }
                var chromeBudget by remember { mutableStateOf(0.dp) }
                var budgetFrame by remember { mutableStateOf(0.dp) }
                LaunchedEffect(chromeVisible) {
                    chromeSettling = true
                    delay(ChromeFadeMs.toLong() + 60L)
                    chromeSettling = false
                }
                LaunchedEffect(frameHeight, stageHeight, chromeVisible, chromeSettling) {
                    if (chromeSettling || !chromeVisible) return@LaunchedEffect
                    val budget = (frameHeight - stageHeight).coerceAtLeast(0.dp)
                    if (frameHeight != budgetFrame || budget >= chromeBudget) {
                        chromeBudget = budget
                        budgetFrame = frameHeight
                    }
                }
                val lockedHeight = if (chromeBudget > 0.dp) {
                    (frameHeight - chromeBudget).coerceAtLeast(0.dp)
                } else {
                    stageHeight
                }

                PlayerStage(
                    state = state,
                    track = track,
                    circular = circular,
                    pageCorner = pageCorner,
                    coverFraction = stageFraction,
                    coverScale = coverScale,
                    showLyrics = showLyrics,
                    onShowLyricsChange = onShowLyricsChange,
                    lines = lyrics,
                    currentIndex = lyricIndex,
                    lyricsLoading = lyricsLoading,
                    showTranslation = settings.showLyricsTranslation,
                    lyricCentered = settings.lyricCentered,
                    allowLyricSwitch = !radioMode,

                    lyricInset = PageSideInset + PlayerSpacing.ProgressSideInset,
                    alignment = Alignment.Center,
                    contentInset = stageInset,
                    modifier = Modifier.fillMaxSize(),

                    lyricViewportFrameHeight = frameHeight,
                    lyricViewportTopInset = lyricViewportTop,
                    lyricViewportBottomInset = lyricViewportBottom,
                    lyricViewportCenterOffset = lyricCenterOffset,
                    lyricViewportImmersiveAlpha = immersiveAlpha,

                    coverOffsetY = coverOffset,
                    fixedCoverSize = minOf(
                        stageContentWidth,
                        (lockedHeight - stageExtend).coerceAtLeast(0.dp),
                    ) * stageFraction,
                    lyricBottomReserve = stageExtend,
                    onPageProgress = {
                        lyricSlide = it
                        state.sheet.pageProgress = it
                    },
                    coverFlipEnabled = coverFlipEnabled,
                    coverFlipDirection = coverFlipDirection,
                )

                if (!compact && !radioMode) {
                    PlayerChromeVisibility(
                        visible = chromeVisible,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                val e = reveal.controls.coerceIn(0f, 1f)
                                alpha = e
                                val p = state.sheet.progress.coerceIn(0f, 1f)
                                translationY = (1f - e) * 28.dp.toPx() +
                                    state.sheet.contentDriftY(p)
                            },
                        enter = fadeIn(tween(ChromeFadeMs, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(ChromeFadeMs - 60, easing = LinearOutSlowInEasing)),
                    ) {
                        Column {
                            Spacer(Modifier.height(20.dp))
                            LyricsActionsRow(
                                alpha = if (radioMode) 0f else lyricSlide.coerceIn(0f, 1f),
                                slideFraction = if (radioMode) 1f else 1f - lyricSlide.coerceIn(0f, 1f),
                                haptic = haptic,
                                onOpenLyricsSettings = onOpenLyricsSettings,
                                modifier = Modifier.padding(horizontal = PageSideInset),
                            )
                        }
                    }
                }
            }

            PlayerTransport(
                state = state,
                track = track,
                onOpenPlaybackSettings = onOpenPlaybackSettings,
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                haptic = haptic,
                scale = scale,
                reveal = reveal.controls,
                chromeVisible = chromeVisible,
                topSpacer = 0.dp,
                modifier = Modifier.padding(horizontal = PageSideInset),
                radioMode = radioMode,
                onFetchOnline = onFetchOnline,
                fetchingOnline = fetchingOnline,
                onToggleImmersive = onToggleImmersive,
                lyricSlide = lyricSlide,
                lyricsActionsInFlow = compact,
                onOpenLyricsSettings = onOpenLyricsSettings,
                sheet = state.sheet,
            )
        }
    }
}

@Composable
internal fun LandscapePlayerUi(
    state: HyperPlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    circular: Boolean,
    pageCorner: Dp,
    coverScale: Float,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    radioMode: Boolean,
    onFetchOnline: () -> Unit,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    onToggleImmersive: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    coverFlipEnabled: Boolean = false,
    coverFlipDirection: Int = 1,
) {
    val trackChangeDirection by remember {
        derivedStateOf { state.playback.trackChangeDirection }
    }
    val layoutDirection = LocalLayoutDirection.current
    val safePadding = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout).asPaddingValues()
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeEnd = safePadding.calculateEndPadding(layoutDirection)
    val statusTop = safePadding.calculateTopPadding().coerceAtLeast(26.dp)
    val navBottom = safePadding.calculateBottomPadding().coerceAtLeast(16.dp)

    LaunchedEffect(Unit) { state.sheet.pageProgress = 0f }
    var chromeRevealed by remember { mutableStateOf(false) }

    val toggleChrome: () -> Unit = { if (!radioMode) chromeRevealed = !chromeRevealed }
    val chromeTarget = radioMode || (chromeRevealed && chromeVisible)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = LandscapeSideInset + safeStart,
                end = LandscapeSideInset + safeEnd,
                top = statusTop,
                bottom = navBottom,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(LandscapeArtworkWeight)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            PlayerCoverLayer(
                state = state,
                track = track,
                circular = circular,
                pageCorner = pageCorner,
                coverFraction = LandscapeCoverFraction,
                coverScale = coverScale,
                contentInset = 0.dp,
                alignment = Alignment.Center,
                onTap = toggleChrome,
                flipEnabled = coverFlipEnabled,
                flipDirection = coverFlipDirection,
            )
        }

        Spacer(Modifier.width(LandscapePaneSpacing))

        Box(
            modifier = Modifier
                .weight(1f - LandscapeArtworkWeight)
                .fillMaxHeight(),
        ) {
            Crossfade(
                targetState = chromeTarget,
                animationSpec = tween(ChromeFadeMs, easing = FastOutSlowInEasing),
                label = "landscapePlayerChrome",
            ) { revealed ->
                if (revealed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                enabled = !radioMode,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { chromeRevealed = false },
                            ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            PlayerTitle(
                                track = track,
                                revealHeader = reveal.header,
                                centered = settings.titleCentered,
                                sheet = state.sheet,
                                direction = trackChangeDirection,
                                onLongPress = rememberTrackCopyAction(track, radioMode),
                            )
                            PlayerTransport(
                                state = state,
                                track = track,
                                onOpenPlaybackSettings = onOpenPlaybackSettings,
                                onOpenQueue = onOpenQueue,
                                onMore = onMore,
                                onOpenSleepTimer = onOpenSleepTimer,
                                haptic = haptic,
                                modifier = Modifier.fillMaxWidth(),
                                chromeVisible = true,
                                radioMode = radioMode,
                                onFetchOnline = onFetchOnline,
                                fetchingOnline = fetchingOnline,
                                onToggleImmersive = onToggleImmersive,
                                lyricsActionsPersistent = true,
                                onOpenLyricsSettings = onOpenLyricsSettings,
                                sheet = state.sheet,
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { toggleChrome() })
                            },
                    ) {
                        PlayerLyricLayer(
                            state = state,
                            lines = lyrics,
                            currentIndex = lyricIndex,
                            lyricsLoading = lyricsLoading,
                            showTranslation = settings.showLyricsTranslation,
                            lyricCentered = settings.lyricCentered,
                            lyricInset = LandscapeLyricInset,
                            onDismiss = toggleChrome,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SystemBarsVisibilityEffect(
    activity: Activity?,
    hidden: Boolean,
    navigationBarHidden: Boolean = false,
) {
    val window = activity?.window
    val controller = remember(window) {
        window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    }
    val originalBehavior = remember(controller) { controller?.systemBarsBehavior }
    var navigationVisibilityToRestore by remember(controller) { mutableStateOf<Boolean?>(null) }
    DisposableEffect(window, controller) {
        val originallyVisible = window?.decorView?.let(ViewCompat::getRootWindowInsets)
            ?.isVisible(WindowInsetsCompat.Type.statusBars()) ?: true
        onDispose {
            controller?.let {
                it.systemBarsBehavior = originalBehavior
                    ?: WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                if (originallyVisible) {
                    it.show(WindowInsetsCompat.Type.statusBars())
                } else {
                    it.hide(WindowInsetsCompat.Type.statusBars())
                }
                navigationVisibilityToRestore?.let { visible ->
                    if (visible) it.show(WindowInsetsCompat.Type.navigationBars())
                    else it.hide(WindowInsetsCompat.Type.navigationBars())
                }
            }
        }
    }
    fun hideNavigationBar() {
        controller?.let {
            if (navigationVisibilityToRestore == null) {
                navigationVisibilityToRestore = window?.decorView
                    ?.let(ViewCompat::getRootWindowInsets)
                    ?.isVisible(WindowInsetsCompat.Type.navigationBars()) ?: true
            }
            it.hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    fun restoreNavigationBar() {
        controller?.let {
            navigationVisibilityToRestore?.let { visible ->
                if (visible) it.show(WindowInsetsCompat.Type.navigationBars())
                else it.hide(WindowInsetsCompat.Type.navigationBars())
            }
            navigationVisibilityToRestore = null
        }
    }

    fun applyHiddenState(statusBarHidden: Boolean, navBarHidden: Boolean) {
        controller?.let {
            it.systemBarsBehavior = if (statusBarHidden || navBarHidden) {
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                originalBehavior ?: WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            }
            if (statusBarHidden) {
                if (navBarHidden) hideNavigationBar()
                it.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                it.show(WindowInsetsCompat.Type.statusBars())
                if (navBarHidden) hideNavigationBar() else restoreNavigationBar()
            }
        }
    }

    val windowFocused = WindowFocusState.focused
    LaunchedEffect(controller, hidden, navigationBarHidden, windowFocused) {
        if (windowFocused) applyHiddenState(hidden, navigationBarHidden)
    }

    val lifecycleOwner = activity as? LifecycleOwner
    DisposableEffect(lifecycleOwner, controller, hidden, navigationBarHidden) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> applyHiddenState(hidden, navigationBarHidden)
                else -> Unit
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
}
