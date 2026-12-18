package moe.megurine.music.ui.screens
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.Song
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.components.FavoriteHeartRed
import moe.megurine.music.ui.components.GlassExpandedTopBar
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.components.TrackRowTrailingAction
import moe.megurine.music.ui.components.rememberGlassTopBarBandStrength
import moe.megurine.music.ui.effects.ContentFadeState
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.rememberLoadingAlpha
import moe.megurine.music.ui.utils.artistAlbumColumns
import moe.megurine.music.ui.utils.globalTabRowWidth
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.isTabRowWidthLimited
import moe.megurine.music.ui.utils.songColumns
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val ArtistHeaderGap = 6.dp

private val ArtistBottomReserve = 76.dp

@Composable
fun ArtistScreen(
    artistName: String,
    artistId: String = "",
    pluginId: String = "",
    initialCover: String = "",
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onOpenAlbum: (String, String, String) -> Unit,
    onSearch: () -> Unit,
) {
    val columns = songColumns()
    val albumColumns = artistAlbumColumns()
    val scheme = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val followedArtists by MusicLibrary.followedArtists.collectAsState()

    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    val contentFade = remember { ContentFadeState(emptyList<Unit>()) }
    LaunchedEffect(loading) { if (!loading) contentFade.blink() }
    var artistPic by remember { mutableStateOf(initialCover) }
    var resolvedId by remember { mutableStateOf(artistId) }
    var songPage by remember { mutableIntStateOf(1) }
    var songTotal by remember { mutableIntStateOf(0) }
    var loadingMoreSongs by remember { mutableStateOf(false) }
    var hasMoreSongs by remember { mutableStateOf(true) }

    var albums by remember { mutableStateOf<List<StreamApi.ArtistAlbum>>(emptyList()) }
    var albumPage by remember { mutableIntStateOf(1) }
    var albumLoading by remember { mutableStateOf(true) }
    var loadingMoreAlbums by remember { mutableStateOf(false) }
    var hasMoreAlbums by remember { mutableStateOf(true) }

    var albumTotal by remember { mutableIntStateOf(0) }
    var infoBrief by remember { mutableStateOf("") }

    val hasWiki = infoBrief.isNotBlank()
    val pagerState = rememberPagerState(pageCount = { if (hasWiki) 3 else 2 })
    val songListState = rememberLazyListState()
    val albumGridState = rememberLazyGridState()
    val infoListState = rememberLazyListState()

    val reveal = remember { Animatable(0f) }
    LaunchedEffect(loading) {
        if (!loading) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
    }
    fun itemAlpha(index: Int): Float =
        ((reveal.value - (index * 0.015f).coerceAtMost(0.12f)) / 0.7f).coerceIn(0f, 1f)

    LaunchedEffect(artistName, artistId, pluginId) {
        loading = true
        albumLoading = true
        songs = emptyList()
        albums = emptyList()
        songPage = 1
        albumPage = 1
        hasMoreSongs = true
        hasMoreAlbums = true
        if (pagerState.currentPage > 1) pagerState.scrollToPage(0)

        val info = runCatching { StreamApi.artistInfo(artistId, artistName, pluginId) }.getOrNull()
        val id = info?.id ?: artistId
        resolvedId = id
        artistPic = info?.avatar?.ifBlank { artistPic } ?: artistPic
        val hot = info?.hotSongs.orEmpty()
        songs = hot
        songTotal = info?.songCount ?: hot.size
        albumTotal = info?.albumCount ?: 0
        infoBrief = info?.brief.orEmpty()

        hasMoreSongs = info?.hasMoreSongs == true && hot.isNotEmpty()
        loading = false

        if (id.isBlank()) {
            albumLoading = false
            hasMoreAlbums = false
            return@LaunchedEffect
        }
        val (firstAlbums, albumMore) = runCatching {
            StreamApi.artistAlbums(id, 1, pluginId, artistName)
        }.getOrDefault(emptyList<StreamApi.ArtistAlbum>() to false)
        albums = firstAlbums
        hasMoreAlbums = albumMore && firstAlbums.isNotEmpty()
        albumLoading = false
    }

    fun loadMoreSongs() {
        if (loadingMoreSongs || !hasMoreSongs || resolvedId.isBlank()) return
        scope.launch {
            loadingMoreSongs = true
            val page = songPage + 1
            val (more, next) = runCatching {
                StreamApi.artistSongs(resolvedId, page, pluginId, artistName)
            }.getOrDefault(emptyList<Song>() to false)
            val fresh = more.filter { s -> songs.none { it.id == s.id } }
            if (fresh.isNotEmpty()) {
                songs = songs + fresh
                songPage = page
            }
            hasMoreSongs = next && fresh.isNotEmpty()
            loadingMoreSongs = false
        }
    }

    fun loadMoreAlbums() {
        if (loadingMoreAlbums || !hasMoreAlbums || resolvedId.isBlank()) return
        scope.launch {
            loadingMoreAlbums = true
            val page = albumPage + 1
            val (more, next) = runCatching {
                StreamApi.artistAlbums(resolvedId, page, pluginId, artistName)
            }.getOrDefault(emptyList<StreamApi.ArtistAlbum>() to false)
            val fresh = more.filter { a -> albums.none { it.id == a.id } }
            if (fresh.isNotEmpty()) {
                albums = albums + fresh
                albumPage = page
            }
            hasMoreAlbums = next && fresh.isNotEmpty()
            loadingMoreAlbums = false
        }
    }

    LaunchedEffect(songListState, songs.size, hasMoreSongs, loadingMoreSongs) {
        snapshotFlow { songListState.layoutInfo }
            .collect { info ->
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@collect
                if (songs.isNotEmpty() && hasMoreSongs && !loadingMoreSongs &&
                    last >= info.totalItemsCount - 3
                ) {
                    loadMoreSongs()
                }
            }
    }
    LaunchedEffect(albumGridState, albums.size, hasMoreAlbums, loadingMoreAlbums) {
        snapshotFlow { albumGridState.layoutInfo }
            .collect { info ->
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@collect
                if (hasMoreAlbums && !loadingMoreAlbums && last >= info.totalItemsCount - 3) {
                    loadMoreAlbums()
                }
            }
    }

    val cover = remember(artistPic) { artistPic.ifBlank { null } }

    val scrollBehavior = MiuixScrollBehavior()
    val bandStrength = rememberGlassTopBarBandStrength(
        scrollBehavior = scrollBehavior,
        expandable = true,
    )
    val barScrolled by remember(scrollBehavior) {
        derivedStateOf { scrollBehavior.state.collapsedFraction > 0.001f }
    }

    BackHandler(onBack = onBack)

    val railInset = LocalRailContentInset.current()
    val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
    val contentStart = railInset + cutoutPadding.calculateStartPadding(LayoutDirection.Ltr)

    val contentEnd = cutoutPadding.calculateEndPadding(LayoutDirection.Ltr)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout),
        containerColor = Color.Transparent,
        topBar = {
            ArtistTopBar(
                artistName = artistName,
                songCount = songTotal,
                albumCount = albumTotal,
                cover = cover,
                hasWiki = hasWiki,
                isFollowed = followedArtists.any { it.name == artistName && it.pluginId == pluginId },
                onToggleFollow = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    MusicLibrary.toggleFollowedArtist(
                        FollowedArtist(
                            name = artistName,
                            id = resolvedId,
                            pluginId = pluginId,
                            avatar = artistPic,
                        ),
                    )
                },
                selectedTab = pagerState.currentPage,
                onSelectTab = { index ->
                    scope.launch { pagerState.animateScrollToPage(index) }
                },
                onBack = onBack,
                onSearch = onSearch,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                bandStrength = bandStrength,
                scrolled = barScrolled,
            )
        },
    ) { contentPadding ->
        val topBarHeight = contentPadding.calculateTopPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop),
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(scheme.surface),
            )
            WallpaperBackground()

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize().padding(start = contentStart, end = contentEnd),
                beyondViewportPageCount = 1,
            ) { tab ->
                if (tab == 1) {
                    LazyVerticalGrid(
                        state = albumGridState,
                        columns = GridCells.Fixed(albumColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .contentFade(contentFade)
                            .overScrollVertical(onOffsetChanged = { offset ->
                                scrollBehavior.state.overscrollOffset = offset
                            })
                            .then(
                                if (tab == pagerState.currentPage) {
                                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                                } else {
                                    Modifier
                                },
                            )
                            .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                        contentPadding = PaddingValues(
                            start = GlassTopAppBarDefaults.HorizontalPadding,
                            end = GlassTopAppBarDefaults.HorizontalPadding,
                            top = topBarHeight + ArtistHeaderGap,
                            bottom = WindowInsets.navigationBarsIgnoringVisibility
                                .asPaddingValues().calculateBottomPadding() + ArtistBottomReserve,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (albums.isEmpty()) {
                            if (!albumLoading) {
                                item(key = "artist-album-empty", span = { GridItemSpan(maxLineSpan) }) {
                                    EmptyHint("没有专辑", icon = MiuixIcons.Symbol.Album2.toImageVector())
                                }
                            }
                        } else {
                            items(
                                count = albums.size,
                                key = { index -> albums[index].id },
                            ) { index ->
                                val album = albums[index]
                                AlbumGridCell(
                                    album = album,
                                    onClick = { onOpenAlbum(album.name, album.id, album.mid) },
                                    modifier = Modifier
                                        .animateItem()
                                        .graphicsLayer { this.alpha = itemAlpha(index) },
                                )
                            }
                        }
                        if (loadingMoreAlbums) {
                            item(key = "artist-album-loading-more", span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    RefreshIndicator(text = "正在加载", size = 20.dp, strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = if (tab == 0) songListState else infoListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .contentFade(contentFade)
                            .overScrollVertical(onOffsetChanged = { offset ->
                                scrollBehavior.state.overscrollOffset = offset
                            })
                            .then(
                                if (tab == pagerState.currentPage) {
                                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                                } else {
                                    Modifier
                                },
                            )
                            .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                        contentPadding = PaddingValues(
                            top = topBarHeight + ArtistHeaderGap,
                            bottom = WindowInsets.navigationBarsIgnoringVisibility
                                .asPaddingValues().calculateBottomPadding() + ArtistBottomReserve,
                        ),
                    ) {
                        if (!loading) {
                            if (tab == 0) {
                                songsContent(
                                    songs = songs,
                                    columns = columns,
                                    alpha = { index -> itemAlpha(index) },
                                    onPlay = onPlay,
                                    onMore = onMore,
                                    loadingMore = loadingMoreSongs,
                                )
                            } else {
                                infoContent(
                                    brief = infoBrief,
                                )
                            }
                        }
                    }
                }
            }

            val loadingAlpha = rememberLoadingAlpha(loading, label = "artistLoadingAlpha")
            if (loadingAlpha > 0.001f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = topBarHeight)
                        .graphicsLayer { alpha = loadingAlpha },
                ) {
                    RefreshIndicator(text = "正在刷新")
                }
            }
        }
    }
}

