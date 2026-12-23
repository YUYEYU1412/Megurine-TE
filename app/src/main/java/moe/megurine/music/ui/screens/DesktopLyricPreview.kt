package moe.megurine.music.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.Song
import moe.megurine.music.music.lyrics.desktop.FLOATING_BACKGROUND_OPACITY_PERCENT
import moe.megurine.music.music.lyrics.desktop.FLOATING_BORDER_OPACITY_PERCENT
import moe.megurine.music.music.lyrics.desktop.FLOATING_CORNER_RADIUS_DP
import moe.megurine.music.music.lyrics.desktop.FLOATING_SURFACE_COLOR
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsAlignment
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsColorMode
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsConfig
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsLineMode
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsStyle
import moe.megurine.music.music.playback.ArtworkProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.JumpNext
import top.yukonga.miuix.kmp.icon.symbol.JumpPrevious
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.symbol.toImageVector

internal data class FloatingPreviewCover(
    val bitmap: ImageBitmap,
    val accentArgb: Int,
)

/** 实时读取当前播放歌曲的封面与主色；无封面返回 null，由预览回退到棋盘格。 */
@Composable
internal fun rememberFloatingPreviewCover(song: Song?): FloatingPreviewCover? {
    val context = LocalContext.current
    return produceState<FloatingPreviewCover?>(initialValue = null, song?.id, song?.cover, song?.localUri) {
        val target = song ?: run { value = null; return@produceState }
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val uri = ArtworkProvider.artworkUri(target, 600) ?: return@runCatching null
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val decoded = BitmapFactory.decodeStream(input) ?: return@runCatching null
                    val small = Bitmap.createScaledBitmap(decoded, 16, 16, true)
                    var r = 0L
                    var g = 0L
                    var b = 0L
                    var count = 0
                    for (y in 0 until small.height) {
                        for (x in 0 until small.width) {
                            val c = small.getPixel(x, y)
                            if ((c ushr 24) < 128) continue
                            r += (c ushr 16) and 0xFF
                            g += (c ushr 8) and 0xFF
                            b += c and 0xFF
                            count++
                        }
                    }
                    val hsv = FloatArray(3)
                    val seed = if (count > 0) {
                        AndroidColor.rgb((r / count).toInt(), (g / count).toInt(), (b / count).toInt())
                    } else 0xFF7FA6F2.toInt()
                    AndroidColor.colorToHSV(seed, hsv)
                    hsv[1] = hsv[1].coerceIn(0.35f, 0.85f)
                    hsv[2] = hsv[2].coerceAtLeast(0.86f)
                    FloatingPreviewCover(decoded.asImageBitmap(), AndroidColor.HSVToColor(0xFF, hsv))
                }
            }.getOrNull()
        }
        value = result
    }.value
}

