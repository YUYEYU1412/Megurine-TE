package moe.megurine.music.ui.player
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private val PlayerBackgroundFallback = Color(0xFF6E6E73)

@Composable
internal fun PlayerBackground(
    flowMode: Boolean,
    flowDark: Boolean,
    coverBitmap: ImageBitmap?,
    palette: AlbumPalette?,
    advancedMaterial: Boolean,
    playing: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val flowState = rememberDynamicFlowBackgroundState()

    Box(
        modifier = modifier
            .fillMaxSize(),
    ) {
        Crossfade(
            targetState = flowMode,
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            label = "playerBgMode",
        ) { flow ->
            if (flow) {
                DynamicFlowBackground(
                    state = flowState,
                    artwork = remember(coverBitmap) { coverBitmap?.asAndroidBitmap() },
                    animate = playing,
                    modifier = Modifier.fillMaxSize(),
                    dark = flowDark,
                )
            } else {
                CoverBlurLayer(
                    coverBitmap = coverBitmap,
                    advancedMaterial = advancedMaterial,
                    palette = palette,
                )
            }
        }
    }
}

@Composable
private fun CoverBlurLayer(
    coverBitmap: ImageBitmap?,
    advancedMaterial: Boolean,
    palette: AlbumPalette?,
) {
    val soft = advancedMaterial && coverBitmap != null
    val fade = tween<Color>(durationMillis = 300, easing = FastOutSlowInEasing)
    // Keep the animated colors as States and only read them in the draw phase.
    // Reading them during composition would recompose this whole background every
    // frame while the palette fades, competing with the title/cover animations.
    val topColor = animateColorAsState(
        targetValue = palette?.top ?: PlayerBackgroundFallback.copy(alpha = 0.92f),
        animationSpec = fade,
        label = "bgTop",
    )
    val middleColor = animateColorAsState(
        targetValue = palette?.middle ?: PlayerBackgroundFallback.copy(alpha = 0.55f),
        animationSpec = fade,
        label = "bgMiddle",
    )
    val bottomColor = animateColorAsState(
        targetValue = palette?.bottom ?: Color.Black,
        animationSpec = fade,
        label = "bgBottom",
    )
    val topAlpha = if (soft) 0.82f else 1f
    val middleAlpha = if (soft) 0.78f else 1f
    val bottomAlpha = if (soft) 0.86f else 1f
    val blurPx = with(LocalDensity.current) { 48.dp.toPx() }

    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(
                            0f to topColor.value.copy(alpha = 1f),
                            0.42f to middleColor.value.copy(alpha = 1f),
                            1f to bottomColor.value.copy(alpha = 1f),
                        )
                    )
                },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.2f
                    scaleY = 1.2f
                    // Blur the crossfading cover once on the shared layer instead of
                    // blurring both full-screen images separately.
                    if (soft) {
                        renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                    }
                },
        ) {
            Crossfade(
                targetState = coverBitmap,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                label = "playerBgCover",
            ) { bitmap ->
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawRect(
                                    Brush.verticalGradient(
                                        0f to Color(0xFF6E6E73),
                                        1f to Color(0xFF1C1C1E),
                                    )
                                )
                            },
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(
                            0f to topColor.value.copy(alpha = topAlpha),
                            0.42f to middleColor.value.copy(alpha = middleAlpha),
                            1f to bottomColor.value.copy(alpha = bottomAlpha),
                        )
                    )
                },
        )
    }
}
