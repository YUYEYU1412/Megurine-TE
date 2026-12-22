package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.AppActions
import moe.megurine.music.ui.actions.LocalAppActions
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToLong
import moe.megurine.music.music.lyrics.BarLyricLine
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.music.playback.PlaybackUiState
import top.yukonga.miuix.kmp.basic.Text
import moe.megurine.music.ui.theme.AppColors

private const val BarLyricFontSizeSp = 15f
private const val BarInactiveAlpha = 0.3f
private const val BarFadeWidthFraction = 0.25f
private const val BarScrollSmoothMs = 250f
private const val BarFrameGapNanos = 250_000_000L
private const val BarScrollEndPaddingDp = 12f

private data class BarCharTiming(
    val startTimeMs: Long,
    val endTimeMs: Long,
)

private fun barCharTimings(line: LyricLine): List<BarCharTiming> {
    val text = line.text
    if (text.isEmpty()) return emptyList()
    val words = line.words
    if (words.isEmpty()) return emptyList()
    val result = ArrayList<BarCharTiming>(text.length)
    var cursor = 0
    for (word in words) {
        val count = word.text.length + if (word.hasTrailingSpace) 1 else 0
        if (count <= 0) continue
        val duration = (word.endTimeMs - word.startTimeMs).coerceAtLeast(0L)
        for (offset in 0 until count) {
            val index = cursor + offset
            if (index >= text.length) break
            result += BarCharTiming(
                word.startTimeMs + duration * offset / count,
                word.startTimeMs + duration * (offset + 1) / count,
            )
        }
        cursor += count
    }
    while (result.size < text.length) {
        result += BarCharTiming(0L, 0L)
    }
    return result
}

private fun barHorizontalPosition(layout: TextLayoutResult, offset: Int): Float {
    val length = layout.layoutInput.text.length
    return runCatching {
        layout.getHorizontalPosition(offset.coerceIn(0, length), usePrimaryDirection = true)
    }.getOrDefault(0f)
}

private fun barCursorX(
    layout: TextLayoutResult,
    timings: List<BarCharTiming>,
    positionMs: Long,
): Float {
    val width = layout.size.width.toFloat()
    if (timings.isEmpty()) return width
    for (index in timings.indices) {
        val timing = timings[index]
        if (positionMs < timing.startTimeMs) return barHorizontalPosition(layout, index)
        if (positionMs < timing.endTimeMs) {
            val span = (timing.endTimeMs - timing.startTimeMs).coerceAtLeast(1L)
            val fraction = ((positionMs - timing.startTimeMs).toFloat() / span).coerceIn(0f, 1f)
            val left = barHorizontalPosition(layout, index)
            val right = barHorizontalPosition(layout, index + 1)
            return left + (right - left).coerceAtLeast(0f) * fraction
        }
    }
    return layout.getLineRight(0).coerceAtLeast(width)
}

private fun barTimingFraction(
    timings: List<BarCharTiming>,
    positionMs: Long,
): Float {
    if (timings.isEmpty()) return 0f
    for (index in timings.indices) {
        val timing = timings[index]
        if (positionMs < timing.startTimeMs) return index / timings.size.toFloat()
        if (positionMs < timing.endTimeMs) {
            val span = (timing.endTimeMs - timing.startTimeMs).coerceAtLeast(1L)
            val fraction = ((positionMs - timing.startTimeMs).toFloat() / span).coerceIn(0f, 1f)
            return (index + fraction) / timings.size
        }
    }
    return 1f
}

private fun barScrollTarget(
    cursorX: Float,
    viewportWidth: Float,
    textWidth: Float,
    endPaddingPx: Float,
): Float {
    if (viewportWidth <= 0f || textWidth <= viewportWidth) return 0f
    val minOffset = minOf(0f, viewportWidth - textWidth - endPaddingPx.coerceAtLeast(0f))
    return (viewportWidth / 2f - cursorX).coerceIn(minOffset, 0f)
}

