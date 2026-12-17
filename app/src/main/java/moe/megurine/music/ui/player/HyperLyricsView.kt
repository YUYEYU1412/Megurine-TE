package moe.megurine.music.ui.player
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import moe.megurine.music.music.LyricLine
import moe.megurine.music.music.LyricWord
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.PlaybackController
import top.yukonga.miuix.kmp.basic.Text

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

    val lifecycleOwner = LocalContext.current as? LifecycleOwner
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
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
