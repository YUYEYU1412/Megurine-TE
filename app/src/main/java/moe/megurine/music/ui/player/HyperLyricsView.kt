package moe.megurine.music.ui.player
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.LyricLine
import moe.megurine.music.music.LyricWord
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.PlaybackController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs
import kotlin.math.roundToInt

private val LyricsInnerPadding = 8.dp

private val LyricsKeepAliveZone = 100.dp

private fun Modifier.lyricRetentionLayout(reservePx: () -> Int): Modifier = layout { measurable, constraints ->
    val keepAlive = reservePx().coerceAtLeast(0)
    val placeable = measurable.measure(
        constraints.copy(maxHeight = constraints.maxHeight + keepAlive * 2),
    )
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place(0, -keepAlive)
    }
}

private const val LyricEdgeFadeDp = 100f

internal fun Modifier.portraitLyricViewport(
    topInset: Dp,
    bottomInset: Dp,
    immersiveAlpha: State<Float>,
): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val top = topInset.toPx().coerceIn(0f, size.height)
        val bottom = (size.height - bottomInset.toPx()).coerceIn(top, size.height)
        val fade = LyricEdgeFadeDp.dp.toPx()
        fun edgeAlpha(y: Float, start: Float, end: Float, band: Float): Float {
            if (start == end || y < start || y > end) return 0f
            val enter = ((y - start) / band.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val exit = ((end - y) / band.coerceAtLeast(1f)).coerceIn(0f, 1f)
            return minOf(enter, exit)
        }
        val normalBand = minOf(fade, (bottom - top) / 2f)
        val fullBand = minOf(fade, size.height / 2f)
        val stops = listOf(
            0f, top, top + normalBand, bottom - normalBand, bottom,
            fullBand, size.height - fullBand, size.height,
        ).distinct().sorted()
        val alpha = immersiveAlpha.value
        val mask = Brush.verticalGradient(
            colorStops = stops.map { y ->
                val opacity = edgeAlpha(y, top, bottom, normalBand) * (1f - alpha) +
                    edgeAlpha(y, 0f, size.height, fullBand) * alpha
                y / size.height.coerceAtLeast(1f) to Color.Black.copy(alpha = opacity)
            }.toTypedArray(),
        )
        onDrawWithContent {
            drawContent()
            drawRect(brush = mask, blendMode = BlendMode.DstIn)
        }
    }

private fun Modifier.lyricViewportHitGuard(
    topInset: Dp,
    bottomInset: Dp,
    immersiveAlpha: State<Float>,
    allowed: MutableState<Boolean>,
): Modifier = pointerInput(topInset, bottomInset, immersiveAlpha) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val top = topInset.toPx()
        val bottom = (size.height - bottomInset.toPx()).coerceIn(top, size.height.toFloat())
        val alpha = immersiveAlpha.value.coerceIn(0f, 1f)
        val upper = top * (1f - alpha)
        val lower = size.height - (size.height - bottom) * (1f - alpha)
        allowed.value = down.position.y >= upper && down.position.y <= lower
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.all { !it.pressed }) break
        }
    }
}

private const val FOLLOW_RESUME_DELAY_MS = 5_000L
private const val LYRIC_RETURN_SCROLL_MS = 640
private const val LYRIC_RETURN_SCROLL_TIMEOUT_MS = 1_200L

private fun lyricLineRenderPositionMs(
    lineIndex: Int,
    displayedPositionMs: Float,
    outgoingSeekLineIndex: Int,
    outgoingSeekPositionMs: Float,
): Float = if (lineIndex == outgoingSeekLineIndex) outgoingSeekPositionMs else displayedPositionMs

private fun lyricOutgoingSeekCanClear(
    lineIndex: Int,
    outgoingSeekLineIndex: Int,
    currentLineIndex: Int,
    settledAlpha: Float,
): Boolean = lineIndex == outgoingSeekLineIndex &&
    currentLineIndex != lineIndex &&
    settledAlpha <= LyricRowRestingAlpha + 0.002f

