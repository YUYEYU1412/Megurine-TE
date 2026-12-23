package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random
import moe.megurine.music.music.LocalMediaMatch
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.DetailMetaCache
import moe.megurine.music.music.store.HiddenLibrary
import moe.megurine.music.music.store.HomeRecommendStore
import moe.megurine.music.music.store.LocalLibrary
import moe.megurine.music.music.Song
import moe.megurine.music.music.PlayStats
import moe.megurine.music.music.api.SongRecommender
import moe.megurine.music.music.api.MetadataApi
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.tag.TagSettings
import moe.megurine.music.ui.components.CardInfoAction
import moe.megurine.music.ui.components.CardInfoSection
import moe.megurine.music.ui.components.SectionHeading
import moe.megurine.music.ui.components.SectionSpacing
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.utils.MemoCache
import moe.megurine.music.ui.utils.PlayBarTopReserve
import moe.megurine.music.ui.utils.responsiveColumnCount
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Album1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.utils.overScrollHorizontal
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import moe.megurine.music.music.api.StreamApi.RankingItem

private const val BoardCardCount = 60

@Composable
fun HomeScreen(
    onPlaySongs: (List<Song>, Int) -> Unit,
    onOpenPlaylist: (RankingItem) -> Unit = {},
    onOpenRadio: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenLocalLibrary: () -> Unit = {},
    onOpenCloudServers: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenSourceSettings: () -> Unit = {},
    /** 打开艺人详情页（艺人推荐 / 听歌时长榜点击）。 */
    onOpenArtist: (name: String) -> Unit = {},
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    active: Boolean = true,
    scrollBehavior: ScrollBehavior? = null,

    contentStartInset: Dp = 0.dp,
    contentEndInset: Dp = 0.dp,
) {
    val appActions = LocalAppActions.current
    val history by appActions.library.history.collectAsStateWithLifecycle()
    val playlists by appActions.library.playlists.collectAsStateWithLifecycle()
    val favorites by appActions.library.favorites.collectAsStateWithLifecycle()
    val followedArtists by appActions.library.followedArtists.collectAsStateWithLifecycle()
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    // 听歌次数只用于艺人推荐的轻微加权，不参与排序。
    val playStats by PlayStats.state.collectAsStateWithLifecycle()

    val hiddenSongIds by HiddenLibrary.songIds.collectAsStateWithLifecycle()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsStateWithLifecycle()

    val localPool = MemoCache.get(
        "home.localPool",
        arrayOf(history, playlists, favorites, hiddenSongIds, hiddenFolderPaths),
    ) {
        HiddenLibrary.visibleSongs(
            (history + favorites + playlists.flatMap { it.songs })
                .distinctBy { it.id }

                .filterNot { it.isRadio },
            hiddenSongIds,
            hiddenFolderPaths,
        )
    }
    val preferenceEnabled = settings.playlistPreferenceEnabled
    val preferences = settings.playlistPreferences
    val onlineRecommendSongs by HomeRecommendStore.onlineSongs.collectAsStateWithLifecycle()
    val offlineRecommendSongs by HomeRecommendStore.offlineSongs.collectAsStateWithLifecycle()

    // ===== 在线模式总开关（关闭时隐藏纯网络入口，首页模块只从本地取数）=====
    val onlineEnabled by TagSettings.state.collectAsStateWithLifecycle()
    val onlinePlaybackEnabled = onlineEnabled.onlinePlaybackEnabled

    // 本地可见歌曲（排除云端/电台）
    val localSongs by LocalLibrary.songs.collectAsStateWithLifecycle()
    val visibleLocalSongs = MemoCache.get(
        "home.visibleLocalSongs",
        arrayOf(localSongs, hiddenSongIds, hiddenFolderPaths),
    ) {
        HiddenLibrary.visibleSongs(
            localSongs.filter { it.isLocal && !it.isCloud && !it.isRadio },
            hiddenSongIds,
            hiddenFolderPaths,
        )
    }

    // 猜你想听：在线模式只从纯在线歌曲池抽样（含磁盘缓存的在线候选池），
    // 首帧即显示在线歌曲；在线池尚未就绪时才用本地可见歌曲兜底，避免空态。
    // 同一次启动内切页/回首页/曲库分批加载都不二次换批，
    // 只有主动下拉刷新才换一批，每次冷启动（新进程）都是新的一批。
    val effectiveRecommendSongs = MemoCache.get(
        tag = "home.recommendSongs",
        refs = arrayOf(onlineRecommendSongs, offlineRecommendSongs, visibleLocalSongs),
        equalsKeys = arrayOf<Any?>(onlinePlaybackEnabled),
    ) {
        if (onlinePlaybackEnabled) {
            val onlineSnapshot = HiddenLibrary.visibleSongs(
                onlineRecommendSongs,
                hiddenSongIds,
                hiddenFolderPaths,
            )
            if (onlineSnapshot.isNotEmpty()) {
                onlineSnapshot
            } else {
                val onlineBatch = HiddenLibrary.visibleSongs(
                    HomeRecommendStore.ensureOnlineBatch(),
                    hiddenSongIds,
                    hiddenFolderPaths,
                )
                if (onlineBatch.isNotEmpty()) {
                    onlineBatch
                } else {
                    HiddenLibrary.visibleSongs(
                        HomeRecommendStore.ensureProcessBatch(visibleLocalSongs),
                        hiddenSongIds,
                        hiddenFolderPaths,
                    )
                }
            }
        } else {
            HiddenLibrary.visibleSongs(
                HomeRecommendStore.ensureProcessBatch(visibleLocalSongs),
                hiddenSongIds,
                hiddenFolderPaths,
            )
        }
    }

    // 艺人推荐：随机抽取，听歌次数只做轻微加权；每次回到首页换一批。
    // 详情页联网写入头像缓存后 revision 变化，这里立即重算，不用重启 App。
    val metaRevision by DetailMetaCache.revision.collectAsStateWithLifecycle()
    // 网易头像首选源：名字 -> 头像 URL。值为 null 表示“查过但没有”，用 emptyMap 占位避免重复请求。
    // 详情页缓存里的头像可能来自旧搜索源（QQ），首页按用户要求始终优先展示网易头像。
    val neteaseAvatars = HomeArtistAvatars.map
    val neteaseAvatarVersion = HomeArtistAvatars.version
    // 种子在 App 进程启动时生成一次：切页/回首页都保持同一批推荐，只有重新启动 App 才换。
    val recommendSeed = HomeRecommendStore.artistRecommendSeed
    val effectiveArtists = MemoCache.get(
        tag = "home.effectiveArtists",
        refs = arrayOf(followedArtists, visibleLocalSongs, playStats),
        equalsKeys = arrayOf<Any?>(onlinePlaybackEnabled, metaRevision, recommendSeed, neteaseAvatarVersion),
    ) {
        if (onlinePlaybackEnabled && followedArtists.isNotEmpty()) {
            val followedByName = followedArtists.associateBy { it.name }
            weightedArtistSample(
                names = followedArtists.map { it.name },
                playStats = playStats,
                songs = visibleLocalSongs,
                seed = recommendSeed,
                limit = 12,
            ).map { name ->
                ArtistView(
                    name = name,
                    cover = neteaseAvatars[name]?.takeIf { it.isNotBlank() }
                        ?: followedByName[name]?.avatar?.ifBlank { null },
                    subtitle = "已关注",
                )
            }
        } else {
            // 一次遍历建「歌手名 -> 封面歌曲」索引，避免下面每个艺人 firstOrNull 全表扫描（O(n²)）。
            val coverByName = HashMap<String, String>()
            for (song in visibleLocalSongs) {
                if (song.cover.isBlank()) continue
                val url = StreamApi.coverUrl(song, CoverSize.MEDIUM.request)
                if (url.isNullOrBlank()) continue
                for (artist in song.artists) {
                    if (artist.isBlank() || artist == "未知艺术家") continue
                    coverByName.putIfAbsent(artist, url)
                }
            }
            val songCountByName = visibleLocalSongs
                .flatMap { song -> song.artists }
                .filter { it.isNotBlank() && it != "未知艺术家" }
                .groupingBy { it }
                .eachCount()
            weightedArtistSample(
                names = songCountByName.keys.toList(),
                playStats = playStats,
                songs = visibleLocalSongs,
                seed = recommendSeed,
                limit = 12,
            ).map { name ->
                val localCover = coverByName[name]
                // 头像优先级：网易头像 > 详情页已缓存头像 > 本地歌曲封面。
                // 三者都作为 cover 传入，NetCover 加载失败会回退到 fallbackCover（本地封面）。
                val cachedAvatar = DetailMetaCache.loadArtist(name)?.let { cached ->
                    cached.avatar.takeIf {
                        it.isNotBlank() &&
                            LocalMediaMatch.cacheStillValid(visibleLocalSongs, cached.verifiedSongKeys)
                    }
                }
                val preferred = neteaseAvatars[name]?.takeIf { it.isNotBlank() }
                    ?: cachedAvatar
                    ?: localCover
                ArtistView(
                    name = name,
                    cover = preferred,
                    // 副标题（X 首）仅在在线模式显示；离线模式头像下不显示，避免杂乱。
                    subtitle = "",
                    fallbackCover = localCover,
                )
            }
        }
    }
    // 联网获取网易头像（仅元数据，与在线模式开关无关）。严格按名字匹配，
    // 结果写回缓存供详情页复用；并发拉取但每个名字只请求一次。
    LaunchedEffect(effectiveArtists.map { it.name }.toSet()) {
        val names = effectiveArtists.map { it.name }.distinct()
        for (name in names) {
            if (neteaseAvatars.containsKey(name)) continue
            kotlinx.coroutines.coroutineScope {
                val avatar = MetadataApi.neteaseAvatar(name)
                if (avatar != null) {
                    HomeArtistAvatars.put(name, avatar)
                    // 严格验证：本地至少一首歌名+歌手名匹配才采信并缓存。
                    val artistSongs = LocalMediaMatch.songsForArtist(visibleLocalSongs, name)
                    val verified = LocalMediaMatch.verifyByLocalSongs(artistSongs, artistSongs)
                    if (verified.isNotEmpty()) {
                        val cached = DetailMetaCache.loadArtist(name)
                        DetailMetaCache.saveArtist(
                            name = name,
                            avatar = avatar,
                            brief = cached?.brief.orEmpty(),
                            verifiedSongKeys = verified,
                        )
                    }
                } else {
                    HomeArtistAvatars.put(name, null)
                }
            }
        }
    }

    // 听歌时长榜单：只统计本软件内播放过的单曲（次数 × 时长）。
    val listenTimeEntries = MemoCache.get(
        "home.listenTimeEntries",
        arrayOf(playStats, visibleLocalSongs, history, hiddenSongIds, hiddenFolderPaths),
    ) {
        val visibleHistory = HiddenLibrary.visibleSongs(history, hiddenSongIds, hiddenFolderPaths)
        val poolById = HashMap<String, Song>(visibleLocalSongs.size + visibleHistory.size)
        for (song in visibleLocalSongs) poolById.putIfAbsent(song.id, song)
        for (song in visibleHistory) poolById.putIfAbsent(song.id, song)
        playStats.entries
            .mapNotNull { (id, stat) -> poolById[id]?.let { it to stat } }
            .sortedWith(
                compareByDescending<Pair<Song, PlayStats.Stat>> { it.second.totalMs }
                    .thenByDescending { it.second.count }
            )
            .take(3)
            .map { (song, stat) ->
                val minutes = stat.totalMs / 60_000L
                val timeText = if (minutes >= 60) {
                    "${minutes / 60} 小时 ${minutes % 60} 分"
                } else {
                    "$minutes 分钟"
                }
                ListenTimeEntry(
                    title = song.name,
                    subtitle = "$timeText · ${stat.count} 次",
                    cover = StreamApi.coverUrl(song, CoverSize.MEDIUM.request).ifBlank { null },
                    artistName = song.artistText,
                    song = song,
                )
            }
    }

    // 最近播放：两种模式都读本地历史（去电台、按时间倒序）。
    val recentSongs = MemoCache.get(
        "home.recentSongs",
        arrayOf(history, hiddenSongIds, hiddenFolderPaths),
    ) {
        HiddenLibrary.visibleSongs(
            history.asReversed().filterNot { it.isRadio },
            hiddenSongIds,
            hiddenFolderPaths,
        ).distinctBy { it.id }.take(10)
    }

    val refreshScope = rememberCoroutineScope()
    val pullState = rememberPullToRefreshState()
    var refreshing by remember { mutableStateOf(false) }

    val recommendRowState = rememberLazyListState()

    var recommendBoards by remember { mutableStateOf<List<RankingItem>>(emptyList()) }

    LaunchedEffect(onlinePlaybackEnabled) {
        if (!onlinePlaybackEnabled) return@LaunchedEffect
        val cached = runCatching { appActions.stream.cachedBoards() }.getOrDefault(emptyList())
        if (cached.isNotEmpty()) recommendBoards = cached.take(BoardCardCount)
    }

    // 在线模式自动预热在线推荐：结果写入纯在线候选池并持久化；
    // 若当前仍显示本地兜底批次则立即替换为在线歌曲，若已锁定在线批次则不打断当前展示。
    LaunchedEffect(onlinePlaybackEnabled) {
        if (!onlinePlaybackEnabled) return@LaunchedEffect
        // 冷启动时历史/收藏/曲库是异步加载的，等首批种子就绪再发起，避免空种子直接跳过。
        snapshotFlow {
            appActions.library.history.value.size +
                appActions.library.favorites.value.size +
                appActions.library.playlists.value.size +
                appActions.library.followedArtists.value.size +
                LocalLibrary.songs.value.size
        }.first { it > 0 }
        if (!HomeRecommendStore.tryBeginOnlinePreheat()) return@LaunchedEffect
        // 插件是 Application 启动时异步加载的，必须等可用音源就绪后再联网推荐，
        // 否则冷启动竞态会拿到空插件列表，导致在线推荐一直为空、首页退回本地歌曲。
        val pluginsReady = withTimeoutOrNull(10_000) {
            MusicFreePluginStore.plugins.first { list -> list.any { it.enabled } }
        }
        if (pluginsReady.isNullOrEmpty()) {
            HomeRecommendStore.resetOnlinePreheat()
            return@LaunchedEffect
        }
        val hiddenIds = hiddenSongIds
        val hiddenFolders = hiddenFolderPaths
        val seeds = HiddenLibrary.visibleSongs(
            (
                appActions.library.history.value +
                    appActions.library.favorites.value +
                    appActions.library.playlists.value.flatMap { it.songs }
                ).distinctBy { it.id }.filterNot { it.isRadio },
            hiddenIds,
            hiddenFolders,
        ).ifEmpty {
            HiddenLibrary.visibleSongs(
                LocalLibrary.songs.value.filter { it.isLocal && !it.isCloud && !it.isRadio },
                hiddenIds,
                hiddenFolders,
            ).take(12)
        }
        val settingsNow = appActions.library.settings.value
        val expanded = runCatching {
            SongRecommender.recommend(
                seeds = seeds,
                followed = appActions.library.followedArtists.value,
                preferences = settingsNow.playlistPreferences,
                preferenceEnabled = settingsNow.playlistPreferenceEnabled,
            )
        }.getOrDefault(emptyList())
        if (expanded.isEmpty()) {
            HomeRecommendStore.resetOnlinePreheat()
        } else {
            HomeRecommendStore.warmOnlinePool(expanded)
        }
    }

    fun refreshRecommend() {
        if (refreshing) return
        // 离线模式：只重新采样本地推荐，不拉取在线榜单。
        if (!onlinePlaybackEnabled) {
            refreshing = true
            refreshScope.launch {
                val songs = visibleLocalSongs
                val seedArtists = localPool.flatMap { it.artists }.toSet()
                val preferred = songs.filter { song -> song.artists.any { it in seedArtists } }
                val others = songs.filterNot { it in preferred }
                val pool = (preferred + others).distinctBy { it.id }
                if (pool.isNotEmpty()) HomeRecommendStore.refreshWith(pool)
                delay(300)
                refreshing = false
            }
            return
        }
        val seeds = localPool
        val followed = followedArtists
        val preferenceOn = preferenceEnabled
        val prefs = preferences
        refreshing = true
        refreshScope.launch {
            val expanded = runCatching {
                SongRecommender.recommend(
                    seeds = seeds,
                    followed = followed,
                    preferences = prefs,
                    preferenceEnabled = preferenceOn,
                )
            }.getOrDefault(emptyList())
            val freshBoards = runCatching { appActions.stream.refreshBoards() }.getOrDefault(emptyList())
            delay(420)
            if (expanded.isNotEmpty()) {
                HomeRecommendStore.update(expanded.shuffled())
            }
            if (freshBoards.isNotEmpty()) {
                recommendBoards = freshBoards.take(BoardCardCount)
            }
            refreshing = false
        }
    }

    LaunchedEffect(effectiveRecommendSongs, active) {
        if (!active) return@LaunchedEffect
        effectiveRecommendSongs.forEach { s ->

            val c = appActions.stream.coverUrl(s, CoverSize.MEDIUM.request)
            if (c.isNotBlank()) CoverLoader.pin(c, CoverSize.MEDIUM.decode)
        }
    }

    val titlePad = 26.dp
    val cardPad = 16.dp
    val cardShape = rememberSquircleShape(20.dp)
    val cardColors = cardGlassColors()
    val pageScrollState = rememberLazyStaggeredGridState()
    val gridScrollState = rememberLazyGridState()

    val emptyRecommendCard: @Composable () -> Unit = {
        Card(
            cornerRadius = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = cardPad, end = cardPad)
                .cardGlass(cardShape),

            insideMargin = PaddingValues(0.dp),
            colors = cardColors,
        ) {
            CardInfoSection(
                icon = MiuixIcons.Symbol.Album1.toImageVector(),
                title = "还没有推荐歌曲",
                subtitle = "多听几首歌，我们会为你生成专属推荐",

                actions = listOf(
                    CardInfoAction("添加 MusicFree 音源", onClick = onOpenSourceSettings),
                    CardInfoAction("搜索歌曲", onClick = onOpenSearch),
                    CardInfoAction("扫描本地歌曲", onClick = onOpenLocalLibrary),
                    CardInfoAction("配置 WebDAV 服务器", onClick = onOpenCloudServers),
                    CardInfoAction("个性化应用设置", onClick = onOpenSettings),
                ),
            )
        }
    }
    val recommendRow: @Composable () -> Unit = {
        LazyRow(
            state = recommendRowState,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val start = contentStartInset.roundToPx()
                    val end = contentEndInset.roundToPx()
                    val slot = constraints.maxWidth
                    val placeable = measurable.measure(
                        Constraints(
                            minWidth = slot + start + end,
                            maxWidth = slot + start + end,
                            minHeight = constraints.minHeight,
                            maxHeight = constraints.maxHeight,
                        ),
                    )
                    layout(slot, placeable.height) {
                        placeable.placeRelative(-start, 0)
                    }
                }
                .overScrollHorizontal(),
            contentPadding = PaddingValues(
                start = cardPad + contentStartInset,
                end = cardPad + contentEndInset,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(effectiveRecommendSongs, key = { _, s -> s.id }) { index, song ->
                RecommendCard(
                    song = song,
                    active = active,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(320, easing = FastOutSlowInEasing),
                        fadeOutSpec = tween(200, easing = FastOutSlowInEasing),
                        placementSpec = null,
                    ),
                ) { onPlaySongs(effectiveRecommendSongs, index) }
            }
        }
    }

        Box(
        modifier = modifier
            .fillMaxSize(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val fullHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

        val pinContent = LocalConfiguration.current.let {
            it.screenWidthDp > it.screenHeightDp
        } && !refreshing && (
            pageScrollState.firstVisibleItemIndex > 0 || pageScrollState.firstVisibleItemScrollOffset > 0 ||
                gridScrollState.firstVisibleItemIndex > 0 || gridScrollState.firstVisibleItemScrollOffset > 0
            )

        PullToRefresh(
            isRefreshing = refreshing,
            onRefresh = { refreshRecommend() },
            pullToRefreshState = pullState,
            topAppBarScrollBehavior = scrollBehavior,

            contentPadding = PaddingValues(top = topInset),
            refreshTexts = listOf("下拉刷新推荐", "松开刷新推荐", "正在为你重新推荐", "推荐已更新"),
            refreshTextStyle = TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
        ) {
            val landscape = maxWidth > maxHeight
            if (landscape) {
                val boardColumns = responsiveColumnCount(
                    availableWidth = maxWidth,
                    horizontalPadding = cardPad * 2 + contentStartInset + contentEndInset,
                    minimumCellWidth = 150.dp,
                    spacing = 12.dp,
                    minimumColumns = 3,
                    maximumColumns = 6,
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(boardColumns),
                    state = gridScrollState,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (pinContent) Modifier.cancelRefreshPush(fullHeightPx) else Modifier)
                        .overScrollVertical(onOffsetChanged = { offset -> scrollBehavior?.state?.overscrollOffset = offset })
                        .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                    contentPadding = PaddingValues(
                        start = contentStartInset,
                        end = contentEndInset,
                        top = topInset + 4.dp,
                        bottom = PlayBarTopReserve + 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(-cardPad, Alignment.Start),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    item(span = { GridItemSpan(boardColumns) }) {
                        Column(Modifier.fillMaxWidth()) {
                            SectionHeading(
                                text = "猜你想听",
                                startPadding = titlePad,
                                endPadding = titlePad,
                            )

                            if (effectiveRecommendSongs.isEmpty()) {
                                emptyRecommendCard()
                            } else {
                                recommendRow()
                            }
                        }
                    }

                    if (onlinePlaybackEnabled) {
                        item(span = { GridItemSpan(boardColumns) }) {
                            Column(Modifier.fillMaxWidth()) {
                                Spacer(Modifier.height(SectionSpacing))

                                SectionHeading(
                                    text = "电台模式",
                                    startPadding = titlePad,
                                    endPadding = titlePad,
                                )

                                RadioModeCard(
                                    onOpen = onOpenRadio,
                                    startPadding = cardPad,
                                    endPadding = cardPad,
                                )
                            }
                        }
                    }

                    // 艺人推荐（横屏）
                    item(span = { GridItemSpan(boardColumns) }) {
                        Column(Modifier.fillMaxWidth()) {
                            Spacer(Modifier.height(SectionSpacing))
                            FavoriteArtistsSection(
                                artists = effectiveArtists,
                                active = active,
                                titlePad = titlePad,
                                cardPad = cardPad,
                                startInset = contentStartInset,
                                endInset = contentEndInset,
                                onOpenArtist = onOpenArtist,
                            )
                        }
                    }

                    // 最近播放（横屏）
                    item(span = { GridItemSpan(boardColumns) }) {
                        Column(Modifier.fillMaxWidth()) {
                            if (recentSongs.isNotEmpty()) {
                                Spacer(Modifier.height(SectionSpacing))
                                RecentPlaysSection(
                                    songs = recentSongs,
                                    active = active,
                                    titlePad = titlePad,
                                    cardPad = cardPad,
                                    onPlaySong = onPlaySongs,
                                )
                            }
                        }
                    }

                    // 听歌时长榜单（横屏）
                    item(span = { GridItemSpan(boardColumns) }) {
                        Column(Modifier.fillMaxWidth()) {
                            Spacer(Modifier.height(SectionSpacing))
                            ListenTimeChartSection(
                                entries = listenTimeEntries,
                                active = active,
                                titlePad = titlePad,
                                cardPad = cardPad,
                                startInset = contentStartInset,
                                endInset = contentEndInset,
                                onPlaySong = onPlaySongs,
                            )
                        }
                    }

                    if (onlinePlaybackEnabled && recommendBoards.isNotEmpty()) {
                        item(span = { GridItemSpan(boardColumns) }) {
                            Column(Modifier.fillMaxWidth()) {
                                Spacer(Modifier.height(SectionSpacing))

                                SectionHeading(
                                    text = "推荐歌单",
                                    startPadding = titlePad,
                                    endPadding = titlePad,
                                )
                            }
                        }
                        gridItems(recommendBoards, key = { it.id }) { board ->
                            Box(
                                Modifier
                                    .animateItem()
                                    .padding(start = cardPad, end = cardPad, bottom = 12.dp),
                            ) {
                                PlaylistCard(
                                    item = board,
                                    active = active,
                                    titleSize = 14.sp,
                                    titleWeight = FontWeight.SemiBold,
                                    titleLines = 2,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                ) { onOpenPlaylist(board) }
                            }
                        }
                    }
                }
            } else {
            val boardColumns = responsiveColumnCount(
                availableWidth = maxWidth,
                horizontalPadding = cardPad * 2 + contentStartInset + contentEndInset,
                minimumCellWidth = 150.dp,
                spacing = 12.dp,
                minimumColumns = 2,
                maximumColumns = 4,
            )
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(boardColumns),
                state = pageScrollState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (pinContent) Modifier.cancelRefreshPush(fullHeightPx) else Modifier)
                    .overScrollVertical(onOffsetChanged = { offset -> scrollBehavior?.state?.overscrollOffset = offset })
                    .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                contentPadding = PaddingValues(
                    start = contentStartInset,
                    end = contentEndInset,
                    top = topInset + 4.dp,
                    bottom = PlayBarTopReserve + 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(-cardPad),
                verticalItemSpacing = 0.dp,
            ) {
                item(key = "recommend", span = StaggeredGridItemSpan.FullLine) {
                Column(Modifier.fillMaxWidth()) {
                SectionHeading(
                    text = "猜你想听",
                    startPadding = titlePad,
                    endPadding = titlePad,
                )

                AnimatedContent(
                    targetState = effectiveRecommendSongs.isEmpty(),
                    transitionSpec = {
                        (
                            fadeIn(animationSpec = tween(260)) + slideInVertically(
                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                            ) { h -> h / 10 }
                            ).togetherWith(
                            fadeOut(animationSpec = tween(170)),
                        ).using(
                            SizeTransform(clip = false) { _, _ ->
                                tween(300, easing = FastOutSlowInEasing)
                            },
                        )
                    },
                    label = "recommendSection",
                ) { empty ->
                    if (empty) {
                        emptyRecommendCard()
                    } else {
                        recommendRow()
                    }
                }
                }
                }

                if (onlinePlaybackEnabled) {
                    item(key = "radio", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(SectionSpacing))

                    SectionHeading(
                        text = "电台模式",
                        startPadding = titlePad,
                        endPadding = titlePad,
                    )

                    RadioModeCard(
                        onOpen = onOpenRadio,
                        startPadding = cardPad,
                        endPadding = cardPad,
                    )
                    }
                    }
                }

                // 猜你喜欢艺人：在线=关注艺人，离线=本地歌手按播放次数聚合。
                item(key = "fav-artists", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(SectionSpacing))
                        FavoriteArtistsSection(
                            artists = effectiveArtists,
                            active = active,
                            titlePad = titlePad,
                            cardPad = cardPad,
                            startInset = contentStartInset,
                            endInset = contentEndInset,
                            onOpenArtist = onOpenArtist,
                        )
                    }
                }

                // 最近播放
                item(key = "recent", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth()) {
                        if (recentSongs.isNotEmpty()) {
                            Spacer(Modifier.height(SectionSpacing))
                            RecentPlaysSection(
                                songs = recentSongs,
                                active = active,
                                titlePad = titlePad,
                                cardPad = cardPad,
                                onPlaySong = onPlaySongs,
                            )
                        }
                    }
                }

                // 听歌时长榜单
                item(key = "listen-time", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(SectionSpacing))
                        ListenTimeChartSection(
                            entries = listenTimeEntries,
                            active = active,
                            titlePad = titlePad,
                            cardPad = cardPad,
                            startInset = contentStartInset,
                            endInset = contentEndInset,
                            onPlaySong = onPlaySongs,
                        )
                    }
                }

                if (onlinePlaybackEnabled && recommendBoards.isNotEmpty()) {
                    item(key = "boards-heading", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(SectionSpacing))

                    SectionHeading(
                        text = "推荐歌单",
                        startPadding = titlePad,
                        endPadding = titlePad,
                    )
                    }
                    }
                    staggeredItemsIndexed(recommendBoards, key = { _, item -> item.id }) { index, item ->
                        Box(Modifier.animateItem().padding(start = cardPad, end = cardPad, bottom = if (landscape) 12.dp else cardPad)) {
                            PlaylistCard(
                                item = item,
                                active = active,
                                titleSize = 14.sp,
                                titleWeight = FontWeight.SemiBold,
                                titleLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(if (landscape) 1f else if (index == 0) 1f else 0.75f),
                            ) { onOpenPlaylist(item) }
                        }
                    }
                }

            }
            }
        }
        }
    }
}

