package moe.megurine.music.ui.components
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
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

    const val Curve: Float = 0.5f

    val RampDistance = 48.dp

    val Overhang = 16.dp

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
    // 顶栏收起后模糊带覆盖在歌曲列表上方，必须消费未被顶栏按钮用掉的触摸，
    // 否则点击模糊区域会穿透到后面的歌曲（曲库页的 GlassTopAppBar 自带拦截）。
    val active by remember(strength) { derivedStateOf { strength() > 0.01f } }
    val blockThroughClicks = Modifier.pointerInput(active) {
        if (!active) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = true)
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                event.changes.forEach { it.consume() }
                if (event.changes.none { it.pressed }) break
            }
        }
    }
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
                .then(blockThroughClicks)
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
                .then(blockThroughClicks)
                .graphicsLayer { alpha = strength().coerceIn(0f, 1f) }
                .drawWithContent { drawRect(brush = brush) },
        )
    }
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
            GlassTopBarBand(
                backdrop = backdrop,
                advanced = advanced,
                strength = strength,
                modifier = Modifier.fillMaxSize(),
            )
            bar()
        },
    ) { measurables, constraints ->
        val barPlaceable = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val collapsedBasePx = topInsets.getTop(this) +
            with(this) { TopAppBarDefaults.CollapsedHeight.roundToPx() } +
            with(this) { (bottomContentHeight ?: 0.dp).roundToPx() }
        val barBasePx = if (bottomContentHeight != null) collapsedBasePx else barPlaceable.height
        val bandHeight = ((barBasePx.toFloat() + overhangPx) * GlassTopBarBandDefaults.Headroom)
            .toInt()
            .coerceAtLeast(1)
        val bandPlaceable = measurables[0].measure(Constraints.fixed(barPlaceable.width, bandHeight))
        layout(barPlaceable.width, barPlaceable.height) {
            bandPlaceable.placeRelative(0, 0)
            barPlaceable.placeRelative(0, 0)
        }
    }
}