@Composable
fun HyperLyricsView(
    lines: List<LyricLine>,
    currentIndex: Int,
    showTranslation: Boolean,
    centered: Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    horizontalInset: Dp? = null,
    bottomReserve: Dp = 0.dp,
    viewportTopInset: Dp = 0.dp,
    viewportBottomInset: Dp = 0.dp,
    viewportCenterOffset: Dp = 0.dp,
    viewportImmersiveAlpha: State<Float>? = null,
    onDismiss: (() -> Unit)? = null,
) {
    val settings by MusicLibrary.settings.collectAsState()
    val playback by PlaybackController.state.collectAsState()
    val isPlaying by remember { derivedStateOf { playback.isPlaying } }
    val songId by remember { derivedStateOf { playback.song?.id } }
    val pausedPositionMs by remember { derivedStateOf { playback.positionMs } }
    val baseFontSize = settings.lyricFontSize
    val showLyricRoman = settings.showLyricRoman
    val lyricRomanMode = settings.lyricRomanMode
    val lyricFontWeight = settings.lyricFontWeight

    val hasWordLyrics = remember(lines) { lines.any { it.words.isNotEmpty() } }
    val wordClock = remember(lines) { mutableFloatStateOf(0f) }
    var pendingSeekKey by remember(lines) { mutableIntStateOf(0) }
    var pendingSeekMs by remember(lines) { mutableStateOf(0L) }
    val latestPendingSeekKey = rememberUpdatedState(pendingSeekKey)
    val latestPendingSeekMs = rememberUpdatedState(pendingSeekMs)
    fun displayedWordPositionMs(): Float =
        if (latestPendingSeekKey.value > 0) latestPendingSeekMs.value.toFloat()
        else wordClock.floatValue

    LaunchedEffect(hasWordLyrics, isPlaying) {
        if (!hasWordLyrics || isPlaying) return@LaunchedEffect
        wordClock.floatValue = pausedPositionMs.toFloat()
    }
    LaunchedEffect(pendingSeekKey) {
        if (pendingSeekKey == 0) return@LaunchedEffect
        val target = pendingSeekMs
        snapshotFlow { PlaybackController.state.value.positionMs }
            .first { (it - target).let { d -> d in -250L..250L } }
        withFrameMillis { }
        pendingSeekKey = 0
    }
    LaunchedEffect(hasWordLyrics, isPlaying, songId) {
        if (!hasWordLyrics || !isPlaying) return@LaunchedEffect
        var lastFrame = 0L
        while (true) {
            withFrameMillis { frame ->
                val snapshot = PlaybackController.state.value
                if (!snapshot.isPlaying) {
                    wordClock.floatValue = snapshot.positionMs.toFloat()
                    lastFrame = frame
                    return@withFrameMillis
                }
                if (latestPendingSeekKey.value > 0) {
                    wordClock.floatValue = latestPendingSeekMs.value.toFloat()
                    lastFrame = frame
                    return@withFrameMillis
                }
                val speed = MusicLibrary.settings.value.playbackSpeed
                    .takeIf { it.isFinite() && it > 0f } ?: 1f
                val sampled = snapshot.positionMs + (SystemClock.elapsedRealtime() -
                    snapshot.positionUpdateElapsedRealtimeMs).coerceIn(0L, 1_200L) * speed
                val frameAdvance = frame - lastFrame
                val clock = wordClock.floatValue
                wordClock.floatValue = if (lastFrame == 0L || frameAdvance > 250L) {
                    sampled
                } else {
                    maxOf(
                        sampled,
                        clock + frameAdvance.coerceIn(0L, 80L) * speed,
                    )
                }
                lastFrame = frame
            }
        }
    }
    // Recreate the list state for a new lyrics set so a track switch starts
    // directly at the first current line instead of composing at the previous
    // song's scroll offset and then scrolling again.
    val listState = remember(lines) {
        LazyListState(
            firstVisibleItemIndex = currentIndex.coerceIn(0, lines.lastIndex.coerceAtLeast(0)),
        )
    }

    val motion = remember(lines) { LyricRowMotion() }
    val translationMotion = remember(lines) { LyricTranslationMotion(showTranslation) }
    LaunchedEffect(lines, showTranslation) {
        if (lines.any { it.translation.isNotBlank() || it.roman.isNotBlank() }) {
            translationMotion.transitionTo(showTranslation)
        }
    }

    var isUserBrowsing by remember(lines) { mutableStateOf(false) }
    var positioned by remember(lines) { mutableStateOf(false) }
    var followResumeKey by remember(lines) { mutableStateOf(0) }

    var lastFocusIndex by remember(lines) { mutableIntStateOf(currentIndex) }

    var outgoingSeekPositions by remember(lines) { mutableStateOf(emptyMap<Int, Float>()) }

    var retainedTravelPx by remember(lines) { mutableFloatStateOf(0f) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val keepAliveZonePx = with(density) { LyricsKeepAliveZone.roundToPx() }

    val revealAlpha = remember(lines) { Animatable(0f) }
    LaunchedEffect(lines) {
        revealAlpha.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
    }
    val browsingState = rememberUpdatedState(isUserBrowsing)
    val scrollInCode = remember { mutableStateOf(false) }
    val isManualScrolling by remember {
        derivedStateOf { listState.isScrollInProgress && !scrollInCode.value }
    }

    val lifecycleOwner = LocalContext.current as? androidx.lifecycle.LifecycleOwner
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
    var appliedResumeTick by remember { mutableIntStateOf(0) }

    val browsingModifier = Modifier.pointerInput(lines) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            var movement = Offset.Zero
            var browsingStarted = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.changedToUpIgnoreConsumed()) break
                movement += change.position - change.previousPosition
                if (!browsingStarted) {
                    if (abs(movement.x) > viewConfiguration.touchSlop &&
                        abs(movement.x) >= abs(movement.y)
                    ) break
                    if (abs(movement.y) > viewConfiguration.touchSlop &&
                        abs(movement.y) > abs(movement.x)
                    ) {
                        browsingStarted = true
                        isUserBrowsing = true
                    }
                }
            }
        }
    }

    LaunchedEffect(isManualScrolling, isUserBrowsing, isPlaying) {
        if (!isPlaying || isManualScrolling || !isUserBrowsing) return@LaunchedEffect
        delay(FOLLOW_RESUME_DELAY_MS)
        if (!isManualScrolling && isUserBrowsing) {
            isUserBrowsing = false
            followResumeKey++
        }
    }

    LaunchedEffect(currentIndex, lines, followResumeKey, resumeTick) {
        if (currentIndex !in lines.indices || viewportHeightPx == 0) return@LaunchedEffect
        val instantReanchor = resumeTick != appliedResumeTick
        appliedResumeTick = resumeTick
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        if (isManualScrolling) {
            snapshotFlow { isManualScrolling }.first { !it }
        }
        if (browsingState.value && !instantReanchor) {
            val consumed = listState.dispatchRawDelta(-motion.offset(lastFocusIndex))
            motion.absorbScroll(consumed)
            retainedTravelPx = maxOf(
                retainedTravelPx,
                motion.retainedTravel(LYRIC_CENTERING_BASE_STIFFNESS),
            )
            positioned = true
            return@LaunchedEffect
        }

        var animateCentering = false
        var centeringSpringStiffness = LYRIC_CENTERING_BASE_STIFFNESS
        var visibleRowOrder = emptyList<Int>()
        var placementCommitted = false

        if (instantReanchor) {
            retainedTravelPx = 0f
            isUserBrowsing = false
            if (positioned && revealAlpha.value < 1f) revealAlpha.snapTo(1f)
        } else if (listState.layoutInfo.visibleItemsInfo.none { it.index == currentIndex }) {
            scrollInCode.value = true
            try {
                withTimeoutOrNull(LYRIC_RETURN_SCROLL_TIMEOUT_MS) {
                    listState.animateScrollToItem(currentIndex.coerceAtMost(lines.lastIndex))
                    val info = listState.layoutInfo
                    val item = info.visibleItemsInfo.firstOrNull { it.index == currentIndex }
                    if (item != null) {
                        val d = item.offset + item.size / 2f -
                            (info.viewportStartOffset + info.viewportEndOffset) / 2f
                        if (abs(d) > 0.5f) {
                            listState.animateScrollBy(
                                d,
                                tween(LYRIC_RETURN_SCROLL_MS, easing = FastOutSlowInEasing),
                            )
                        }
                    }
                }
            } finally {
                scrollInCode.value = false
            }
        }
        try {
            scrollInCode.value = true

            val layoutInfo = listState.layoutInfo
            val targetItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == currentIndex }
            animateCentering = positioned && !instantReanchor
            val gapMs = lines.getOrNull(currentIndex + 1)?.timeMs?.minus(lines[currentIndex].timeMs)
            centeringSpringStiffness = lyricCenteringSpringStiffness(gapMs)
            val estimatedItemSize = layoutInfo.visibleItemsInfo
                .map { it.size }
                .average()
                .takeIf { !it.isNaN() }
                ?.roundToInt()
                ?: with(density) { 64.dp.roundToPx() }
            val itemSize = targetItem?.size ?: estimatedItemSize
            val anchor = itemSize / 2f
            val measuredScrollDelta = targetItem?.let { visibleTarget ->
                lyricCenterScrollDelta(
                    itemOffset = visibleTarget.offset,
                    anchorFromItemTopPx = anchor,
                    viewportStartOffset = layoutInfo.viewportStartOffset,
                    viewportEndOffset = layoutInfo.viewportEndOffset,
                )
            }
            val offscreenCenteringTravelPx = lyricOffscreenTranslationDistance(
                viewportStartOffset = 0,
                viewportEndOffset = viewportHeightPx + keepAliveZonePx * 2,
                itemSize = itemSize,
            )
            val previousTranslation = motion.offset(currentIndex)
            val requestedTranslation = if (animateCentering) {
                val translationStart = lyricProgrammaticTranslationStart(
                    currentTranslationY = previousTranslation,
                    measuredScrollDelta = measuredScrollDelta,
                    targetRenderIndex = currentIndex,
                    previousRenderIndex = lastFocusIndex,
                    offscreenTravelPx = offscreenCenteringTravelPx,
                )

                retainedTravelPx = maxOf(
                    retainedTravelPx,
                    motion.retainedTravel(centeringSpringStiffness) +
                        abs(translationStart - previousTranslation),
                    lyricRetainedTravelPx(
                        translationStartPx = translationStart,
                        velocityPxPerSecond = motion.velocity(currentIndex),
                        stiffness = centeringSpringStiffness,
                    ),
                )
                translationStart
            } else {
                retainedTravelPx = 0f
                0f
            }
            val reservePx = keepAliveZonePx + retainedTravelPx.roundToInt()

            withTimeoutOrNull(1_000L) {
                snapshotFlow { listState.layoutInfo }.first { measured ->
                    lyricRetentionIsMeasured(
                        viewportHeightPx = viewportHeightPx,
                        reservePx = reservePx,
                        measuredHeightPx = measured.viewportSize.height,
                        beforePaddingPx = measured.beforeContentPadding,
                        afterPaddingPx = measured.afterContentPadding,
                    )
                }
            }

            val readyLayout = listState.layoutInfo
            val readyTarget = readyLayout.visibleItemsInfo.firstOrNull { it.index == currentIndex }
            val previousVisualOffsets = readyLayout.visibleItemsInfo.associate { item ->
                item.index to item.offset + motion.offset(item.index)
            }
            val viewportStart = readyLayout.viewportStartOffset + reservePx
            visibleRowOrder = lyricVisibleRowOrder(
                rows = readyLayout.visibleItemsInfo.map { item ->
                    LyricVisualRow(
                        index = item.index,
                        top = previousVisualOffsets.getValue(item.index),
                        height = item.size,
                    )
                },
                viewportStart = viewportStart.toFloat(),
                viewportEnd = viewportStart + viewportHeightPx.toFloat(),
            )
            val placementTranslation = motion.offset(currentIndex)
            val placementVelocity = motion.velocity(currentIndex)

            listState.scrollToItem(
                index = currentIndex,
                scrollOffset = lyricTargetScrollOffset(
                    anchorFromItemTopPx = anchor,
                    viewportStartOffset = readyLayout.viewportStartOffset,
                    viewportEndOffset = readyLayout.viewportEndOffset,
                ),
            )

            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == currentIndex }?.let { centeredItem ->
                val centeredLayoutInfo = listState.layoutInfo
                val correction = lyricCenterScrollDelta(
                    itemOffset = centeredItem.offset,
                    anchorFromItemTopPx = centeredItem.size / 2f,
                    viewportStartOffset = centeredLayoutInfo.viewportStartOffset,
                    viewportEndOffset = centeredLayoutInfo.viewportEndOffset,
                )
                if (abs(correction) > 0.5f) {
                    listState.scrollToItem(
                        index = currentIndex,
                        scrollOffset = lyricTargetScrollOffset(
                            anchorFromItemTopPx = centeredItem.size / 2f,
                            viewportStartOffset = centeredLayoutInfo.viewportStartOffset,
                            viewportEndOffset = centeredLayoutInfo.viewportEndOffset,
                        ),
                    )
                }
            }
            val placedOffsets = listState.layoutInfo.visibleItemsInfo
                .associate { item -> item.index to item.offset }
            motion.place(
                previousVisualOffsets = previousVisualOffsets,
                placedOffsets = placedOffsets,
                fallbackTranslation = lyricActualPlacementTranslation(
                    previousTranslationPx = placementTranslation,
                    previousTargetOffsetPx = readyTarget?.offset,
                    placedTargetOffsetPx = placedOffsets[currentIndex],
                    offscreenTranslationPx = requestedTranslation,
                ),
                fallbackVelocity = placementVelocity,
                animate = animateCentering,
            )
            placementCommitted = true
        } finally {
            scrollInCode.value = false
        }
        if (!placementCommitted) return@LaunchedEffect
        positioned = true
        lastFocusIndex = currentIndex
        if (animateCentering) {
            motion.settle(centeringSpringStiffness, visibleRowOrder, cascade = true)
            retainedTravelPx = 0f
        }
    }

    val blurEnabled = isPlaying && settings.advancedMaterial && !isUserBrowsing

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewportHeightPx = it.height }
            .then(browsingModifier),
    ) {
        val listContentPadding = remember(
            density,
            horizontalInset,
            centered,
            maxWidth,
        ) {
            val sideInset = horizontalInset
                ?: if (centered) LyricsInnerPadding else maxWidth * (1f - CoverSizeFraction) / 2f
            object : PaddingValues {
                override fun calculateLeftPadding(layoutDirection: LayoutDirection) = sideInset
                override fun calculateRightPadding(layoutDirection: LayoutDirection) = sideInset
                override fun calculateTopPadding() = verticalPadding()
                override fun calculateBottomPadding() = verticalPadding()

                private fun verticalPadding() = with(density) {
                    (viewportHeightPx / 2f + keepAliveZonePx + retainedTravelPx.roundToInt()).toDp()
                }
            }
        }

        if (lines.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "暂无歌词",
                    color = PlayerPagePalette.primary.copy(alpha = 0.6f),
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val centerOffsetPx = with(density) { viewportCenterOffset.toPx() }
            val fallbackImmersive = remember { mutableFloatStateOf(0f) }
            val immersiveAlpha = viewportImmersiveAlpha ?: fallbackImmersive
            val viewportTapAllowed = remember { mutableStateOf(true) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = revealAlpha.value }
                    .then(
                        Modifier.portraitLyricViewport(
                            topInset = viewportTopInset,
                            bottomInset = viewportBottomInset,
                            immersiveAlpha = immersiveAlpha,
                        ),
                    )
                    .lyricViewportHitGuard(
                        topInset = viewportTopInset,
                        bottomInset = viewportBottomInset,
                        immersiveAlpha = immersiveAlpha,
                        allowed = viewportTapAllowed,
                    ),
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = centerOffsetPx * (1f - immersiveAlpha.value)
                    }
                    .lyricRetentionLayout { keepAliveZonePx + retainedTravelPx.roundToInt() },
                contentPadding = listContentPadding,
                horizontalAlignment = if (centered) {
                    Alignment.CenterHorizontally
                } else {
                    Alignment.Start
                },
            ) {
                items(lines.size, key = { i -> "${lines[i].timeMs}_$i" }) { i ->
                    val preservesOutgoingSeekProgress = i != currentIndex && i in outgoingSeekPositions
                    LyricRow(
                        line = lines[i],
                        distance = abs(i - currentIndex),
                        isCurrent = i == currentIndex,
                        translationMotion = translationMotion,
                        centered = centered,
                        baseFontSize = baseFontSize,
                        lyricFontWeight = lyricFontWeight,
                        showLyricRoman = showLyricRoman,
                        lyricRomanMode = lyricRomanMode,
                        blurEnabled = blurEnabled,
                        trackAlphaSettle = preservesOutgoingSeekProgress,
                        shift = { motion.offset(i) },
                        wordByWord = hasWordLyrics,
                        wordPosition = {
                            lyricLineRenderPositionMs(
                                lineIndex = i,
                                displayedPositionMs = displayedWordPositionMs(),
                                outgoingSeekLineIndex = if (preservesOutgoingSeekProgress) i else -1,
                                outgoingSeekPositionMs = outgoingSeekPositions[i] ?: 0f,
                            )
                        },
                        seekEnabled = { viewportTapAllowed.value },
                        onSeek = { time ->
                            val leavingTime = displayedWordPositionMs()
                            outgoingSeekPositions = (outgoingSeekPositions +
                                (currentIndex to leavingTime)) - i
                            isUserBrowsing = false
                            pendingSeekMs = time
                            pendingSeekKey += 1
                            wordClock.floatValue = time.toFloat()
                            onSeek(time)
                        },
                        onAlphaSettled = { settledAlpha ->
                            if (
                                lyricOutgoingSeekCanClear(
                                    lineIndex = i,
                                    outgoingSeekLineIndex = if (i in outgoingSeekPositions) i else -1,
                                    currentLineIndex = currentIndex,
                                    settledAlpha = settledAlpha,
                                )
                            ) {
                                outgoingSeekPositions = outgoingSeekPositions - i
                            }
                        },
                        onDismiss = onDismiss,
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun LyricRow(
    line: LyricLine,
    distance: Int,
    isCurrent: Boolean,
    translationMotion: LyricTranslationMotion,
    centered: Boolean,
    baseFontSize: Float,
    lyricFontWeight: Int,
    showLyricRoman: Boolean,
    lyricRomanMode: String,
    blurEnabled: Boolean,
    trackAlphaSettle: Boolean,
    shift: () -> Float,
    wordByWord: Boolean,
    wordPosition: () -> Float,
    seekEnabled: () -> Boolean,
    onSeek: (Long) -> Unit,
    onAlphaSettled: (Float) -> Unit,
    onDismiss: (() -> Unit)?,
) {
    val hasRoman = showLyricRoman && line.roman.isNotBlank()
    val romanParallel = hasRoman && lyricRomanMode == "parallel"
    val secondary = if (hasRoman && !romanParallel) {
        line.roman
    } else {
        line.translation
    }
    val romanAbove = if (romanParallel) line.roman else ""
    val hasRomanAbove = romanAbove.isNotBlank() && line.text.isNotBlank()
    val hasSecondary = secondary.isNotBlank() && line.text.isNotBlank()
    val secondaryExpansion = if (hasSecondary) translationMotion.expansion.value else 0f
    val secondaryOpacity = if (hasSecondary) translationMotion.opacity.value else 0f
    val romanExpansion = if (hasRomanAbove) translationMotion.expansion.value else 0f
    val romanOpacity = if (hasRomanAbove) translationMotion.opacity.value else 0f
    val lyricFontScale = baseFontSize / LYRIC_PRIMARY_FONT_SIZE_SP

    val targetAlpha = if (isCurrent) 1f else when (distance) {
        1 -> LyricRowRestingAlpha
        2 -> 0.44f
        else -> 0.30f
    }
    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = 240, easing = LinearOutSlowInEasing),
        label = "lyricRowAlpha",
    )
    LaunchedEffect(targetAlpha, trackAlphaSettle) {
        if (!trackAlphaSettle) return@LaunchedEffect
        snapshotFlow { alpha }.first { abs(it - targetAlpha) < 0.002f }
        onAlphaSettled(targetAlpha)
    }
    val blurDp by animateDpAsState(
        targetValue = if (!blurEnabled || isCurrent) {
            0.dp
        } else {
            (distance * 1.6f).coerceAtMost(5.5f).dp
        },
        animationSpec = tween(durationMillis = 300, easing = LinearOutSlowInEasing),
        label = "lyricRowBlur",
    )

    val fontSize = baseFontSize.sp
    val translationSize = (baseFontSize * 0.81f).sp
    val mainLineHeight = (baseFontSize * 1.43f).sp
    val translationLineHeight = (baseFontSize * 1.14f).sp
    val baseWeight = lyricFontWeight
    val fontWeight = FontWeight(baseWeight)
    val translationWeight = FontWeight((baseWeight - 100).coerceAtLeast(300))

    val alignFraction = animateFloatAsState(
        targetValue = if (centered) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "lyricAlignFraction",
    )
    var mainLayout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
    var secondaryLayout by remember(secondary) { mutableStateOf<TextLayoutResult?>(null) }
    var romanLayout by remember(romanAbove) { mutableStateOf<TextLayoutResult?>(null) }
    val density = LocalDensity.current
    val secondaryGapPx = with(density) { LYRIC_TRANSLATION_GAP_DP.dp.roundToPx() }
    val blurRadiusPx = with(density) { blurDp.toPx() }
    val glyphOutsetPx = lyricGlyphOutsetPx(with(density) { fontSize.toPx() } * 1.43f)
    val glyphOutset = with(density) { glyphOutsetPx.toDp() }
    val blurOutset = with(density) { (blurRadiusPx * 3f).toDp() }
    val secondaryFullPx = (
        secondaryLayout?.size?.height?.toFloat()
            ?: with(density) { translationLineHeight.toPx() }
        ) + secondaryGapPx
    val romanAboveFullPx = if (hasRomanAbove) {
        with(density) { translationLineHeight.toPx() } + secondaryGapPx
    } else {
        0f
    }

    val rowLayerOutsets = LayerOutsets(
        left = glyphOutset + blurOutset,
        top = with(density) { (glyphOutsetPx + romanAboveFullPx).toDp() } + blurOutset,
        right = glyphOutset + blurOutset,
        bottom = with(density) { (glyphOutsetPx + secondaryFullPx).toDp() } + blurOutset,
    )

    val liftStrength = if (isCurrent) {
        1f
    } else {
        ((alpha - LyricRowRestingAlpha) / (1f - LyricRowRestingAlpha)).coerceIn(0f, 1f)
    }
    val drawsWords = wordByWord && line.words.isNotEmpty() && mainLayout != null &&
        (isCurrent || alpha > LyricRowRestingAlpha + 0.002f)
    val drawsRomanWords = drawsWords && hasRomanAbove && line.romanWords.isNotEmpty() &&
        romanLayout != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = shift()
                compositingStrategy = if (blurRadiusPx > 0f) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
                renderEffect = if (blurRadiusPx > 0f) {
                    BlurEffect(blurRadiusPx, blurRadiusPx, TileMode.Clamp)
                } else {
                    null
                }
                outsets = rowLayerOutsets
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!seekEnabled()) return@clickable
                if (isCurrent) onDismiss?.invoke() else onSeek(line.timeMs)
            }
            .padding(vertical = lyricTranslationPaddingDp(secondaryExpansion, lyricFontScale).dp),
    ) {
        if (hasRomanAbove) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(minHeight = 0))
                        val height = ((placeable.height + secondaryGapPx) * romanExpansion)
                            .roundToInt()
                        layout(placeable.width, height.coerceIn(0, constraints.maxHeight)) {
                            placeable.place(0, 0)
                        }
                    }
                    .clipToBounds()
                    .graphicsLayer {
                        this.alpha = romanOpacity
                        outsets = LayerOutsets(
                            left = 0.dp,
                            top = with(density) {
                                (translationLineHeight.toPx() + secondaryGapPx) *
                                    (1f - romanExpansion.coerceIn(0f, 1f))
                            }.toDp(),
                            right = 0.dp,
                            bottom = 0.dp,
                        )
                    },
            ) {
                Text(
                    text = romanAbove,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animatedTextAlignment(romanLayout, alignFraction)
                        .graphicsLayer { this.alpha = if (drawsRomanWords) 0f else 1f }
                        .then(
                            if (romanOpacity == 0f) {
                                Modifier.clearAndSetSemantics { }
                            } else {
                                Modifier
                            },
                        ),
                    color = PlayerPagePalette.primary.copy(alpha = alpha * 0.78f),
                    fontSize = translationSize,
                    fontWeight = translationWeight,
                    textAlign = TextAlign.Start,
                    lineHeight = translationLineHeight,
                    onTextLayout = { romanLayout = it },
                )
                if (drawsRomanWords && romanLayout != null) {
                    WordRevealCanvas(
                        layout = romanLayout,
                        words = line.romanWords,
                        position = wordPosition,
                        color = PlayerPagePalette.primary,
                        rowAlpha = alpha * 0.78f,
                        focused = isCurrent,
                        liftStrength = liftStrength,
                        alignFraction = alignFraction,
                        fontSizePx = with(density) { translationSize.toPx() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (line.text.isNotBlank()) {
            if (drawsWords) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = line.text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { this.alpha = 0f },
                        color = PlayerPagePalette.primary,
                        fontSize = fontSize,
                        fontWeight = fontWeight,
                        textAlign = TextAlign.Start,
                        lineHeight = mainLineHeight,
                        onTextLayout = { mainLayout = it },
                    )
                    WordRevealCanvas(
                        layout = mainLayout,
                        words = line.words,
                        position = wordPosition,
                        color = PlayerPagePalette.primary,
                        rowAlpha = alpha,
                        focused = isCurrent,
                        liftStrength = liftStrength,
                        alignFraction = alignFraction,
                        fontSizePx = with(LocalDensity.current) { fontSize.toPx() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                Text(
                    text = line.text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animatedTextAlignment(mainLayout, alignFraction),
                    color = PlayerPagePalette.primary.copy(alpha = alpha),
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    textAlign = TextAlign.Start,
                    lineHeight = mainLineHeight,
                    onTextLayout = { mainLayout = it },
                )
            }
        } else {
            Spacer(Modifier.height(10.dp))
        }
        if (hasSecondary) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints.copy(minHeight = 0))
                            val height = ((placeable.height + secondaryGapPx) * secondaryExpansion)
                                .roundToInt()
                            layout(placeable.width, height.coerceIn(0, constraints.maxHeight)) {
                                placeable.place(0, secondaryGapPx)
                            }
                        }
                        .animatedTextAlignment(secondaryLayout, alignFraction)
                        .graphicsLayer {
                            this.alpha = secondaryOpacity

                            outsets = LayerOutsets(
                                left = 0.dp,
                                top = 0.dp,
                                right = 0.dp,
                                bottom = with(density) {
                                    (secondaryFullPx * (1f - secondaryExpansion.coerceIn(0f, 1f))).toDp()
                                },
                            )
                        }
                        .then(
                            if (secondaryOpacity == 0f) {
                                Modifier.clearAndSetSemantics { }
                            } else {
                                Modifier
                            },
                        ),
                    color = PlayerPagePalette.primary.copy(alpha = alpha * 0.78f),
                    fontSize = translationSize,
                    fontWeight = translationWeight,
                    textAlign = TextAlign.Start,
                    lineHeight = translationLineHeight,
                    onTextLayout = { secondaryLayout = it },
                )
            }
        }
    }
}

