package moe.megurine.music.ui.player
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

internal const val LYRIC_ROW_DAMPING_RATIO = 1.1f

internal data class LyricVisualRow(val index: Int, val top: Float, val height: Int)

internal fun lyricVisibleRowOrder(
    rows: List<LyricVisualRow>,
    viewportStart: Float,
    viewportEnd: Float,
): List<Int> = rows.filter { it.top + it.height > viewportStart && it.top < viewportEnd }
    .sortedWith(compareBy<LyricVisualRow> { it.top }.thenBy { it.index })
    .map { it.index }

internal fun lyricCascadeDelays(visibleOrder: List<Int>): Map<Int, Long> {
    val stepMs = minOf(50.0, 200.0 / (visibleOrder.size - 1).coerceAtLeast(1))
    return visibleOrder.mapIndexed { rank, index -> index to (rank * stepMs).roundToLong() }.toMap()
}

internal const val LYRIC_CENTERING_BASE_STIFFNESS = 80f
internal const val LYRIC_CENTERING_REFERENCE_INTERVAL_MS = 1_000L
internal const val LYRIC_CENTERING_MAX_STIFFNESS = 1_200f

internal fun lyricCenteringSpringStiffness(nextTimestampGapMs: Long?): Float {
    val gapMs = nextTimestampGapMs?.takeIf { it > 0L }
        ?: return LYRIC_CENTERING_BASE_STIFFNESS
    val speedRatio = (
        LYRIC_CENTERING_REFERENCE_INTERVAL_MS.toFloat() / gapMs.toFloat()
    ).coerceAtLeast(1f)
    return (
        LYRIC_CENTERING_BASE_STIFFNESS * speedRatio * speedRatio
    ).coerceAtMost(LYRIC_CENTERING_MAX_STIFFNESS)
}

internal fun lyricCenterScrollDelta(
    itemOffset: Int,
    anchorFromItemTopPx: Float,
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    centerOffsetPx: Float = 0f,
): Float = itemOffset + anchorFromItemTopPx -
    ((viewportStartOffset + viewportEndOffset) / 2f + centerOffsetPx)

internal fun lyricTargetScrollOffset(
    anchorFromItemTopPx: Float,
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    centerOffsetPx: Float = 0f,
): Int = -(
    (viewportStartOffset + viewportEndOffset) / 2f +
        centerOffsetPx -
        anchorFromItemTopPx
    ).roundToInt()

internal fun lyricOffscreenTranslationDistance(
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    itemSize: Int,
): Float = (viewportEndOffset - viewportStartOffset).coerceAtLeast(0) / 2f +
    itemSize.coerceAtLeast(0) / 2f

internal fun lyricProgrammaticTranslationStart(
    currentTranslationY: Float,
    measuredScrollDelta: Float?,
    targetRenderIndex: Int,
    previousRenderIndex: Int,
    offscreenTravelPx: Float,
): Float = currentTranslationY + when {
    measuredScrollDelta != null -> measuredScrollDelta
    targetRenderIndex > previousRenderIndex -> offscreenTravelPx
    targetRenderIndex < previousRenderIndex -> -offscreenTravelPx
    else -> 0f
}

internal fun lyricRetainedTravelPx(
    translationStartPx: Float,
    velocityPxPerSecond: Float,
    stiffness: Float,
): Float = abs(translationStartPx) +
    abs(velocityPxPerSecond) / sqrt(stiffness.coerceAtLeast(1f))

internal fun lyricRetentionIsMeasured(
    viewportHeightPx: Int,
    reservePx: Int,
    measuredHeightPx: Int,
    beforePaddingPx: Int,
    afterPaddingPx: Int,
): Boolean {
    val expectedPadding = viewportHeightPx / 2 + reservePx
    return abs(measuredHeightPx - (viewportHeightPx + reservePx * 2)) <= 1 &&
        abs(beforePaddingPx - expectedPadding) <= 1 &&
        abs(afterPaddingPx - expectedPadding) <= 1
}

internal fun lyricActualPlacementTranslation(
    previousTranslationPx: Float,
    previousTargetOffsetPx: Int?,
    placedTargetOffsetPx: Int?,
    offscreenTranslationPx: Float,
): Float = if (previousTargetOffsetPx != null && placedTargetOffsetPx != null) {
    previousTranslationPx + previousTargetOffsetPx - placedTargetOffsetPx
} else {
    offscreenTranslationPx
}

internal const val LYRIC_TRANSLATION_GAP_DP = 6f

internal const val LYRIC_PRIMARY_FONT_SIZE_SP = 24f

internal fun lyricTranslationPaddingDp(expansion: Float, lyricFontScale: Float = 1f): Float {
    val spacingScale = 1f + (lyricFontScale - 1f) * 0.25f
    val hidden = 12f * spacingScale
    val shown = 10f * spacingScale
    return hidden + (shown - hidden) * expansion.coerceIn(0f, 1f)
}

internal class LyricTranslationMotion(initiallyVisible: Boolean) {
    val expansion = Animatable(if (initiallyVisible) 1f else 0f)
    val opacity = Animatable(if (initiallyVisible) 1f else 0f)
    private var expansionVelocity = 0f

