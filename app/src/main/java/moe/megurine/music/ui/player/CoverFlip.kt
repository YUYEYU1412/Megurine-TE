package moe.megurine.music.ui.player
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.ui.components.MusicCoverPlaceholder

private const val FlipDurationMs = 400
private const val FlipOvershoot = 1.04f
private const val BlurEdgeFraction = 0.08f
private const val CoverFadeMs = 400
private const val CoverPlaceholderIconFraction = 0.46f

internal data class CoverFlipFrame(
    val showBack: Boolean,
    val rotationY: Float,
    val blurFraction: Float,

    val spinWeight: Float,
)

internal sealed interface CoverFace {
    class Bitmap(val image: ImageBitmap) : CoverFace
    data object Placeholder : CoverFace
}

private const val PlaceholderCoverKey = ""

internal fun coverFlipCameraDistance(width: Float, height: Float): Float =
    maxOf(width, height, 1f) * 3f / 72f

internal fun coverFlipFrame(progress: Float, direction: Int): CoverFlipFrame {
    val raw = progress
    val p = raw.coerceIn(0f, 1f)
    val showBack = p >= 0.5f
    val sign = if (direction < 0) -1f else 1f
    return CoverFlipFrame(
        showBack = showBack,
        rotationY = sign * (180f * raw - if (showBack) 180f else 0f),
        blurFraction = if (raw <= 0f || raw >= 1f) 0f else sin(PI * p).toFloat(),

        spinWeight = (1f - 2f * p).coerceAtLeast(0f),
    )
}

internal class CoverFlipState(
    initialValue: CoverFace,
    initialKey: String,
) {
    var front by mutableStateOf(initialValue)
        private set
    var back by mutableStateOf<CoverFace?>(null)
        private set

    private var frontKey: String = initialKey
    private var backKey: String? = null
    private var direction = 1
    private var initialResolved = initialKey != PlaceholderCoverKey
    val reveal = Animatable(if (initialResolved) 1f else 0f)
    var spinTrackKey: String? = null

    val progress = Animatable(1f)

    val isRunning: Boolean get() = back != null

    private val visibleIsBack by derivedStateOf { isRunning && progress.value >= 0.5f }

    val visibleValue: CoverFace get() = if (visibleIsBack) back ?: front else front

    val frame: CoverFlipFrame
        get() = coverFlipFrame(if (isRunning) progress.value else 0f, direction)

    fun setImmediate(value: CoverFace, key: String) {
        front = value
        frontKey = key
        back = null
        backKey = null
    }

    suspend fun transitionTo(value: CoverFace, key: String, requestedDirection: Int) {
        if (!initialResolved) {
            CoverSpinClock.resetForTrack(spinTrackKey ?: key)
            setImmediate(value, key)
            if (value is CoverFace.Bitmap) {
                initialResolved = true
                reveal.animateTo(1f, tween(CoverFadeMs, easing = FastOutSlowInEasing))
            }
            return
        }
        if (reveal.value < 1f) reveal.snapTo(1f)
        if (isRunning) {
            if (key == backKey) {
                back = value
                finish()
                return
            }
            if (progress.value < 0.5f) {
                if (key == frontKey) {
                    front = value
                    settleToFront()
                    return
                }
                back = value
                backKey = key
                finish()
                return
            }
            finish()
        }
        if (key == frontKey) {
            front = value
            return
        }

        progress.snapTo(0f)
        back = value
        backKey = key
        direction = if (requestedDirection < 0) -1 else 1
        finish()
    }

    private suspend fun settleToFront() {
        val remaining = (FlipDurationMs * progress.value).toInt().coerceAtLeast(1)
        progress.animateTo(0f, tween(remaining, easing = FastOutSlowInEasing))
        back = null
        backKey = null
    }

    private suspend fun finish() {
        val start = progress.value
        if (start < 1f) {
            val remaining = (FlipDurationMs * (1f - start)).toInt().coerceAtLeast(60)
            progress.animateTo(FlipOvershoot, tween(remaining, easing = FastOutSlowInEasing))
            progress.animateTo(
                1f,
                spring(dampingRatio = 1f, stiffness = 100f, visibilityThreshold = 0.001f),
            )
        } else {
            progress.animateTo(
                1f,
                spring(dampingRatio = 1f, stiffness = 100f, visibilityThreshold = 0.001f),
            )
        }
        val incoming = back
        if (incoming != null) {
            front = incoming
            frontKey = backKey ?: frontKey

            CoverSpinClock.resetForTrack(spinTrackKey ?: frontKey)
        }
        back = null
        backKey = null
    }
}

@Composable
internal fun FlippingCover(
    url: String?,
    enabled: Boolean,
    spin: Boolean,
    direction: Int,
    circular: Boolean,
    corner: Dp,
    contentDescription: String?,
    maxSize: Int = CoverSize.LARGE.decode,
    modifier: Modifier = Modifier,

    shape: Shape? = null,
    placeholderIconFraction: Float = CoverPlaceholderIconFraction,
    spinKey: String? = url,
) {
    if (enabled) {
        FlipCover(
            url = url,
            direction = direction,
            spin = spin,
            circular = circular,
            corner = corner,
            contentDescription = contentDescription,
            maxSize = maxSize,
            shape = shape,
            placeholderIconFraction = placeholderIconFraction,
            modifier = modifier,
            spinKey = spinKey,
        )
    } else {
        LaunchedEffect(spinKey) {
            if (spin) CoverSpinClock.resetForTrack(spinKey)
        }
        FadingCover(
            url = url,
            corner = corner,
            contentDescription = contentDescription,
            maxSize = maxSize,
            modifier = if (spin) {
                modifier.graphicsLayer { rotationZ = CoverSpinClock.angle }
            } else {
                modifier
            },
        )
    }
}