private const val LyricFloatMaxOffsetPx = 4f

private fun lyricGlyphOutsetPx(textHeightPx: Float): Float =
    maxOf(
        textHeightPx * 0.72f,
        textHeightPx * 0.12f + 12f * 3f * 1.12f + LyricFloatMaxOffsetPx,
    )

private const val LyricInactiveAlpha = 0.55f

private const val LyricRowRestingAlpha = 0.58f

private data class WordSpan(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val startX: Float,
    val endX: Float,
) {
    fun xAt(positionMs: Float): Float {
        if (endTimeMs <= startTimeMs) return if (positionMs >= startTimeMs) endX else startX
        val p = ((positionMs - startTimeMs) / (endTimeMs - startTimeMs).toFloat()).coerceIn(0f, 1f)
        return startX + (endX - startX) * p
    }
}

private data class WordGlyph(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val wordStartMs: Long,
    val wordEndMs: Long,
    val charIndex: Int,
    val charCount: Int,
    val scaleEnabled: Boolean,
    val pulseAmplitude: Float,
)

private class WordLine(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    val spans: List<WordSpan>,
    val glyphs: List<WordGlyph>,
) {
    fun distanceAt(positionMs: Float): Float {
        if (spans.isEmpty()) return left
        if (positionMs <= spans.first().startTimeMs) return spans.first().startX
        if (positionMs >= spans.last().endTimeMs) return spans.last().endX
        var low = 0
        var high = spans.lastIndex
        while (low <= high) {
            val middle = (low + high) ushr 1
            val span = spans[middle]
            when {
                positionMs < span.startTimeMs -> high = middle - 1
                positionMs >= span.endTimeMs -> low = middle + 1
                else -> return span.xAt(positionMs)
            }
        }
        return spans[low.coerceIn(0, spans.lastIndex)].startX
    }
}

