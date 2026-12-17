package moe.megurine.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.LyricLine
import moe.megurine.music.ui.utils.rememberSetting
import moe.megurine.music.ui.utils.saveCoverOnLongPress
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AfterSalesPolicy
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec

private const val CoverFadeSpecMs = 320

private const val LyricContentDurationMs = 400
private const val LyricContentOverlapMs = 100
private const val LyricContentPhaseMs = (LyricContentDurationMs + LyricContentOverlapMs) / 2
private const val LyricContentEnterDelayMs = LyricContentDurationMs - LyricContentPhaseMs
private const val LyricContentMinScale = 0.92f

internal class ArtworkOverride(val bounds: Rect, val corner: Float)
private const val CoverPage = 0
private const val LyricPage = 1
private const val PagerSnapThreshold = 0.15f

@Composable
internal fun PlayerStage(
    state: HyperPlayerState,
    track: PlayerTrack,
    circular: Boolean,
    pageCorner: Dp,
    coverFraction: Float,
    coverScale: Float,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    lines: List<LyricLine>,
    currentIndex: Int,
    lyricsLoading: Boolean = false,
    showTranslation: Boolean,
    lyricCentered: Boolean,
    allowLyricSwitch: Boolean = true,
    lyricInset: Dp?,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
    contentInset: Dp = 0.dp,
    coverOffsetY: Dp = 0.dp,
    fixedCoverSize: Dp? = null,
    lyricBottomReserve: Dp = 0.dp,
    lyricViewportFrameHeight: Dp = 0.dp,
    lyricViewportTopInset: Dp = 0.dp,
    lyricViewportBottomInset: Dp = 0.dp,
    lyricViewportCenterOffset: Dp = 0.dp,
    lyricViewportImmersiveAlpha: State<Float>? = null,
    onPageProgress: (Float) -> Unit = {},
    coverFlipEnabled: Boolean = false,
    coverFlipDirection: Int = 1,
) {
    val stageModifier = if (lyricViewportFrameHeight > 0.dp) {
        modifier.layout { measurable, constraints ->
            val framePx = lyricViewportFrameHeight.roundToPx()
            val topPx = lyricViewportTopInset.roundToPx()
            val placeable = measurable.measure(
                Constraints.fixed(constraints.maxWidth, framePx),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(0, -topPx)
            }
        }
    } else {
        modifier
    }

    Box(
        modifier = stageModifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = state.sheet.contentDriftY(
                    state.sheet.progress.coerceIn(0f, 1f),
                )
            },
    ) {
        SwipeSwitchStage(
            state = state,
            track = track,
            circular = circular,
            pageCorner = pageCorner,
            coverFraction = coverFraction,
            coverScale = coverScale,
            showLyrics = showLyrics,
            onShowLyricsChange = onShowLyricsChange,
            lines = lines,
            currentIndex = currentIndex,
            lyricsLoading = lyricsLoading,
            showTranslation = showTranslation,
            lyricCentered = lyricCentered,
            allowLyricSwitch = allowLyricSwitch,
            lyricInset = lyricInset,
            modifier = Modifier.fillMaxSize(),
            alignment = alignment,
            contentInset = contentInset,
            coverOffsetY = coverOffsetY,
            fixedCoverSize = fixedCoverSize,
            lyricBottomReserve = lyricBottomReserve,
            lyricViewportFrameHeight = lyricViewportFrameHeight,
            lyricViewportTopInset = lyricViewportTopInset,
            lyricViewportBottomInset = lyricViewportBottomInset,
            lyricViewportCenterOffset = lyricViewportCenterOffset,
            lyricViewportImmersiveAlpha = lyricViewportImmersiveAlpha,
            onPageProgress = onPageProgress,
            coverFlipEnabled = coverFlipEnabled,
            coverFlipDirection = coverFlipDirection,
        )
    }
}

