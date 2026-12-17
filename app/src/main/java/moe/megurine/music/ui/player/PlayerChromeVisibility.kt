package moe.megurine.music.ui.player
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics

@Composable
internal fun playerChromeAlpha(visible: Boolean): State<Float> =
    animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (visible) ChromeFadeMs else ChromeFadeMs - 60,
            easing = if (visible) FastOutSlowInEasing else LinearOutSlowInEasing,
        ),
        label = "playerChromeAlpha",
    )

@Composable
internal fun Modifier.playerChromeVisibility(visible: Boolean): Modifier {
    val contentAlpha by playerChromeAlpha(visible)
    return graphicsLayer { alpha = contentAlpha }
        .then(if (visible) Modifier else Modifier.clearAndSetSemantics {})
}