private class WordRaster(val image: ImageBitmap, val padding: Int) {
    fun slice(left: Float, top: Float, right: Float, bottom: Float): LyricRasterSlice? {
        val start = (left + padding).roundToInt().coerceIn(0, image.width)
        val end = (right + padding).roundToInt().coerceIn(start, image.width)
        val sliceTop = (top + padding).roundToInt().coerceIn(0, image.height)
        val sliceBottom = (bottom + padding).roundToInt().coerceIn(sliceTop, image.height)
        if (end <= start || sliceBottom <= sliceTop) return null
        return LyricRasterSlice(IntOffset(start, sliceTop), IntSize(end - start, sliceBottom - sliceTop))
    }

    fun draw(scope: DrawScope, x: Float, y: Float, slice: LyricRasterSlice, alpha: Float) {
        with(scope) {
            translate(x, y) {
                drawImage(
                    image = image,
                    srcOffset = slice.offset,
                    srcSize = slice.size,
                    dstSize = slice.size,
                    alpha = alpha,
                    filterQuality = FilterQuality.Low,
                )
            }
        }
    }
}

private data class LyricRasterSlice(val offset: IntOffset, val size: IntSize)

private fun prepareWordRaster(
    layout: TextLayoutResult,
    color: Color,
    density: Density,
    layoutDirection: LayoutDirection,
): WordRaster? {
    val lineHeight = (0 until layout.lineCount).maxOfOrNull {
        layout.getLineBottom(it) - layout.getLineTop(it)
    } ?: layout.size.height.toFloat()
    val padding = ceil(lineHeight * 0.12f + 2f).toInt()
    val width = layout.size.width + padding * 2
    val height = layout.size.height + padding * 2
    if (width <= 0 || height <= 0 || width > 4096 || height > 4096) return null
    val image = ImageBitmap(width, height)
    CanvasDrawScope().draw(density, layoutDirection, GraphicsCanvas(image), Size(width.toFloat(), height.toFloat())) {
        drawText(layout, color = color, topLeft = Offset(padding.toFloat(), padding.toFloat()), shadow = Shadow.None)
    }
    return WordRaster(image, padding)
}