    suspend fun transitionTo(visible: Boolean) = coroutineScope {
        val target = if (visible) 1f else 0f
        launch { fadeTo(target) }
        launch {
            if (expansion.value != target) {
                expansion.animateTo(
                    target,
                    spring(dampingRatio = 1f, stiffness = 300f),
                    initialVelocity = expansionVelocity,
                ) {
                    expansionVelocity = velocity
                }
                expansionVelocity = 0f
            }
        }
    }

    private suspend fun fadeTo(target: Float) {
        if (opacity.value == target) return
        opacity.animateTo(target, tween(180, easing = LinearOutSlowInEasing))
    }
}

internal class LyricRowMotion {
    private class Row {
        val translation = mutableFloatStateOf(0f)
        var velocity = 0f
        var target = 0f

        fun place(value: Float, preservedVelocity: Float, animate: Boolean) {
            target = if (animate) target + value - translation.floatValue else 0f
            translation.floatValue = if (animate) value else 0f
            velocity = if (animate) preservedVelocity else 0f
        }

        fun springTo(stiffness: Float, destination: Float) = TargetBasedAnimation(
            animationSpec = spring<Float>(
                dampingRatio = LYRIC_ROW_DAMPING_RATIO,
                stiffness = stiffness,
                visibilityThreshold = 0.01f,
            ),
            typeConverter = Float.VectorConverter,
            initialValue = translation.floatValue,
            targetValue = destination,
            initialVelocityVector = AnimationVector1D(velocity),
        )
    }

    private class RunningRow(val row: Row, stiffness: Float, val waitNanos: Long) {
        private var animation = row.springTo(stiffness, row.target)
        private var switched = false
        private val stiffness = stiffness

        fun sample(elapsedNanos: Long): Boolean {
            if (!switched && elapsedNanos >= waitNanos) {
                row.translation.floatValue = animation.getValueFromNanos(waitNanos)
                row.velocity = animation.getVelocityVectorFromNanos(waitNanos).value
                row.target = 0f
                animation = row.springTo(stiffness, 0f)
                switched = true
            }
            val playTime = if (switched) elapsedNanos - waitNanos else elapsedNanos
            row.translation.floatValue = animation.getValueFromNanos(playTime)
            row.velocity = animation.getVelocityVectorFromNanos(playTime).value
            return switched && animation.isFinishedFromNanos(playTime)
        }
    }

    private val reference = Row()
    private val rows = mutableStateMapOf<Int, Row>()

    fun offset(index: Int): Float = (rows[index] ?: reference).translation.floatValue
    fun velocity(index: Int): Float = (rows[index] ?: reference).velocity

    fun retainedTravel(stiffness: Float): Float = (rows.values + reference).maxOf { row ->
        abs(row.target) + abs(row.translation.floatValue - row.target) +
            abs(row.velocity) / sqrt(stiffness.coerceAtLeast(1f))
    }

    fun place(
        previousVisualOffsets: Map<Int, Float>,
        placedOffsets: Map<Int, Int>,
        fallbackTranslation: Float,
        fallbackVelocity: Float,
        animate: Boolean,
    ) {
        for ((index, offset) in placedOffsets) {
            val oldVelocity = rows[index]?.velocity ?: fallbackVelocity
            val translation = previousVisualOffsets[index]?.minus(offset) ?: fallbackTranslation
            rows.getOrPut(index) { Row() }.place(translation, oldVelocity, animate)
        }
        rows.keys.retainAll(placedOffsets.keys)
        reference.place(fallbackTranslation, fallbackVelocity, animate)
    }

    fun absorbScroll(consumedPx: Float) {
        for (row in rows.values + reference) {
            row.translation.floatValue += consumedPx
            row.velocity = 0f
            row.target = row.translation.floatValue
        }
    }

    suspend fun settle(
        stiffness: Float,
        visibleOrder: List<Int> = emptyList(),
        cascade: Boolean = false,
    ) {
        val retainedVisibleOrder = visibleOrder.filter { it in rows }
        val delays = if (cascade) lyricCascadeDelays(retainedVisibleOrder) else emptyMap()
        val lastVisibleIndex = retainedVisibleOrder.maxOrNull()
        val running = (rows.map { (index, row) ->
            val delay = delays[index] ?: if (
                cascade && lastVisibleIndex != null && index > lastVisibleIndex
            ) delays.values.maxOrNull() ?: 0L else 0L
            RunningRow(row, stiffness, delay * 1_000_000L)
        } + RunningRow(reference, stiffness, 0L))
        val context = currentCoroutineContext()
        var previousFrame = withFrameNanos { it }
        var elapsedNanos = 0L
        while (true) {
            val scale = context[MotionDurationScale]?.scaleFactor ?: 1f
            if (scale <= 0f) {
                for (row in rows.values + reference) row.place(0f, 0f, false)
                return
            }

            var finished = true
            for (row in running) {
                if (!row.sample(elapsedNanos)) finished = false
            }
            if (finished) {
                for (row in rows.values + reference) row.place(0f, 0f, false)
                return
            }
            val frame = withFrameNanos { it }
            elapsedNanos += ((frame - previousFrame).coerceAtLeast(0L) / scale).roundToLong()
            previousFrame = frame
        }
    }
}
