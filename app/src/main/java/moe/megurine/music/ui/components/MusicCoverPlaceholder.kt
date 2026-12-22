package moe.megurine.music.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.megurine.music.ui.utils.isAppDarkTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.symbol.toImageVector
import moe.megurine.music.ui.theme.AppColors

@Composable
fun MusicCoverPlaceholder(
    modifier: Modifier = Modifier,
    corner: Dp = 12.dp,
    iconFraction: Float = 0.46f,
) {
    val dark = isAppDarkTheme()
    val shape = remember(corner) { RoundedCornerShape(corner) }
    val icon = remember { MiuixIcons.Symbol.Music2.toImageVector() }
    val baseColors = if (dark) {
        arrayOf(
            0f to AppColors.PlaceholderDarkStart,
            0.46f to AppColors.PlaceholderDarkMiddle,
            1f to AppColors.PlaceholderDarkEnd,
        )
    } else {
        arrayOf(
            0f to AppColors.PlaceholderLightStart,
            0.46f to AppColors.PlaceholderLightMiddle,
            1f to AppColors.PlaceholderLightEnd,
        )
    }
    val warmGlow = if (dark) AppColors.PlaceholderWarmGlowDark else AppColors.PlaceholderWarmGlowLight
    val lavenderGlow = if (dark) AppColors.PlaceholderLavenderGlowDark else AppColors.PlaceholderLavenderGlowLight
    val blueGlow = if (dark) AppColors.PlaceholderBlueGlowDark else AppColors.PlaceholderBlueGlowLight
    val iconAlpha = if (dark) 0.72f else 0.64f
    val iconColors = if (dark) {
        listOf(
            AppColors.PlaceholderIconPeachDark.copy(alpha = iconAlpha),
            AppColors.PlaceholderIconPinkDark.copy(alpha = iconAlpha),
            AppColors.PlaceholderIconBlueDark.copy(alpha = iconAlpha),
        )
    } else {
        listOf(
            AppColors.PlaceholderIconPeachLight.copy(alpha = iconAlpha),
            AppColors.PlaceholderIconPinkLight.copy(alpha = iconAlpha),
            AppColors.PlaceholderIconBlueLight.copy(alpha = iconAlpha),
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val m = minOf(w, h)
                val cornerPx = corner.toPx().coerceAtMost(m / 2f)
                val stroke = 1.dp.toPx()
                val frameCorner = (cornerPx - stroke / 2f).coerceAtLeast(0f)
                val frameSize = Size((w - stroke).coerceAtLeast(0f), (h - stroke).coerceAtLeast(0f))
                val base = Brush.linearGradient(
                    colorStops = baseColors,
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                )
                val warm = Brush.radialGradient(
                    colors = listOf(warmGlow, AppColors.Transparent),
                    center = Offset(w * 0.12f, h * 0.08f),
                    radius = m * 1.05f,
                )
                val lavender = Brush.radialGradient(
                    colors = listOf(lavenderGlow, AppColors.Transparent),
                    center = Offset(w * 0.94f, h * 0.34f),
                    radius = m * 0.9f,
                )
                val blue = Brush.radialGradient(
                    colors = listOf(blueGlow, AppColors.Transparent),
                    center = Offset(w * 0.56f, h * 1.02f),
                    radius = m * 0.95f,
                )
                val shine = Brush.linearGradient(
                    colors = listOf(AppColors.White.copy(alpha = if (dark) 0.08f else 0.3f), AppColors.Transparent),
                    start = Offset(w * 0.18f, 0f),
                    end = Offset(w * 0.72f, h * 0.62f),
                )
                val edgeColors = baseColors.map { (stop, color) ->
                    stop to color.copy(alpha = if (dark) 0.35f else 0.5f)
                }.toTypedArray()
                val edge = Brush.linearGradient(
                    colorStops = edgeColors,
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                )
                onDrawBehind {
                    drawRect(brush = base)
                    drawRect(brush = warm)
                    drawRect(brush = lavender)
                    drawRect(brush = blue)
                    drawRect(brush = shine)
                    drawRoundRect(
                        brush = edge,
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = frameSize,
                        cornerRadius = CornerRadius(frameCorner),
                        style = Stroke(width = stroke),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AppColors.Black,
            modifier = Modifier
                .fillMaxSize(iconFraction)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithCache {
                    val brush = Brush.linearGradient(
                        colors = iconColors,
                        start = Offset(size.width, 0f),
                        end = Offset(0f, size.height),
                    )
                    onDrawWithContent {
                        drawContent()
                        drawRect(brush = brush, blendMode = BlendMode.SrcIn)
                    }
                },
        )
    }
}