private fun prepareWordLines(layout: TextLayoutResult, words: List<LyricWord>): List<WordLine> {
    if (words.isEmpty() || layout.lineCount == 0) return emptyList()
    val lineCount = layout.lineCount
    val textLength = layout.getLineEnd(lineCount - 1, visibleEnd = true).coerceAtLeast(0)
    if (textLength <= 0) return emptyList()

    val wordOfChar = IntArray(textLength) { -1 }
    val indexInWord = IntArray(textLength)
    var cursor = 0
    words.forEachIndexed { index, word ->
        val count = word.text.length + if (word.hasTrailingSpace) 1 else 0
        for (offset in 0 until count) {
            val at = cursor + offset
            if (at in 0 until textLength) {
                wordOfChar[at] = index
                indexInWord[at] = offset
            }
        }
        cursor += count
    }

    val scaleByWord = BooleanArray(words.size)
    words.forEachIndexed { index, word ->
        val duration = word.endTimeMs - word.startTimeMs
        scaleByWord[index] = duration >= 1_000L && lyricWordIsAnimated(
            word.text,
            duration,
            word.text.length.coerceAtLeast(1),
        )
    }

    val lineTops = FloatArray(lineCount) { layout.getLineTop(it) }
    val lineBottoms = FloatArray(lineCount) { layout.getLineBottom(it) }
    val glyphsByLine = Array(lineCount) { ArrayList<WordGlyph>() }
    val spansByLine = Array(lineCount) { ArrayList<WordSpan>() }

    for (index in 0 until textLength) {
        val line = layout.getLineForOffset(index)
        val visibleEnd = layout.getLineEnd(line, visibleEnd = true)
        val left = layout.getHorizontalPosition(index, true)
        val lineRight = layout.getLineRight(line)
        val nextOnSameLine = index + 1 <= visibleEnd && layout.getLineForOffset(index + 1) == line
        val right = if (nextOnSameLine) {
            layout.getHorizontalPosition(index + 1, true).takeIf { it > left } ?: lineRight
        } else {
            lineRight
        }
        if (right <= left) continue

        val wordIndex = wordOfChar[index]
        val word = words.getOrNull(wordIndex)
        val charInWord = if (word != null) indexInWord[index] else 0
        val charCount = if (word != null) {
            (word.text.length + if (word.hasTrailingSpace) 1 else 0).coerceAtLeast(1)
        } else {
            1
        }
        val startTime: Long
        val endTime: Long
        if (word != null) {
            val duration = (word.endTimeMs - word.startTimeMs).coerceAtLeast(0L)
            startTime = word.startTimeMs + duration * charInWord / charCount
            endTime = word.startTimeMs + duration * (charInWord + 1) / charCount
        } else {
            startTime = 0L
            endTime = 0L
        }
        val wordDuration = if (word != null) {
            (word.endTimeMs - word.startTimeMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val scaleEnabled = wordIndex >= 0 && scaleByWord[wordIndex]
        glyphsByLine[line] += WordGlyph(
            left = left,
            right = right,
            top = lineTops[line],
            bottom = lineBottoms[line],
            startTimeMs = startTime,
            endTimeMs = endTime,
            wordStartMs = word?.startTimeMs ?: 0L,
            wordEndMs = word?.endTimeMs ?: 0L,
            charIndex = charInWord,
            charCount = charCount,
            scaleEnabled = scaleEnabled,
            pulseAmplitude = if (scaleEnabled) 0.06f + 0.06f * lyricPulseIntensity(wordDuration) else 0f,
        )
        spansByLine[line] += WordSpan(startTime, endTime, left, right)
    }

    return (0 until lineCount).mapNotNull { line ->
        val glyphs = glyphsByLine[line]
        val spans = spansByLine[line]
        if (glyphs.isEmpty() || spans.isEmpty()) return@mapNotNull null
        WordLine(
            left = glyphs.minOf { it.left },
            right = glyphs.maxOf { it.right },
            top = lineTops[line],
            bottom = lineBottoms[line],
            spans = spans,
            glyphs = glyphs,
        )
    }
}

private fun lyricWordIsAnimated(text: String, durationMs: Long, charCount: Int): Boolean {
    if (durationMs < 1_000L) return false
    val visible = text.filterNot { it.isWhitespace() || it.code.isPunctuationCode() }
    if (visible.isEmpty()) return false
    val cjk = visible.all {
        it.code in 0x3400..0x4DBF || it.code in 0x4E00..0x9FFF ||
            it.code in 0xF900..0xFAFF || it.code in 0x20000..0x323AF
    }
    return cjk || durationMs.toDouble() / charCount.coerceAtLeast(1) > 200.0
}

private fun Int.isPunctuationCode(): Boolean = when (Character.getType(this)) {
    Character.CONNECTOR_PUNCTUATION.toInt(), Character.DASH_PUNCTUATION.toInt(),
    Character.START_PUNCTUATION.toInt(), Character.END_PUNCTUATION.toInt(),
    Character.INITIAL_QUOTE_PUNCTUATION.toInt(), Character.FINAL_QUOTE_PUNCTUATION.toInt(),
    Character.OTHER_PUNCTUATION.toInt() -> true
    else -> false
}

@Composable
private fun WordRevealCanvas(
    layout: TextLayoutResult?,
    words: List<LyricWord>,
    position: () -> Float,
    color: Color,
    rowAlpha: Float,
    focused: Boolean,
    liftStrength: Float,
    alignFraction: androidx.compose.runtime.State<Float>,
    fontSizePx: Float,
    modifier: Modifier = Modifier,
) {
    if (layout == null || layout.lineCount == 0) return
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val raster = remember(layout, color, density, layoutDirection) {
        prepareWordRaster(layout, color, density, layoutDirection)
    }
    val lines = remember(layout, words) { prepareWordLines(layout, words) }
    val heightDp = with(density) { layout.size.height.toDp() }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp),
    ) {
        drawWordReveal(
            layout = layout,
            lines = lines,
            raster = raster,
            positionMs = position(),
            color = color,
            rowAlpha = rowAlpha,
            focused = focused,
            liftStrength = liftStrength,
            alignFraction = alignFraction.value,
            fontSizePx = fontSizePx,
        )
    }
}