@Composable
private fun ArtistTopBar(
    artistName: String,
    songCount: Int,
    albumCount: Int,
    cover: String?,
    hasWiki: Boolean,
    isFollowed: Boolean,
    onToggleFollow: () -> Unit,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    backdrop: LayerBackdrop,
    scrollBehavior: ScrollBehavior,
    bandStrength: () -> Float,
    scrolled: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val advanced = LocalAdvancedMaterialEnabled.current

    GlassTopBarBandHost(
        backdrop = backdrop,
        advanced = advanced,
        strength = bandStrength,
    ) {
        GlassExpandedTopBar(
            title = artistName,
            scrollBehavior = scrollBehavior,
            modifier = modifier.padding(start = LocalRailContentInset.current()),
            navigationIcon = {
                val backAlpha by animateFloatAsState(
                    targetValue = if (scrolled) 1f else 0f,
                    animationSpec = tween(durationMillis = 160, easing = LinearEasing),
                    label = "artistBackGlass",
                )
                Box(modifier = Modifier.size(GlassTopAppBarDefaults.ButtonSize)) {
                    if (backAlpha > 0.002f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = backAlpha },
                        ) {
                            GlassIconButton(
                                onClick = onBack,
                                inheritTopBarMaterial = false,
                                backdrop = backdrop,
                                material = GlassMaterials.puredThinGlass(isAppDarkTheme()),
                                size = GlassTopAppBarDefaults.ButtonSize,
                                shadow = GlassShadows.Regular,
                                stroke = GlassTopAppBarDefaults.buttonStroke(),
                            ) {}
                        }
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onBack,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        TopBarIcon(
                            symbol = MiuixIcons.Symbol.ChevronBackward,
                            contentDescription = "返回",
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            actions = {
                val searchAlpha by animateFloatAsState(
                    targetValue = if (scrolled) 1f else 0f,
                    animationSpec = tween(durationMillis = 160, easing = LinearEasing),
                    label = "artistSearchGlass",
                )
                Box(modifier = Modifier.size(GlassTopAppBarDefaults.ButtonSize)) {
                    if (searchAlpha > 0.002f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = searchAlpha },
                        ) {
                            GlassIconButton(
                                onClick = onSearch,
                                inheritTopBarMaterial = false,
                                backdrop = backdrop,
                                material = GlassMaterials.puredThinGlass(isAppDarkTheme()),
                                size = GlassTopAppBarDefaults.ButtonSize,
                                shadow = GlassShadows.Regular,
                                stroke = GlassTopAppBarDefaults.buttonStroke(),
                            ) {}
                        }
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onSearch,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        TopBarIcon(
                            symbol = MiuixIcons.Symbol.Search,
                            contentDescription = "搜索",
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            bottomContent = {
                GlassSegmentedTabRow(
                    tabs = if (hasWiki) listOf("歌曲", "专辑", "百科") else listOf("歌曲", "专辑"),
                    selectedIndex = selectedTab,
                    onSelect = onSelectTab,
                    backdrop = backdrop,

                    surfaceAlpha = if (advanced) 1f else 0f,
                    trackColor = scheme.onSurface.copy(alpha = 0.06f),
                    modifier = Modifier
                        .padding(horizontal = GlassTopAppBarDefaults.HorizontalPadding)
                        .padding(top = 6.dp, bottom = 6.dp)

                        .globalTabRowWidth(isTabRowWidthLimited()),
                )
            },
            expandedContent = {
                ArtistHeader(
                    artistName = artistName,
                    artistPic = cover,
                    songCount = songCount,
                    albumCount = albumCount,
                    isFollowed = isFollowed,
                    onToggleFollow = onToggleFollow,
                )
            },
        )
    }
}

@Composable
private fun ArtistHeader(
    artistName: String,
    artistPic: String?,
    songCount: Int,
    albumCount: Int,
    isFollowed: Boolean,
    onToggleFollow: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NetCover(
            url = artistPic,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape),
            corner = 100.dp,
            maxSize = CoverSize.MEDIUM.decode,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = artistName,
                color = scheme.onSurface,
                style = MiuixTheme.textStyles.title3.copy(fontSize = 20.sp),
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (songCount > 0) {
                Text(
                    text = "${songCount}首歌曲",
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
                    maxLines = 1,
                )
            }
            if (albumCount > 0) {
                Text(
                    text = "${albumCount}张专辑",
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
                    maxLines = 1,
                )
            }
        }
        ArtistFollowAction(
            isFollowed = isFollowed,
            onClick = onToggleFollow,
        )
    }
}

@Composable
internal fun ArtistFollowAction(
    isFollowed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackRowTrailingAction(
        onClick = onClick,
        modifier = modifier,
    ) {
        FavoriteHeartIcon(
            liked = isFollowed,
            contentDescription = if (isFollowed) "取消关注" else "关注歌手",
            label = "artistFavoriteHeart",
        )
    }
}

@Composable
internal fun FavoriteHeartIcon(
    liked: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    unselectedTint: Color = MiuixTheme.colorScheme.onSurface,
    label: String = "favoriteHeart",
) {
    AnimatedContent(
        targetState = liked,
        transitionSpec = { artistFavoriteIconTransition() },
        label = label,
    ) { likedState ->
        Image(
            imageVector = if (likedState) {
                MiuixIcons.Symbol.FavoritesFill.toImageVector(SymbolWeights.Demibold)
            } else {
                MiuixIcons.Symbol.Favorites.toImageVector(SymbolWeights.Demibold)
            },
            contentDescription = contentDescription,
            modifier = modifier.size(iconSize),
            colorFilter = ColorFilter.tint(
                if (likedState) FavoriteHeartRed else unselectedTint,
            ),
        )
    }
}

private fun <S> AnimatedContentTransitionScope<S>.artistFavoriteIconTransition() =
    (
        fadeIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing)) +
            scaleIn(
                tween(180, delayMillis = 130, easing = LinearOutSlowInEasing),
                initialScale = 0.6f,
            )
        ).togetherWith(
        fadeOut(tween(120, delayMillis = 20, easing = LinearEasing)) +
            scaleOut(tween(140, easing = LinearOutSlowInEasing), targetScale = 0.5f),
    )

