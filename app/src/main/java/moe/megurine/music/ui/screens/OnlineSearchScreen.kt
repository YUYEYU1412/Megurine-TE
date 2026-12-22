package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.api.SearchHistoryStore
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.StreamApi.SearchAlbum
import moe.megurine.music.music.api.StreamApi.SearchArtist
import moe.megurine.music.music.api.StreamApi.SearchPlaylist
import moe.megurine.music.music.store.WallpaperManager
import moe.megurine.music.ui.basic.SearchImeBridge
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.effects.contentCrossfade
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.search.SearchResultBackdrop
import moe.megurine.music.ui.search.SearchScrollStrengthEffect
import moe.megurine.music.ui.search.SearchTabRowGap
import moe.megurine.music.ui.search.rememberSearchLayout
import moe.megurine.music.ui.utils.globalTabRowWidth
import moe.megurine.music.ui.utils.isTabRowWidthLimited
import moe.megurine.music.ui.utils.songColumns
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults

@Composable
fun ColumnScope.OnlineSearchScreen(
    query: String,
    onQueryText: (String) -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onOpenArtist: (String, String) -> Unit,
    onOpenAlbum: (String, String, String, String) -> Unit,
    onOpenPlaylist: (SearchPlaylist) -> Unit,
    active: Boolean,
    onScrollStrengthChange: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val appActions = LocalAppActions.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current

    var searchedKeyword by remember { mutableStateOf("") }
    var lastResetKeyword by remember { mutableStateOf("") }
    var sourceSwitching by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var pendingKeyword by remember { mutableStateOf("") }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var artists by remember { mutableStateOf<List<SearchArtist>>(emptyList()) }
    var albums by remember { mutableStateOf<List<SearchAlbum>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<SearchPlaylist>>(emptyList()) }
    var addingPlaylistIds by remember { mutableStateOf(setOf<String>()) }
    var category by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var noMore by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var playlistPage by remember { mutableIntStateOf(1) }
    var playlistsNoMore by remember { mutableStateOf(false) }
    var loadingMorePlaylists by remember { mutableStateOf(false) }
    val searchSeq = remember { AtomicInteger(0) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val songListState = rememberLazyListState()
    val artistListState = rememberLazyListState()
    val albumListState = rememberLazyListState()
    val playlistListState = rememberLazyListState()
    val listStates = remember(songListState, artistListState, albumListState, playlistListState) {
        listOf(songListState, artistListState, albumListState, playlistListState)
    }

    val pagerState = rememberPagerState(pageCount = { 4 })
    val searched = searchedKeyword.isNotBlank()
    val searchHistory by SearchHistoryStore.items.collectAsStateWithLifecycle()
    val searchPluginId = appActions.library.settings.collectAsStateWithLifecycle().value.searchPluginId
    val enabledPlugins by MusicFreePluginStore.plugins.collectAsStateWithLifecycle()
    val sourcePlugins = remember(enabledPlugins) {
        MusicFreePluginStore.enabledPlugins()
    }
    val activeSearchPluginId = remember(searchPluginId, sourcePlugins) {
        sourcePlugins.firstOrNull { it.id == searchPluginId }?.id
            ?: sourcePlugins.firstOrNull()?.id.orEmpty()
    }
    val sourceMissing = remember(sourcePlugins) {
        sourcePlugins.isEmpty()
    }
    LaunchedEffect(searchPluginId, sourcePlugins) {
        if (sourcePlugins.isNotEmpty() && sourcePlugins.none { it.id == searchPluginId }) {
            appActions.library.setSearchPluginId(sourcePlugins.first().id)
        }
    }

    val density = LocalDensity.current
    val wallpaperState by WallpaperManager.state.collectAsStateWithLifecycle()

    val searchSongColumns = songColumns()

    val layout = rememberSearchLayout()
    val wideScreen = layout.wideScreen
    val searchBarBottom = layout.searchBarBottom
    val contentStartPadding = layout.contentStartPadding
    val contentEndPadding = layout.contentEndPadding

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var clearingHistory by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { SearchHistoryStore.init(context) }

    suspend fun runThreeWaySearch(keyword: String, silent: Boolean = false) {
        val kw = keyword.trim()
        if (kw.isBlank()) return
        val my = searchSeq.incrementAndGet()
        pendingKeyword = kw
        // 切源时静默刷新：不进入 loading 态，旧结果保持显示直到新结果就绪，避免闪一下「正在搜索」。
        if (!silent) loading = true
        try {
            val sJob = scope.async {
                runCatching {
                    appActions.stream.searchSongs(kw, 30, 1) { partial ->
                        if (my == searchSeq.get()) songs = partial
                    }
                }.getOrElse { emptyList() }
            }
            val aJob = scope.async { runCatching { appActions.stream.searchArtists(kw, 30) }.getOrElse { emptyList() } }
            val alJob = scope.async { runCatching { appActions.stream.searchAlbums(kw, 30) }.getOrElse { emptyList() } }
            val pJob = scope.async { runCatching { appActions.stream.searchPlaylists(kw, 30) }.getOrElse { emptyList() } }
            val sList = sJob.await()
            if (my != searchSeq.get()) return

            // 静默切源时，新音源恰好返回空就保留旧结果，避免列表闪成空白。
            if (!silent || sList.isNotEmpty()) songs = sList
            page = 1

            noMore = sList.isEmpty()
            if (kw != searchedKeyword) category = 0
            searchedKeyword = kw
            SearchHistoryStore.add(kw)

            // 歌曲结果已就绪就立刻解除 loading，默认「歌曲」tab 立即可见。
            // 不让它被歌手/专辑/歌单里偶发的慢请求（插件单次可达数秒）拖住整个页面。
            if (my == searchSeq.get()) {
                if (!silent) loading = false
                pendingKeyword = ""
            }

            // 其余 tab 结果各自异步填入；某个失败或变慢都不影响已展示的歌曲结果。
            val aList = aJob.await()
            if (my != searchSeq.get()) return
            artists = aList
            val alList = alJob.await()
            if (my != searchSeq.get()) return
            albums = alList
            val pList = pJob.await()
            if (my != searchSeq.get()) return
            playlists = pList
            playlistPage = 1
            playlistsNoMore = pList.isEmpty()
            loadingMore = false
            loadingMorePlaylists = false
        } finally {
            // 兜底：异常路径下也要解除 loading，避免永久卡在「正在搜索」。
            // 静默切源不碰 loading，防止误伤其他搜索流程的 loading 状态。
            if (my == searchSeq.get()) {
                if (!silent) loading = false
                pendingKeyword = ""
            }
        }
    }

    fun loadMoreSongs() {
        if (loadingMore || loading || noMore) return
        val kw = searchedKeyword
        if (kw.isBlank()) return
        loadingMore = true
        scope.launch {
            val next = runCatching { appActions.stream.searchSongs(kw, 30, page + 1) }
                .getOrElse { emptyList() }

            if (kw != searchedKeyword) {
                loadingMore = false
                return@launch
            }
            val fresh = next.filter { n -> songs.none { it.id == n.id } }
            if (fresh.isEmpty()) {
                noMore = true
            } else {
                songs = songs + fresh
                page += 1
            }
            loadingMore = false
        }
    }

    fun loadMorePlaylists() {
        if (loadingMorePlaylists || loading || playlistsNoMore) return
        val kw = searchedKeyword
        if (kw.isBlank()) return
        loadingMorePlaylists = true
        scope.launch {
            val next = runCatching {
                appActions.stream.searchPlaylists(kw, 30, playlistPage * 30)
            }.getOrElse { emptyList() }
            if (kw != searchedKeyword) {
                loadingMorePlaylists = false
                return@launch
            }
            val fresh = next.filter { n -> playlists.none { it.id == n.id } }
            if (fresh.isEmpty()) {
                playlistsNoMore = true
            } else {
                playlists = playlists + fresh
                playlistPage += 1
            }
            loadingMorePlaylists = false
        }
    }

    LaunchedEffect(query) {
        val kw = query.trim()
        if (kw.isBlank()) {
            searchJob?.cancel()
            songs = emptyList()
            artists = emptyList()
            albums = emptyList()
            playlists = emptyList()
            searchedKeyword = ""
            lastResetKeyword = ""
            sourceSwitching = false
            pendingKeyword = ""
            loading = false
            page = 1
            noMore = false
            playlistPage = 1
            playlistsNoMore = false
            loadingMorePlaylists = false
            return@LaunchedEffect
        }
        if (kw == searchedKeyword || kw == pendingKeyword) return@LaunchedEffect
        loading = true
        delay(400)
        if (query.trim() != kw) return@LaunchedEffect
        if (kw == searchedKeyword || kw == pendingKeyword) return@LaunchedEffect
        searchJob?.cancel()
        searchJob = scope.launch { runThreeWaySearch(kw) }
    }

    LaunchedEffect(searchPluginId) {
        // 切源静默刷新：不进 loading 态、不闪「正在搜索」，旧结果保持到新结果就绪。
        if (searchedKeyword.isNotBlank()) {
            searchJob?.cancel()
            sourceSwitching = true
            searchJob = scope.launch {
                try {
                    runThreeWaySearch(searchedKeyword, silent = true)
                } finally {
                    sourceSwitching = false
                }
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { category = it }
    }

    LaunchedEffect(songListState, songs.size, searchSongColumns) {
        snapshotFlow { songListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last ->

                val rows = (songs.size + searchSongColumns - 1) / searchSongColumns
                if (rows > 0 && last >= rows - 4) loadMoreSongs()
            }
    }

    LaunchedEffect(playlistListState, playlists.size) {
        snapshotFlow { playlistListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { last ->
                val rows = playlists.size
                if (rows > 0 && last >= rows - 4) loadMorePlaylists()
            }
    }

    LaunchedEffect(active) {
        if (!active) {
            searchJob?.cancel()
            delay(520)
            searchedKeyword = ""
            lastResetKeyword = ""
            sourceSwitching = false
            pendingKeyword = ""
            songs = emptyList()
            artists = emptyList()
            albums = emptyList()
            playlists = emptyList()
            addingPlaylistIds = emptySet()
            category = 0
            page = 1
            noMore = false
            loadingMore = false
            playlistPage = 1
            playlistsNoMore = false
            loadingMorePlaylists = false
            loading = false
        }
    }

    DisposableEffect(Unit) { onDispose { searchJob?.cancel() } }
    LaunchedEffect(active) {
        if (!active) onScrollStrengthChange(0f)
    }

    val addPlaylistToLibrary: (SearchPlaylist) -> Unit = { p ->
        if (p.id !in addingPlaylistIds) {
            addingPlaylistIds = addingPlaylistIds + p.id
            scope.launch {
                val ok = addOnlinePlaylistToLibrary(p.id, p.name, p.cover, appActions)
                addingPlaylistIds = addingPlaylistIds - p.id
                Toast.makeText(
                    context,
                    if (ok) "已添加该歌单" else "添加失败，请重试",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val stage = when {
        loading && !sourceSwitching -> SearchStage.Loading
        searched -> SearchStage.Results
        else -> SearchStage.History
    }
    AnimatedContent(
        targetState = stage,
        modifier = modifier.fillMaxWidth().weight(1f),
        transitionSpec = {
            val unified = targetState != SearchStage.History
            val transform = if (unified) {
                contentCrossfade()
            } else {
                fadeIn(animationSpec = tween(240)) togetherWith fadeOut(animationSpec = tween(160))
            }
            transform.using(SizeTransform(clip = false))
        },
        label = "searchStage",
    ) { current ->
        when (current) {
        SearchStage.History -> {
            LaunchedEffect(Unit) { onScrollStrengthChange(0f) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(start = contentStartPadding, end = contentEndPadding),
            ) {
                SearchHistorySection(
                    history = searchHistory,
                    topPadding = searchBarBottom + 12.dp,
                    clearing = clearingHistory,
                    onClearFinished = {
                        SearchHistoryStore.clear()
                        clearingHistory = false
                    },
                    onPick = { keyword ->
                        onQueryText(keyword)
                        val kw = keyword.trim()
                        if (kw.isNotBlank() && kw != searchedKeyword) {
                            pendingKeyword = kw
                            loading = true
                            searchJob?.cancel()
                            searchJob = scope.launch { runThreeWaySearch(kw) }
                        }
                    },
                    onClear = {
                        keyboard?.hide()
                        SearchImeBridge.hide?.invoke()
                        scope.launch {
                            delay(60)
                            showClearHistoryDialog = true
                        }
                    },
                )
            }
        }
        SearchStage.Loading -> Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(start = contentStartPadding, end = contentEndPadding),
        ) {
            LaunchedEffect(Unit) { onScrollStrengthChange(0f) }
            SearchLoadingView()
        }
        SearchStage.Results -> {
            val tabTop = layout.tabTop
            val sourceRowHeight = if (sourcePlugins.isNotEmpty()) {
                GlassTabRowDefaults.Height + SearchTabRowGap
            } else {
                0.dp
            }
            val listTop = layout.listTop + sourceRowHeight

            val rampPx = with(density) { 48.dp.toPx() }
            val scrolled by remember(pagerState, listStates) {
                derivedStateOf {
                    val state = listStates.getOrNull(pagerState.currentPage)
                    when {
                        state == null -> 0f
                        state.firstVisibleItemIndex > 0 -> 1f
                        else -> (state.firstVisibleItemScrollOffset / rampPx).coerceIn(0f, 1f)
                    }
                }
            }
            SearchScrollStrengthEffect(
                scrolled = scrolled,
                onStrengthChange = onScrollStrengthChange,
                label = "searchHeaderBand",
            )

            Box(modifier = Modifier.fillMaxSize()) {
                LaunchedEffect(searchedKeyword) {
                    if (searchedKeyword.isNotBlank() && searchedKeyword != lastResetKeyword) {
                        lastResetKeyword = searchedKeyword
                        if (pagerState.currentPage != 0) pagerState.scrollToPage(0)

                        listStates.forEach { it.scrollToItem(0) }
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    SearchResultBackdrop(wideScreen, wallpaperState.showing)
                    HorizontalPager(
                        state = pagerState,

                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                            .padding(start = contentStartPadding, end = contentEndPadding),
                        beyondViewportPageCount = 1,
                    ) { page ->
                        SearchResults(
                            category = page,
                            songs = songs,
                            artists = artists,
                            albums = albums,
                            playlists = playlists,
                            loading = loading,
                            listStates = listStates,
                            topPadding = listTop,
                            onPlaySongs = onPlaySongs,
                            onMore = onMore,
                            onOpenArtist = onOpenArtist,
                            onOpenAlbum = onOpenAlbum,
                            onOpenPlaylist = onOpenPlaylist,
                            onAddPlaylist = addPlaylistToLibrary,
                            addingPlaylistIds = addingPlaylistIds,
                            onLoadMoreSongs = { loadMoreSongs() },
                            loadingMoreSongs = loadingMore,
                            onLoadMorePlaylists = { loadMorePlaylists() },
                            loadingMorePlaylists = loadingMorePlaylists,
                            sourceMissing = sourceMissing,
                            searchPluginId = activeSearchPluginId,
                        )
                    }
                }

                val tabRowWidthLimited = isTabRowWidthLimited()
                val horizontalPadding = GlassTopAppBarDefaults.HorizontalPadding
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = tabTop)
                        .zIndex(2f),
                ) {
                    GlassTabRow(
                        tabs = listOf("歌曲", "歌手", "专辑", "歌单"),
                        selectedIndex = pagerState.currentPage,
                        onSelect = { index ->

                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                        backdrop = null,
                        modifier = Modifier
                            .padding(
                                start = contentStartPadding + horizontalPadding,
                                end = contentEndPadding + horizontalPadding,
                            )
                            .globalTabRowWidth(tabRowWidthLimited),
                        colors = GlassTabRowDefaults.primaryColors(),
                    )
                    if (sourcePlugins.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(SearchTabRowGap))
                        val selectedSource = sourcePlugins.indexOfFirst { it.id == activeSearchPluginId }
                            .coerceAtLeast(0)
                        val sourceRowContentPadding = if (tabRowWidthLimited) {
                            PaddingValues(start = 0.dp, end = horizontalPadding)
                        } else {
                            val contentStart = if (wideScreen) 0.dp else contentStartPadding
                            val contentEnd = if (wideScreen) 0.dp else contentEndPadding
                            PaddingValues(
                                start = contentStart + horizontalPadding,
                                end = contentEnd + horizontalPadding,
                            )
                        }
                        val sourceRowModifier = if (tabRowWidthLimited) {
                            Modifier
                                .padding(
                                    start = contentStartPadding + horizontalPadding,
                                    end = contentEndPadding + horizontalPadding,
                                )
                                .globalTabRowWidth(true)
                        } else {
                            Modifier
                                .padding(
                                    start = if (wideScreen) contentStartPadding else 0.dp,
                                    end = if (wideScreen) contentEndPadding else 0.dp,
                                )
                                .globalTabRowWidth(false)
                        }
                        GlassScrollableTabRow(
                            tabs = sourcePlugins.map { it.displayName },
                            selectedIndex = selectedSource,
                            onSelect = { index ->
                                val plugin = sourcePlugins.getOrNull(index)
                                if (plugin != null && plugin.id != activeSearchPluginId) {
                                    appActions.library.setSearchPluginId(plugin.id)
                                }
                            },
                            backdrop = null,
                            contentPadding = sourceRowContentPadding,
                            modifier = sourceRowModifier,
                            colors = GlassTabRowDefaults.primaryColors(),
                        )
                    }
                }
            }
        }
        }
    }

    ConfirmDialog(
        show = showClearHistoryDialog,
        title = "清除搜索历史",
        summary = "确认清空所有搜索历史吗？",
        confirmText = "清空",
        onConfirm = {
            showClearHistoryDialog = false
            clearingHistory = true
        },
        onDismiss = { showClearHistoryDialog = false },
        backdrop = rememberPopupBackdrop(),
    )
}

private enum class SearchStage { History, Loading, Results }

@Composable
private fun SearchLoadingView() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        RefreshIndicator(text = "正在搜索", size = 22.dp, strokeWidth = 2.dp)
    }
}
