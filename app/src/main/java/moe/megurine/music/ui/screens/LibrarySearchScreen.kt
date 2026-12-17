package moe.megurine.music.ui.screens
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.Song
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.music.WebDavApi
import moe.megurine.music.ui.effects.contentCrossfade
import moe.megurine.music.ui.search.SearchResultBackdrop
import moe.megurine.music.ui.search.SearchTabRowGap
import moe.megurine.music.ui.search.SearchTabRowLayer
import moe.megurine.music.ui.search.matchesSearchKeyword
import moe.megurine.music.ui.search.rememberSearchLayout
import moe.megurine.music.ui.utils.globalTabRowWidth
import moe.megurine.music.ui.utils.isTabRowWidthLimited
import moe.megurine.music.ui.utils.searchTopInsets
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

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
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val localSongs by LocalLibrary.songs.collectAsState()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsState()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsState()
    val wallpaperState by WallpaperManager.state.collectAsState()

    var cloudSongs by remember { mutableStateOf(emptyList<Song>()) }
    var cloudLoading by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(pageCount = { 2 })
    val localListState = rememberLazyListState()
    val cloudListState = rememberLazyListState()
    val listStates = remember(localListState, cloudListState) {
        listOf(localListState, cloudListState)
    }

    LaunchedEffect(active) {
        if (!active) {
            onScrollStrengthChange(0f)
            return@LaunchedEffect
        }
        cloudLoading = true
        cloudSongs = WebDavApi.listSongs().getOrNull() ?: emptyList()
        cloudLoading = false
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
    val headerStrengthState = animateFloatAsState(
        targetValue = scrolled,
        animationSpec = tween(200),
        label = "librarySearchHeaderBand",
    )
    LaunchedEffect(Unit) {
        snapshotFlow { headerStrengthState.value }.collect(onScrollStrengthChange)
    }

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
                    top = listTop,
                    bottom = secondaryBottomInset(),
                )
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
                                    loading = page == 1 && cloudLoading,
                                    listState = listStates[page],
                                    contentPadding = contentPadding,
                                    onPlaySongs = onPlaySongs,
                                    onMore = onMore,
                                    onLoadMore = {},
                                    loadingMore = false,
                                )
                            }
                        }
                    }

                    SearchTabRowLayer(
                        tabs = listOf("本地", "云端"),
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