@Composable
private fun SwipeSwitchStage(
    state: HyperPlayerState,
    track: PlayerTrack,
    circular: Boolean,
    pageCorner: Dp,
    coverFraction: Float,
    coverScale: Float,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    lines: List<LyricLine>,
    currentIndex: Int,
    lyricsLoading: Boolean = false,
    showTranslation: Boolean,
    lyricCentered: Boolean,
    allowLyricSwitch: Boolean,
    lyricInset: Dp?,
    modifier: Modifier,
    alignment: Alignment,
    contentInset: Dp,
    coverOffsetY: Dp,
    fixedCoverSize: Dp? = null,
    lyricBottomReserve: Dp = 0.dp,
    lyricViewportFrameHeight: Dp = 0.dp,
    lyricViewportTopInset: Dp = 0.dp,
    lyricViewportBottomInset: Dp = 0.dp,
    lyricViewportCenterOffset: Dp = 0.dp,
    lyricViewportImmersiveAlpha: State<Float>? = null,
    onPageProgress: (Float) -> Unit,
    coverFlipEnabled: Boolean = false,
    coverFlipDirection: Int = 1,
) {
    val coverContentShift = (lyricViewportTopInset - lyricViewportBottomInset) / 2
    val pagerState = rememberPagerState(
        initialPage = if (showLyrics) LyricPage else CoverPage,
        pageCount = { if (allowLyricSwitch) 2 else 1 },
    )
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
        snapPositionalThreshold = PagerSnapThreshold,
    )

    LaunchedEffect(pagerState.settledPage) {
        val lyrics = pagerState.settledPage == LyricPage
        if (lyrics != showLyrics) onShowLyricsChange(lyrics)
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
            .collect { onPageProgress(it) }
    }

    LaunchedEffect(allowLyricSwitch) {
        if (!allowLyricSwitch && pagerState.currentPage != CoverPage) {
            pagerState.scrollToPage(CoverPage)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier.clipToBounds(),
        flingBehavior = flingBehavior,
        beyondViewportPageCount = 1,
        userScrollEnabled = track.hasSong && allowLyricSwitch,
        key = { it },
    ) { page ->
        if (page == CoverPage) {
            PlayerCoverLayer(
                state = state,
                track = track,
                circular = circular,
                pageCorner = pageCorner,
                coverFraction = coverFraction,
                coverScale = coverScale,
                contentInset = contentInset,
                alignment = alignment,
                offsetY = coverOffsetY,
                fixedSize = fixedCoverSize,
                contentShift = coverContentShift,
                onTap = null,
                flipEnabled = coverFlipEnabled,
                flipDirection = coverFlipDirection,
            )
        } else {
            PlayerLyricLayer(
                state = state,
                lines = lines,
                currentIndex = currentIndex,
                lyricsLoading = lyricsLoading,
                showTranslation = showTranslation,
                lyricCentered = lyricCentered,
                lyricInset = lyricInset,
                bottomReserve = lyricBottomReserve,
                viewportTopInset = lyricViewportTopInset,
                viewportBottomInset = lyricViewportBottomInset,
                viewportCenterOffset = lyricViewportCenterOffset,
                viewportImmersiveAlpha = lyricViewportImmersiveAlpha,
                onDismiss = null,
            )
        }
    }
}