private fun barPlaybackPositionMs(
    snapshot: PlaybackUiState,
    nowElapsedRealtimeMs: Long,
    actions: AppActions,
): Long {
    val base = snapshot.positionMs.coerceAtLeast(0L)
    if (!snapshot.isPlaying || snapshot.positionUpdateElapsedRealtimeMs <= 0L) return base
    val elapsed = (nowElapsedRealtimeMs - snapshot.positionUpdateElapsedRealtimeMs).coerceAtLeast(0L)
    val speed = actions.library.settings.value.playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
    return (base + elapsed * speed).roundToLong().coerceAtLeast(0L)
}

private fun barStabilizedPositionMs(
    previousPositionMs: Double,
    sampledPositionMs: Long,
    frameAdvanceNanos: Long,
    playbackSpeed: Float,
): Double {
    if (frameAdvanceNanos > BarFrameGapNanos) return sampledPositionMs.coerceAtLeast(0L).toDouble()
    val speed = playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
    val advanced = previousPositionMs.coerceAtLeast(0.0) +
        frameAdvanceNanos.coerceAtLeast(0L) / 1_000_000.0 * speed
    return maxOf(sampledPositionMs.coerceAtLeast(0L).toDouble(), advanced)
}

private class BarLyricScroll {
    private var offset = Float.NaN
    private var positionMs = 0L
    private var viewportWidth = Float.NaN
    private var textWidth = Float.NaN

    fun update(target: Float, currentPositionMs: Long, viewport: Float, content: Float): Float {
        val elapsed = currentPositionMs - positionMs
        val sameGeometry = abs(viewportWidth - viewport) < 0.5f && abs(textWidth - content) < 0.5f
        offset = if (offset.isFinite() && sameGeometry && elapsed == 0L) {
            offset
        } else if (offset.isFinite() && sameGeometry && elapsed in 1..1000) {
            offset + (target - offset) * (1f - exp(-elapsed / BarScrollSmoothMs))
        } else {
            target
        }
        positionMs = currentPositionMs
        viewportWidth = viewport
        textWidth = content
        return offset
    }
}

private suspend fun publishBarPlaybackFrames(
    playing: Boolean,
    actions: AppActions,
    publish: (Long) -> Unit,
) {
    val initial = actions.playback.state.value
    if (!playing) {
        publish(initial.positionMs.coerceAtLeast(0L))
        return
    }
    var previousFrameNanos = 0L
    var smoothPositionMs = barPlaybackPositionMs(initial, SystemClock.elapsedRealtime(), actions).toDouble()
    var running = true
    while (running) {
        withFrameNanos { frameTimeNanos ->
            val frameAdvanceNanos = if (previousFrameNanos > 0L) {
                (frameTimeNanos - previousFrameNanos).coerceAtLeast(0L)
            } else {
                0L
            }
            previousFrameNanos = frameTimeNanos
            val snapshot = actions.playback.state.value
            if (!snapshot.isPlaying) {
                smoothPositionMs = snapshot.positionMs.coerceAtLeast(0L).toDouble()
                publish(smoothPositionMs.toLong())
                running = false
                return@withFrameNanos
            }
            val speed = actions.library.settings.value.playbackSpeed.takeIf { it.isFinite() && it > 0f } ?: 1f
            val sampled = barPlaybackPositionMs(snapshot, SystemClock.elapsedRealtime(), actions)
            smoothPositionMs = barStabilizedPositionMs(
                previousPositionMs = smoothPositionMs,
                sampledPositionMs = sampled,
                frameAdvanceNanos = frameAdvanceNanos,
                playbackSpeed = speed,
            )
            publish(smoothPositionMs.toLong())
        }
    }
}

