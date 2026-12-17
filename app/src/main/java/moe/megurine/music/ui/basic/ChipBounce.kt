package moe.megurine.music.ui.basic
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class ChipBounce internal constructor(
    private val anim: Animatable<Float, AnimationVector1D>,
) {
    val scale: State<Float> = derivedStateOf { anim.value }
}

private const val PressedScale = 0.94f

private const val TapDipScale = 0.90f

private const val TapThresholdMs = 120L

private val PressSpring = spring<Float>(dampingRatio = 0.8f, stiffness = 600f)

@Composable
fun rememberChipBounce(interactionSource: MutableInteractionSource): ChipBounce {
    val anim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(interactionSource) {
        var pressedAt = 0L
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressedAt = System.currentTimeMillis()
                    scope.launch {
                        anim.animateTo(PressedScale, PressSpring)
                    }
                }

                is PressInteraction.Release -> {
                    val heldMs = System.currentTimeMillis() - pressedAt
                    scope.launch {
                        if (heldMs < TapThresholdMs) {
                            anim.animateTo(
                                targetValue = TapDipScale,
                                animationSpec = tween(
                                    durationMillis = 45,
                                    easing = LinearOutSlowInEasing,
                                ),
                            )
                        }
                        anim.animateTo(1f, PressSpring)
                    }
                }

                is PressInteraction.Cancel -> {
                    scope.launch {
                        anim.animateTo(1f, PressSpring)
                    }
                }
            }
        }
    }

    return remember(interactionSource) { ChipBounce(anim) }
}

@Composable
fun Modifier.chipBounce(bounce: ChipBounce): Modifier = this.graphicsLayer {
    val s = bounce.scale.value
    scaleX = s
    scaleY = s
}
