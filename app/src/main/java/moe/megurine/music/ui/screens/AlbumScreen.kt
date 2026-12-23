package moe.megurine.music.ui.screens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.ui.actions.LocalAppActions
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.api.MetadataApi
import moe.megurine.music.music.api.CoverResolver
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.DetailMetaCache
import moe.megurine.music.music.store.HiddenLibrary
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.SongText
import moe.megurine.music.music.LocalMediaMatch
import moe.megurine.music.music.tag.TagSettings
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.music.store.LocalLibrary
import moe.megurine.music.ui.components.BottomScrim
import moe.megurine.music.ui.components.EmptyStateOverlay
import moe.megurine.music.ui.components.PickerSheet
import moe.megurine.music.ui.components.LocalTrackNumberBadgeColors
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.effects.ContentFadeState
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.effects.rememberLoadingAlpha
import moe.megurine.music.ui.player.ShuffleIcon
import moe.megurine.music.ui.player.smoothstep
import moe.megurine.music.ui.theme.PopupPaletteOverride
import moe.megurine.music.ui.theme.lerpColors
import moe.megurine.music.ui.theme.miuixLocalColors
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
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.theme.AppColors

@Composable
fun AlbumScreen(
    albumName: String,
    artistName: String,
    albumId: String = "",
    albumMid: String = "",
    initialCover: String = "",
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song) -> Unit,
    onOpenArtist: (String) -> Unit = {},
) {
    val appActions = LocalAppActions.current
    // 专辑页统一使用默认音源，与搜索页音源完全独立。
    val pluginId = appActions.stream.defaultPluginId()
    val columns = songColumns()
    val onlineEnabled = TagSettings.state.collectAsStateWithLifecycle().value.onlinePlaybackEnabled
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
    val favoriteAlbums by appActions.library.favoriteAlbums.collectAsStateWithLifecycle()
    val localSongs by LocalLibrary.songs.collectAsStateWithLifecycle()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsStateWithLifecycle()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    val contentFade = remember { ContentFadeState(emptyList<Unit>(), initialAlpha = 0f) }
    LaunchedEffect(loading) { if (!loading) contentFade.blink() }

    val localAlbumSongs = remember(localSongs, hiddenSongIds, hiddenFolderPaths, albumName, artistName) {
        HiddenLibrary.visibleSongs(
            LocalMediaMatch.songsForAlbum(localSongs, albumName, artistName),
            hiddenSongIds,
            hiddenFolderPaths,
        )
    }
    val displaySongs = remember(songs, localAlbumSongs, onlineEnabled) {
        // 关闭在线模式时只认本地歌曲，绝不让后台联网拿到的在线歌曲混进列表。
        if (!onlineEnabled) localAlbumSongs
        else if (songs.isNotEmpty()) songs else localAlbumSongs
    }
    val localAlbumCover = remember(localAlbumSongs) {
        LocalMediaMatch.albumCover(localAlbumSongs)
    }
    val displayCover = cover ?: localAlbumCover.ifBlank { null }

    val albumArtwork = rememberAlbumArtwork(displayCover)
    val dominant = albumArtwork?.palette?.dominant
    val albumDark = dominant?.let { it.luminance() < 0.38f } ?: true

    // 页面背景色是「稳定目标值」：只在 artwork 加载完成时变化，不参与下面的逐帧动画。
    // 标题实际压在 Hero 底部羽化后露出的这层背景上，所以反色与按钮取色都必须基于它，
    // 而不是动画中的 albumScheme.background —— 后者每帧都变，是按钮闪变/反色跳变的根源。
    val targetScheme = remember(albumArtwork?.palette, albumDark) {
        val base = albumControlColors(albumArtwork?.palette, albumDark)
        val surface = dominant?.let(::musicArtworkSurface) ?: base.surface
        base.copy(
            background = surface,
            surface = surface,
            surfaceContainer = lerp(surface, if (albumDark) AppColors.White else AppColors.Black, 0.08f),
            dividerLine = base.onSurface.copy(alpha = 0.12f),
        )
    }
    val heroBackground = targetScheme.background

    // 反色判据：标题压在「封面羽化区」上，那里封面仍可见、并未完全透出页面背景。
    // 两类场景都该用白字：① 封面标题区采样偏暗（如图文四格封面，dominant 是亮黄但
    // 标题恰好压在深色人像上）；② 页面背景本身偏暗（深蓝/深灰封面采样易误判时的兜底）。
    // 所以取 OR —— 任一信号判暗即白字。旧逻辑把采样结果额外要求 heroLum < 0.45，
    // 导致「亮 dominant + 深色标题区」的封面被误判成黑字（深灰字压深色人像看不清）。
    val heroLum = heroBackground.luminance()
    val sampledDark = albumArtwork?.heroTextOnDark ?: albumDark
    val heroDark = sampledDark || heroLum < 0.32f
    val controlBackground by animateColorAsState(
        targetValue = if (heroDark) AppColors.White else AppColors.Black,
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        label = "albumControlBackground",
    )
    val controlContent by animateColorAsState(
        targetValue = if (heroDark) AppColors.Black else AppColors.White,
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        label = "albumControlContent",
    )

    var albumScheme by remember { mutableStateOf(targetScheme) }
    LaunchedEffect(targetScheme) {
        val start = albumScheme
        if (start == targetScheme) return@LaunchedEffect
        Animatable(0f).animateTo(1f, tween(450, easing = FastOutSlowInEasing)) {
            albumScheme = lerpColors(start, targetScheme, value)
        }
    }

    // 「播放全部」取色：基于稳定的页面背景色一次性算出目标色，再用动画平滑过渡。
    // 不再依赖逐帧变化的 albumScheme.background，消除按钮进入时的连续闪色。
    val themePrimary = MiuixTheme.colorScheme.primary
    val playAccentTarget = remember(albumArtwork?.palette, heroBackground, themePrimary) {
        heroPlayAccent(
            paletteAccent = albumArtwork?.palette?.accent,
            dominant = albumArtwork?.palette?.dominant,
            themePrimary = themePrimary,
            pageBackground = heroBackground,
        )
    }
    val playAccent by animateColorAsState(
        targetValue = playAccentTarget,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "albumPlayAccent",
    )
    val playOnPrimary = remember(playAccent) { heroButtonColors(playAccent).second }
    val albumCardStyle = rememberUpdatedState(
        remember(albumDark) { albumControlCardStyle(albumDark) },
    )
    val albumBackdrop = rememberLayerBackdrop(backgroundColor = albumScheme.surface)

    // 兜底封面：本地专辑封面（含 initialCover），联网期间立即显示，不留空白占位图。
    val fallbackCover = remember(albumName, artistName, initialCover, localAlbumCover) {
        CoverResolver.forUrl(initialCover, CoverResolver.DETAIL)
            .ifBlank { localAlbumCover }
            .ifBlank { null }
    }

    // 进入专辑先走本地快照：清掉上一张的元数据、套用缓存和本地歌曲，立刻结束 loading。
    // 所有联网核对都放到下面的后台任务，绝不因为网络慢而转圈等待。
    LaunchedEffect(albumId, albumMid, pluginId, albumName, artistName) {
        albumPlatform = appActions.stream.platformOfPlugin(pluginId)
        resolvedAlbumId = albumId
        rawCover = ""
        cover = CoverResolver.forUrl(initialCover, CoverResolver.DETAIL).ifBlank { null }
        albumTitle = albumName
        albumArtist = artistName
        publishDate = ""
        albumWiki = ""
        showWiki = false
        if (albumId.startsWith("local:")) songs = localAlbumSongs
        // 缓存读文件 + 封面解析 + 有效性校验是同步重活，切后台避免进专辑页时卡一下。
        val cachedResult = withContext(Dispatchers.Default) {
            val cached = DetailMetaCache.loadAlbum(albumName, artistName)
            if (cached != null && LocalMediaMatch.cacheStillValid(localSongs, cached.verifiedSongKeys)) {
                Triple(
                    cached.cover,
                    CoverResolver.forUrl(cached.cover, CoverResolver.DETAIL)
                        .ifBlank { cached.cover }
                        .takeIf { it.isNotBlank() }
                        ?: fallbackCover,
                    cached.publishDate to cached.description,
                )
            } else {
                null
            }
        }
        if (cachedResult != null) {
            rawCover = cachedResult.first
            cover = cachedResult.second
            publishDate = cachedResult.third.first
            albumWiki = cachedResult.third.second
        }
        if (cover == null) cover = fallbackCover
        loading = false
    }

    // 后台核对：每次进入都联网，严格验证后才采信；与缓存一致则什么都不做，
    // 不一致才更新界面并持久化（封面 / 介绍 / 发布日期都走同一套规则）。
    LaunchedEffect(albumId, albumMid, pluginId, albumName, artistName, onlineEnabled) {
        val isLocalAlbumId = albumId.startsWith("local:")
        val queryAlbumId = if (isLocalAlbumId) "" else albumId
        val canQuery = queryAlbumId.isNotBlank() || albumMid.isNotBlank() || albumName.isNotBlank()
        // 本地专辑 id 形如 "local:xxx"，联网时传空 id，靠 albumName + artistName 让插件按名搜索；
        // 歌曲列表仍保留本地，绝不被在线歌曲覆盖。
        val info = if (canQuery) {
            runCatching {
                appActions.stream.albumInfo(queryAlbumId, pluginId, albumMid, albumName, artistName)
            }.getOrNull()
        } else {
            null
        }
        if (info != null) {
            if (!isLocalAlbumId && onlineEnabled) {
                // 仅在在线模式开启时才用在线歌曲覆盖列表；关闭时歌曲列表只认本地。
                songs = info.songs
            }
            if (!isLocalAlbumId) {
                albumTitle = info.name.ifBlank { albumName }
                albumArtist = info.artist.ifBlank { artistName }
                resolvedAlbumId = info.id.ifBlank { albumId }
            }
            // 本地专辑用「专辑名+歌手名」验证；在线专辑仍用本地单曲级验证。
            // 验证要遍历本地曲库，切后台避免阻塞主线程。
            val verified = withContext(Dispatchers.Default) {
                if (isLocalAlbumId) {
                    LocalMediaMatch.verifyAlbumMetadata(
                        localAlbumSongs = localAlbumSongs,
                        localAlbumName = albumName,
                        localArtistName = artistName,
                        onlineAlbumName = info.name.ifBlank { albumName },
                        onlineArtistName = info.artist.ifBlank { artistName },
                    )
                } else {
                    LocalMediaMatch.verifyByLocalSongs(localSongs, info.songs)
                }
            }
            if (verified.isNotEmpty()) {
                // 仅在联网字段非空时覆盖，避免用空介绍/空日期冲掉缓存里已有的值。
                val netCover = CoverResolver.forUrl(info.cover, CoverResolver.DETAIL)
                    .ifBlank { info.cover }
                if (netCover.isNotBlank()) {
                    rawCover = info.cover
                    cover = netCover
                }
                if (info.publishDate.isNotBlank()) publishDate = info.publishDate
                // 插件 description 常为空（尤其网易源），用网易 /api/v1/album 的 description 兜底。
                val description = info.description.ifBlank {
                    runCatching {
                        MetadataApi.neteaseAlbumDescription(
                            info.name.ifBlank { albumName },
                            info.artist.ifBlank { artistName },
                            refresh = true,
                        )
                    }.getOrDefault("")
                }
                if (description.isNotBlank()) albumWiki = description
                withContext(Dispatchers.Default) {
                    val cached = DetailMetaCache.loadAlbum(albumName, artistName)
                    val unchanged = cached != null &&
                        cached.cover == rawCover &&
                        cached.description == albumWiki &&
                        cached.publishDate == publishDate &&
                        LocalMediaMatch.cacheStillValid(localSongs, cached.verifiedSongKeys)
                    if (!unchanged) {
                        DetailMetaCache.saveAlbum(
                            name = albumName,
                            artist = artistName,
                            cover = rawCover,
                            description = albumWiki,
                            publishDate = publishDate,
                            verifiedSongKeys = verified,
                        )
                    }
                }
            }
        }

        // 介绍兜底：插件链路没拿到介绍时，直接按「本地专辑名+歌手」从网易核对。
        if (albumWiki.isBlank() && localAlbumSongs.isNotEmpty()) {
            val netDesc = runCatching {
                MetadataApi.neteaseAlbumDescription(albumName, artistName, refresh = true)
            }.getOrDefault("")
            if (netDesc.isNotBlank()) {
                val verifiedOk = withContext(Dispatchers.Default) {
                    val verified = LocalMediaMatch.verifyAlbumMetadata(
                        localAlbumSongs = localAlbumSongs,
                        localAlbumName = albumName,
                        localArtistName = artistName,
                        onlineAlbumName = albumName,
                        onlineArtistName = artistName,
                    )
                    if (verified.isNotEmpty()) {
                        val cached = DetailMetaCache.loadAlbum(albumName, artistName)
                        val unchanged = cached != null &&
                            cached.description == netDesc &&
                            cached.cover == rawCover &&
                            cached.publishDate == publishDate &&
                            LocalMediaMatch.cacheStillValid(localSongs, cached.verifiedSongKeys)
                        if (!unchanged) {
                            DetailMetaCache.saveAlbum(
                                name = albumName,
                                artist = artistName,
                                cover = rawCover,
                                description = netDesc,
                                publishDate = publishDate,
                                verifiedSongKeys = verified,
                            )
                        }
                        true
                    } else {
                        false
                    }
                }
                // 与原逻辑一致：只有验证通过才用联网介绍覆盖界面。
                if (verifiedOk) albumWiki = netDesc
            }
        }
    }

    val isAlbumFavorite = remember(
        favoriteAlbums,
        resolvedAlbumId,
        albumMid,
        albumTitle,
        albumArtist,
    ) {
        favoriteAlbums.any {
            it.matchesAlbum(
                albumId = resolvedAlbumId,
                albumMid = albumMid,
                albumName = albumTitle,
                albumArtist = albumArtist,
            )
        }
    }
    val toggleAlbumFavorite = {
        if (!loading) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            appActions.library.toggleFavoriteAlbum(
                FavoriteAlbum(
                    id = resolvedAlbumId.ifBlank { albumId }.ifBlank { albumMid },
                    name = albumTitle,
                    artist = albumArtist,
                    cover = rawCover.ifBlank { cover.orEmpty() },
                    mid = albumMid,
                ),
            )
        }
        Unit
    }

    val albumArtistLabel = remember(albumArtist, displaySongs, albumPlatform) {
        val split = SongText.splitArtists(albumArtist, albumPlatform)
        when {
            split.isNotEmpty() -> split.joinToString(" / ")
            albumArtist.isNotBlank() -> albumArtist
            else -> {
                val mainArtists = displaySongs.mapNotNull {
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

    // 歌手名点击跳转目标：取专辑艺术家的第一位，避免把 "A / B" 整串传给搜索导致找不到。
    val artistForOpen = remember(albumArtist, albumPlatform, displaySongs) {
        SongText.splitArtists(albumArtist, albumPlatform).firstOrNull()
            ?: albumArtist.takeIf { it.isNotBlank() && it != "Various Artists" && it != "未知专辑艺术家" }
            ?: displaySongs.firstNotNullOfOrNull { song ->
                song.artists.firstOrNull()?.takeIf { it.isNotBlank() && it != "Various Artists" }
            }
    }

    CompositionLocalProvider(
        miuixLocalColors provides albumScheme,
        LocalCardGlassStyle provides albumCardStyle,
        LocalTrackNumberBadgeColors provides albumScheme,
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
                            cover = displayCover,
                            fallbackUrl = localAlbumCover.ifBlank { null },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            },
            listModifier = Modifier.contentFade(contentFade),
            header = {
                AlbumHeroHeader(
                    cover = displayCover,
                    fallbackCover = localAlbumCover.ifBlank { null },
                    title = albumTitle,
                    artist = albumArtistLabel,
                    summary = "${displaySongs.size} 首歌曲" + if (publishDate.isNotBlank()) " · $publishDate" else "",
                    hasWiki = albumWiki.isNotBlank(),
                    isFavorite = isAlbumFavorite,
                    onWiki = {
                        showWiki = true
                    },
                    onOpenArtist = {
                        artistForOpen?.let(onOpenArtist)
                    },
                    onPlayAll = {
                        if (displaySongs.isEmpty()) return@AlbumHeroHeader
                        onPlay(displaySongs, 0)
                    },
                    onShuffle = {
                        if (displaySongs.isEmpty()) return@AlbumHeroHeader
                        onShuffle(displaySongs)
                    },
                    onToggleFavorite = toggleAlbumFavorite,
                    controlBackground = controlBackground,
                    controlContent = controlContent,
                    playAllBackground = playAccent,
                    playAllContent = playOnPrimary,
                )
            },
            overlay = {
                val loadingAlpha = rememberLoadingAlpha(loading, label = "albumLoadingAlpha")
                if (loadingAlpha > 0.001f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .graphicsLayer { alpha = loadingAlpha },
                    ) {
                        RefreshIndicator(text = "正在加载", size = 22.dp, strokeWidth = 2.dp)
                    }
                } else if (displaySongs.isEmpty()) {
                    EmptyStateOverlay(icon = null, text = "暂无歌曲")
                }
            },
        ) {
            if (!loading) when {
                displaySongs.isEmpty() -> {}
                else -> itemsIndexed(displaySongs.chunked(columns), key = { _, group -> group.first().id }) { groupIndex, group ->
                    SongPairRow(
                        pair = group,
                        startIndex = groupIndex * columns,
                        columns = columns,
                    ) { index, song ->
                        TrackRow(
                            song = song,
                            onClick = { onPlay(displaySongs, index) },
                            onMore = { onMore(song) },
                            highlightCurrentSong = true,
                            showCover = false,
                            showAlbum = false,
                            trackNumber = index + 1,
                            contentPadding = if (columns == 2) {
                                PaddingValues(start = 8.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                            } else {
                                PaddingValues(start = 24.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                            },
                        )
                    }
                }
            }
        }
        AlbumWikiSheet(
            visible = showWiki,
            onDismiss = { showWiki = false },
            text = albumWiki,
            scheme = albumScheme,
            dark = albumDark,
        )
        BottomScrim(
            modifier = Modifier.align(Alignment.BottomCenter),
            color = albumScheme.surface.copy(alpha = 0.96f),
        )
        }
    }
}

@Composable
internal fun AlbumWikiSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    text: String,
    scheme: Colors,
    dark: Boolean,
) {
    SideEffect { if (visible) PopupPaletteOverride.colors = scheme }
    DisposableEffect(Unit) {
        onDispose { PopupPaletteOverride.colors = null }
    }
    PickerSheet(
        visible = visible,
        title = "专辑百科",
        onDismiss = onDismiss,
        onDismissFinished = { PopupPaletteOverride.colors = null },
        material = glassSurfaceMaterial(dark),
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
    fallbackUrl: String? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(color = AppColors.Black.copy(alpha = 0.15f))
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = Array(HeroFeatherStops) { index ->
                            val t = index / (HeroFeatherStops - 1f)
                            val fall = smoothstep(
                                ((t - HeroFeatherStart) / (1f - HeroFeatherStart)).coerceIn(0f, 1f),
                            )
                            t to AppColors.White.copy(alpha = 1f - fall)
                        },
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        if (cover != null) {
            NetCover(
                url = cover,
                fallbackUrl = fallbackUrl,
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
    fallbackCover: String? = null,
    title: String,
    artist: String,
    summary: String,
    hasWiki: Boolean,
    isFavorite: Boolean,
    onWiki: () -> Unit,
    onOpenArtist: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
    controlBackground: Color,
    controlContent: Color,
    playAllBackground: Color,
    playAllContent: Color,
) {
    val heroHeight = albumHeroHeight()
    val pullOffset = LocalAlbumPullOffset.current
    // 阴影只用于「白字压在浅色块上」时补一点深色轮廓；黑字绝不加白色阴影，
    // 否则标题外圈会出现一圈白色描边。黑字场景直接用透明阴影（等于无描边）。
    val titleShadow = Shadow(
        color = if (controlBackground.luminance() > 0.5f) {
            AppColors.Black.copy(alpha = 0.32f)
        } else {
            AppColors.Transparent
        },
        blurRadius = 5f,
    )
    Box(modifier = Modifier.fillMaxWidth().height(heroHeight)) {
        AlbumHeroCover(
            cover = cover,
            fallbackUrl = fallbackCover,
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
                color = controlBackground,
                fontSize = 34.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = titleShadow),
            )
            if (artist.isNotBlank()) {
                val artistInteraction = remember { MutableInteractionSource() }
                val artistBounce = rememberChipBounce(artistInteraction)
                Text(
                    text = artist,
                    modifier = Modifier
                        .chipBounce(artistBounce)
                        .clickable(
                            interactionSource = artistInteraction,
                            indication = null,
                            onClick = onOpenArtist,
                        ),
                    color = controlBackground.copy(alpha = 0.78f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = titleShadow),
                )
            }
            Text(
                text = summary,
                color = controlBackground.copy(alpha = 0.78f),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = titleShadow),
            )
            if (hasWiki) {
                val interaction = remember { MutableInteractionSource() }
                val bounce = rememberChipBounce(interaction)
                Row(
                    modifier = Modifier
                        .height(HeroWikiCapsuleHeight)
                        .chipBounce(bounce)
                        .background(HeroWikiCapsuleContainer, RoundedCornerShape(999.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onWiki,
                        )
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "百科",
                        color = HeroInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronForward.toImageVector(),
                        contentDescription = null,
                        tint = HeroInk,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.padding(top = HeroButtonRowTopGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AlbumPlayAllPill(
                    onClick = onPlayAll,
                    background = playAllBackground,
                    content = playAllContent,
                )
                AlbumShuffleButton(onClick = onShuffle)
                AlbumFavoriteButton(
                    isFavorite = isFavorite,
                    onClick = onToggleFavorite,
                )
            }
        }
    }
}

/** Hero 按钮统一高度：主按钮与圆形按钮等高 48dp（迁移前本地最终版样式） */
private val HeroButtonSize = 48.dp
private val HeroButtonRowTopGap = 5.dp
private val HeroInk = Color(0xFF15120F)
private val HeroCircleContainer = Color.White.copy(alpha = 0.88f)
private val HeroWikiCapsuleContainer = Color.White.copy(alpha = 0.72f)
private val HeroWikiCapsuleHeight = 32.dp

@Composable
internal fun AlbumPlayAllPill(
    onClick: () -> Unit,
    background: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interaction)
    val shape = remember { RoundedCornerShape(999.dp) }
    Row(
        modifier = modifier
            .height(HeroButtonSize)
            .chipBounce(bounce)
            .background(color = background, shape = shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Play.toImageVector(),
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "播放全部",
            color = content,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun AlbumHeroCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interaction)
    val shape = remember { RoundedCornerShape(999.dp) }
    Box(
        modifier = modifier
            .size(HeroButtonSize)
            .chipBounce(bounce)
            .background(color = HeroCircleContainer, shape = shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
internal fun AlbumShuffleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlbumHeroCircleButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = ShuffleIcon,
            contentDescription = "随机播放",
            tint = HeroInk,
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
    AlbumHeroCircleButton(onClick = onClick, modifier = modifier) {
        FavoriteHeartIcon(
            liked = isFavorite,
            contentDescription = if (isFavorite) "取消收藏专辑" else "收藏专辑",
            iconSize = 18.dp,
            unselectedTint = HeroInk,
            selectedTint = HeroInk,
            label = "albumFavoriteHeart",
        )
    }
}