@Composable
private fun FadingCover(
    url: String?,
    corner: Dp,
    contentDescription: String?,
    maxSize: Int,
    modifier: Modifier,
) {
    var readyUrl by remember(url, maxSize) {
        mutableStateOf(
            url?.takeIf {
                CoverLoader.cached(it, maxSize) != null || CoverLoader.cachedBest(it) != null
            },
        )
    }
    val desiredUrl by rememberUpdatedState(url)
    LaunchedEffect(url) {
        if (url == null) {
            readyUrl = null
            return@LaunchedEffect
        }
        val decoded = CoverLoader.cached(url, maxSize)
            ?: CoverLoader.cachedBest(url)
            ?: CoverLoader.load(url, maxSize, foreground = true)
        if (decoded != null && desiredUrl == url) readyUrl = url
    }
    if (url == null) {
        CoverPlaceholderFace(
            corner = corner,
            iconFraction = CoverPlaceholderIconFraction,
            modifier = modifier,
        )
        return
    }
    Crossfade(
        targetState = readyUrl,
        animationSpec = tween(durationMillis = CoverFadeMs, easing = FastOutSlowInEasing),
        label = "coverCrossfade",
    ) { target ->
        if (target == null) {
            CoverPlaceholderFace(
                corner = corner,
                iconFraction = CoverPlaceholderIconFraction,
                modifier = modifier,
            )
        } else {
            NetCover(
                url = target,
                modifier = modifier,
                corner = corner,
                contentDescription = contentDescription,
                maxSize = maxSize,
                fadeIn = false,
            )
        }
    }
}

@Composable
private fun CoverPlaceholderFace(
    corner: Dp,
    iconFraction: Float,
    modifier: Modifier = Modifier,
) {
    MusicCoverPlaceholder(
        modifier = modifier,
        corner = corner,
        iconFraction = iconFraction,
    )
}

@Composable
private fun FlipCover(
    url: String?,
    direction: Int,
    spin: Boolean,
    circular: Boolean,
    corner: Dp,
    contentDescription: String?,
    maxSize: Int,
    shape: Shape?,
    placeholderIconFraction: Float,
    modifier: Modifier,
    spinKey: String?,
) {
    val key = url ?: PlaceholderCoverKey
    val cached = remember(key, maxSize) {
        url?.let { CoverLoader.cached(it, maxSize) }?.let { CoverFace.Bitmap(it) }
    }
    val flip = remember {
        CoverFlipState(cached ?: CoverFace.Placeholder, if (cached != null) key else PlaceholderCoverKey)
    }
    val latestDirection by rememberUpdatedState(direction)
    flip.spinTrackKey = spinKey
    val mountSpinKey = remember { spinKey }
    LaunchedEffect(Unit) {
        if (spin) CoverSpinClock.resetForTrack(mountSpinKey)
    }

    LaunchedEffect(key) {
        if (url == null) {
            flip.setImmediate(CoverFace.Placeholder, PlaceholderCoverKey)
            return@LaunchedEffect
        }
        val target = CoverLoader.cached(url, maxSize) ?: CoverLoader.load(url, maxSize, foreground = true)
        // 封面不存在或解码失败时必须翻回占位图，否则会残留上一首歌的封面。
        if (target == null) {
            flip.transitionTo(CoverFace.Placeholder, PlaceholderCoverKey, latestDirection)
            return@LaunchedEffect
        }
        flip.transitionTo(CoverFace.Bitmap(target), url, latestDirection)
    }

    val face = if (url == null) CoverFace.Placeholder else flip.visibleValue
    Box(
        modifier = modifier.graphicsLayer {
            val current = flip.frame
            rotationY = if (url == null) 0f else current.rotationY

            rotationZ = if (spin && url != null) CoverSpinClock.angle * current.spinWeight else 0f
            cameraDistance = coverFlipCameraDistance(size.width, size.height)

            clip = false
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (shape != null) {
                        Modifier.clip(shape)
                    } else {
                        Modifier.coverFrame(circular, corner)
                    },
                )
                .graphicsLayer {
                    val current = flip.frame
                    val radius = if (url == null) 0f else minOf(size.width, size.height) *
                        BlurEdgeFraction * current.blurFraction
                    renderEffect = if (radius > 0.1f) {
                        BlurEffect(radius, radius, TileMode.Clamp)
                    } else {
                        null
                    }
                },
        ) {
            when (face) {
                is CoverFace.Bitmap -> {
                    val reveal = flip.reveal.value
                    if (reveal < 1f) {
                        CoverPlaceholderFace(
                            corner = 0.dp,
                            iconFraction = placeholderIconFraction,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { alpha = 1f - reveal },
                        )
                    }
                    Image(
                        bitmap = face.image,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = reveal },
                    )
                }

                CoverFace.Placeholder -> CoverPlaceholderFace(
                    corner = 0.dp,
                    iconFraction = placeholderIconFraction,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
