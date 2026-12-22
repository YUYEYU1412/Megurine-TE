package moe.megurine.music.ui.player
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import moe.megurine.music.ui.theme.AppColors
import java.util.WeakHashMap
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.sqrt

private val PlayerBackgroundFallback = AppColors.PlayerNeutralFallback
private const val PlayerBlurSizePx = 128
private const val PlayerBlurRadius = 25
private const val PlayerBlurSaturation = 1.5f
private const val PlayerBlurOverlayColor = 0x4D000000
private val playerBlurCache = WeakHashMap<Bitmap, Bitmap>()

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
    val blurred = remember(coverBitmap, soft) {
        if (!soft) {
            null
        } else {
            val source = coverBitmap.asAndroidBitmap()
            val bitmap = synchronized(playerBlurCache) { playerBlurCache[source] }
                ?: createBlurredCover(source).also { blurred ->
                    synchronized(playerBlurCache) { playerBlurCache[source] = blurred }
                }
            bitmap.asImageBitmap()
        }
    }
    val fade = tween<Color>(durationMillis = 300, easing = FastOutSlowInEasing)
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
        targetValue = palette?.bottom ?: AppColors.Black,
        animationSpec = fade,
        label = "bgBottom",
    )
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
    ) {
        if (blurred != null) {
            BlurredCoverBackdrop(blurred)
        }
    }
}

@Composable
private fun BlurredCoverBackdrop(bitmap: ImageBitmap) {
    var backdrop by remember { mutableStateOf(bitmap) }
    var incoming by remember { mutableStateOf<ImageBitmap?>(null) }
    val incomingAlpha = remember { Animatable(1f) }
    LaunchedEffect(bitmap) {
        val visible = incoming ?: backdrop
        if (visible === bitmap) {
            backdrop = bitmap
            incoming = null
            incomingAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        backdrop = visible
        incoming = bitmap
        incomingAlpha.snapTo(0f)
        incomingAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        )
        backdrop = bitmap
        incoming = null
        incomingAlpha.snapTo(1f)
    }
    Image(
        bitmap = backdrop,
        contentDescription = null,
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.Low,
    )
    incoming?.let { image ->
        Image(
            bitmap = image,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = incomingAlpha.value },
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Low,
        )
    }
}

private fun createBlurredCover(source: Bitmap): Bitmap {
    val sampled = Bitmap.createBitmap(
        PlayerBlurSizePx,
        PlayerBlurSizePx,
        Bitmap.Config.ARGB_8888,
    )
    val sourceSize = minOf(source.width, source.height)
    val sourceLeft = (source.width - sourceSize) / 2
    val sourceTop = (source.height - sourceSize) / 2
    val artworkPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(
            ColorMatrix().apply {
                setSaturation(PlayerBlurSaturation)
            },
        )
    }
    Canvas(sampled).apply {
        drawBitmap(
            source,
            Rect(sourceLeft, sourceTop, sourceLeft + sourceSize, sourceTop + sourceSize),
            RectF(
                0f,
                0f,
                PlayerBlurSizePx.toFloat(),
                PlayerBlurSizePx.toFloat(),
            ),
            artworkPaint,
        )
        drawColor(PlayerBlurOverlayColor, PorterDuff.Mode.OVERLAY)
        drawColor(PlayerBlurOverlayColor)
    }
    val blurred = blurCoverBitmap(sampled, PlayerBlurRadius)
    sampled.recycle()
    return blurred
}

