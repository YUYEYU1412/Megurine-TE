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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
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

object GlassTopBarBandDefaults {
    const val BlurRadius: Float = 80f

    const val Curve: Float = 0.25f

    val RampDistance = 48.dp

    val Overhang = 20.dp

    const val Headroom: Float = 1.2f

    const val BlurEndFraction: Float = 0.80f

    private const val FadeMaskStart: Float = 0.66f

    private const val FallbackMaxAlpha = 0.90f

    val TransparentBrush: Brush = Brush.verticalGradient(
        listOf(Color.Transparent, Color.Transparent),
    )

    val FadeMaskBrush: Brush = Brush.verticalGradient(
        0f to Color.Black,
        FadeMaskStart to Color.Black,
        1f to Color.Transparent,
    )

    @Composable
    fun scrimBrush(surface: Color): Brush = remember(surface) {
        Brush.verticalGradient(
            0f to surface.copy(alpha = 0.50f),
            0.25f to surface.copy(alpha = 0.44f),
            0.5f to surface.copy(alpha = 0.32f),
            0.75f to surface.copy(alpha = 0.16f),
            0.9f to surface.copy(alpha = 0.05f),
            1f to Color.Transparent,
        )
    }

    @Composable
    fun fallbackBrush(surface: Color): Brush = remember(surface) {
        val stops = List(17) { it / 16f }
        val colorStops = stops.map { t ->
            val fade = t * t * t * (t * (t * 6f - 15f) + 10f)
            t to surface.copy(alpha = FallbackMaxAlpha * (1f - fade))
        }
        Brush.verticalGradient(colorStops = colorStops.toTypedArray())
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
    if (advanced) {
        val blendColors = remember(surface) {
            listOf(BlendColorEntry(surface.copy(alpha = 0.2f)))
        }
        val colors = BlurDefaults.blurColors(blendColors = blendColors)
        val gradient = remember {
            ProgressiveBlur.Top.copy(
                endFraction = GlassTopBarBandDefaults.BlurEndFraction,
                curve = GlassTopBarBandDefaults.Curve,
            )
        }
        val scrim = GlassTopBarBandDefaults.scrimBrush(surface)
        val fadeMask = GlassTopBarBandDefaults.FadeMaskBrush
        val active by remember(strength) { derivedStateOf { strength() > 0.001f } }
        Box(
            modifier = modifier
                .graphicsLayer {
                    alpha = strength().coerceIn(0f, 1f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }

                .drawWithContent {
                    drawContent()
                    if (active) drawRect(brush = fadeMask, blendMode = BlendMode.DstIn)
                },
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .progressiveTextureBlur(
                        backdrop = backdrop,
                        shape = RectangleShape,
                        gradient = gradient,
                        blurRadius = GlassTopBarBandDefaults.BlurRadius,
                        colors = colors,
                        enabled = active,
                    )
                    .drawWithContent {
                        drawContent()
                        if (active) drawRect(brush = scrim)
                    },
            )
        }
    } else {
        val brush = GlassTopBarBandDefaults.fallbackBrush(surface)
        Box(
            modifier = modifier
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
    val topInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.captionBar)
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
