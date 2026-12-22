package moe.megurine.music.ui.screens
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.ui.effects.miuix.CardGlassStyle
import moe.megurine.music.ui.player.AlbumPalette
import moe.megurine.music.ui.player.AlbumPaletteExtractor
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import moe.megurine.music.ui.theme.AppColors
import moe.megurine.music.ui.theme.contrastRatio

internal data class AlbumArtwork(
    val bitmap: ImageBitmap,
    val palette: AlbumPalette?,
    /** 文字实际覆盖的封面下半区是深色还是浅色，用于标题反色，独立于整图主题色。 */
    val heroTextOnDark: Boolean,
)

/**
 * 采样封面「标题大致覆盖区」的平均亮度，作为反色的辅助信号。
 *
 * 注意：Hero 里标题下方封面被羽化到透明，露出的其实是页面背景色，
 * 所以这个采样只作为辅助，真正的主判据是页面背景色（见 AlbumScreen 的 heroDark）。
 * 采样区间对齐标题实际所在的 55%~80%，不再取到最底部（那里几乎全是透明）。
 */
private fun detectHeroTextOnDark(bitmap: ImageBitmap): Boolean {
    val androidBitmap = bitmap.asAndroidBitmap()
    val width = androidBitmap.width
    val height = androidBitmap.height
    if (width <= 0 || height <= 0) return true
    val fromY = (height * 0.55f).toInt().coerceAtMost(height - 1)
    val toY = (height * 0.80f).toInt().coerceIn(fromY, height - 1)
    val stepX = maxOf(1, width / 72)
    val stepY = maxOf(1, (toY - fromY) / 24)
    var sum = 0.0
    var count = 0
    var darkPixels = 0
    var y = fromY
    while (y <= toY) {
        var x = 0
        while (x < width) {
            val pixel = androidBitmap.getPixel(x, y)
            if ((pixel ushr 24) >= 0x80) {
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                val lum = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
                sum += lum
                if (lum < 0.36) darkPixels++
                count++
            }
            x += stepX
        }
        y += stepY
    }
    if (count == 0) return true
    val avg = sum / count
    val darkRatio = darkPixels.toFloat() / count
    // 中位偏向：平均亮度偏暗，或暗像素占比过半，都认为是深色区域。
    return avg < 0.42f || darkRatio > 0.55f
}

internal fun musicArtworkSurface(dominant: Color): Color {
    val dark = dominant.luminance() < 0.38f
    return lerp(dominant, if (dark) AppColors.Black else AppColors.White, if (dark) 0.38f else 0.36f)
}

@Composable
internal fun rememberAlbumArtwork(cover: String?): AlbumArtwork? {
    var artwork by remember { mutableStateOf<AlbumArtwork?>(null) }
    LaunchedEffect(cover) {
        val url = cover?.takeIf { it.isNotBlank() }
        if (url == null) {
            artwork = null
            return@LaunchedEffect
        }
        artwork = null
        val bitmap = runCatching {
            withContext(Dispatchers.Default) {
                CoverLoader.load(url, maxSize = CoverSize.MEDIUM.decode, foreground = true)
            }
        }.getOrNull() ?: return@LaunchedEffect
        val palette = withContext(Dispatchers.Default) {
            runCatching { AlbumPaletteExtractor.paletteOf(bitmap.asAndroidBitmap()) }.getOrNull()
        }
        val heroTextOnDark = withContext(Dispatchers.Default) {
            runCatching { detectHeroTextOnDark(bitmap) }.getOrDefault(true)
        }
        artwork = AlbumArtwork(
            bitmap = bitmap,
            palette = palette,
            heroTextOnDark = heroTextOnDark,
        )
    }
    return artwork
}






