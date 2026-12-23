package moe.megurine.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.lyrics.desktop.DesktopLyricAppearance
import moe.megurine.music.ui.components.AppSheet
import top.yukonga.miuix.kmp.basic.Text

/** Live appearance preview, ported from lyrics-android OverlaySettings' lyrics_preview card. */
@Composable
internal fun DesktopLyricPreview(settings: MusicSettings) {
    val foreground = DesktopLyricAppearance.parseColor(settings.desktopLyricTextColor)
    val background = Color(
        DesktopLyricAppearance.backgroundColor(
            settings.desktopLyricBackground,
            foreground,
            settings.desktopLyricBackgroundOpacity,
        ),
    )
    val border = Color(DesktopLyricAppearance.backgroundBorderColor(foreground))
    val radius = RoundedCornerShape(settings.desktopLyricCornerRadius.dp)
    val brush: Brush = if (settings.desktopLyricGradient) {
        val end = Color(DesktopLyricAppearance.parseColor(settings.desktopLyricGradientEnd))
        if (settings.desktopLyricGradientVertical) {
            Brush.verticalGradient(listOf(Color(foreground), end))
        } else {
            Brush.horizontalGradient(listOf(Color(foreground), end))
        }
    } else {
        SolidColor(Color(foreground))
    }
    val scale = (settings.desktopLyricFontSize / 20f).coerceIn(0.35f, 1.5f)
    val font = FontWeight(settings.desktopLyricFontWeight)
    val align = when (settings.desktopLyricAlign) {
        DesktopLyricAppearance.LEFT -> Alignment.Start
        DesktopLyricAppearance.RIGHT -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val samples = listOf(
        "City lights" to "城市灯火",
        "A quiet melody" to "安静的旋律",
        "Stay with me" to "留在我身边",
        "One more song" to "再唱一首歌",
        "Until tomorrow" to "直到明天",
    )
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Box(
        modifier = Modifier
            .fillMaxWidth((settings.desktopLyricWidthPercent / 100f).coerceIn(0.4f, 1f))
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .drawBehind {
                val tile = 12.dp.toPx()
                for (row in 0..(size.height / tile).toInt()) {
                    for (column in 0..(size.width / tile).toInt()) {
                        drawRect(
                            color = if ((row + column) % 2 == 0) Color(0xFF506173) else Color(0xFF687B8F),
                            topLeft = Offset(column * tile, row * tile),
                            size = Size(tile, tile),
                        )
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(background, radius)
                .border(1.dp, if (background.alpha == 0f) Color.Transparent else border, radius)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = align,
        ) {
            for (index in (2 - settings.desktopLyricContextBefore)..(2 + settings.desktopLyricContextAfter)) {
                val (original, translated) = samples[index]
                val size = (if (index == 2) 30f else 23f) * scale
                val text = when (settings.desktopLyricTranslationMode) {
                    DesktopLyricAppearance.TRANSLATION_TRANSLATED -> translated
                    else -> original
                }
                Text(
                    text = text,
                    style = TextStyle(brush = brush, fontSize = size.sp, fontWeight = font),
                    modifier = Modifier.alpha(if (index == 2) 1f else 0.55f),
                    maxLines = 1,
                )
                if (index == 2 && settings.desktopLyricTranslationMode == DesktopLyricAppearance.TRANSLATION_BILINGUAL) {
                    Text(
                        text = translated,
                        style = TextStyle(
                            brush = brush,
                            fontSize = (23f * scale).sp,
                            fontWeight = font,
                        ),
                        modifier = Modifier.alpha(0.8f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
    }
}

internal val DesktopLyricSwatches = listOf(
    "#F4F6FA", "#FFFFFF", "#18181B", "#9FD8FF", "#FFB3C1", "#B8F2C9",
    "#FFE08A", "#3482FF", "#FF6B81", "#A78BFA", "#6EE7B7", "#FDBA74",
    "#F472B6", "#38BDF8", "#FACC15", "#94A3B8",
)

@Composable
internal fun DesktopLyricColorSheet(
    visible: Boolean,
    title: String,
    current: String,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(
        visible = visible,
        onDismiss = onDismiss,
        title = title,
        backdrop = backdrop,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DesktopLyricSwatches.chunked(4).forEach { row ->
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    row.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(DesktopLyricAppearance.parseColor(hex)))
                                .border(
                                    width = if (current.equals(hex, ignoreCase = true)) 3.dp else 1.dp,
                                    color = if (current.equals(hex, ignoreCase = true)) {
                                        Color(0xFF3482FF)
                                    } else {
                                        Color(0x33FFFFFF)
                                    },
                                    shape = CircleShape,
                                )
                                .clickable { onSelect(hex) },
                        )
                    }
                }
            }
        }
    }
}
