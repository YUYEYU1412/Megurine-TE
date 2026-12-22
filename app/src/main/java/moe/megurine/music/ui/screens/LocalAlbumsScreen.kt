package moe.megurine.music.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalHapticFeedback
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.HiddenLibrary
import moe.megurine.music.music.store.LocalLibrary
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.utils.MemoCache
import moe.megurine.music.ui.utils.PlayBarTopReserve
import moe.megurine.music.ui.utils.artistAlbumColumns
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/** 本地专辑聚合的空分组兜底名（专辑标签为空的本地歌曲全部归入这里）。 */
internal const val LocalUnknownAlbumLabel = "未知专辑"

/** 本地专辑聚合组。 */
internal data class LocalAlbumGroup(
    val album: String,
    val songs: List<Song>,
) {
    /** 组内第一个非空歌手（多个时折叠显示）。 */
    val artistText: String
        get() = songs.map { it.artistText }
            .firstOrNull { it.isNotBlank() && it != "未知艺术家" } ?: "未知艺术家"
}

/**
 * 本地专辑页（离线播放模式的底部第二页 / 底部第二页「专辑」态）。
 *
 * 设计约束：
 *  - 结构与 RankingScreen 同构（LazyVerticalGrid + overScrollVertical + 同款 contentPadding），
 *    但刻意不走 Hero / 判色链路（AlbumScreen 的视觉复杂度对「本地文件聚合」没有收益），
 *    简单干净的宫格 + Miuix 占位封面即可。
 *  - 数据源只读 [LocalLibrary.songs]，过滤隐藏歌曲与云端歌曲，按专辑名聚合（空白归入未知专辑）。
 */
@Composable
fun LocalAlbumsScreen(
    onOpenAlbum: (albumName: String, artistName: String) -> Unit,
    onPlay: (songs: List<Song>, index: Int) -> Unit,
    onMore: (Song) -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 0.dp,
    active: Boolean = true,
    scrollBehavior: ScrollBehavior? = null,
    contentStartInset: Dp = 0.dp,
    contentEndInset: Dp = 0.dp,
) {
    val localSongs by LocalLibrary.songs.collectAsStateWithLifecycle()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsStateWithLifecycle()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsStateWithLifecycle()

    val groups = MemoCache.get("albums.groups", arrayOf(localSongs, hiddenSongIds, hiddenFolderPaths)) {
        val visible = HiddenLibrary.visibleSongs(localSongs, hiddenSongIds, hiddenFolderPaths)
            .filter { it.isLocal && !it.isCloud }
        visible.groupBy { it.album.trim().ifBlank { LocalUnknownAlbumLabel } }
            .map { (album, songs) ->
                LocalAlbumGroup(album, songs.sortedBy { it.name.lowercase() })
            }
            .sortedWith(
                compareByDescending<LocalAlbumGroup> { it.songs.size }
                    .thenBy { it.album.lowercase() },
            )
    }

    val gridState = rememberLazyGridState()
    Box(modifier = modifier.fillMaxSize()) {
        val columns = artistAlbumColumns()
        val contentPadding = PaddingValues(
            start = 20.dp + contentStartInset,
            end = 20.dp + contentEndInset,
            top = topInset + 12.dp,
            bottom = PlayBarTopReserve + 24.dp,
        )
        if (groups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topInset, bottom = bottomInset + 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                LocalAlbumsEmptyHint()
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical(onOffsetChanged = { offset ->
                        scrollBehavior?.state?.overscrollOffset = offset
                    })
                    .then(scrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) } ?: Modifier)
                    .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                contentPadding = contentPadding,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(groups, key = { it.album }) { group ->
                    LocalAlbumCard(
                        group = group,
                        active = active,
                        onClick = { onOpenAlbum(group.album, group.artistText) },
                        onPlay = { onPlay(group.songs, 0) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalAlbumsEmptyHint() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            imageVector = MiuixIcons.Symbol.Album2.toImageVector(),
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantSummary),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "没有本地歌曲\n先在「曲库」页添加本地文件",
            fontSize = 14.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
    }
}

/** 单张本地专辑卡片（封面 + 专辑名 + 歌手 + 数量），封面用组内第一首有封面的歌。 */
@Composable
private fun LocalAlbumCard(
    group: LocalAlbumGroup,
    active: Boolean,
    onClick: () -> Unit,
    onPlay: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val coverUrl = remember(group.songs) {
        group.songs.firstOrNull { it.cover.isNotBlank() }
            ?.let { StreamApi.coverUrl(it, CoverSize.MEDIUM.request) }
            ?.takeIf { it.isNotBlank() }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // 不要在这里 clip：圆角会把底部专辑名/歌手文字的左右下角裁掉。
            // 封面 Box 自己已有圆角，外层只需可点击。
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(scheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            NetCover(
                url = coverUrl,
                modifier = Modifier.fillMaxSize(),
                corner = 18.dp,
                contentDescription = group.album,
                active = active,
            )
            // 右下角「全部播放」轻入口：主点击仍是进专辑详情
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .size(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(scheme.surface.copy(alpha = 0.72f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onPlay()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                    contentDescription = "播放整张专辑",
                    modifier = Modifier.size(18.dp),
                    colorFilter = ColorFilter.tint(scheme.onSurface),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        // 专辑名固定单行，避免两行标题 + 副标题在窄列里被 card/layout 裁掉右下角。
        Text(
            text = group.album,
            fontSize = 14.sp,
            fontWeight = FontWeight(550),
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        // 副标题使用 Row：歌手名独立省略，数量固定右对齐，长歌手名不会把「N 首」顶出屏幕。
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = group.artistText,
                modifier = Modifier.weight(1f),
                fontSize = 11.sp,
                color = scheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "${group.songs.size} 首",
                fontSize = 11.sp,
                color = scheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 本地专辑详情页：专辑名对应的所有本地歌曲（TrackRow 列表）。
 */
@Composable
fun LocalAlbumDetailScreen(
    albumName: String,
    onBack: () -> Unit,
    onPlay: (songs: List<Song>, index: Int) -> Unit,
    onMore: (Song) -> Unit,
    backdrop: LayerBackdrop,
) {
    val localSongs by LocalLibrary.songs.collectAsStateWithLifecycle()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsStateWithLifecycle()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsStateWithLifecycle()

    val songs = remember(localSongs, hiddenSongIds, hiddenFolderPaths, albumName) {
        HiddenLibrary.visibleSongs(localSongs, hiddenSongIds, hiddenFolderPaths)
            .filter {
                it.isLocal && !it.isCloud &&
                    it.album.trim().ifBlank { LocalUnknownAlbumLabel } == albumName
            }
            .sortedBy { it.name.lowercase() }
    }
    val subtitle = "${songs.size} 首"
    val listState: LazyListState = rememberLazyListState()

    DetailPage(
        title = albumName,
        subtitle = subtitle.takeIf { it != "0 首" },
        onBack = onBack,
        backdrop = backdrop,
        header = {},
        listState = listState,
    ) {
        if (songs.isEmpty()) {
            item {
                SmallTitle(text = "没有该专辑下的本地歌曲")
            }
        } else {
            itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                TrackRow(
                    song = song,
                    showLocalBadge = false,
                    onClick = { onPlay(songs, index) },
                    onMore = { onMore(song) },
                )
            }
        }
    }
}