internal fun albumControlColors(palette: AlbumPalette?, dark: Boolean): Colors {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val accentRaw = palette?.accent ?: base.primary
    val primary = if (dark) accentRaw else lerp(accentRaw, AppColors.Black, 0.22f)
    val dominant = palette?.dominant ?: accentRaw
    val surface = if (dark) {
        lerp(base.surface, dominant, 0.08f)
    } else {
        lerp(base.surface, dominant, 0.05f)
    }
    val surfaceVariant = if (dark) {
        lerp(base.surfaceVariant, dominant, 0.18f)
    } else {
        lerp(base.surfaceVariant, dominant, 0.12f)
    }
    val surfaceContainer = if (dark) {
        lerp(base.surfaceContainer, dominant, 0.15f)
    } else {
        lerp(base.surfaceContainer, dominant, 0.10f)
    }
    val surfaceContainerHigh = if (dark) {
        lerp(base.surfaceContainerHigh, dominant, 0.18f)
    } else {
        lerp(base.surfaceContainerHigh, dominant, 0.12f)
    }
    val surfaceContainerHighest = if (dark) {
        lerp(base.surfaceContainerHighest, dominant, 0.22f)
    } else {
        lerp(base.surfaceContainerHighest, dominant, 0.14f)
    }
    val onAccent = if (primary.luminance() > 0.55f) AppColors.Black else AppColors.White
    val primaryContainer = if (dark) {
        lerp(primary, surfaceContainer, 0.58f)
    } else {
        lerp(primary, AppColors.White, 0.80f)
    }
    val secondary = if (dark) {
        lerp(primary, surfaceContainer, 0.38f)
    } else {
        lerp(primary, surface, 0.36f)
    }
    val secondaryContainer = if (dark) {
        lerp(dominant, surfaceContainer, 0.60f)
    } else {
        lerp(dominant, AppColors.White, 0.74f)
    }
    val tertiaryContainer = if (dark) {
        lerp(primary, surface, 0.68f)
    } else {
        lerp(primary, AppColors.White, 0.82f)
    }

    return base.copy(
        primary = primary,
        onPrimary = onAccent,
        primaryVariant = lerp(primary, AppColors.Black, 0.14f),
        onPrimaryVariant = onAccent,
        disabledPrimary = lerp(primary, surface, 0.62f),
        disabledOnPrimary = lerp(primary, surface, 0.85f),
        disabledPrimaryButton = lerp(primary, surface, 0.62f),
        disabledOnPrimaryButton = lerp(primary, surface, 0.85f),
        disabledPrimarySlider = lerp(primary, surface, 0.48f),
        primaryContainer = primaryContainer,
        onPrimaryContainer = if (dark) AppColors.White else lerp(primary, AppColors.Black, 0.18f),
        secondary = secondary,
        onSecondary = AppColors.White,
        secondaryVariant = lerp(secondary, AppColors.Black, 0.14f),
        onSecondaryVariant = AppColors.White,
        disabledSecondary = lerp(secondary, surface, 0.62f),
        disabledOnSecondary = lerp(secondary, surface, 0.85f),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = base.onSurfaceContainer,
        secondaryContainerVariant = lerp(secondaryContainer, surface, 0.35f),
        onSecondaryContainerVariant = base.onSurfaceContainerVariant,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = primary,
        tertiaryContainerVariant = lerp(tertiaryContainer, surface, 0.35f),
        background = surface,
        onBackground = base.onBackground,
        onBackgroundVariant = base.onBackgroundVariant,
        surface = surface,
        onSurface = base.onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceSecondary = base.onSurfaceSecondary,
        onSurfaceVariantSummary = base.onSurfaceVariantSummary,
        onSurfaceVariantActions = base.onSurfaceVariantActions,
        disabledOnSurface = base.disabledOnSurface,
        surfaceContainer = surfaceContainer,
        onSurfaceContainer = base.onSurfaceContainer,
        onSurfaceContainerVariant = base.onSurfaceContainerVariant,
        surfaceContainerHigh = surfaceContainerHigh,
        onSurfaceContainerHigh = base.onSurfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        onSurfaceContainerHighest = base.onSurfaceContainerHighest,
        outline = lerp(base.outline, dominant, 0.20f),
        dividerLine = lerp(base.dividerLine, dominant, 0.12f),
        sliderKeyPoint = primary,
        sliderKeyPointForeground = lerp(primary, if (dark) AppColors.White else AppColors.Black, 0.14f),
        sliderBackground = lerp(base.sliderBackground, dominant, 0.15f),
    )
}

internal fun albumControlCardStyle(dark: Boolean): CardGlassStyle = CardGlassStyle(
    enabled = true,
    alpha = if (dark) 0.58f else 0.64f,
    blurPx = 28f,
)

// ---- Hero「播放全部」按钮取色：移植自迁移前本地最终版 local-v28 ----
// 取色目标：偏亮的色块（亮灰 / 亮蓝等），不再使用偏暗颜色。
// 页面对比门槛放宽到 1.12 —— 亮色按钮与浅色封面本就接近，靠深色文字 + 色块边界区分即可。
private const val HeroPlayAccentMinPageContrast = 1.12f
private const val HeroPlayAccentMinLightness = 0.62f
private const val HeroPlayAccentMaxLightness = 0.80f
private const val HeroPlayAccentMinSaturation = 0.34f
private const val HeroPlayAccentMaxSaturation = 0.70f
private const val HeroPlayFallbackMinSaturation = 0.60f
private const val HeroPlayFallbackMaxSaturation = 0.82f
private const val HeroPlayFallbackWhiteContrast = 4.65f
private const val HeroPlayFallbackHue = 217f

