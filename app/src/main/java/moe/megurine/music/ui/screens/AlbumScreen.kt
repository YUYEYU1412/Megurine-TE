package moe.megurine.music.ui.screens
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.CoverResolver
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongText
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.components.PickerSheet
import moe.megurine.music.ui.components.LocalTrackNumberBadgeColors
import moe.megurine.music.ui.components.LocalTrackNumberBadgeStyle
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.effects.ContentFadeState
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.rememberLoadingAlpha
import moe.megurine.music.ui.player.ShuffleIcon
import moe.megurine.music.ui.player.smoothstep
import moe.megurine.music.ui.theme.lerpColors
import moe.megurine.music.ui.theme.miuixLocalColors
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.songColumns
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AlbumScreen(
    albumName: String,
    artistName: String,
    albumId: String = "",
    pluginId: String = "",
    albumMid: String = "",
    initialCover: String = "",
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song) -> Unit,
) {
    val columns = songColumns()
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var cover by remember {
        mutableStateOf(
            CoverResolver.forUrl(initialCover, CoverResolver.DETAIL).ifBlank { null },
        )
    }
    var albumTitle by remember { mutableStateOf(albumName) }
    var albumArtist by remember { mutableStateOf(artistName) }
    var publishDate by remember { mutableStateOf("") }
    var albumWiki by remember { mutableStateOf("") }
    var showWiki by remember { mutableStateOf(false) }
    var albumPlatform by remember { mutableStateOf("") }
    var resolvedAlbumId by remember(albumId, albumMid) { mutableStateOf(albumId) }
    var rawCover by remember(albumId, albumMid) { mutableStateOf("") }
    val favoriteAlbums by MusicLibrary.favoriteAlbums.collectAsState()
    val haptic = LocalHapticFeedback.current

    val contentFade = remember { ContentFadeState(emptyList<Unit>(), initialAlpha = 0f) }
    LaunchedEffect(loading) { if (!loading) contentFade.blink() }

    val appDark = isAppDarkTheme()
    val albumArtwork = rememberAlbumArtwork(cover)
    val dominant = albumArtwork?.palette?.dominant
    val albumDark = dominant?.let { it.luminance() < 0.38f } ?: appDark
    val targetScheme = remember(albumArtwork?.palette, albumDark) {
        val base = albumControlColors(albumArtwork?.palette, albumDark)
        val surface = dominant?.let(::musicArtworkSurface) ?: base.surface
        base.copy(
            background = surface,
            surface = surface,
            surfaceContainer = lerp(surface, if (albumDark) Color.White else Color.Black, 0.08f),
            dividerLine = base.onSurface.copy(alpha = 0.12f),
        )
    }
    var albumScheme by remember { mutableStateOf(targetScheme) }
    LaunchedEffect(targetScheme) {
        val start = albumScheme
        if (start == targetScheme) return@LaunchedEffect
        Animatable(0f).animateTo(1f, tween(450, easing = FastOutSlowInEasing)) {
            albumScheme = lerpColors(start, targetScheme, value)
        }
    }
    val albumCardStyle = rememberUpdatedState(
        remember(albumDark) { albumControlCardStyle(albumDark) },
    )
    val albumListScheme = remember(albumArtwork?.palette) {
        albumControlColors(albumArtwork?.palette, dark = true)
    }
    val albumListCardStyle = rememberUpdatedState(
        remember { albumControlCardStyle(dark = true) },
    )
    val albumBackdrop = rememberLayerBackdrop(backgroundColor = albumScheme.surface)

    LaunchedEffect(albumId, albumMid, pluginId, albumName, artistName) {
        loading = true
        albumPlatform = StreamApi.platformOfPlugin(pluginId)
        resolvedAlbumId = albumId
        rawCover = ""
        val info = if (albumId.isNotBlank() || albumMid.isNotBlank() || albumName.isNotBlank()) {
            runCatching {
                StreamApi.albumInfo(albumId, pluginId, albumMid, albumName, artistName)
            }.getOrNull()
        } else {
            null
        }
        if (info != null) {
            songs = info.songs
            albumTitle = info.name.ifBlank { albumName }
            rawCover = info.cover
            val resolved = CoverResolver.forUrl(info.cover, CoverResolver.DETAIL)
            cover = resolved.ifBlank { cover.orEmpty() }.ifBlank { null }
            albumArtist = info.artist.ifBlank { artistName }
            publishDate = info.publishDate
            albumWiki = info.description
            resolvedAlbumId = info.id.ifBlank { albumId }
        }
        loading = false
    }

    val isAlbumFavorite = remember(
        favoriteAlbums,
        resolvedAlbumId,
        albumMid,
        albumTitle,
        albumArtist,
        pluginId,
    ) {
        favoriteAlbums.any {
            it.matchesAlbum(
                albumId = resolvedAlbumId,
                albumMid = albumMid,
                albumName = albumTitle,
                albumArtist = albumArtist,
                albumPluginId = pluginId,
            )
        }
    }
    val toggleAlbumFavorite = {
        if (!loading) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            MusicLibrary.toggleFavoriteAlbum(
                FavoriteAlbum(
                    id = resolvedAlbumId.ifBlank { albumId }.ifBlank { albumMid },
                    name = albumTitle,
                    artist = albumArtist,
                    cover = rawCover.ifBlank { cover.orEmpty() },
                    mid = albumMid,
                    pluginId = pluginId,
                ),
            )
        }
        Unit
    }

    val albumArtistLabel = remember(albumArtist, songs, albumPlatform) {
        val split = SongText.splitArtists(albumArtist, albumPlatform)
        when {
            split.isNotEmpty() -> split.joinToString(" / ")
            albumArtist.isNotBlank() -> albumArtist
            else -> {
                val mainArtists = songs.mapNotNull {
                    it.artists.firstOrNull()?.trim()?.takeIf { n -> n.isNotEmpty() }
                }.distinct()
                when {
                    mainArtists.size > 1 -> "Various Artists"
                    mainArtists.size == 1 -> mainArtists.first()
                    else -> "未知专辑艺术家"
                }
            }
        }
    }

    CompositionLocalProvider(
        miuixLocalColors provides albumScheme,
        LocalCardGlassStyle provides albumCardStyle,
        LocalTrackNumberBadgeColors provides albumScheme,
        LocalTrackNumberBadgeStyle provides albumCardStyle,
        LocalActiveBackdrop provides albumBackdrop,
        LocalAdvancedMaterialEnabled provides true,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(albumScheme.surface),
        ) {
            DetailPage(
            title = albumTitle,
            onBack = onBack,
            backdrop = backdrop,
            compactTitle = true,
            bleedHeader = true,
            autoHideTitle = true,
            autoHideTitleInWideScreen = true,
            hideWallpaper = true,
            activeBackdrop = albumBackdrop,
            background = {
                val heroHeight = albumHeroHeight()
                val pullOffset = LocalAlbumPullOffset.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(albumBackdrop)
                        .background(albumScheme.surface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroHeight)
                            .graphicsLayer {
                                val pull = pullOffset().coerceAtLeast(0f)
                                val scale = 1f + pull / heroHeight.toPx()
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                alpha = if (pull > 0.5f) 1f else 0f
                            },
                    ) {
                        AlbumHeroCover(
                            cover = cover,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            },
            listModifier = Modifier.contentFade(contentFade),
            header = {
                AlbumHeroHeader(
                    cover = cover,
                    title = albumTitle,
                    artist = albumArtistLabel,
                    summary = "${songs.size} 首歌曲" + if (publishDate.isNotBlank()) " · $publishDate" else "",
                    hasWiki = albumWiki.isNotBlank(),
                    isFavorite = isAlbumFavorite,
                    onWiki = {
                        showWiki = true
                    },
                    onPlayAll = {
                        if (songs.isEmpty()) return@AlbumHeroHeader
                        onPlay(songs, 0)
                    },
                    onShuffle = {
                        if (songs.isEmpty()) return@AlbumHeroHeader
                        onShuffle(songs)
                    },
                    onToggleFavorite = toggleAlbumFavorite,
                )
            },
            overlay = {
                val loadingAlpha = rememberLoadingAlpha(loading, label = "albumLoadingAlpha")
                if (loadingAlpha > 0.001f) {
                    CompositionLocalProvider(
                        miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer { alpha = loadingAlpha },
                        ) {
                            RefreshIndicator(text = "正在加载", size = 22.dp, strokeWidth = 2.dp)
                        }
                    }
                }
            },
        ) {
            if (!loading) when {
                songs.isEmpty() -> item {
                    CompositionLocalProvider(
                        miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        EmptyHint("暂无歌曲")
                    }
                }
                else -> itemsIndexed(songs.chunked(columns), key = { _, group -> group.first().id }) { groupIndex, group ->
                    CompositionLocalProvider(
                        miuixLocalColors provides albumListScheme,
                        LocalCardGlassStyle provides albumListCardStyle,
                    ) {
                        SongPairRow(
                            pair = group,
                            startIndex = groupIndex * columns,
                            columns = columns,
                        ) { index, song ->
                            TrackRow(
                                song = song,
                                onClick = { onPlay(songs, index) },
                                onMore = { onMore(song) },
                                highlightCurrentSong = true,
                                showCover = false,
                                showAlbum = false,
                                forceSourceTag = true,
                                trackNumber = index + 1,
                                contentPadding = if (columns == 2) {
                                    PaddingValues(vertical = 8.dp)
                                } else {
                                    PaddingValues(start = 16.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                                },
                            )
                        }
                    }
                }
            }
        }
        AlbumWikiSheet(
            visible = showWiki,
            onDismiss = { showWiki = false },
            text = albumWiki,
        )
        }
    }
}

