package moe.megurine.music.ui.player
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import moe.megurine.music.R

private const val SkipIconViewport = 24f
private const val TrackSkipGlyphWidth = 19.6781f
private const val TrackSkipTriangleTravel = TrackSkipGlyphWidth * 0.13f
private const val TrackSkipBarTravel = TrackSkipGlyphWidth * 0.36f

internal class ControlPressFeedback(
    val modifier: Modifier,
    val scale: State<Float>,
)

@Composable
internal fun rememberControlPressFeedback(enabled: Boolean = true): ControlPressFeedback {
    var pressed by remember { mutableStateOf(false) }
    val scale = animateFloatAsState(
        targetValue = if (enabled && pressed) 0.94f else 1f,
        animationSpec = tween(if (pressed) 100 else 140, easing = LinearOutSlowInEasing),
        label = "controlPressScale",
    )
    val modifier = Modifier.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var cancelled = false
            pressed = true
            try {
                do {
                    val change = awaitPointerEvent(PointerEventPass.Final).changes
                        .firstOrNull { it.id == down.id } ?: break
                    val p = change.position
                    val outside = p.x < 0f || p.y < 0f || p.x > size.width || p.y > size.height
                    cancelled = cancelled || outside ||
                        (change.isConsumed && p != change.previousPosition)
                    pressed = change.pressed && !cancelled
                } while (change.pressed)
            } finally {
                pressed = false
            }
        }
    }
    return ControlPressFeedback(modifier, scale)
}

internal class TrackSkipIconMotion {
    val triangle = Animatable(0f, visibilityThreshold = 0.01f)
    val bar = Animatable(0f, visibilityThreshold = 0.01f)
    val scale = Animatable(1f, visibilityThreshold = 0.001f)
    val barHeight = Animatable(1f, visibilityThreshold = 0.001f)
    private var barVelocity = 0f

    suspend fun play() = coroutineScope {
        launch {
            triangle.animateTo(1f, tween(60, easing = LinearOutSlowInEasing))
            triangle.animateTo(0f, tween(300, easing = LinearOutSlowInEasing))
        }
        launch {
            bar.animateTo(
                1f,
                tween(100, delayMillis = if (bar.value == 0f) 60 else 0, easing = LinearEasing),
                initialVelocity = barVelocity,
            ) { barVelocity = velocity }
            bar.animateTo(
                0f,
                spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = 0.01f),
                initialVelocity = barVelocity,
            ) { barVelocity = velocity }
            barVelocity = 0f
        }
        launch {
            scale.animateTo(0.82f, tween(100, easing = FastOutSlowInEasing))
            scale.animateTo(1f, spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = 0.001f))
        }
        launch {
            barHeight.animateTo(
                0.84f,
                tween(160, delayMillis = if (barHeight.value == 1f) 60 else 0, easing = FastOutSlowInEasing),
            )
            barHeight.animateTo(
                1f,
                spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = 0.001f),
            )
        }
    }
}

@Composable
internal fun TrackSkipButton(
    isNext: Boolean,
    tint: Color,
    iconSize: Dp,
    boxSize: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val motion = remember { TrackSkipIconMotion() }
    val scope = rememberCoroutineScope()
    var animationJob by remember { mutableStateOf<Job?>(null) }
    val press = rememberControlPressFeedback(enabled)
    val direction = if (isNext) 1 else -1
    val triangleRes = if (isNext) R.drawable.ic_skip_next_triangle else R.drawable.ic_skip_prev_triangle
    val barRes = if (isNext) R.drawable.ic_skip_next_bar else R.drawable.ic_skip_prev_bar

    Box(
        modifier = modifier
            .size(boxSize)
            .then(press.modifier)
            .combinedClickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    onClick()
                    animationJob?.cancel()
                    animationJob = scope.launch { motion.play() }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    val s = motion.scale.value * press.scale.value
                    scaleX = s
                    scaleY = s
                },
        ) {
            Image(
                painter = painterResource(triangleRes),
                contentDescription = if (isNext) "下一首" else "上一首",
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        translationX = direction * TrackSkipTriangleTravel *
                            size.width / SkipIconViewport * motion.triangle.value
                    },
                colorFilter = ColorFilter.tint(tint),
            )
            Image(
                painter = painterResource(barRes),
                contentDescription = null,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, (0.75f + 23.3972f) / 48f)
                        scaleY = motion.barHeight.value
                        translationX = direction * TrackSkipBarTravel *
                            size.width / SkipIconViewport * motion.bar.value
                    },
                colorFilter = ColorFilter.tint(tint),
            )
        }
    }
}

private fun AnimatedContentTransitionScope<*>.controlIconTransition() =
    (
        fadeIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing)) +
            scaleIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing), initialScale = 0.6f)
        ).togetherWith(
        fadeOut(tween(120, delayMillis = 20, easing = LinearEasing)) +
            scaleOut(tween(140, easing = LinearOutSlowInEasing), targetScale = 0.5f),
    ).using(SizeTransform(clip = false))

@Composable
internal fun PlayPauseButton(
    playing: Boolean,
    tint: Color,
    iconSize: Dp,
    boxSize: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val press = rememberControlPressFeedback(enabled)

    Box(
        modifier = modifier
            .size(boxSize)
            .then(press.modifier)
            .combinedClickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            modifier = Modifier.graphicsLayer {
                scaleX = press.scale.value
                scaleY = press.scale.value
            },
            targetState = playing,
            transitionSpec = { controlIconTransition() },
            label = "playPauseIcon",
        ) { isPlaying ->
            Image(
                painter = painterResource(
                    if (isPlaying) R.drawable.ic_player_pause else R.drawable.ic_player_play,
                ),
                contentDescription = if (isPlaying) "暂停" else "播放",
                modifier = Modifier.size(iconSize),
                colorFilter = ColorFilter.tint(tint),
            )
        }
    }
}
