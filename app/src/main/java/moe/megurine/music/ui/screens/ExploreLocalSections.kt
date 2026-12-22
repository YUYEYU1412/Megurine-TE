package moe.megurine.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.StreamApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.components.SectionHeading
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 首页「猜你喜欢艺人 / 听歌时长榜」的艺人视图数据（在线/离线统一结构）。 */
internal data class ArtistView(
    val name: String,
    val cover: String?,
    val subtitle: String = "",
    val fallbackCover: String? = null,
)

/** 首页「听歌时长榜单」条目。 */
internal data class ListenTimeEntry(
    val title: String,
    val subtitle: String,
    val cover: String?,
    val artistName: String,
    val song: Song,
)

/**
 * 艺人推荐：横滑圆形头像卡片，MIUIX 风格。
 * 在线模式数据来自关注艺人，离线模式数据来自本地曲库按播放次数聚合。
 */
@Composable
internal fun FavoriteArtistsSection(
    artists: List<ArtistView>,
    active: Boolean,
    titlePad: Dp,
    cardPad: Dp,
    startInset: Dp,
    endInset: Dp,
    onOpenArtist: (String) -> Unit,
) {
    if (artists.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        SectionHeading(text = "艺人推荐", startPadding = titlePad, endPadding = titlePad)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalBleed(startInset, endInset),
            contentPadding = PaddingValues(
                start = cardPad + startInset,
                end = cardPad + endInset,
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(artists, key = { _, a -> a.name }) { _, artist ->
                ArtistCircleCard(
                    artist = artist,
                    active = active,
                    onClick = { onOpenArtist(artist.name) },
                )
            }
        }
    }
}

@Composable
private fun ArtistCircleCard(
    artist: ArtistView,
    active: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interactionSource)
    Column(
        modifier = Modifier
            .width(92.dp)
            .chipBounce(bounce)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            NetCover(
                url = artist.cover,
                fallbackUrl = artist.fallbackCover,
                modifier = Modifier.fillMaxSize(),
                corner = 44.dp,
                active = active,
                contentDescription = artist.name,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = artist.name,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (artist.subtitle.isNotBlank()) {
            Text(
                text = artist.subtitle,
                fontSize = 11.sp,
                color = scheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 最近播放：纵向列表，MIUIX 玻璃卡片行。
 * 在线/离线都读本地历史，按行铺开比横滑卡片更易读。
 */
@Composable
internal fun RecentPlaysSection(
    songs: List<Song>,
    active: Boolean,
    titlePad: Dp,
    cardPad: Dp,
    onPlaySong: (List<Song>, Int) -> Unit,
) {
    if (songs.isEmpty()) return
    val rows = songs.take(3)
    val cardShape = rememberSquircleShape(16.dp)
    val cardColors = cardGlassColors()
    Column(Modifier.fillMaxWidth()) {
        SectionHeading(text = "最近播放", startPadding = titlePad, endPadding = titlePad)
        Column(
            modifier = Modifier.padding(start = cardPad, end = cardPad),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rows.forEachIndexed { index, song ->
                val coverUrl = remember(song.cover, song.picId) {
                    StreamApi.coverUrl(song, CoverSize.MEDIUM.request).ifBlank { null }
                }
                RankedListRow(
                    rank = null,
                    title = song.name,
                    subtitle = song.artistText,
                    cover = coverUrl,
                    active = active,
                    cardShape = cardShape,
                    cardColors = cardColors,
                    onClick = { onPlaySong(rows, index) },
                )
            }
        }
    }
}

/**
 * 听歌时长榜单：纵向列表带排名，MIUIX 玻璃卡片行。
 * 在线模式按在线热度、离线模式按本地历史累计时长排序。
 */
@Composable
internal fun ListenTimeChartSection(
    entries: List<ListenTimeEntry>,
    active: Boolean,
    titlePad: Dp,
    cardPad: Dp,
    startInset: Dp,
    endInset: Dp,
    onPlaySong: (List<Song>, Int) -> Unit,
) {
    if (entries.isEmpty()) {
        Column(Modifier.fillMaxWidth()) {
            SectionHeading(text = "听歌时长榜单", startPadding = titlePad, endPadding = titlePad)
            Text(
                text = "暂无播放记录，听过的歌曲会自动排在这里",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = titlePad, end = titlePad, top = 2.dp),
            )
        }
        return
    }
    val rows = entries.take(3)
    val rowSongs = rows.map { it.song }
    val cardShape = rememberSquircleShape(16.dp)
    val cardColors = cardGlassColors()
    Column(Modifier.fillMaxWidth()) {
        SectionHeading(text = "听歌时长榜单", startPadding = titlePad, endPadding = titlePad)
        Column(
            modifier = Modifier.padding(start = cardPad + startInset, end = cardPad + endInset),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rows.forEachIndexed { index, entry ->
                RankedListRow(
                    rank = index + 1,
                    title = entry.title,
                    subtitle = entry.subtitle,
                    cover = entry.cover,
                    active = active,
                    cardShape = cardShape,
                    cardColors = cardColors,
                    onClick = { onPlaySong(rowSongs, index) },
                )
            }
        }
    }
}

/** 最近播放 / 听歌时长榜共用的单行卡片：排名(可选) + 封面 + 标题/副标题。 */
@Composable
private fun RankedListRow(
    rank: Int?,
    title: String,
    subtitle: String,
    cover: String?,
    active: Boolean,
    cardShape: androidx.compose.ui.graphics.Shape,
    cardColors: CardColors,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interactionSource)
    Card(
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .chipBounce(bounce)
            .cardGlass(cardShape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = cardColors,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (rank != null) {
                Text(
                    text = "$rank",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.onSurface, // 浅色=近黑，深色=近白，随主题自动切换
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(24.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                NetCover(
                    url = cover,
                    modifier = Modifier.fillMaxSize(),
                    corner = 10.dp,
                    active = active,
                    contentDescription = title,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 让横滑列表左右边缘出血到屏幕两侧，与页面 padding 对齐。 */
internal fun Modifier.horizontalBleed(start: Dp, end: Dp): Modifier = layout { measurable, constraints ->
    val startPx = start.roundToPx()
    val endPx = end.roundToPx()
    val slot = constraints.maxWidth
    val placeable = measurable.measure(
        Constraints(
            minWidth = slot + startPx + endPx,
            maxWidth = slot + startPx + endPx,
            minHeight = constraints.minHeight,
            maxHeight = constraints.maxHeight,
        ),
    )
    layout(slot, placeable.height) {
        placeable.placeRelative(-startPx, 0)
    }
}