private fun DrawScope.drawWordReveal(
    layout: TextLayoutResult,
    lines: List<WordLine>,
    raster: WordRaster?,
    positionMs: Float,
    color: Color,
    rowAlpha: Float,
    focused: Boolean,
    liftStrength: Float,
    alignFraction: Float,
    fontSizePx: Float,
) {
    if (lines.isEmpty() || size.width <= 0f) return
    val effectScale = (fontSizePx / 72f).coerceAtLeast(0f)
    val fadeWidthPx = fontSizePx.coerceIn(1f, 36f)
    val activeAlpha = rowAlpha
    val inactiveAlpha = if (focused) LyricInactiveAlpha else rowAlpha
    val motionStrength = liftStrength.coerceIn(0f, 1f)
    val canvasWidth = size.width

    for (line in lines) {
        val lineWidth = (line.right - line.left).coerceAtLeast(1f)
        val alignOffset = ((canvasWidth - lineWidth) / 2f - line.left) * alignFraction
        val distance = line.distanceAt(positionMs)
        val fade = lyricFadeBounds(line.left, line.right, distance, fadeWidthPx)

        withTransform({ translate(left = alignOffset) }) {
            val raisedY = -LyricFloatMaxOffsetPx * effectScale * motionStrength
            if (raster == null) {
                val right = fade.endX.coerceIn(line.left, line.right)
                if (right > line.left) {
                    clipRect(0f, 0f, right, layout.size.height.toFloat()) {
                        drawText(
                            textLayoutResult = layout,
                            color = color.copy(alpha = activeAlpha),
                            topLeft = Offset.Zero,
                            shadow = Shadow.None,
                        )
                    }
                }
                return@withTransform
            }
            if (fade.endX <= line.left) {
                raster.slice(line.left, line.top, line.right, line.bottom)?.let { slice ->
                    raster.draw(this, line.left, line.top, slice, inactiveAlpha)
                }
                return@withTransform
            }
            if (fade.startX >= line.right) {
                raster.slice(line.left, line.top, line.right, line.bottom)?.let { slice ->
                    raster.draw(this, line.left, line.top + raisedY, slice, activeAlpha)
                }
                return@withTransform
            }
            val layerTop = line.top + raisedY - raster.padding
            val layerBottom = line.bottom + raster.padding
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(0f, layerTop, canvasWidth, layerBottom), Paint())
                for (glyph in line.glyphs) {
                    val reveal = lyricGlyphRevealProgress(glyph.left, glyph.right, fade)
                    val lift = lyricRevealFloatOffset(reveal) * effectScale * motionStrength
                    val glyphScale = if (glyph.scaleEnabled && glyph.pulseAmplitude > 0f &&
                        reveal > 0f && reveal < 1f
                    ) {
                        1f + glyph.pulseAmplitude * glyphPulse(positionMs, glyph)
                    } else {
                        1f
                    }
                    val slice = raster.slice(glyph.left, glyph.top, glyph.right, glyph.bottom) ?: continue
                    withTransform(
                        {
                            if (glyphScale != 1f) {
                                scale(
                                    glyphScale,
                                    glyphScale,
                                    Offset(
                                        glyph.left + (glyph.right - glyph.left) / 2f,
                                        glyph.top + lift + (glyph.bottom - glyph.top) / 2f,
                                    ),
                                )
                            }
                        },
                    ) {
                        raster.draw(this, glyph.left, glyph.top + lift, slice, 1f)
                    }
                }
                drawRect(
                    brush = inlineFadeBrush(fade, activeAlpha, inactiveAlpha, canvasWidth),
                    topLeft = Offset(0f, layerTop),
                    size = Size(canvasWidth, layerBottom - layerTop),
                    blendMode = BlendMode.DstIn,
                )
                canvas.restore()
            }
        }
    }
}