/** Aura 悬浮歌词实时效果预览：固定深色 30% 背景、32dp 圆角、11% 边框，MIUIX 16dp 图标。 */
@Composable
internal fun DesktopLyricPreview(
    config: FloatingLyricsConfig,
    previewColor: Int?,
    cover: FloatingPreviewCover?,
    primaryText: String = "City lights",
    secondaryText: String = "城市灯火",
) {
    val accent = previewColor?.let { Color(it) } ?: when (config.colorMode) {
        FloatingLyricsColorMode.CLASSIC_WHITE -> Color.White
        FloatingLyricsColorMode.CUSTOM -> Color(config.customColor)
        FloatingLyricsColorMode.FOLLOW_COVER -> cover?.accentArgb?.let { Color(it) } ?: Color(0xFFA8C7FF)
        FloatingLyricsColorMode.FOLLOW_THEME -> Color(0xFFA8C7FF)
    }
    val align = when (config.alignment) {
        FloatingLyricsAlignment.LEFT -> Alignment.Start
        FloatingLyricsAlignment.RIGHT -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val textAlign = when (config.alignment) {
        FloatingLyricsAlignment.LEFT -> TextAlign.Start
        FloatingLyricsAlignment.RIGHT -> TextAlign.End
        else -> TextAlign.Center
    }
    val glass = config.style == FloatingLyricsStyle.FROSTED_GLASS
    val radius = RoundedCornerShape(FLOATING_CORNER_RADIUS_DP.dp)
    val surface = Color(FLOATING_SURFACE_COLOR).copy(alpha = FLOATING_BACKGROUND_OPACITY_PERCENT / 100f)
    val border = Color.White.copy(alpha = FLOATING_BORDER_OPACITY_PERCENT / 100f)

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.matchParentSize().then(
                    if (cover != null) Modifier else Modifier.drawBehind {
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
                ),
            ) {
                if (cover != null) {
                    Image(
                        bitmap = cover.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .clip(radius)
                    .then(if (glass) Modifier.border(1.dp, border, radius) else Modifier),
            ) {
                if (glass && cover != null) {
                    Image(
                        bitmap = cover.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize().blur(13.dp),
                    )
                    Box(modifier = Modifier.matchParentSize().background(surface))
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalAlignment = align,
                ) {
                Text(
                    text = primaryText,
                    fontSize = config.fontSizeSp.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    textAlign = textAlign,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(config.opacityPercent / 100f),
                )
                if (config.lineMode == FloatingLyricsLineMode.DUAL_LINE && secondaryText.isNotBlank()) {
                    Text(
                        text = secondaryText,
                        fontSize = (config.fontSizeSp * 0.78f).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.84f * config.opacityPercent / 100f),
                        textAlign = textAlign,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .height(40.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icons = listOf(
                        MiuixIcons.Symbol.Lock.toImageVector(),
                        MiuixIcons.Symbol.JumpNext.toImageVector(),
                        MiuixIcons.Symbol.Pause.toImageVector(),
                        MiuixIcons.Symbol.JumpPrevious.toImageVector(),
                        null,
                        MiuixIcons.Symbol.Add.toImageVector(),
                        MiuixIcons.Symbol.Close1.toImageVector(),
                    )
                    for (icon in icons) {
                        if (icon == null) {
                            Box(
                                modifier = Modifier.size(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.56f)
                                        .height(2.dp)
                                        .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(1.dp)),
                                )
                            }
                        } else {
                            Image(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                colorFilter = ColorFilter.tint(Color.White.copy(alpha = 0.9f)),
                            )
                        }
                    }
                }
                }
            }
        }
    }
}

internal val DesktopLyricSwatches = listOf(
    "#F4F6FA" to "雾白",
    "#FFFFFF" to "纯白",
    "#18181B" to "墨黑",
    "#9FD8FF" to "天蓝",
    "#FFB3C1" to "樱粉",
    "#B8F2C9" to "薄荷绿",
    "#FFE08A" to "暖黄",
    "#3482FF" to "亮蓝",
    "#FF6B81" to "珊瑚红",
    "#A78BFA" to "丁香紫",
    "#6EE7B7" to "青绿",
    "#FDBA74" to "蜜桃橙",
    "#F472B6" to "玫粉",
    "#38BDF8" to "晴空蓝",
    "#FACC15" to "柠檬黄",
    "#94A3B8" to "石板灰",
)

internal fun desktopLyricColorName(argb: Int): String {
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    var bestName = "自定义颜色"
    var bestDistance = Long.MAX_VALUE
    for ((hex, name) in DesktopLyricSwatches) {
        val c = hex.removePrefix("#").toIntOrNull(16) ?: continue
        val dr = r - ((c ushr 16) and 0xFF).toLong()
        val dg = g - ((c ushr 8) and 0xFF).toLong()
        val db = b - (c and 0xFF).toLong()
        val distance = dr * dr + dg * dg + db * db
        if (distance < bestDistance) {
            bestDistance = distance
            bestName = name
        }
    }
    return bestName
}

@Composable
internal fun DesktopLyricColorSheet(
    visible: Boolean,
    title: String,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    moe.megurine.music.ui.components.AppSheet(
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    row.forEach { (hex, name) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelect(hex) },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF000000.toInt() or (hex.removePrefix("#").toIntOrNull(16) ?: 0x7FA6F2))),
                            )
                            Text(
                                text = name,
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
