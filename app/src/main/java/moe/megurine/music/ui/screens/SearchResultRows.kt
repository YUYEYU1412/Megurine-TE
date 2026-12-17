package moe.megurine.music.ui.screens
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.megurine.music.R
import moe.megurine.music.music.CoverLoader
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.HomeRecommendStore
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.SearchHistoryStore
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongRecommender
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.StreamApi.SearchAlbum
import moe.megurine.music.music.StreamApi.SearchArtist
import moe.megurine.music.music.StreamApi.SearchPlaylist
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.components.CardInfoAction
import moe.megurine.music.ui.components.CardInfoSection
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SectionHeading
import moe.megurine.music.ui.components.SectionSpacing
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.components.TrackRowTrailingAction
import moe.megurine.music.ui.components.trackRowPressFeedback
import moe.megurine.music.ui.effects.contentCrossfade
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.search.SearchTabRowGap
import moe.megurine.music.ui.utils.contentFraction
import moe.megurine.music.ui.utils.responsiveColumnCount
import moe.megurine.music.ui.utils.songColumns
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Album1
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun SearchResults(
    category: Int,
    songs: List<Song>,
    artists: List<SearchArtist>,
    albums: List<SearchAlbum>,
    playlists: List<SearchPlaylist>,
    loading: Boolean,
    listStates: List<LazyListState>,
    topPadding: Dp,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenAlbum: (String, String, String, String) -> Unit,
    onOpenPlaylist: (SearchPlaylist) -> Unit,
    onAddPlaylist: (SearchPlaylist) -> Unit,
    addingPlaylistIds: Set<String>,
    onLoadMoreSongs: () -> Unit,
    loadingMoreSongs: Boolean,
    onLoadMorePlaylists: () -> Unit,
    loadingMorePlaylists: Boolean,
    sourceMissing: Boolean = false,
    searchPluginId: String = "",
) {
    val contentPadding = PaddingValues(
        top = topPadding,
        bottom = secondaryBottomInset(),
    )
    val songState = listStates.getOrNull(0) ?: rememberLazyListState()
    val artistState = listStates.getOrNull(1) ?: rememberLazyListState()
    val albumState = listStates.getOrNull(2) ?: rememberLazyListState()
    val playlistState = listStates.getOrNull(3) ?: rememberLazyListState()
    val emptyModifier = Modifier
        .fillMaxSize()
        .padding(top = (topPadding - SearchTabRowGap).coerceAtLeast(0.dp))
    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = loading,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { contentCrossfade() },
            label = "sourceSwitchContent",
        ) { loadingNow ->
            if (loadingNow) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    RefreshIndicator(text = "正在搜索", size = 22.dp, strokeWidth = 2.dp)
                }
            } else when (category) {
            0 -> SongResultList(
                songs = songs,
                loading = loading,
                listState = songState,
                contentPadding = contentPadding,
                onPlaySongs = onPlaySongs,
                onMore = onMore,
                onLoadMore = onLoadMoreSongs,
                loadingMore = loadingMoreSongs,
                emptyText = if (sourceMissing) "请先选择音源" else "没有找到相关歌曲",
                emptyModifier = emptyModifier,
            )

            1 -> if (artists.isEmpty() && !loading) {
                EmptyHint(
                    text = if (sourceMissing) "请先选择音源" else "没有找到相关歌手",
                    modifier = emptyModifier,
                    centered = true,
                    icon = MiuixIcons.Symbol.ContactsCircle.toImageVector(),
                )
            } else {
                LazyColumn(
                    state = artistState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                ) {
                    items(artists, key = { it.id }) { a ->
                        ArtistResultRow(
                            artist = a,
                            pluginId = searchPluginId,
                            onClick = { onOpenArtist(a.name, a.id) },
                        )
                    }
                }
            }

            2 -> if (albums.isEmpty() && !loading) {
                EmptyHint(
                    text = if (sourceMissing) "请先选择音源" else "没有找到相关专辑",
                    modifier = emptyModifier,
                    centered = true,
                    icon = MiuixIcons.Symbol.Album2.toImageVector(),
                )
            } else {
                LazyColumn(
                    state = albumState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                ) {
                    items(albums, key = { it.id }) { al ->
                        AlbumResultRow(
                            album = al,
                            pluginId = searchPluginId,
                            onClick = { onOpenAlbum(al.name, al.artist, al.id, al.mid) },
                        )
                    }
                }
            }

            3 -> if (playlists.isEmpty() && !loading) {
                EmptyHint(
                    text = if (sourceMissing) "请先选择音源" else "没有找到相关歌单",
                    modifier = emptyModifier,
                    centered = true,
                    icon = MiuixIcons.Symbol.Item.toImageVector(),
                )
            } else {
                LazyColumn(
                    state = playlistState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                ) {
                    items(playlists, key = { it.id }) { p ->
                        PlaylistResultRow(
                            playlist = p,
                            adding = p.id in addingPlaylistIds,
                            onClick = { onOpenPlaylist(p) },
                            onAdd = { onAddPlaylist(p) },
                        )
                    }
                    if (loadingMorePlaylists) {
                        item(key = "loadingMorePlaylists") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                RefreshIndicator(text = "正在加载", size = 20.dp, strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
internal fun SongResultList(
    songs: List<Song>,
    loading: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onLoadMore: () -> Unit,
    loadingMore: Boolean,
    emptyText: String = "没有找到相关歌曲",
    emptyModifier: Modifier = Modifier,
) {
    val columns = songColumns()
    if (songs.isEmpty() && !loading) {
        EmptyHint(
            text = emptyText,
            modifier = emptyModifier,
            centered = true,
            icon = MiuixIcons.Symbol.Music2.toImageVector(),
        )
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            itemsIndexed(songs.chunked(columns), key = { _, group -> group.first().id }) { groupIndex, group ->
                SongPairRow(
                    pair = group,
                    startIndex = groupIndex * columns,
                    columns = columns,

                    cellHorizontalPadding = 0.dp,
                ) { index, song ->
                    TrackRow(
                        song = song,
                        onClick = { onPlaySongs(songs, index) },
                        onMore = { onMore(song) },
                        forceSourceTag = true,
                        contentPadding = if (columns == 2) {
                            PaddingValues(vertical = 8.dp)
                        } else {
                            PaddingValues(start = 16.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                        },
                    )
                }
            }
            if (loadingMore) {
                item(key = "loadingMore") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        RefreshIndicator(text = "正在加载", size = 20.dp, strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ArtistResultRow(
    artist: SearchArtist,
    pluginId: String,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val followedArtists by MusicLibrary.followedArtists.collectAsState()
    val isFollowed = followedArtists.any { it.name == artist.name && it.pluginId == pluginId }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .trackRowPressFeedback(
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetCover(
            url = StreamApi.sizedCover(artist.avatar, CoverSize.SMALL.request).ifBlank { null },
            modifier = Modifier.size(48.dp),
            corner = 100.dp,
            maxSize = CoverSize.SMALL.decode,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.name,
                color = scheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist.songCount > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${artist.songCount} 首歌曲",
                    color = scheme.onSurfaceVariantSummary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ArtistFollowAction(
            isFollowed = isFollowed,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                MusicLibrary.toggleFollowedArtist(
                    FollowedArtist(
                        name = artist.name,
                        id = artist.id,
                        pluginId = pluginId,
                        avatar = artist.avatar,
                    ),
                )
            },
        )
    }
}

@Composable
internal fun AlbumResultRow(
    album: SearchAlbum,
    pluginId: String,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val favoriteAlbums by MusicLibrary.favoriteAlbums.collectAsState()
    val isFavorite = favoriteAlbums.any {
        it.matchesAlbum(
            albumId = album.id,
            albumMid = album.mid,
            albumName = album.name,
            albumArtist = album.artist,
            albumPluginId = pluginId,
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .trackRowPressFeedback(
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetCover(
            url = StreamApi.sizedCover(album.cover, CoverSize.SMALL.request).ifBlank { null },
            modifier = Modifier.size(48.dp),
            corner = 12.dp,
            maxSize = CoverSize.SMALL.decode,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = album.name,
                color = scheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(album.artist.ifBlank { "未知艺人" })
                    if (album.size > 0) append(" · ${album.size} 首歌曲")
                },
                color = scheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TrackRowTrailingAction(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                MusicLibrary.toggleFavoriteAlbum(
                    FavoriteAlbum(
                        id = album.id,
                        name = album.name,
                        artist = album.artist,
                        cover = album.cover,
                        mid = album.mid,
                        pluginId = pluginId,
                    ),
                )
            },
        ) {
            FavoriteHeartIcon(
                liked = isFavorite,
                contentDescription = if (isFavorite) "取消收藏专辑" else "收藏专辑",
                label = "albumResultFavoriteHeart",
            )
        }
    }
}

@Composable
internal fun PlaylistResultRow(
    playlist: SearchPlaylist,
    adding: Boolean,
    onClick: () -> Unit,
    onAdd: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    var fallbackCover by remember(playlist.id) { mutableStateOf("") }
    LaunchedEffect(playlist.id, playlist.cover) {
        fallbackCover = if (playlist.cover.isBlank()) {
            StreamApi.playlistFirstCover(playlist.id)
        } else {
            ""
        }
    }
    val cover = remember(playlist.cover, fallbackCover) {
        StreamApi.sizedCover(
            playlist.cover.ifBlank { fallbackCover },
            CoverSize.SMALL.request,
        ).ifBlank { null }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .trackRowPressFeedback(
                interactionSource = remember { MutableInteractionSource() },
                onClick = onClick,
            )

            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetCover(
            url = cover,
            modifier = Modifier.size(48.dp),
            corner = 12.dp,
            maxSize = CoverSize.SMALL.decode,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                color = scheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(playlist.creator.ifBlank { "网易云音乐" })
                    if (playlist.trackCount > 0) append(" · ${playlist.trackCount} 首")
                },
                color = scheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !adding,
                    onClick = onAdd,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                imageVector = MiuixIcons.Symbol.Add.toImageVector(),
                contentDescription = "添加到歌单",
                modifier = Modifier.size(24.dp).graphicsLayer { alpha = if (adding) 0.35f else 1f },
                colorFilter = ColorFilter.tint(scheme.onSurface),
            )
        }
    }
}