private fun inlineFadeBrush(
    fade: LyricFadeBounds,
    activeAlpha: Float,
    inactiveAlpha: Float,
    canvasWidth: Float,
): Brush {
    val width = canvasWidth.coerceAtLeast(1f)
    val startStop = (fade.startX / width).coerceIn(0f, 1f)
    val endStop = (fade.endX / width).coerceIn(startStop, 1f)
    val active = Color.White.copy(alpha = activeAlpha.coerceIn(0f, 1f))
    val inactive = Color.White.copy(alpha = inactiveAlpha.coerceIn(0f, 1f))
    return Brush.horizontalGradient(
        0f to active,
        startStop to active,
        endStop to inactive,
        1f to inactive,
        startX = 0f,
        endX = width,
    )
}

private fun glyphPulse(positionMs: Float, glyph: WordGlyph): Float {
    val duration = characterPulseDuration(glyph.wordEndMs - glyph.wordStartMs, glyph.charCount)
    if (duration <= 0f) return if (positionMs >= glyph.wordStartMs) 1f else 0f
    val start = characterPulseStart(
        glyph.wordStartMs,
        glyph.wordEndMs,
        glyph.charIndex,
        glyph.charCount,
        duration,
    )
    val progress = ((positionMs - start) / duration).coerceIn(0f, 1f)
    return sin(progress * Math.PI).toFloat().let { it * it }
}