@Composable
internal fun AlbumWikiSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    text: String,
) {
    val scheme = MiuixTheme.colorScheme
    PickerSheet(
        visible = visible,
        title = "专辑百科",
        onDismiss = onDismiss,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            color = scheme.onSurfaceSecondary,
            fontSize = 15.sp,
            lineHeight = 24.sp,
        )
    }
}

internal const val HeroFeatherStops = 13
internal const val HeroFeatherStart = 0.55f

@Composable
internal fun albumHeroHeight(): Dp {
    val screenHeight = LocalConfiguration.current.screenHeightDp
    return (screenHeight * 0.56f).coerceIn(340f, 620f).dp
}

@Composable
internal fun AlbumHeroCover(
    cover: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(color = Color.Black.copy(alpha = 0.15f))
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = Array(HeroFeatherStops) { index ->
                            val t = index / (HeroFeatherStops - 1f)
                            val fall = smoothstep(
                                ((t - HeroFeatherStart) / (1f - HeroFeatherStart)).coerceIn(0f, 1f),
                            )
                            t to Color.White.copy(alpha = 1f - fall)
                        },
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        if (cover != null) {
            NetCover(
                url = cover,
                modifier = Modifier.fillMaxSize(),
                corner = 0.dp,
                maxSize = CoverSize.LARGE.decode,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.secondaryContainer),
            )
        }
    }
}

