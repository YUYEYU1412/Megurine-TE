package moe.megurine.music.ui.player
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal object PlayerSheetSpec {
    const val ContentAppearStart = 0.1f
    const val ContentAppearEnd = 0.6f
    const val HandoffEnd = 0.6f
    const val MiniContentEnd = 0.3f
    const val Settled = 0.9995f
    const val VelocityThresholdDp = 125f
    const val PositionThresholdDp = 56f
}

internal fun easeOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val inv = 1f - x
    return 1f - inv * inv * inv
}

internal fun easeInCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * x
}

internal fun lerpF(from: Float, to: Float, t: Float): Float = from + (to - from) * t

internal fun lerpRect(from: Rect, to: Rect, t: Float): Rect = Rect(
    lerpF(from.left, to.left, t),
    lerpF(from.top, to.top, t),
    lerpF(from.right, to.right, t),
    lerpF(from.bottom, to.bottom, t),
)

internal class SheetTransform {
    var origin: Offset = Offset.Zero
    var scale: Float = 1f
}

internal val LocalSheetTransform = compositionLocalOf { SheetTransform() }

internal val LocalSharedArtwork = compositionLocalOf { false }

@Stable
internal class PlayerSheetState(private val scope: CoroutineScope) {
    private val animation = Animatable(0f)
    private var animationJob: Job? = null

    var renderedProgress by mutableFloatStateOf(0f)
        private set

    var targetOpen by mutableStateOf(false)
        private set

    var isDragging by mutableStateOf(false)
        private set

    var barBounds by mutableStateOf(Rect.Zero)
    var barArtworkBounds by mutableStateOf(Rect.Zero)
    var pageArtworkBounds by mutableStateOf(Rect.Zero)
    var pageArtworkCorner by mutableFloatStateOf(0f)
    var pageArtworkScale by mutableFloatStateOf(1f)

    var pageArtworkAnchored by mutableStateOf(false)

    var pageOnLyricsPage by mutableStateOf(false)
    var windowWidth by mutableFloatStateOf(0f)
    var windowHeight by mutableFloatStateOf(0f)
    var pageProgress by mutableFloatStateOf(0f)

    private var dragOriginProgress = 0f
    private var dragOriginOpen = false
    private var dragAccumulated = 0f
    private var dragTravel = 1f

    val progress: Float get() = renderedProgress

    val isMounted: Boolean
        get() = isDragging || targetOpen || renderedProgress > 0.0005f

    val isTransitionActive: Boolean
        get() = isDragging ||
            (renderedProgress > 0.0005f && !(targetOpen && renderedProgress > PlayerSheetSpec.Settled))

    val isCollapsing: Boolean
        get() = if (isDragging) {
            dragOriginOpen && renderedProgress < dragOriginProgress
        } else {
            !targetOpen
        }

    fun open() {
        if (targetOpen) return
        targetOpen = true
        animateTo(1f, 0f)
    }

    fun close() {
        if (!targetOpen && renderedProgress <= 0f) return
        targetOpen = false
        animateTo(0f, 0f)
    }

    fun dragStart() {
        if (isDragging) return
        dragOriginOpen = targetOpen
        dragOriginProgress = renderedProgress
        dragAccumulated = 0f
        dragTravel = travelPx()
        isDragging = true
        animationJob?.cancel()
    }

    fun dragBy(delta: Float) {
        if (!isDragging) return
        dragAccumulated += delta
        renderedProgress = (dragOriginProgress - dragAccumulated / dragTravel).coerceIn(0f, 1f)
    }

    fun dragEnd(velocityY: Float, density: Float) {
        if (!isDragging) return
        isDragging = false
        val velocityThreshold = PlayerSheetSpec.VelocityThresholdDp * density
        val positionThreshold = PlayerSheetSpec.PositionThresholdDp * density
        val delta = renderedProgress - dragOriginProgress
        val open = when {
            velocityY <= -velocityThreshold -> true
            velocityY >= velocityThreshold -> false
            abs(delta) * dragTravel < positionThreshold -> dragOriginOpen
            else -> delta > 0f
        }
        targetOpen = open
        animateTo(if (open) 1f else 0f, (-velocityY / dragTravel).coerceIn(-4f, 4f))
    }

    fun dragCancel() {
        if (!isDragging) return
        isDragging = false
        animateTo(if (targetOpen) 1f else 0f, 0f)
    }

    fun containerRect(progress: Float): Rect {
        val full = Rect(0f, 0f, windowWidth, windowHeight)
        val source = barBounds.takeIf { it.width > 0f && it.height > 0f }
            ?: Rect(0f, windowHeight, windowWidth, windowHeight)
        return lerpRect(source, full, progress.coerceIn(0f, 1f))
    }

    fun contentDriftY(progress: Float): Float =
        containerRect(progress).top - containerRect(1f).top

    private fun travelPx(): Float {
        val bar = barBounds
        if (bar.width <= 0f) return 1f
        val fromTop = abs(bar.top)
        val fromBottom = if (windowHeight > 0f) abs(windowHeight - bar.bottom) else 0f
        return max(fromTop, fromBottom).coerceAtLeast(1f)
    }

    private fun animateTo(target: Float, velocity: Float) {
        val carried = if (animationJob?.isActive == true) animation.velocity else velocity
        animationJob?.cancel()
        animationJob = scope.launch {
            animation.snapTo(renderedProgress)
            animation.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 360f,
                    visibilityThreshold = 0.0004f,
                ),
                initialVelocity = carried,
            ) {
                if (!isDragging) renderedProgress = value
            }
        }
    }
}

internal fun Modifier.playerSheetDrag(
    sheet: PlayerSheetState,
): Modifier = pointerInput(sheet) {
    val slop = viewConfiguration.touchSlop
    val tracker = VelocityTracker()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        // 子节点（标题/歌手名点击区、按钮等）已经接管 down 时直接退出，避免父级拖拽抢走点击
        if (down.isConsumed) return@awaitEachGesture
        tracker.resetTracking()
        tracker.addPosition(down.uptimeMillis, down.position)
        var accumulated = 0f
        var active = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val dy = change.position.y - change.previousPosition.y
            tracker.addPosition(change.uptimeMillis, change.position)
            if (!active) {
                if (change.isConsumed) break
                accumulated += dy
                if (abs(accumulated) > slop) {
                    active = true
                    sheet.dragStart()
                    sheet.dragBy(accumulated - if (accumulated > 0f) slop else -slop)
                }
            } else {
                sheet.dragBy(dy)
            }
            if (active) change.consume()
        }
        if (active) sheet.dragEnd(tracker.calculateVelocity().y, density) else sheet.dragCancel()
    }
}