@Composable
internal fun PlayerCoverLayer(
    state: HyperPlayerState,
    track: PlayerTrack,
    circular: Boolean,
    pageCorner: Dp,
    coverFraction: Float,
    coverScale: Float,
    contentInset: Dp,
    alignment: Alignment,
    offsetY: Dp = 0.dp,
    fixedSize: Dp? = null,
    contentShift: Dp = 0.dp,
    onTap: (() -> Unit)?,
    modifier: Modifier = Modifier,
    boundsOverride: (() -> ArtworkOverride?)? = null,

    pageDriftWeight: () -> Float = { 0f },

    pageFadeWeight: () -> Float = { 0f },
    flipEnabled: Boolean = false,
    flipDirection: Int = 1,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .offset(y = contentShift),
        contentAlignment = alignment,
    ) {
        val contentWidth = (maxWidth - contentInset * 2).coerceAtLeast(0.dp)

        val desiredOffset = offsetY.coerceAtLeast(0.dp)
        val maxSizeForOffset = (maxHeight - desiredOffset * 2).coerceAtLeast(0.dp)
        val coverSize = fixedSize ?: (minOf(contentWidth, maxHeight) * coverFraction)
            .coerceAtMost(maxSizeForOffset)
            .coerceAtLeast(0.dp)
        val appliedOffset = desiredOffset.coerceAtMost(((maxHeight - coverSize) / 2).coerceAtLeast(0.dp))
        val sheet = state.sheet
        val transform = LocalSheetTransform.current
        val sharedArtwork = LocalSharedArtwork.current

        val flyable = track.hasSong && track.coverUrl != null &&
            PlayerArtwork.peek(track.coverUrl) != null
        val density = LocalDensity.current
        val layoutRect = remember { mutableStateOf(Rect.Zero) }

        fun report(scale: Float) {
            val override = boundsOverride?.invoke()
            if (override != null) {
                if (sheet.pageArtworkBounds != override.bounds) {
                    sheet.pageArtworkBounds = override.bounds
                }
                if (abs(sheet.pageArtworkCorner - override.corner) > 0.15f) {
                    sheet.pageArtworkCorner = override.corner
                }
                return
            }
            val rect = layoutRect.value
            if (rect.width <= 0f || rect.height <= 0f) return
            val applied = scale.coerceIn(0.05f, 1f)
            val halfWidth = rect.width * applied / 2f
            val halfHeight = rect.height * applied / 2f
            val visible = Rect(
                rect.center.x - halfWidth,
                rect.center.y - halfHeight,
                rect.center.x + halfWidth,
                rect.center.y + halfHeight,
            )
            val previous = sheet.pageArtworkBounds
            if (abs(previous.left - visible.left) > 0.15f ||
                abs(previous.top - visible.top) > 0.15f ||
                abs(previous.width - visible.width) > 0.15f ||
                abs(previous.height - visible.height) > 0.15f
            ) {
                sheet.pageArtworkBounds = visible
            }
            val base = if (circular) rect.width / 2f else with(density) { pageCorner.toPx() }
            if (abs(sheet.pageArtworkCorner - base * applied) > 0.15f) {
                sheet.pageArtworkCorner = base * applied
            }
        }

        SideEffect { report(coverScale) }
        Box(
            modifier = Modifier
                .offset(y = appliedOffset)
                .size(coverSize)
                .graphicsLayer {
                    alpha = if (sharedArtwork) 0f else 1f
                    val p = sheet.progress.coerceIn(0f, 1f)
                    val fadeWeight = pageFadeWeight().coerceIn(0f, 1f)
                    if (fadeWeight > 0f) {
                        alpha *= lerpF(1f, easeOutCubic((p - 0.1f) / 0.5f), fadeWeight)
                    }
                    if (flyable) {
                        val yield = pageDriftWeight().coerceIn(0f, 1f)
                        translationY = -sheet.contentDriftY(p) * (1f - yield)
                    } else {
                        alpha *= easeOutCubic((p - 0.1f) / 0.5f)
                    }
                }

                .onGloballyPositioned { coords ->
                    val origin = coords.positionInRoot()
                    val scale = transform.scale.takeIf { it > 0.0001f } ?: 1f
                    layoutRect.value = Rect(
                        (origin.x - transform.origin.x) / scale,
                        (origin.y - transform.origin.y) / scale,
                        (origin.x - transform.origin.x) / scale + coords.size.width / scale,
                        (origin.y - transform.origin.y) / scale + coords.size.height / scale,
                    )
                    report(coverScale)
                }

                .graphicsLayer {
                    scaleX = coverScale
                    scaleY = coverScale
                }
                .then(
                    if (track.hasSong) {
                        Modifier
                    } else {
                        Modifier.background(
                            MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f)
                        )
                    }
                )
                .coverFrame(circular, pageCorner),
            contentAlignment = Alignment.Center,
        ) {
            CoverArt(
                track = track,
                pageCorner = pageCorner,
                circular = circular,
                flipEnabled = flipEnabled,
                flipDirection = flipDirection,
                onTap = onTap,
                onPickCover = state.onPickCover?.takeIf { state.canPickCover },
            )
        }
    }
}

