package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.theme.AppColors

private const val ALBUM_FAN_PORTRAIT_RADIUS = 3
private const val ALBUM_FAN_LANDSCAPE_RADIUS = 4
private const val ALBUM_FAN_ANGLE_PER_SLOT = 14f
private const val ALBUM_FAN_SCALE_STEP = 0.12f
private const val ALBUM_FAN_FADE_SPAN = 0.45f
private const val ALBUM_FAN_SPACING_TO_CARD = 0.15f
private const val ALBUM_FAN_CAMERA_DISTANCE = 39.6f
private const val ALBUM_FAN_CYCLE_MS = 3_200L
private const val ALBUM_FAN_MANUAL_PAUSE_MS = 8_000L
private const val ALBUM_FAN_EXIT_TRAVEL_MS = 420
private const val ALBUM_FAN_PER_SLOT_MS = 180

private val AlbumFanMaxCardWidth = 360.dp
private val AlbumFanStageExtraHeight = 18.dp
private val AlbumFanCardShape = RoundedCornerShape(14.dp)
private val AlbumFanEasing = CubicBezierEasing(0.22f, 0.9f, 0.24f, 1f)

private enum class AlbumFanFeather { None, Neighbor, Front }

internal fun albumFanSlot(index: Int, focus: Float, count: Int, radius: Float): Float {
    val center = radius + 0.5f
    val raw = (index - focus + center) % count
    val wrapped = if (raw < 0f) raw + count else raw
    return wrapped - center
}

internal fun albumFanRotation(slot: Float): Float = -slot * ALBUM_FAN_ANGLE_PER_SLOT

internal fun albumFanScale(slot: Float): Float =
    (1f - abs(slot) * ALBUM_FAN_SCALE_STEP).coerceAtLeast(0.5f)

internal fun albumFanAlpha(slot: Float, radius: Float): Float {
    val distance = abs(slot)
    if (distance <= radius) return 1f
    if (distance >= radius + ALBUM_FAN_FADE_SPAN) return 0f
    val t = (distance - radius) / ALBUM_FAN_FADE_SPAN
    return 1f - t * t * (3f - 2f * t)
}

internal fun albumFanCycleRadius(count: Int, maxRadius: Int): Float =
    if (count <= 2) 1f else minOf(maxRadius, (count - 1) / 2).toFloat()

internal fun albumFanCardRatio(radius: Float): Float {
    val scale = albumFanScale(radius)
    return 0.5f / (radius * ALBUM_FAN_SPACING_TO_CARD + scale / 2f)
}

internal fun albumFanSlotFor(index: Int, focus: Float, count: Int, radius: Float): Float =
    if (count == 2) index - focus else albumFanSlot(index, focus, count, radius)

private fun albumFanTween(distance: Float): TweenSpec<Float> =
    tween(
        durationMillis = ALBUM_FAN_EXIT_TRAVEL_MS + (abs(distance) * ALBUM_FAN_PER_SLOT_MS).roundToInt(),
        easing = AlbumFanEasing,
    )

@Composable
internal fun AlbumBanner(
    albums: List<FavoriteAlbum>,
    onOpen: (FavoriteAlbum) -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = true,
) {
    val configuration = LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val maxRadius = if (landscape) ALBUM_FAN_LANDSCAPE_RADIUS else ALBUM_FAN_PORTRAIT_RADIUS
    val maxCards = maxRadius * 2 + 2
    val fan = remember(albums, maxCards) {
        albums.asReversed().distinctBy { it.stableKey }.take(maxCards)
    }
    if (fan.isEmpty()) return
    val fanIds = remember(fan) { fan.map { it.stableKey } }
    val count = fan.size
    val canCycle = count >= 2
    val fanRadius = albumFanCycleRadius(count, maxRadius)
    val focus = remember(fanIds) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var pausedUntil by remember(fanIds) { mutableLongStateOf(0L) }
    val windowFocused = LocalWindowInfo.current.isWindowFocused

    LaunchedEffect(fanIds, canCycle, windowFocused, active) {
        if (!canCycle || !windowFocused || !active) return@LaunchedEffect
        while (isActive) {
            val remaining = pausedUntil - SystemClock.elapsedRealtime()
            delay(maxOf(ALBUM_FAN_CYCLE_MS, remaining))
            if (SystemClock.elapsedRealtime() < pausedUntil) continue
            val next = if (count == 2) 1f - focus.targetValue else focus.targetValue + 1f
            focus.animateTo(next, albumFanTween(abs(next - focus.value)))
        }
    }

    fun pauseAuto() {
        pausedUntil = SystemClock.elapsedRealtime() + ALBUM_FAN_MANUAL_PAUSE_MS
    }

    AlbumFanStage(
        fan = fan,
        canCycle = canCycle,
        radius = fanRadius,
        cardRadius = maxRadius.toFloat(),
        focus = focus,
        onSelect = { index ->
            val album = fan[index]
            val target = focus.targetValue
            val targetSlot = if (canCycle) {
                albumFanSlotFor(index, target, count, fanRadius)
            } else {
                index - (count - 1) / 2f
            }
            when {
                !canCycle -> onOpen(album)
                abs(targetSlot) < 0.5f -> onOpen(album)
                else -> {
                    pauseAuto()
                    scope.launch {
                        val next = target + targetSlot
                        focus.animateTo(next, albumFanTween(abs(next - focus.value)))
                    }
                }
            }
        },
        onSwipe = { direction ->
            if (canCycle) {
                pauseAuto()
                scope.launch {
                    val target = focus.targetValue
                    val next = if (count == 2) {
                        val candidate = target + direction
                        if (candidate in 0f..1f) candidate else 1f - target
                    } else {
                        target + direction
                    }
                    focus.animateTo(next, albumFanTween(abs(next - focus.value)))
                }
            }
        },
        active = active,
        modifier = modifier,
    )
}

