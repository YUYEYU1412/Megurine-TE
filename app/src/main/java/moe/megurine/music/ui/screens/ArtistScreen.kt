package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.LocalMediaMatch
import moe.megurine.music.music.Song
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.DetailMetaCache
import moe.megurine.music.music.tag.TagSettings
import moe.megurine.music.music.store.LocalRailContentInset
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.music.store.WallpaperBackground
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.components.EmptyStateOverlay
import moe.megurine.music.ui.components.FavoriteHeartRed
import moe.megurine.music.ui.components.iconSwapTransition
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
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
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
import moe.megurine.music.ui.utils.displayCutoutPadding
import moe.megurine.music.ui.utils.pageContentWindowInsets
import moe.megurine.music.ui.utils.navigationBarsBottomPadding
import moe.megurine.music.ui.theme.AppColors
import moe.megurine.music.music.api.StreamApi.ArtistAlbum
import moe.megurine.music.music.api.MetadataApi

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
    val appActions = LocalAppActions.current
    val columns = songColumns()
    val albumColumns = artistAlbumColumns()
    val scheme = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val followedArtists by appActions.library.followedArtists.collectAsStateWithLifecycle()
    val onlineEnabled = TagSettings.state.collectAsStateWithLifecycle().value.onlinePlaybackEnabled
    val allLocalSongs by appActions.local.songs.collectAsStateWithLifecycle()

    // 本地兜底头像：该歌手自己的歌曲封面。联网头像/TopBar 头像加载失败时回退到它，
    // 绝不用默认剪影占位图。
    val localFallbackCover = remember(artistName, initialCover, allLocalSongs) {
        val artistSongs = LocalMediaMatch.songsForArtist(allLocalSongs, artistName)
        initialCover.ifBlank { LocalMediaMatch.albumCover(artistSongs) }.ifBlank { null }
    }

    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    val contentFade = remember { ContentFadeState(emptyList<Unit>()) }
    LaunchedEffect(loading) { if (!loading) contentFade.blink() }
    // 头像秒开：首页/专辑页加载过的头像 URL 已写入 DetailMetaCache（同步 O(1) 可读）。
    // 进入页面第一帧就用它，NetCover 命中内存图片缓存直接显示，不会先闪本地封面再"重新加载"。
    var artistPic by remember(artistName, initialCover) {
        mutableStateOf(
            initialCover.ifBlank {
                HomeArtistAvatars.map[artistName]?.takeIf { it.isNotBlank() }.orEmpty()
            }.ifBlank {
                DetailMetaCache.loadArtist(artistName)?.avatar?.takeIf { it.isNotBlank() }.orEmpty()
            }.ifBlank { localFallbackCover.orEmpty() }
        )
    }
    var resolvedId by remember { mutableStateOf(artistId) }
    var songPage by remember { mutableIntStateOf(1) }
    var songTotal by remember { mutableIntStateOf(0) }
    var loadingMoreSongs by remember { mutableStateOf(false) }
    var hasMoreSongs by remember { mutableStateOf(true) }

    var albums by remember { mutableStateOf<List<ArtistAlbum>>(emptyList()) }
    var albumPage by remember { mutableIntStateOf(1) }
    var albumLoading by remember { mutableStateOf(true) }
    var loadingMoreAlbums by remember { mutableStateOf(false) }
    var hasMoreAlbums by remember { mutableStateOf(true) }

    var albumTotal by remember { mutableIntStateOf(0) }
    var infoBrief by remember { mutableStateOf("") }
    // 主信息请求顺带拿到的在线头像/简介，供头像核对后台任务复用，避免重复请求。
    var streamAvatar by remember { mutableStateOf("") }
    var streamBrief by remember { mutableStateOf("") }

    val hasWiki = infoBrief.isNotBlank()
    val pagerState = rememberPagerState(pageCount = { if (hasWiki) 3 else 2 })
    // 分段栏选中态：完全照搬曲库的做法——传离散 tab，翻页稳定后才同步一次，
    // 点击时立即置位并震动。绝不传连续取整值（会反复打断 MIUIX 内部 spring 造成抽搐）。
    var tab by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (tab != page) tab = page
        }
    }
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

    LaunchedEffect(artistName, artistId, pluginId, onlineEnabled) {
        loading = true
        albumLoading = true
        songs = emptyList()
        albums = emptyList()
        songPage = 1
        albumPage = 1
        hasMoreSongs = true
        hasMoreAlbums = true
        streamAvatar = ""
        streamBrief = ""
        if (pagerState.currentPage > 1) pagerState.scrollToPage(0)

        if (!onlineEnabled) {
            // 在线模式关闭时，艺人页只展示本地曲库，绝不发起在线检索。
            // 歌曲筛选 / 分组 / 封面选取是同步重活，切后台避免阻塞主线程。
            val (localSongs, localAlbums) = withContext(Dispatchers.Default) {
                val ls = LocalMediaMatch.songsForArtist(appActions.local.songs.value, artistName)
                val la = ls.groupBy { it.album.trim() }
                    .filter { (name, _) -> name.isNotBlank() }
                    .map { (name, group) ->
                        ArtistAlbum(
                            id = "local:$name",
                            name = name,
                            cover = LocalMediaMatch.albumCover(group),
                            year = "",
                            size = group.size,
                            artist = artistName,
                        )
                    }
                ls to la
            }
            songs = localSongs
            songTotal = localSongs.size
            albums = localAlbums
            albumTotal = localAlbums.size
            hasMoreSongs = false
            hasMoreAlbums = false
            loading = false
            albumLoading = false
            return@LaunchedEffect
        }

        val info = runCatching { appActions.stream.artistInfo(artistId, artistName, pluginId) }.getOrNull()
        val id = info?.id ?: artistId
        resolvedId = id
        if (info != null &&
            LocalMediaMatch.verifyByLocalSongs(appActions.local.songs.value, info.hotSongs).isNotEmpty()
        ) {
            streamAvatar = info.avatar.trim()
            streamBrief = info.brief.trim()
            if (infoBrief.isBlank()) infoBrief = streamBrief
        } else {
            infoBrief = ""
        }
        val hot = info?.hotSongs.orEmpty()
        songs = hot
        songTotal = info?.songCount ?: hot.size
        albumTotal = info?.albumCount ?: 0

        hasMoreSongs = info?.hasMoreSongs == true && hot.isNotEmpty()
        loading = false

        if (id.isBlank()) {
            albumLoading = false
            hasMoreAlbums = false
            return@LaunchedEffect
        }
        val (firstAlbums, albumMore) = runCatching {
            appActions.stream.artistAlbums(id, 1, pluginId, artistName)
        }.getOrDefault(emptyList<ArtistAlbum>() to false)
        albums = firstAlbums
        hasMoreAlbums = albumMore && firstAlbums.isNotEmpty()
        albumLoading = false
    }

    // 歌手头像 / 简介：与在线模式开关无关，每次进入都后台联网核对一次。
    // 1) 先用持久化缓存 / 该歌手自己的歌曲封面秒开；
    // 2) 后台直接向网易取头像（绕过内存搜索缓存），严格按名字 + 本地歌曲验证；
    // 3) 与缓存头像相同则什么都不做，不同才更新 UI 并持久化。
    //    联网失败时保留现有头像，绝不留默认占位图，也不打断正在显示的页面。
    LaunchedEffect(artistName, artistId, pluginId, localFallbackCover) {
        val fallback = localFallbackCover.orEmpty()
        // 不再无条件重置为本地封面：进入时 artistPic 已是缓存头像（秒开）；
        // 只有当前确实没有头像时才用本地封面兜底。
        if (artistPic.isNullOrBlank()) artistPic = fallback
        // 本地歌曲遍历 / 缓存文件读写 / 元数据验证都是同步重活，切到后台线程，
        // 避免进入艺人页时阻塞主线程造成"卡一下"（原版没有这套核对，故原版不卡）。
        data class AvatarResult(
            val initialPic: String,
            val initialBrief: String,
            val verified: List<String>,
            val candidate: String?,
            val cacheUsable: Boolean,
            val cachedAvatar: String,
            val brief: String,
        )
        val result = withContext(Dispatchers.Default) {
            val localSongsNow = appActions.local.songs.value
            val cached = DetailMetaCache.loadArtist(artistName)
            val cacheUsable = cached != null &&
                LocalMediaMatch.cacheStillValid(localSongsNow, cached.verifiedSongKeys)
            val cachedAvatar = cached?.avatar?.takeIf { it.isNotBlank() }.orEmpty()
            val cachedBrief = cached?.brief?.takeIf { it.isNotBlank() }.orEmpty()
            // 只要持久缓存里有头像 URL 就用于秒开，不依赖 cacheUsable（key 校验只影响是否强制联网刷新）。
            val initialPic = cachedAvatar.ifBlank { fallback }

            val artistSongs = LocalMediaMatch.songsForArtist(localSongsNow, artistName)
            val verified = LocalMediaMatch.verifyByLocalSongs(artistSongs, artistSongs)
            if (verified.isEmpty()) {
                return@withContext AvatarResult(
                    initialPic, cachedBrief, emptyList(), null, cacheUsable, cachedAvatar, cachedBrief,
                )
            }
            // 本地已有可用缓存时不强制联网刷新（走内存搜索缓存），避免每次进入都重新拉网络；
            // 无可用缓存时才 refresh=true 联网核对。
            val netAvatar = runCatching { MetadataApi.neteaseAvatar(artistName, refresh = !cacheUsable) }
                .getOrNull()?.takeIf { it.isNotBlank() }
            val candidate = netAvatar ?: streamAvatar.takeIf { it.isNotBlank() }
            AvatarResult(
                initialPic, cachedBrief, verified, candidate, cacheUsable, cachedAvatar,
                cachedBrief.ifBlank { streamBrief },
            )
        }

        // 不覆盖进入时已秒开的头像（来自 DetailMetaCache/initialCover）；只在仍无头像时用后台结果兜底。
        if (artistPic.isNullOrBlank() && result.initialPic.isNotBlank()) artistPic = result.initialPic
        if (result.initialBrief.isNotBlank()) infoBrief = result.initialBrief
        if (result.verified.isEmpty()) {
            if (artistPic.isNullOrBlank()) artistPic = fallback
            return@LaunchedEffect
        }
        val candidate = result.candidate
        if (candidate.isNullOrBlank()) {
            if (artistPic.isNullOrBlank()) artistPic = fallback
            return@LaunchedEffect
        }
        // 头像和缓存一样就什么都不动（不触发 Crossfade 重载，不写缓存）——用户既定机制：
        // 有缓存不刷新，后台比对后一致即保持原样；只有真的换了头像才更新 UI 并持久化。
        if (result.cachedAvatar.isNotBlank() && result.cachedAvatar == candidate) {
            return@LaunchedEffect
        }
        artistPic = candidate
        infoBrief = result.brief
        withContext(Dispatchers.Default) {
            DetailMetaCache.saveArtist(artistName, candidate, result.brief, result.verified)
        }
    }

    fun loadMoreSongs() {
        if (loadingMoreSongs || !hasMoreSongs || resolvedId.isBlank()) return
        scope.launch {
            loadingMoreSongs = true
            val page = songPage + 1
            val (more, next) = runCatching {
                appActions.stream.artistSongs(resolvedId, page, pluginId, artistName)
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
                appActions.stream.artistAlbums(resolvedId, page, pluginId, artistName)
            }.getOrDefault(emptyList<ArtistAlbum>() to false)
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

    // 每个页签独立折叠状态：列表各页用自己的 behavior 记录滚动折叠量，互不干扰。
    val behavior0 = MiuixScrollBehavior()
    val behavior1 = MiuixScrollBehavior()
    val behavior2 = MiuixScrollBehavior()
    val pageBehaviors = listOf(behavior0, behavior1, behavior2)
    // 顶栏用专用 behavior，其 heightOffset 由「翻页位置 + 各页折叠量」插值直接驱动，
    // 不再用独立 Animatable 做二次动画（那会与 pager 自身动画/拖拽打架造成回弹抽搐）。
    val scrollBehavior = MiuixScrollBehavior()
    // 顶栏测得的 heightOffsetLimit 同步给各页 behavior，否则列表滚动会被 clamp 到 0。
    LaunchedEffect(scrollBehavior.state.heightOffsetLimit) {
        val limit = scrollBehavior.state.heightOffsetLimit
        if (limit != 0f) pageBehaviors.forEach { it.state.heightOffsetLimit = limit }
    }
    // 单一真相源：按 pager 的连续滑动位置，在相邻两页的折叠量之间插值。
    // 拖动时 currentPageOffsetFraction 连续变化 → 切换栏连续跟随手指；
    // 松手后 pager 自身动画继续推进该值 → 无缝到位，没有独立的回弹动画。
    LaunchedEffect(Unit) {
        snapshotFlow {
            val last = pageBehaviors.lastIndex
            val pos = (pagerState.currentPage.toFloat() + pagerState.currentPageOffsetFraction)
                .coerceIn(0f, last.toFloat())
            val from = pos.toInt().coerceIn(0, last)
            val to = (from + 1).coerceIn(0, last)
            val frac = (pos - from).coerceIn(0f, 1f)
            val fromOffset = pageBehaviors[from].state.heightOffset
            val toOffset = pageBehaviors[to].state.heightOffset
            fromOffset + (toOffset - fromOffset) * frac
        }.collect { offset ->
            scrollBehavior.state.heightOffset = offset
        }
    }
    val bandStrength = rememberGlassTopBarBandStrength(
        scrollBehavior = scrollBehavior,
        expandable = true,
    )
    val barScrolled by remember(scrollBehavior) {
        derivedStateOf { scrollBehavior.state.collapsedFraction > 0.001f }
    }

    BackHandler(onBack = onBack)

    val railInset = LocalRailContentInset.current()
    val cutoutPadding = displayCutoutPadding()
    val contentStart = railInset + cutoutPadding.calculateStartPadding(LayoutDirection.Ltr)

    val contentEnd = cutoutPadding.calculateEndPadding(LayoutDirection.Ltr)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = pageContentWindowInsets(),
        containerColor = AppColors.Transparent,
        topBar = {
            ArtistTopBar(
                artistName = artistName,
                songCount = songTotal,
                albumCount = albumTotal,
                cover = cover,
                fallbackCover = localFallbackCover,
                hasWiki = hasWiki,
                isFollowed = followedArtists.any { it.name == artistName && it.pluginId == pluginId },
                onToggleFollow = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.toggleFollowedArtist(
                        FollowedArtist(
                            name = artistName,
                            id = resolvedId,
                            pluginId = pluginId,
                            avatar = artistPic,
                        ),
                    )
                },
                // 与曲库一致：离散选中态 + 点击震动反馈。MIUIX 分段栏自带 spring 滑动，
                // 只要目标值稳定（翻页完成才变一次），滑块就平滑到位，不会抽搐。
                selectedTab = tab.coerceIn(0, if (hasWiki) 2 else 1),
                onSelectTab = { index ->
                    if (index != tab) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        tab = index
                    }
                    scope.launch { pagerState.animateScrollToPage(index) }
                },
                onBack = onBack,
                onSearch = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onSearch()
                },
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
                val pageBehavior = pageBehaviors[tab.coerceIn(0, pageBehaviors.lastIndex)]
                if (tab == 1) {
                    LazyVerticalGrid(
                        state = albumGridState,
                        columns = GridCells.Fixed(albumColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .contentFade(contentFade)
                            .overScrollVertical(onOffsetChanged = { offset ->
                                pageBehavior.state.overscrollOffset = offset
                            })
                            .nestedScroll(pageBehavior.nestedScrollConnection)
                            .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                        contentPadding = PaddingValues(
                            start = GlassTopAppBarDefaults.HorizontalPadding,
                            end = GlassTopAppBarDefaults.HorizontalPadding,
                            top = topBarHeight + ArtistHeaderGap,
                            bottom = navigationBarsBottomPadding() + ArtistBottomReserve,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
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
                                pageBehavior.state.overscrollOffset = offset
                            })
                            .nestedScroll(pageBehavior.nestedScrollConnection)
                            .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                        contentPadding = PaddingValues(
                            top = topBarHeight + ArtistHeaderGap,
                            bottom = navigationBarsBottomPadding() + ArtistBottomReserve,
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

            // 顶栏收起后模糊带覆盖在列表上方；在内容层补一层触摸拦截，
            // 避免点击收起顶栏中间区域穿透到后面的歌曲行。左右返回/搜索按钮与下方页签栏不受影响。
            if (bandStrength() > 0.5f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.systemBarsIgnoringVisibility)
                        .padding(horizontal = 72.dp)
                        .height(TopAppBarDefaults.CollapsedHeight)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    event.changes.forEach { it.consume() }
                                    if (event.changes.none { it.pressed }) break
                                }
                            }
                        },
                )
            }

            val loadingAlpha = rememberLoadingAlpha(loading, label = "artistLoadingAlpha")
            if (loadingAlpha > 0.001f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = contentStart, end = contentEnd, top = topBarHeight)
                        .graphicsLayer { alpha = loadingAlpha },
                ) {
                    RefreshIndicator(text = "正在刷新")
                }
            } else {
                val page = pagerState.currentPage
                val empty = when (page) {
                    0 -> songs.isEmpty()
                    1 -> albums.isEmpty() && !albumLoading
                    else -> false
                }
                if (empty) {
                    EmptyStateOverlay(
                        icon = if (page == 1) {
                            MiuixIcons.Symbol.Album2.toImageVector()
                        } else {
                            MiuixIcons.Symbol.Music2.toImageVector()
                        },
                        text = if (page == 1) "没有专辑" else "暂无歌曲",
                        modifier = Modifier
                            .padding(start = contentStart, end = contentEnd)
                            .padding(top = topBarHeight)
                            .graphicsLayer { alpha = contentFade.alpha },
                    )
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
    fallbackCover: String?,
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
                    fallbackCover = fallbackCover,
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
    fallbackCover: String?,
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
            fallbackUrl = fallbackCover,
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
    selectedTint: Color = FavoriteHeartRed,
    label: String = "favoriteHeart",
) {
    AnimatedContent(
        targetState = liked,
        transitionSpec = { iconSwapTransition() },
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
                if (likedState) selectedTint else unselectedTint,
            ),
        )
    }
}

private fun LazyListScope.songsContent(
    songs: List<Song>,
    columns: Int,
    alpha: (Int) -> Float,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    loadingMore: Boolean,
) {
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
    album: ArtistAlbum,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val appActions2 = LocalAppActions.current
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
            url = appActions2.stream.sizedCover(album.cover, CoverSize.MEDIUM.request).ifBlank { null },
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