private fun LazyListScope.songsContent(
    songs: List<Song>,
    columns: Int,
    alpha: (Int) -> Float,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    loadingMore: Boolean,
) {
    if (songs.isEmpty()) {
        item {
            Box(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { this.alpha = alpha(0) },
            ) {
                EmptyHint("暂无歌曲", icon = MiuixIcons.Symbol.Music2.toImageVector())
            }
        }
    }
    itemsIndexed(songs.chunked(columns), key = { _, group -> group.first().id }) { groupIndex, group ->
        SongPairRow(
            pair = group,
            startIndex = groupIndex * columns,
            columns = columns,
        ) { index, song ->
            val a = alpha(index)
            TrackRow(
                song = song,
                onClick = { onPlay(songs, index) },
                onMore = { onMore(song) },
                highlightCurrentSong = true,
                forceSourceTag = true,
                contentPadding = if (columns == 2) {
                    PaddingValues(vertical = 8.dp)
                } else {
                    PaddingValues(start = 16.dp, top = 8.dp, end = 0.dp, bottom = 8.dp)
                },
                modifier = Modifier.graphicsLayer { this.alpha = a },
            )
        }
    }
    if (loadingMore) {
        item(key = "loading-more-songs") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                RefreshIndicator(text = "正在加载", size = 20.dp, strokeWidth = 2.dp)
            }
        }
    }
}

private fun LazyListScope.infoContent(brief: String) {
    item(key = "artist-info-brief") {
        Text(
            text = brief,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp),
        )
    }
}

@Composable
private fun AlbumGridCell(
    album: StreamApi.ArtistAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interactionSource)
    Column(
        modifier = modifier
            .chipBounce(bounce)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        NetCover(
            url = StreamApi.sizedCover(album.cover, CoverSize.MEDIUM.request).ifBlank { null },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            corner = 20.dp,
            maxSize = CoverSize.MEDIUM.decode,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = album.name,
            modifier = Modifier.padding(horizontal = 6.dp),
            color = MiuixTheme.colorScheme.onSurface,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
        )
        if (album.size > 0) {
            Text(
                text = "${album.size}首",
                modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1.copy(fontSize = 12.sp),
                maxLines = 1,
            )
        }
    }
}