private data class LyricFadeBounds(val startX: Float, val endX: Float)

private fun lyricFadeBounds(minX: Float, maxX: Float, pixelPosition: Float, fadeWidthPx: Float): LyricFadeBounds {
    val width = maxX - minX
    if (width <= 0f) return LyricFadeBounds(minX, minX)
    val fadeWidth = fadeWidthPx.coerceIn(0f, width)
    val progress = ((pixelPosition - minX) / width).coerceIn(0f, 1f)
    val end = (width + fadeWidth) * progress
    return LyricFadeBounds(
        minX + (end - fadeWidth).coerceIn(0f, width),
        minX + end.coerceIn(0f, width),
    )
}

private fun lyricGlyphRevealProgress(left: Float, right: Float, fade: LyricFadeBounds): Float {
    val width = (right - left).coerceAtLeast(0f)
    val fadeWidth = (fade.endX - fade.startX).coerceAtLeast(0f)
    if (width + fadeWidth <= 0f) return if (fade.startX >= right) 1f else 0f
    return ((fade.endX - left) / (width + fadeWidth)).coerceIn(0f, 1f)
}

private fun lyricRevealFloatOffset(progress: Float): Float =
    -LyricFloatMaxOffsetPx * (1f - cos(progress.coerceIn(0f, 1f) * Math.PI).toFloat()) / 2f

private fun characterPulseDuration(wordDurationMs: Long, characterCount: Int): Float {
    val windowFraction = if (characterCount <= 10) 0.68f else 4f / (characterCount + 3)
    return wordDurationMs.coerceAtLeast(0L) * windowFraction
}

private fun characterPulseStart(
    wordStartTimeMs: Long,
    wordEndTimeMs: Long,
    characterIndex: Int,
    characterCount: Int,
    duration: Float,
): Float {
    val boundedCharacterCount = characterCount.coerceAtLeast(1)
    val characterRatio = if (boundedCharacterCount > 1) {
        characterIndex.coerceIn(0, boundedCharacterCount - 1).toFloat() /
            (boundedCharacterCount - 1)
    } else {
        0.5f
    }
    val latestStartTimeMs = wordEndTimeMs - duration
    return wordStartTimeMs + (latestStartTimeMs - wordStartTimeMs) * characterRatio
}

private fun lyricPulseIntensity(durationMs: Long): Float {
    val durationRatio = ((durationMs - 1_000L) / 2_000f).coerceIn(0f, 1f)
    return durationRatio * durationRatio * (3f - 2f * durationRatio)
}

private fun Modifier.animatedTextAlignment(
    layout: TextLayoutResult?,
    progress: androidx.compose.runtime.State<Float>,
): Modifier = drawWithContent {
    if (layout == null || layout.lineCount == 0) {
        drawContent()
    } else {
        repeat(layout.lineCount) { lineIndex ->
            val lineLeft = layout.getLineLeft(lineIndex)
            val lineRight = layout.getLineRight(lineIndex)
            val lineWidth = lineRight - lineLeft
            val offset = ((size.width - lineWidth) / 2f - lineLeft) * progress.value
            withTransform({ translate(left = offset) }) {
                clipRect(
                    left = -size.width,
                    top = layout.getLineTop(lineIndex),
                    right = size.width * 2f,
                    bottom = layout.getLineBottom(lineIndex),
                ) {
                    this@drawWithContent.drawContent()
                }
            }
        }
    }
}