/**
 * 艺人推荐随机抽样：每位艺人基础权重 1，播放次数只做轻微加权（40 次封顶约 2.4 倍），
 * 避免听得多的艺人霸屏，同时比纯随机稍微更容易出现。
 */
private fun weightedArtistSample(
    names: List<String>,
    playStats: Map<String, PlayStats.Stat>,
    songs: List<Song>,
    seed: Long,
    limit: Int,
): List<String> {
    val unique = names.distinct().filter { it.isNotBlank() && it != "未知艺术家" }
    if (unique.isEmpty()) return emptyList()
    val allowed = unique.toSet()
    val playCountByArtist = HashMap<String, Int>()
    songs.forEach { song ->
        val count = playStats[song.id]?.count ?: 0
        if (count > 0) {
            song.artists.forEach { name ->
                if (name in allowed) {
                    playCountByArtist[name] = (playCountByArtist[name] ?: 0) + count
                }
            }
        }
    }
    val weights = unique.associateWith { name ->
        1f + (playCountByArtist[name] ?: 0).coerceAtMost(40) * 0.035f
    }
    val random = Random(seed)
    val pool = unique.toMutableList()
    val out = ArrayList<String>()
    while (out.size < limit && pool.isNotEmpty()) {
        val total = pool.fold(0f) { acc, name -> acc + (weights[name] ?: 1f) }
        var ticket = random.nextFloat() * total
        var picked = pool.last()
        for (name in pool) {
            ticket -= weights[name] ?: 1f
            if (ticket <= 0f) {
                picked = name
                break
            }
        }
        out += picked
        pool -= picked
    }
    return out
}
/** 网易艺人头像缓存：放在进程级，首页被销毁重建时无需重新拉取网络头像；详情页点击同歌手时复用秒开。 */
internal object HomeArtistAvatars {
    val map = mutableStateMapOf<String, String?>()

    var version by mutableIntStateOf(0)
        private set

    fun put(name: String, avatar: String?) {
        map[name] = avatar
        version++
    }
}