@Composable
private fun AlbumFanStage(
    fan: List<FavoriteAlbum>,
    canCycle: Boolean,
    radius: Float,
    cardRadius: Float,
    focus: Animatable<Float, AnimationVector1D>,
    onSelect: (Int) -> Unit,
    onSwipe: (Int) -> Unit,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val currentOnSwipe by rememberUpdatedState(onSwipe)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val ratio = albumFanCardRatio(cardRadius)
        val maxCardWidth = AlbumFanMaxCardWidth * (ratio / albumFanCardRatio(2f))
        val cardWidth = (maxWidth * ratio).coerceAtMost(maxCardWidth)
        val stageHeight = cardWidth + AlbumFanStageExtraHeight
        val density = LocalDensity.current
        val spacingPx = with(density) { (cardWidth * ALBUM_FAN_SPACING_TO_CARD).toPx() }
        val swipeThresholdPx = with(density) { 42.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stageHeight)
                .pointerInput(canCycle, swipeThresholdPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        var totalX = 0f
                        var totalY = 0f
                        var claimed = false
                        var switched = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            totalX += change.positionChange().x
                            totalY += change.positionChange().y
                            if (!claimed && abs(totalX) > viewConfiguration.touchSlop &&
                                abs(totalX) > abs(totalY)
                            ) {
                                claimed = true
                            }
                            if (claimed) {
                                change.consume()
                                if (!switched && abs(totalX) >= swipeThresholdPx) {
                                    currentOnSwipe(if (totalX < 0f) 1 else -1)
                                    switched = true
                                }
                            }
                            if (event.changes.none { it.pressed }) break
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val frontIndex by remember(fan.size, canCycle, focus) {
                derivedStateOf {
                    if (!canCycle) {
                        0
                    } else {
                        val count = fan.size
                        ((focus.targetValue.roundToInt() % count) + count) % count
                    }
                }
            }
            fan.forEachIndexed { index, album ->
                val staticSlot = index - (fan.size - 1) / 2f
                val slot = if (canCycle) {
                    albumFanSlotFor(index, focus.targetValue, fan.size, radius)
                } else {
                    staticSlot
                }
                val feather = when {
                    index == frontIndex -> AlbumFanFeather.Front
                    canCycle && fan.size > 1 && (
                        index == (frontIndex - 1 + fan.size) % fan.size ||
                            index == (frontIndex + 1) % fan.size
                        ) -> AlbumFanFeather.Neighbor
                    else -> AlbumFanFeather.None
                }
                key(album.stableKey) {
                    AlbumFanCard(
                        album = album,
                        slot = slot,
                        staticSlot = staticSlot,
                        cyclic = canCycle,
                        focus = focus,
                        index = index,
                        count = fan.size,
                        radius = radius,
                        cardWidth = cardWidth,
                        spacingPx = spacingPx,
                        active = active,
                        feather = feather,
                        onClick = { onSelect(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumFanCard(
    album: FavoriteAlbum,
    slot: Float,
    staticSlot: Float,
    cyclic: Boolean,
    focus: Animatable<Float, AnimationVector1D>,
    index: Int,
    count: Int,
    radius: Float,
    cardWidth: Dp,
    spacingPx: Float,
    active: Boolean,
    feather: AlbumFanFeather,
    onClick: () -> Unit,
) {
    val appActions = LocalAppActions.current
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val coverUrl = remember(album.cover) {
        appActions.stream.sizedCover(album.cover, CoverSize.MEDIUM.request).ifBlank { null }
    }
    val distance = abs(slot)
    val sideScrim = if (distance < 0.5f) 0f else (0.18f + distance * 0.06f).coerceAtMost(0.32f)
    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(cardWidth)
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                val liveSlot = if (cyclic) {
                    albumFanSlotFor(index, focus.value, count, radius)
                } else {
                    staticSlot
                }
                translationX = liveSlot * spacingPx
                rotationY = albumFanRotation(liveSlot)
                cameraDistance = ALBUM_FAN_CAMERA_DISTANCE
                val liveScale = albumFanScale(liveSlot)
                scaleX = liveScale
                scaleY = liveScale
                alpha = if (cyclic) albumFanAlpha(liveSlot, radius) else 1f
            }
            .zIndex(10f - distance)
            .clip(AlbumFanCardShape)
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    ) {
        NetCover(
            url = coverUrl,
            modifier = Modifier.fillMaxSize(),
            corner = 0.dp,
            maxSize = CoverSize.MEDIUM.decode,
            pinned = true,
            active = active,
        )
        if (advancedMaterial && feather != AlbumFanFeather.None) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (feather == AlbumFanFeather.Front) 1f else 0f
                    }
                    .blur(38.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.58f to AppColors.Transparent,
                                    0.74f to AppColors.Black,
                                    1.0f to AppColors.Black,
                                )
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                NetCover(
                    url = coverUrl,
                    modifier = Modifier.fillMaxSize(),
                    corner = 0.dp,
                    maxSize = CoverSize.MEDIUM.decode,
                    pinned = true,
                    active = active,
                    placeholder = false,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.45f to AppColors.Transparent,
                            1.0f to AppColors.Black.copy(alpha = if (advancedMaterial) 0.40f else 0.62f),
                        )
                    )
                ),
        )
        if (sideScrim > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppColors.Black.copy(alpha = sideScrim)),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
        ) {
            Text(
                text = album.name,
                color = AppColors.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
