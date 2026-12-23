package moe.megurine.music.ui.components
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.utils.stableWindowInsets
import moe.megurine.music.ui.theme.AppColors

object GlassTopBarBandDefaults {
    const val BlurRadius: Float = 32f

    // 线性渐变让模糊在顶栏下方逐渐衰减，避免底边出现生硬截断。
    const val Curve: Float = 1f

    val RampDistance = 48.dp

    // 模糊带向顶栏下方多延伸 40dp，留出充足的柔和过渡区。
    val Overhang = 40.dp

    const val Headroom: Float = 1f

    val TransparentBrush: Brush = Brush.verticalGradient(
        listOf(AppColors.Transparent, AppColors.Transparent),
    )

    @Composable
    fun fallbackBrush(surface: Color): Brush = remember(surface) {
        Brush.verticalGradient(
            0f to surface.copy(alpha = 0.94f),
            0.5f to surface.copy(alpha = 0.55f),
            1f to AppColors.Transparent,
        )
    }
}

@Composable
fun rememberGlassTopBarBandStrength(
    scrollBehavior: ScrollBehavior?,
    expandable: Boolean,
    isContentScrolled: Boolean = false,
): () -> Float {
    if (expandable && scrollBehavior != null) {
        return remember(scrollBehavior) {
            { scrollBehavior.state.collapsedFraction.coerceIn(0f, 1f) }
        }
    }
    val density = LocalDensity.current
    val rampPx = with(density) { GlassTopBarBandDefaults.RampDistance.toPx() }
    val mask by animateFloatAsState(
        targetValue = if (isContentScrolled) 1f else 0f,
        animationSpec = tween(durationMillis = 100, easing = LinearEasing),
        label = "glassTopBarBandMask",
    )
    val behavior = scrollBehavior
    if (behavior != null) {
        return remember(behavior, rampPx) {
            { ((-behavior.state.contentOffset) / rampPx).coerceIn(0f, 1f) }
        }
    }
    return remember(mask) { { mask } }
}

@Composable
fun GlassTopBarBand(
    backdrop: Backdrop,
    advanced: Boolean,
    strength: () -> Float,
    modifier: Modifier = Modifier,
) {
    val surface = MiuixTheme.colorScheme.surface
    val active by remember(strength) { derivedStateOf { strength() > 0.01f } }
    if (advanced) {
        val blendColors = remember(surface) {
            listOf(BlendColorEntry(surface.copy(alpha = 0.3f)))
        }
        val colors = BlurDefaults.blurColors(blendColors = blendColors)
        val gradient = remember {
            ProgressiveBlur.Top.copy(curve = GlassTopBarBandDefaults.Curve)
        }
        Box(
            modifier = modifier
                .graphicsLayer { alpha = strength().coerceIn(0f, 1f) }
                .progressiveTextureBlur(
                    backdrop = backdrop,
                    shape = RectangleShape,
                    gradient = gradient,
                    blurRadius = GlassTopBarBandDefaults.BlurRadius,
                    colors = colors,
                    enabled = active,
                ),
        )
    } else {
        val brush = GlassTopBarBandDefaults.fallbackBrush(surface)
        Box(
            modifier = modifier
                .graphicsLayer { alpha = strength().coerceIn(0f, 1f) }
                .drawWithContent { drawRect(brush = brush) },
        )
    }
}

/**
 * 仅拦截顶栏本体范围内的触摸，避免顶栏收起后点击穿透到列表；
 * 模糊带向下延伸的过渡区域不拦截，保证列表可以正常滑动与点击。
 */
@Composable
private fun TopBarTouchBlocker(strength: () -> Float) {
    val active by remember(strength) { derivedStateOf { strength() > 0.01f } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(active) {
                if (!active) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = true)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            },
    )
}

@Composable
fun GlassTopBarBandHost(
    backdrop: Backdrop,
    advanced: Boolean,
    strength: () -> Float,
    bottomContentHeight: Dp? = null,
    bar: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val topInsets = stableWindowInsets()
    val overhangPx = with(density) { GlassTopBarBandDefaults.Overhang.roundToPx() }
    Layout(
        content = {
            TopBarTouchBlocker(strength = strength)
            GlassTopBarBand(
                backdrop = backdrop,
                advanced = advanced,
                strength = strength,
                modifier = Modifier.fillMaxSize(),
            )
            bar()
        },
    ) { measurables, constraints ->
        val barPlaceable = measurables[2].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val collapsedBasePx = topInsets.getTop(this) +
            with(this) { TopAppBarDefaults.CollapsedHeight.roundToPx() } +
            with(this) { (bottomContentHeight ?: 0.dp).roundToPx() }
        val barBasePx = if (bottomContentHeight != null) collapsedBasePx else barPlaceable.height
        val bandHeight = ((barBasePx.toFloat() + overhangPx) * GlassTopBarBandDefaults.Headroom)
            .toInt()
            .coerceAtLeast(1)
        val bandPlaceable = measurables[1].measure(Constraints.fixed(barPlaceable.width, bandHeight))
        // 触摸拦截区域只覆盖顶栏本体，不含向下延伸的模糊过渡带。
        val blockerPlaceable = measurables[0].measure(
            Constraints.fixed(barPlaceable.width, barPlaceable.height),
        )
        layout(barPlaceable.width, barPlaceable.height) {
            blockerPlaceable.placeRelative(0, 0)
            bandPlaceable.placeRelative(0, 0)
            barPlaceable.placeRelative(0, 0)
        }
    }
}