@Composable
internal fun AlbumHeroHeader(
    cover: String?,
    title: String,
    artist: String,
    summary: String,
    hasWiki: Boolean,
    isFavorite: Boolean,
    onWiki: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val heroHeight = albumHeroHeight()
    val pullOffset = LocalAlbumPullOffset.current
    Box(modifier = Modifier.fillMaxWidth().height(heroHeight)) {
        AlbumHeroCover(
            cover = cover,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pull = pullOffset().coerceAtLeast(0f)
                    alpha = if (pull > 0.5f) 0f else 1f
                },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                modifier = Modifier.offset(x = (-2).dp),
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist.isNotBlank()) {
                Text(
                    text = artist,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = summary,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasWiki) {
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onWiki,
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "百科",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AlbumPlayAllPill(onClick = onPlayAll)
                AlbumShuffleButton(onClick = onShuffle)
                AlbumFavoriteButton(
                    isFavorite = isFavorite,
                    onClick = onToggleFavorite,
                )
            }
        }
    }
}

@Composable
internal fun AlbumPlayAllPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Row(
        modifier = modifier
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Play.toImageVector(),
            contentDescription = null,
            tint = scheme.onSurfaceContainer,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "播放全部",
            color = scheme.onSurfaceContainer,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
internal fun AlbumShuffleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Box(
        modifier = modifier
            .size(38.dp)
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = ShuffleIcon,
            contentDescription = "随机播放",
            tint = scheme.onSurfaceContainer,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun AlbumFavoriteButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val shape = remember { RoundedCornerShape(999.dp) }
    Box(
        modifier = modifier
            .size(38.dp)
            .cardGlass(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        FavoriteHeartIcon(
            liked = isFavorite,
            contentDescription = if (isFavorite) "取消收藏专辑" else "收藏专辑",
            iconSize = 18.dp,
            unselectedTint = scheme.onSurfaceContainer,
            label = "albumFavoriteHeart",
        )
    }
}
