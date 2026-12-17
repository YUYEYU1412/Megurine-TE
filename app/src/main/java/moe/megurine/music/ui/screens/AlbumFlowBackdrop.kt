package moe.megurine.music.ui.screens
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.CoverLoader
import moe.megurine.music.music.CoverSize
import moe.megurine.music.ui.effects.miuix.CardGlassStyle
import moe.megurine.music.ui.player.AlbumPalette
import moe.megurine.music.ui.player.AlbumPaletteExtractor
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

internal data class AlbumArtwork(
    val bitmap: ImageBitmap,
    val palette: AlbumPalette?,
)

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
        artwork = AlbumArtwork(bitmap = bitmap, palette = palette)
    }
    return artwork
}





@Composable
internal fun AlbumBlurBackdrop(
    artwork: AlbumArtwork?,
    modifier: Modifier = Modifier,
) {
    val palette = artwork?.palette
    val dominant = palette?.dominant ?: Color(0xFF2B2930)
    val base = remember(dominant) { lerp(dominant, Color.Black, 0.72f) }
    val topWash = remember(dominant) { lerp(dominant, Color.Black, 0.35f).copy(alpha = 0.46f) }
    val bottomWash = Color.Black.copy(alpha = 0.72f)
    val blurPx = with(LocalDensity.current) { 32.dp.toPx() }

    Box(modifier = modifier.fillMaxSize().background(base)) {
        val bitmap = artwork?.bitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.12f
                        scaleY = 1.12f
                        renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                    },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to topWash,
                        0.45f to Color.Transparent,
                        1f to bottomWash,
                    ),
                ),
        )
    }
}





internal fun albumControlColors(palette: AlbumPalette?, dark: Boolean): Colors {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val accentRaw = palette?.accent ?: base.primary
    val primary = if (dark) accentRaw else lerp(accentRaw, Color.Black, 0.22f)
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
    val onAccent = if (primary.luminance() > 0.55f) Color.Black else Color.White
    val primaryContainer = if (dark) {
        lerp(primary, surfaceContainer, 0.58f)
    } else {
        lerp(primary, Color.White, 0.80f)
    }
    val secondary = if (dark) {
        lerp(primary, surfaceContainer, 0.38f)
    } else {
        lerp(primary, surface, 0.36f)
    }
    val secondaryContainer = if (dark) {
        lerp(dominant, surfaceContainer, 0.60f)
    } else {
        lerp(dominant, Color.White, 0.74f)
    }
    val tertiaryContainer = if (dark) {
        lerp(primary, surface, 0.68f)
    } else {
        lerp(primary, Color.White, 0.82f)
    }

    return base.copy(
        primary = primary,
        onPrimary = onAccent,
        primaryVariant = lerp(primary, Color.Black, 0.14f),
        onPrimaryVariant = onAccent,
        disabledPrimary = lerp(primary, surface, 0.62f),
        disabledOnPrimary = lerp(primary, surface, 0.85f),
        disabledPrimaryButton = lerp(primary, surface, 0.62f),
        disabledOnPrimaryButton = lerp(primary, surface, 0.85f),
        disabledPrimarySlider = lerp(primary, surface, 0.48f),
        primaryContainer = primaryContainer,
        onPrimaryContainer = if (dark) Color.White else lerp(primary, Color.Black, 0.18f),
        secondary = secondary,
        onSecondary = Color.White,
        secondaryVariant = lerp(secondary, Color.Black, 0.14f),
        onSecondaryVariant = Color.White,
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
        sliderKeyPointForeground = lerp(primary, if (dark) Color.White else Color.Black, 0.14f),
        sliderBackground = lerp(base.sliderBackground, dominant, 0.15f),
    )
}

internal fun albumControlCardStyle(dark: Boolean): CardGlassStyle = CardGlassStyle(
    enabled = true,
    alpha = if (dark) 0.58f else 0.64f,
    blurPx = 28f,
)