@Composable
internal fun PlayerLyricLayer(
    state: HyperPlayerState,
    lines: List<LyricLine>,
    currentIndex: Int,
    lyricsLoading: Boolean = false,
    showTranslation: Boolean,
    lyricCentered: Boolean,
    lyricInset: Dp?,
    bottomReserve: Dp = 0.dp,
    viewportTopInset: Dp = 0.dp,
    viewportBottomInset: Dp = 0.dp,
    viewportCenterOffset: Dp = 0.dp,
    viewportImmersiveAlpha: State<Float>? = null,
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val hasLyrics = lines.isNotEmpty()
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = state.sheet.progress.coerceIn(0f, 1f)
                alpha = easeOutCubic((p - 0.1f) / 0.5f)
            },
    ) {
        if (hasLyrics) {
            AnimatedContent(
                targetState = lines,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val enter = tween<Float>(
                        LyricContentPhaseMs,
                        LyricContentEnterDelayMs,
                        easing = LinearOutSlowInEasing,
                    )
                    val exit = tween<Float>(LyricContentPhaseMs, easing = LinearEasing)
                    (fadeIn(enter) + scaleIn(enter, LyricContentMinScale)).togetherWith(
                        fadeOut(exit) + scaleOut(exit, LyricContentMinScale)
                    ).using(null)
                },
                contentAlignment = Alignment.Center,
                label = "playerLyricContent",
            ) { targetLines ->
                HyperLyricsView(
                    lines = targetLines,
                    currentIndex = currentIndex,
                    showTranslation = showTranslation,
                    centered = lyricCentered,
                    onSeek = { state.seekTo(it) },
                    modifier = Modifier.fillMaxSize(),
                    horizontalInset = lyricInset,
                    bottomReserve = bottomReserve,
                    viewportTopInset = viewportTopInset,
                    viewportBottomInset = viewportBottomInset,
                    viewportCenterOffset = viewportCenterOffset,
                    viewportImmersiveAlpha = viewportImmersiveAlpha,
                    onDismiss = onDismiss,
                )
            }
        } else {
            NoLyricsHint(onBack = onDismiss, loading = lyricsLoading)
        }
    }
}

@Composable
private fun CoverArt(
    track: PlayerTrack,
    pageCorner: Dp,
    circular: Boolean,
    flipEnabled: Boolean,
    flipDirection: Int,
    onTap: (() -> Unit)?,
    onPickCover: (() -> Unit)? = null,
) {
    val spin = circular && rememberSetting { it.coverRotate } && !rememberSetting { it.immersiveCover }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .saveCoverOnLongPress(
                url = track.coverUrl,
                name = track.title,
                onTap = onTap,
                onLongPress = onPickCover,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (track.hasSong) {
            FlippingCover(
                url = track.coverUrl,
                enabled = flipEnabled,

                spin = spin,
                direction = flipDirection,
                circular = circular,

                corner = pageCorner,
                contentDescription = track.title,
                maxSize = CoverSize.LARGE.decode,
                modifier = Modifier.fillMaxSize(),
                spinKey = track.coverKey,
            )
        }
    }
}

@Composable
private fun NoLyricsHint(onBack: (() -> Unit)? = null, loading: Boolean = false) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (onBack != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onBack,
                    )
                } else {
                    Modifier
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            imageVector = MiuixIcons.Symbol.AfterSalesPolicy.toImageVector(SymbolWeights.Demibold),
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            colorFilter = ColorFilter.tint(PlayerPagePalette.primary.copy(alpha = 0.42f)),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (loading) "加载歌词中..." else "没有歌词",
            color = PlayerPagePalette.secondary,
            fontSize = 17.sp,
        )
    }
}

internal val CoverRoundedCorner = 6.dp
internal val PlayPageCoverCorner = 14.dp
internal const val CoverSizeFraction = 0.92f
internal val CoverCircleCorner = 999.dp

@Composable
internal fun Modifier.coverFrame(circular: Boolean, corner: Dp = CoverRoundedCorner): Modifier {
    return if (circular) {
        clip(CircleShape)
    } else {
        squircleClip(corner)
    }
}
