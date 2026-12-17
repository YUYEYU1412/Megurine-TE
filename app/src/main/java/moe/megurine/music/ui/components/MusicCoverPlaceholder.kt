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
            0f to Color(0xFF35313C),
            0.46f to Color(0xFF2A2C38),
            1f to Color(0xFF242B3D),
        )
    } else {
        arrayOf(
            0f to Color(0xFFFDF4F0),
            0.46f to Color(0xFFF6F4FB),
            1f to Color(0xFFE7EDFD),
        )
    }
    val warmGlow = if (dark) Color(0x40F0A48F) else Color(0xFFFFE9DF)
    val lavenderGlow = if (dark) Color(0x3D8B7FE8) else Color(0xFFE9E4FF)
    val blueGlow = if (dark) Color(0x335A7BD8) else Color(0xFFDCE6FF)
    val iconAlpha = if (dark) 0.72f else 0.64f
    val iconColors = if (dark) {
        listOf(
            Color(0xFFFFC4B0).copy(alpha = iconAlpha),
            Color(0xFFE5C6DD).copy(alpha = iconAlpha),
            Color(0xFFB9C4F2).copy(alpha = iconAlpha),
        )
    } else {
        listOf(
            Color(0xFFF6BFA8).copy(alpha = iconAlpha),
            Color(0xFFE3BDCD).copy(alpha = iconAlpha),
            Color(0xFFB4C2F5).copy(alpha = iconAlpha),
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
                    colors = listOf(warmGlow, Color.Transparent),
                    center = Offset(w * 0.12f, h * 0.08f),
                    radius = m * 1.05f,
                )
                val lavender = Brush.radialGradient(
                    colors = listOf(lavenderGlow, Color.Transparent),
                    center = Offset(w * 0.94f, h * 0.34f),
                    radius = m * 0.9f,
                )
                val blue = Brush.radialGradient(
                    colors = listOf(blueGlow, Color.Transparent),
                    center = Offset(w * 0.56f, h * 1.02f),
                    radius = m * 0.95f,
                )
                val shine = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = if (dark) 0.08f else 0.3f), Color.Transparent),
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
            tint = Color.Black,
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