private fun blurCoverBitmap(source: Bitmap, radius: Int): Bitmap {
    val width = source.width
    val height = source.height
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)
    val horizontalPixels = IntArray(pixels.size)
    var channelAverages = ByteArray(0)
    createBlurBoxSizes(radius).forEach { boxSize ->
        val boxRadius = boxSize / 2
        val averageCount = 255 * boxSize + 1
        if (channelAverages.size != averageCount) {
            channelAverages = ByteArray(averageCount) { sum -> (sum / boxSize).toByte() }
        }
        boxBlurHorizontal(
            source = pixels,
            destination = horizontalPixels,
            width = width,
            height = height,
            radius = boxRadius,
            channelAverages = channelAverages,
        )
        boxBlurVertical(
            source = horizontalPixels,
            destination = pixels,
            width = width,
            height = height,
            radius = boxRadius,
            channelAverages = channelAverages,
        )
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private fun createBlurBoxSizes(radius: Int): IntArray {
    val boundedRadius = radius.coerceIn(1, 25)
    val sigma = 0.4f * boundedRadius + 0.6f
    val passCount = 3
    val idealWidth = sqrt((12f * sigma * sigma / passCount) + 1f)
    var lowerWidth = floor(idealWidth).toInt()
    if (lowerWidth % 2 == 0) lowerWidth -= 1
    val upperWidth = lowerWidth + 2
    val lowerPassCount = round(
        (12f * sigma * sigma -
            passCount * lowerWidth * lowerWidth -
            4f * passCount * lowerWidth -
            3f * passCount) /
            (-4f * lowerWidth - 4f),
    ).toInt().coerceIn(0, passCount)
    return IntArray(passCount) { index ->
        if (index < lowerPassCount) lowerWidth else upperWidth
    }
}

private fun boxBlurHorizontal(
    source: IntArray,
    destination: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    channelAverages: ByteArray,
) {
    for (y in 0 until height) {
        val rowOffset = y * width
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = source[rowOffset + offset.coerceIn(0, width - 1)]
            alpha += color ushr 24 and 0xff
            red += color ushr 16 and 0xff
            green += color ushr 8 and 0xff
            blue += color and 0xff
        }
        for (x in 0 until width) {
            destination[rowOffset + x] = packAveragedArgb(
                alpha = alpha,
                red = red,
                green = green,
                blue = blue,
                channelAverages = channelAverages,
            )
            val removed = source[rowOffset + (x - radius).coerceIn(0, width - 1)]
            val added = source[rowOffset + (x + radius + 1).coerceIn(0, width - 1)]
            alpha += (added ushr 24 and 0xff) - (removed ushr 24 and 0xff)
            red += (added ushr 16 and 0xff) - (removed ushr 16 and 0xff)
            green += (added ushr 8 and 0xff) - (removed ushr 8 and 0xff)
            blue += (added and 0xff) - (removed and 0xff)
        }
    }
}

private fun boxBlurVertical(
    source: IntArray,
    destination: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    channelAverages: ByteArray,
) {
    for (x in 0 until width) {
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val color = source[offset.coerceIn(0, height - 1) * width + x]
            alpha += color ushr 24 and 0xff
            red += color ushr 16 and 0xff
            green += color ushr 8 and 0xff
            blue += color and 0xff
        }
        for (y in 0 until height) {
            destination[y * width + x] = packAveragedArgb(
                alpha = alpha,
                red = red,
                green = green,
                blue = blue,
                channelAverages = channelAverages,
            )
            val removed = source[(y - radius).coerceIn(0, height - 1) * width + x]
            val added = source[(y + radius + 1).coerceIn(0, height - 1) * width + x]
            alpha += (added ushr 24 and 0xff) - (removed ushr 24 and 0xff)
            red += (added ushr 16 and 0xff) - (removed ushr 16 and 0xff)
            green += (added ushr 8 and 0xff) - (removed ushr 8 and 0xff)
            blue += (added and 0xff) - (removed and 0xff)
        }
    }
}

private fun packAveragedArgb(
    alpha: Int,
    red: Int,
    green: Int,
    blue: Int,
    channelAverages: ByteArray,
): Int =
    (channelAverages[alpha].toInt() shl 24) or
        ((channelAverages[red].toInt() and 0xff) shl 16) or
        ((channelAverages[green].toInt() and 0xff) shl 8) or
        (channelAverages[blue].toInt() and 0xff)
