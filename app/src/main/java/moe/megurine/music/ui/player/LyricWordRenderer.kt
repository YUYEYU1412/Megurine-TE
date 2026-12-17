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

internal const val LyricFloatMaxOffsetPx = 4f

internal fun lyricGlyphOutsetPx(textHeightPx: Float): Float =
    maxOf(
        textHeightPx * 0.72f,
        textHeightPx * 0.12f + 12f * 3f * 1.12f + LyricFloatMaxOffsetPx,
    )

internal const val LyricInactiveAlpha = 0.55f

internal const val LyricRowRestingAlpha = 0.58f

internal data class WordSpan(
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

internal data class WordGlyph(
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

internal class WordLine(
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

internal class WordRaster(val image: ImageBitmap, val padding: Int) {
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

internal data class LyricRasterSlice(val offset: IntOffset, val size: IntSize)

internal fun prepareWordRaster(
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

internal fun prepareWordLines(layout: TextLayoutResult, words: List<LyricWord>): List<WordLine> {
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

internal fun lyricWordIsAnimated(text: String, durationMs: Long, charCount: Int): Boolean {
    if (durationMs < 1_000L) return false
    val visible = text.filterNot { it.isWhitespace() || it.code.isPunctuationCode() }
    if (visible.isEmpty()) return false
    val cjk = visible.all {
        it.code in 0x3400..0x4DBF || it.code in 0x4E00..0x9FFF ||
            it.code in 0xF900..0xFAFF || it.code in 0x20000..0x323AF
    }
    return cjk || durationMs.toDouble() / charCount.coerceAtLeast(1) > 200.0
}

internal fun Int.isPunctuationCode(): Boolean = when (Character.getType(this)) {
    Character.CONNECTOR_PUNCTUATION.toInt(), Character.DASH_PUNCTUATION.toInt(),
    Character.START_PUNCTUATION.toInt(), Character.END_PUNCTUATION.toInt(),
    Character.INITIAL_QUOTE_PUNCTUATION.toInt(), Character.FINAL_QUOTE_PUNCTUATION.toInt(),
    Character.OTHER_PUNCTUATION.toInt() -> true
    else -> false
}

@Composable
internal fun WordRevealCanvas(
    layout: TextLayoutResult?,
    words: List<LyricWord>,
    position: () -> Float,
    color: Color,
    rowAlpha: Float,
    focused: Boolean,
    liftStrength: Float,
    alignFraction: State<Float>,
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

internal fun DrawScope.drawWordReveal(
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

internal fun inlineFadeBrush(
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

internal fun glyphPulse(positionMs: Float, glyph: WordGlyph): Float {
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

internal data class LyricFadeBounds(val startX: Float, val endX: Float)

internal fun lyricFadeBounds(minX: Float, maxX: Float, pixelPosition: Float, fadeWidthPx: Float): LyricFadeBounds {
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

internal fun lyricGlyphRevealProgress(left: Float, right: Float, fade: LyricFadeBounds): Float {
    val width = (right - left).coerceAtLeast(0f)
    val fadeWidth = (fade.endX - fade.startX).coerceAtLeast(0f)
    if (width + fadeWidth <= 0f) return if (fade.startX >= right) 1f else 0f
    return ((fade.endX - left) / (width + fadeWidth)).coerceIn(0f, 1f)
}

internal fun lyricRevealFloatOffset(progress: Float): Float =
    -LyricFloatMaxOffsetPx * (1f - cos(progress.coerceIn(0f, 1f) * Math.PI).toFloat()) / 2f

internal fun characterPulseDuration(wordDurationMs: Long, characterCount: Int): Float {
    val windowFraction = if (characterCount <= 10) 0.68f else 4f / (characterCount + 3)
    return wordDurationMs.coerceAtLeast(0L) * windowFraction
}

internal fun characterPulseStart(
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

internal fun lyricPulseIntensity(durationMs: Long): Float {
    val durationRatio = ((durationMs - 1_000L) / 2_000f).coerceIn(0f, 1f)
    return durationRatio * durationRatio * (3f - 2f * durationRatio)
}

internal fun Modifier.animatedTextAlignment(
    layout: TextLayoutResult?,
    progress: State<Float>,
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
