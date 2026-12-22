package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToLong
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.megurine.music.ui.utils.isAppDarkTheme

internal val PlayerProgressIdleHeight = 4.5.dp
internal val PlayerProgressPressedHeight = 9.5.dp
internal val PlayerProgressTouchHeight = 28.dp

internal fun progressGestureIsDrag(
    horizontalDistancePx: Float,
    touchSlopPx: Float,
): Boolean = abs(horizontalDistancePx) >= touchSlopPx

internal fun playerProgressSeekPosition(
    anchorPositionMs: Long,
    horizontalDistancePx: Float,
    widthPx: Int,
    durationMs: Long,
    rtl: Boolean,
): Long {
    if (widthPx <= 0) return anchorPositionMs
    val fraction = horizontalDistancePx.toDouble() / widthPx
    val offset = fraction * durationMs * if (rtl) -1 else 1
    return (anchorPositionMs + offset).roundToLong().coerceIn(0L, durationMs)
}

@Composable
internal fun PlayerProgressBar(
    positionMs: () -> Long,
    durationMs: Long,
    playbackIteration: Any?,
    enabled: Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appActions = LocalAppActions.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    val interactionEnabled = enabled && durationMs > 0L
    var seekPositionMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentPositionMs by rememberUpdatedState(positionMs)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current

    val progressSettings by appActions.library.settings.collectAsStateWithLifecycle()
    val lightFlow = progressSettings.playerBackground == "flow" && when (progressSettings.flowStyle) {
        "dark" -> false
        "light" -> true
        else -> !isAppDarkTheme()
    }
    val palette = LocalPlayerPalette.current
    val trackColor = palette.primary.copy(alpha = 0.19f)
    val fallbackColor = palette.primary.copy(alpha = 0.82f)

    val displayedPosition = remember(currentPositionMs, safeDuration) {
        { if (isSeeking) seekPositionMs else currentPositionMs().coerceIn(0L, safeDuration) }
    }
    val progress = remember(displayedPosition, safeDuration) {
        { (displayedPosition() / safeDuration.toFloat()).coerceIn(0f, 1f) }
    }
    val indicatorHeight = animateDpAsState(
        targetValue = if (isSeeking) PlayerProgressPressedHeight else PlayerProgressIdleHeight,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = 620f,
        ),
        label = "playerProgressPressedHeight",
    )

    Box(
        modifier = modifier
            .height(PlayerProgressTouchHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress(), 0f..1f)
                if (interactionEnabled) {
                    setProgress { targetProgress ->
                        seekPositionMs = (
                            targetProgress.coerceIn(0f, 1f).toDouble() * safeDuration
                            ).roundToLong()
                        currentOnSeek(seekPositionMs)
                        true
                    }
                }
            }
            .pointerInput(interactionEnabled, safeDuration, rtl, playbackIteration) {
                if (!interactionEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val anchorPositionMs = currentPositionMs().coerceIn(0L, safeDuration)
                    seekPositionMs = anchorPositionMs
                    isSeeking = true
                    down.consume()
                    var isDragging = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) {
                                break
                            }
                            val horizontalDistance = change.position.x - down.position.x
                            if (!isDragging) {
                                val verticalDistance = abs(change.position.y - down.position.y)
                                if (verticalDistance > abs(horizontalDistance) &&
                                    verticalDistance >= viewConfiguration.touchSlop
                                ) {
                                    break
                                }
                                isDragging = progressGestureIsDrag(
                                    horizontalDistance,
                                    viewConfiguration.touchSlop,
                                )
                            }
                            val dragTarget = if (isDragging) {
                                playerProgressSeekPosition(
                                    anchorPositionMs,
                                    horizontalDistance,
                                    size.width,
                                    safeDuration,
                                    rtl,
                                )
                            } else {
                                null
                            }
                            if (!change.pressed) {
                                val elapsed = change.uptimeMillis - down.uptimeMillis
                                val target = dragTarget ?: if (elapsed < viewConfiguration.longPressTimeoutMillis) {
                                    playerProgressSeekPosition(
                                        if (rtl) safeDuration else 0L,
                                        down.position.x,
                                        size.width,
                                        safeDuration,
                                        rtl,
                                    )
                                } else {
                                    null
                                }
                                change.consume()
                                if (target != null) currentOnSeek(target)
                                break
                            }
                            if (dragTarget != null) seekPositionMs = dragTarget
                            change.consume()
                        }
                    } finally {
                        isSeeking = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        GlowProgress(
            progress = progress,
            trackHeightPx = { with(density) { indicatorHeight.value.toPx() } },
            modifier = Modifier.fillMaxSize(),
            content = palette.primary,
            track = trackColor,
            fallback = fallbackColor,
            glow = !lightFlow,
        )
    }
}
