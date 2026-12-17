package moe.megurine.music.ui.components
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun Modifier.edgeFadeMask(
    strength: () -> Float,
    width: Dp = 12.dp,
    maxFraction: Float = 0.18f,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val fadeWidth = width.toPx()
        val edgeFraction = (fadeWidth / size.width.coerceAtLeast(1f)).coerceIn(0f, maxFraction)
        onDrawWithContent {
            drawContent()
            val s = strength().coerceIn(0f, 1f)
            if (s > 0.001f) {
                val clear = Color.Black.copy(alpha = 1f - s)
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to clear,
                        edgeFraction to Color.Black,
                        1f - edgeFraction to Color.Black,
                        1f to clear,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }

fun Modifier.verticalEdgeFade(
    edgeHeight: Dp,
    edgeAlpha: Float = 0.2f,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fadePx = edgeHeight.toPx().coerceAtMost(size.height / 2f)
        if (fadePx <= 0f) return@drawWithContent
        val fraction = (fadePx / size.height).coerceIn(0f, 0.49f)
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color.Black.copy(alpha = edgeAlpha),
                    fraction * 0.35f to Color.Black.copy(alpha = 0.35f + edgeAlpha * 0.65f),
                    fraction * 0.7f to Color.Black.copy(alpha = 0.82f + edgeAlpha * 0.18f),
                    fraction to Color.Black,
                    1f - fraction to Color.Black,
                    1f - fraction * 0.7f to Color.Black.copy(alpha = 0.82f + edgeAlpha * 0.18f),
                    1f - fraction * 0.35f to Color.Black.copy(alpha = 0.35f + edgeAlpha * 0.65f),
                    1f to Color.Black.copy(alpha = edgeAlpha),
                ),
            ),
            blendMode = BlendMode.DstIn,
        )
    }

fun Modifier.bottomContentFade(
    startFromBottom: Dp,
    bottomAlpha: Float = 0.12f,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fadePx = startFromBottom.toPx().coerceAtMost(size.height)
        if (fadePx <= 0f) return@drawWithContent
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.Black,
                    0.25f to Color.Black.copy(alpha = 0.88f),
                    0.50f to Color.Black.copy(alpha = 0.62f),
                    0.75f to Color.Black.copy(alpha = 0.34f),
                    1.00f to Color.Black.copy(alpha = bottomAlpha),
                ),
                startY = size.height - fadePx,
                endY = size.height,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
