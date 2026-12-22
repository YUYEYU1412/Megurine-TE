package moe.megurine.music.ui.components
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal object DockMotion {
    const val HideScale = 0.6f
    const val MaxBlurPx = 50f
    const val ShowDelayMs = 100L
    const val Stiffness = 438.65f
    const val Damping = 1.0f
    const val ActionDamping = 0.82f
    const val ActionDelayMs = 100L
    const val ActionFadeMs = 150
    const val ActionSinkDp = 15
    const val Threshold = 0.001f
}

@Stable
internal class DockPresenceState internal constructor(
    internal val anim: Animatable<Float, AnimationVector1D>,
    hidden: Boolean,
) {
    internal var hidden by mutableStateOf(hidden)
    val visible: Boolean get() = !hidden
    val value: Float get() = anim.value
}

@Composable
internal fun rememberDockPresence(visible: Boolean): DockPresenceState {
    val state = remember {
        DockPresenceState(
            anim = Animatable(if (visible) 1f else 0f),
            hidden = !visible,
        )
    }
    LaunchedEffect(visible) {
        if (visible) {
            if (state.anim.value < 1f) {
                delay(DockMotion.ShowDelayMs)
                state.hidden = false
                state.anim.animateTo(
                    1f,
                    spring(
                        dampingRatio = DockMotion.Damping,
                        stiffness = DockMotion.Stiffness,
                        visibilityThreshold = DockMotion.Threshold,
                    ),
                )
            } else {
                state.hidden = false
            }
        } else {
            if (state.anim.value > 0f || !state.hidden) {
                state.anim.animateTo(
                    0f,
                    spring(
                        dampingRatio = DockMotion.Damping,
                        stiffness = DockMotion.Stiffness,
                        visibilityThreshold = DockMotion.Threshold,
                    ),
                )
            }
            state.hidden = true
        }
    }
    return state
}

internal fun Modifier.dockPresenceLayer(presence: () -> Float): Modifier = graphicsLayer {
    val p = presence().coerceIn(0f, 1f)
    val scale = DockMotion.HideScale + (1f - DockMotion.HideScale) * p
    scaleX = scale
    scaleY = scale
    alpha = p
    transformOrigin = TransformOrigin.Center
    outsets = LayerOutsets(all = 16.dp)
    val blur = (1f - p) * DockMotion.MaxBlurPx
    renderEffect = if (blur > 0.5f) {
        BlurEffect(blur, blur, TileMode.Decal)
    } else {
        null
    }
}

@Stable
internal class ActionBarMotionState internal constructor(
    internal val offsetAnim: Animatable<Float, AnimationVector1D>,
    internal val fadeAnim: Animatable<Float, AnimationVector1D>,
    rendered: Boolean,
) {
    var rendered: Boolean by mutableStateOf(rendered)
        internal set
    val offset: Float get() = offsetAnim.value
    val fade: Float get() = fadeAnim.value
}

@Composable
internal fun rememberActionBarMotion(visible: Boolean): ActionBarMotionState {
    val state = remember {
        ActionBarMotionState(
            offsetAnim = Animatable(if (visible) 1f else 0f),
            fadeAnim = Animatable(if (visible) 1f else 0f),
            rendered = visible,
        )
    }
    LaunchedEffect(visible) {
        val offsetSpec = spring(
            dampingRatio = DockMotion.ActionDamping,
            stiffness = DockMotion.Stiffness,
            visibilityThreshold = DockMotion.Threshold,
        )
        val fadeSpec = tween<Float>(DockMotion.ActionFadeMs, easing = LinearEasing)
        if (visible) {
            state.rendered = true
            coroutineScope {
                launch {
                    delay(DockMotion.ActionDelayMs)
                    state.offsetAnim.animateTo(1f, offsetSpec)
                }
                launch {
                    delay(DockMotion.ActionDelayMs)
                    state.fadeAnim.animateTo(1f, fadeSpec)
                }
            }
        } else if (state.rendered) {
            coroutineScope {
                launch { state.offsetAnim.animateTo(0f, offsetSpec) }
                launch { state.fadeAnim.animateTo(0f, fadeSpec) }
            }
            state.rendered = false
        }
    }
    return state
}
