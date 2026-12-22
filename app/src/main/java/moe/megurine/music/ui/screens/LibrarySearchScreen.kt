package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import moe.megurine.music.music.store.HiddenLibrary
import moe.megurine.music.music.Song
import moe.megurine.music.music.store.WallpaperManager
import moe.megurine.music.music.api.WebDavApi
import moe.megurine.music.ui.effects.contentCrossfade
import moe.megurine.music.ui.search.SearchResultBackdrop
import moe.megurine.music.ui.search.SearchScrollStrengthEffect
import moe.megurine.music.ui.search.SearchTabRowGap
import moe.megurine.music.ui.search.SearchTabRowLayer
import moe.megurine.music.ui.search.matchesSearchKeyword
import moe.megurine.music.ui.search.rememberSearchLayout

private enum class LibrarySearchStage { Idle, Results }

@Composable
fun ColumnScope.LibrarySearchScreen(
    query: String,
    active: Boolean,
    onQueryText: (String) -> Unit,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onScrollStrengthChange: (Float) -> Unit = {},
) {
    val appActions = LocalAppActions.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val searchTabs = if (settings.showCloudTab) listOf("本地", "云端") else listOf("本地")
    // 只剩一个本地 tab 时整行隐藏，避免孤零零挂一个标签
    val showTabs = searchTabs.size > 1

    val localSongs by appActions.local.songs.collectAsStateWithLifecycle()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsStateWithLifecycle()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsStateWithLifecycle()
    val wallpaperState by WallpaperManager.state.collectAsStateWithLifecycle()

    val cloudSongs by WebDavApi.songs.collectAsStateWithLifecycle()

    val pagerState = rememberPagerState(pageCount = { if (settings.showCloudTab) 2 else 1 })
    val localListState = rememberLazyListState()
    val cloudListState = rememberLazyListState()
    val listStates = remember(localListState, cloudListState) {
        listOf(localListState, cloudListState)
    }

    LaunchedEffect(active) {
        if (!active) onScrollStrengthChange(0f)
    }

    // 运行中关掉云端标签时，如果当前停在第 2 页，先退回本地页
    LaunchedEffect(settings.showCloudTab) {
        if (pagerState.currentPage >= pagerState.pageCount) {
            pagerState.scrollToPage(0)
        }
    }

    val visibleLocal = remember(localSongs, hiddenSongIds, hiddenFolderPaths) {
        HiddenLibrary.visibleSongs(localSongs, hiddenSongIds, hiddenFolderPaths)
    }

    val keyword = query.trim()
    val localResults = remember(visibleLocal, keyword) {
        if (keyword.isEmpty()) emptyList() else visibleLocal.filter { it.matchesSearchKeyword(keyword) }
    }
    val cloudResults = remember(cloudSongs, keyword) {
        if (keyword.isEmpty()) emptyList() else cloudSongs.filter { it.matchesSearchKeyword(keyword) }
    }

    val layout = rememberSearchLayout()
    val wideScreen = layout.wideScreen
    val contentStartPadding = layout.contentStartPadding
    val contentEndPadding = layout.contentEndPadding
    val tabTop = layout.tabTop
    val listTop = layout.listTop
    // 隐藏 tab 行时列表上移到搜索栏下方，不再留出标签行的空档
    val contentTop = if (showTabs) listTop else tabTop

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
        label = "librarySearchHeaderBand",
    )

    LaunchedEffect(keyword) {
        if (keyword.isNotEmpty()) {
            if (pagerState.currentPage != 0) pagerState.scrollToPage(0)
            listStates.forEach { it.scrollToItem(0) }
        }
    }

    val stage = if (keyword.isEmpty()) LibrarySearchStage.Idle else LibrarySearchStage.Results
    AnimatedContent(
        targetState = stage,
        modifier = Modifier.fillMaxWidth().weight(1f),
        transitionSpec = {
            contentCrossfade().using(SizeTransform(clip = false))
        },
        label = "librarySearchStage",
    ) { current ->
        when (current) {
            LibrarySearchStage.Idle -> Box(modifier = Modifier.fillMaxSize()) {
                LaunchedEffect(Unit) { onScrollStrengthChange(0f) }
            }

            LibrarySearchStage.Results -> {
                val contentPadding = PaddingValues(
                    top = contentTop,
                    bottom = secondaryBottomInset(),
                )
                val emptyModifier = Modifier
                    .fillMaxSize()
                    .padding(top = (contentTop - SearchTabRowGap).coerceAtLeast(0.dp))
                Box(modifier = Modifier.fillMaxSize()) {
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
                            Box(modifier = Modifier.fillMaxSize()) {
                                SongResultList(
                                    songs = if (page == 0) localResults else cloudResults,
                                    loading = false,
                                    listState = listStates[page],
                                    contentPadding = contentPadding,
                                    onPlaySongs = onPlaySongs,
                                    onMore = onMore,
                                    onLoadMore = {},
                                    loadingMore = false,
                                    emptyModifier = emptyModifier,
                                )
                            }
                        }
                    }

                    if (showTabs) {
                        SearchTabRowLayer(
                            tabs = searchTabs,
                            selectedIndex = pagerState.currentPage,
                            onSelect = { index ->
                                scope.launch { pagerState.animateScrollToPage(index) }
                            },
                            tabTop = tabTop,
                            contentStartPadding = contentStartPadding,
                            contentEndPadding = contentEndPadding,
                        )
                    }
                }
            }
        }
    }
}
