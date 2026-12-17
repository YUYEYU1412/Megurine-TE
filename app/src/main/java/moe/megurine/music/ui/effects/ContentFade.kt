package moe.megurine.music.ui.effects
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

const val ContentFadeMillis = 280

@Stable
class ContentFadeState<T> internal constructor(initial: List<T>, initialAlpha: Float = 1f) {
    var shown: List<T> by mutableStateOf(initial)
        private set

    private val anim = Animatable(initialAlpha)

    private var clearing = false
    private var pending: List<T>? = null

    val alpha: Float get() = anim.value

    suspend fun accept(next: List<T>) {
        if (clearing) {
            if (next.isNotEmpty()) pending = next
            return
        }
        if (next.isNotEmpty()) {
            shown = next
            anim.snapTo(1f)
            return
        }
        if (shown.isEmpty()) {
            anim.snapTo(1f)
            return
        }
        clearing = true
        val previous = shown
        anim.snapTo(1f)
        anim.animateTo(0f, tween(ContentFadeMillis, easing = FastOutSlowInEasing))
        shown = next
        anim.snapTo(1f)
        clearing = false
        pending?.let { restored ->

            if (restored != previous) {
                shown = restored
                anim.snapTo(1f)
            }
        }
        pending = null
    }

    suspend fun blink() {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(ContentFadeMillis, easing = FastOutSlowInEasing))
    }
}

@Composable
fun <T> rememberContentFade(source: List<T>): ContentFadeState<T> {
    val state = remember { ContentFadeState(source) }
    LaunchedEffect(source) { state.accept(source) }
    return state
}

fun Modifier.contentFade(state: ContentFadeState<*>): Modifier =
    graphicsLayer { alpha = state.alpha }

fun contentCrossfade(): ContentTransform =
    fadeIn(tween(ContentFadeMillis, easing = FastOutSlowInEasing)) togetherWith
        fadeOut(tween(ContentFadeMillis, easing = FastOutSlowInEasing))

@Composable
fun rememberLoadingAlpha(loading: Boolean, label: String = "loadingAlpha"): Float =
    animateFloatAsState(
        targetValue = if (loading) 1f else 0f,
        animationSpec = tween(ContentFadeMillis, easing = FastOutSlowInEasing),
        label = label,
    ).value
