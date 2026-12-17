package moe.megurine.music.ui.player
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun ImmersiveCoverBleed(
    bitmap: ImageBitmap?,
    bounds: () -> Rect,
    alpha: () -> Float,
    modifier: Modifier = Modifier,
) {
    val image = bitmap ?: return

    val contentFade = remember(image) { Animatable(0.72f) }
    LaunchedEffect(image) {
        contentFade.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
    }

    val density = LocalDensity.current
    val skirtPx = with(density) { BleedSkirt.toPx() }
    val blurPx = with(density) { BleedBlurRadius.toPx() }

    Box(
        modifier = modifier

            .fillMaxWidth()
            .height(BleedBandHeight)
            .graphicsLayer {
                val rect = bounds()
                val a = alpha()

                translationY = rect.bottom - rect.height * ImmersiveCoverFeather * BleedAnchor
                this.alpha = a * contentFade.value
                compositingStrategy = CompositingStrategy.Offscreen

                renderEffect = if (a * contentFade.value > 0.002f) {
                    BlurEffect(blurPx, blurPx, TileMode.Clamp)
                } else {
                    null
                }
            }
            .drawBehind {
                if (alpha() * contentFade.value <= 0.002f) return@drawBehind
                val rect = bounds()
                val featherStart = rect.height * ImmersiveCoverFeather
                val top = rect.bottom - featherStart * BleedAnchor
                val band = size.height.coerceAtLeast(1f)

                val scale = max(rect.width / image.width, rect.height / image.height)
                val drawWidth = image.width * scale
                val drawHeight = image.height * scale
                drawImage(
                    image = image,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(image.width, image.height),
                    dstOffset = IntOffset(
                        (rect.center.x - drawWidth / 2f).roundToInt(),
                        (rect.center.y - drawHeight / 2f - top).roundToInt(),
                    ),
                    dstSize = IntSize(drawWidth.roundToInt(), drawHeight.roundToInt()),
                    filterQuality = FilterQuality.Low,
                )

                val fadeInEnd = (featherStart * (BleedAnchor - 1f)).coerceAtLeast(1f)
                val skirt = skirtPx.coerceAtLeast(1f)
                val stops = Array(TailStopCount) { index ->
                    val t = index / (TailStopCount - 1f)
                    val y = t * band
                    val rise = smoothstep((y / fadeInEnd).coerceIn(0f, 1f))
                    val fall = if (y <= fadeInEnd) {
                        0f
                    } else {
                        smoothstep(((y - fadeInEnd) / skirt).coerceIn(0f, 1f))
                    }
                    t to Color.Black.copy(alpha = (rise * (1f - fall)).coerceIn(0f, 1f))
                }
                drawRect(
                    brush = Brush.verticalGradient(*stops),
                    blendMode = BlendMode.DstIn,
                )
            },
    )
}

internal const val ImmersiveCoverFeather = 0.14f

private const val TailStopCount = 13

private const val BleedAnchor = 1.35f

internal fun smoothstep(t: Float): Float = t * t * (3f - 2f * t)

private val BleedBandHeight = 320.dp

private val BleedSkirt = 180.dp

private val BleedBlurRadius = 44.dp

internal const val ImmersiveLandscapeFeather = 0.28f

internal fun immersiveRightFeatherBrush(
    edge: Float = ImmersiveLandscapeFeather,
    startX: Float = 0f,
    endX: Float = Float.POSITIVE_INFINITY,
): Brush {
    val fade = edge.coerceIn(0.001f, 0.999f)
    val stops = ArrayList<Pair<Float, Color>>(TailStopCount + 1)
    stops += 0f to Color.Black
    stops += (1f - fade) to Color.Black
    for (index in 1 until TailStopCount) {
        val t = index / (TailStopCount - 1f)
        stops += ((1f - fade) + fade * t) to Color.Black.copy(alpha = 1f - smoothstep(t))
    }
    return Brush.horizontalGradient(
        *stops.toTypedArray(),
        startX = startX,
        endX = endX,
    )
}

internal fun immersiveFeatherBrush(
    feather: Float,
    startY: Float = 0f,
    endY: Float = Float.POSITIVE_INFINITY,
): Brush {
    val edge = feather.coerceIn(0f, 0.5f)
    if (edge <= 0.001f) {
        return Brush.verticalGradient(
            0f to Color.Black,
            1f to Color.Black,
            startY = startY,
            endY = endY,
        )
    }
    val stops = ArrayList<Pair<Float, Color>>(TailStopCount * 2)
    for (index in 0 until TailStopCount) {
        val t = index / (TailStopCount - 1f)
        stops += (edge * t) to Color.Black.copy(alpha = smoothstep(t))
    }
    for (index in 0 until TailStopCount) {
        val t = index / (TailStopCount - 1f)
        stops += ((1f - edge) + edge * t) to Color.Black.copy(alpha = 1f - smoothstep(t))
    }
    return Brush.verticalGradient(*stops.toTypedArray(), startY = startY, endY = endY)
}