@Composable
internal fun MiniBarLyric(
    barLine: BarLyricLine,
    color: Color,
    playing: Boolean,
    modifier: Modifier = Modifier,
    text: String = barLine.line.text,
    style: TextStyle? = null,
    karaoke: Boolean = true,
) {
    val appActions = LocalAppActions.current
    val line = barLine.line
    val timings = remember(line) { barCharTimings(line) }
    val density = LocalDensity.current
    val fadeWidthPx = with(density) { BarLyricFontSizeSp.sp.toPx() } * BarFadeWidthFraction
    val endPaddingPx = with(density) { BarScrollEndPaddingDp.dp.toPx() }
    val scroll = remember(line, text) { BarLyricScroll() }
    var layout by remember(line, text) { mutableStateOf<TextLayoutResult?>(null) }
    var viewportWidth by remember(line, text) { mutableFloatStateOf(0f) }
    val revealX = remember(line, text) { mutableFloatStateOf(0f) }
    val scrollX = remember(line, text) { mutableFloatStateOf(0f) }
    val songId = appActions.playback.state.value.song?.id.orEmpty()

    LaunchedEffect(line, text, playing, songId, layout, viewportWidth) {
        val measured = layout ?: return@LaunchedEffect
        val textWidth = measured.size.width.toFloat()
        fun publish(positionMs: Long) {
            if (timings.isEmpty()) {
                revealX.floatValue = measured.size.width.toFloat()
                scrollX.floatValue = 0f
                return
            }
            val cursor = if (karaoke) {
                barCursorX(measured, timings, positionMs)
            } else {
                barTimingFraction(timings, positionMs) * textWidth
            }
            if (karaoke) revealX.floatValue = cursor
            val target = barScrollTarget(cursor, viewportWidth, textWidth, endPaddingPx)
            scrollX.floatValue = scroll.update(target, positionMs, viewportWidth, textWidth)
        }
        publishBarPlaybackFrames(playing, appActions) { positionMs -> publish(positionMs) }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .onGloballyPositioned { coordinates ->
                viewportWidth = coordinates.size.width.toFloat()
            },
    ) {
        Box(
            modifier = Modifier
                .wrapContentWidth(align = Alignment.Start, unbounded = true)
                .graphicsLayer { translationX = scrollX.floatValue },
        ) {
            if (karaoke) {
                Text(
                    text = text,
                    color = color.copy(alpha = color.alpha * BarInactiveAlpha),
                    fontSize = BarLyricFontSizeSp.sp,
                    maxLines = 1,
                    onTextLayout = { result -> layout = result },
                    modifier = Modifier.wrapContentWidth(align = Alignment.Start, unbounded = true),
                )
                Text(
                    text = text,
                    color = color,
                    fontSize = BarLyricFontSizeSp.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .wrapContentWidth(align = Alignment.Start, unbounded = true)
                        .drawWithContent {
                            val cursor = revealX.floatValue
                            if (cursor <= 0f) return@drawWithContent
                            if (cursor >= size.width) {
                                this@drawWithContent.drawContent()
                                return@drawWithContent
                            }
                            val width = size.width.coerceAtLeast(1f)
                            val startStop = ((cursor - fadeWidthPx) / width).coerceIn(0f, 1f)
                            val endStop = (cursor / width).coerceIn(startStop, 1f)
                            val mask = Brush.horizontalGradient(
                                0f to AppColors.White,
                                startStop to AppColors.White,
                                endStop to AppColors.Transparent,
                                1f to AppColors.Transparent,
                                startX = 0f,
                                endX = width,
                            )
                            drawIntoCanvas { canvas ->
                                canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
                                this@drawWithContent.drawContent()
                                drawRect(
                                    brush = mask,
                                    topLeft = Offset.Zero,
                                    size = size,
                                    blendMode = BlendMode.DstIn,
                                )
                                canvas.restore()
                            }
                        },
                )
            } else if (style != null) {
                Text(
                    text = text,
                    color = color,
                    style = style,
                    maxLines = 1,
                    onTextLayout = { result -> layout = result },
                    modifier = Modifier.wrapContentWidth(align = Alignment.Start, unbounded = true),
                )
            } else {
                Text(
                    text = text,
                    color = color,
                    fontSize = BarLyricFontSizeSp.sp,
                    maxLines = 1,
                    onTextLayout = { result -> layout = result },
                    modifier = Modifier.wrapContentWidth(align = Alignment.Start, unbounded = true),
                )
            }
        }
    }
}