private data class Hsl(val h: Float, val s: Float, val l: Float)

private fun colorToHsl(color: Color): Hsl? {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) * 0.5f
    val delta = max - min
    if (delta <= 1e-4f) return null
    val s = if (l > 0.5f) delta / (2f - max - min) else delta / (max + min)
    val h = when (max) {
        r -> (g - b) / delta + if (g < b) 6f else 0f
        g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    } * 60f
    return Hsl(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToColor(h: Float, s: Float, l: Float): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val light = l.coerceIn(0f, 1f)
    val c = (1f - kotlin.math.abs(2f * light - 1f)) * sat
    val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
    val m = light - c * 0.5f
    val sector = (hue / 60f).toInt() % 6
    val rgb = when (sector) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (rgb.first + m).coerceIn(0f, 1f),
        green = (rgb.second + m).coerceIn(0f, 1f),
        blue = (rgb.third + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

/** 兜底亮蓝：主题蓝提到高亮区间，配深色字；不再为白字对比度把按钮压暗。 */
private fun themePlayBlue(themePrimary: Color, pageBackground: Color): Color {
    val hsl = colorToHsl(themePrimary)
    val hue = hsl?.h ?: HeroPlayFallbackHue
    val sat = (hsl?.s ?: HeroPlayFallbackMaxSaturation)
        .coerceIn(HeroPlayFallbackMinSaturation, HeroPlayFallbackMaxSaturation)
    var l = 0.80f
    repeat(24) {
        val color = hslToColor(hue, sat, l)
        if (contrastRatio(color, pageBackground) >= HeroPlayAccentMinPageContrast) return color
        l = (l + 0.01f).coerceAtMost(0.92f)
    }
    return hslToColor(hue, sat, 0.86f)
}

/**
 * 黑白/近灰度封面：给一块「亮灰」按钮（偏亮中性色），不能用偏暗灰，
 * 也不能被 palette.accent 的强制提饱和变成粉红/蓝色。
 * 深色文字由 [heroButtonColors] 按对比度自动择优，保证亮灰底上是黑字。
 */
private fun heroNeutralAccent(dominant: Color?, pageBackground: Color): Color {
    val pageDark = pageBackground.luminance() < 0.35f
    // 基准亮灰：浅色页面用 ~0.80 亮灰（明显区别于页面），深色页面也保持 0.78 起步。
    var level = 0.80f
    // 从基准往「远离页面背景」的方向微调，但始终维持在高亮区间。
    val step = if (pageDark) 0.015f else -0.015f
    repeat(20) {
        val color = Color(level, level, level)
        if (contrastRatio(color, pageBackground) >= HeroPlayAccentMinPageContrast) return color
        level = (level + step).coerceIn(0.70f, 0.94f)
    }
    return Color(level, level, level)
}

internal fun heroPlayAccent(
    paletteAccent: Color?,
    dominant: Color?,
    themePrimary: Color,
    pageBackground: Color,
): Color {
    // dominant 是封面真实主色：饱和度过低说明是黑白/近灰封面。
    // 此时 palette.accent 被强制提过饱和，不能拿来取色，否则灰封面会出现粉红按钮。
    val dominantHsl = dominant?.let(::colorToHsl)
    if (dominant != null && (dominantHsl == null || dominantHsl.s < 0.14f)) {
        return heroNeutralAccent(dominant, pageBackground)
    }
    val sourceHsl = paletteAccent?.let(::colorToHsl) ?: dominantHsl
    if (sourceHsl != null) {
        val hue = sourceHsl.h
        val sat = sourceHsl.s.coerceIn(HeroPlayAccentMinSaturation, HeroPlayAccentMaxSaturation)
        // 从高亮区间起步，优先取亮色；饱和色保持色相但整体提亮，配深色字。
        val startL = 0.78f.coerceIn(HeroPlayAccentMinLightness, HeroPlayAccentMaxLightness)
        for (l in generateSequence(startL) { it - 0.01f }
            .takeWhile { it >= HeroPlayAccentMinLightness }) {
            val candidate = hslToColor(hue, sat, l)
            if (contrastRatio(candidate, pageBackground) >= HeroPlayAccentMinPageContrast) return candidate
        }
        return hslToColor(hue, sat, HeroPlayAccentMaxLightness)
    }
    return themePlayBlue(themePrimary, pageBackground)
}

internal fun heroButtonColors(accent: Color): Pair<Color, Color> {
    val black = contrastRatio(Color.Black, accent)
    val white = contrastRatio(Color.White, accent)
    return if (black >= white) accent to Color.Black else accent to Color.White
}
