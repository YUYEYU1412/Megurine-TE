package moe.megurine.music.ui.search
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.Song
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.ui.effects.contentCrossfade
import moe.megurine.music.ui.screens.SongResultList
import moe.megurine.music.ui.screens.secondaryBottomInset
import moe.megurine.music.ui.utils.searchTopInsets
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ColumnScope.PlaylistSearchScreen(
    songs: List<Song>,
    query: String,
    active: Boolean,
    onPlaySongs: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onScrollStrengthChange: (Float) -> Unit = {},
) {
    val density = LocalDensity.current
    val wideScreen = LocalIsWideScreen.current
    val wallpaperState by WallpaperManager.state.collectAsState()
    val keyword = query.trim()
    val results = remember(songs, keyword) {
        if (keyword.isEmpty()) emptyList() else songs.filter { it.matchesSearchKeyword(keyword) }
    }
    val listState = rememberLazyListState()
    val searchTopInset = with(density) { searchTopInsets().getTop(density).toDp() }
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val contentStartPadding = LocalRailContentInset.current() +
        cutout.calculateStartPadding(LayoutDirection.Ltr)
    val contentEndPadding = cutout.calculateEndPadding(LayoutDirection.Ltr)
    val listTop = searchTopInset + SearchBarBlockHeight + SearchTabRowGap
    val rampPx = with(density) { 48.dp.toPx() }
    val scrolled by remember(listState, rampPx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> (listState.firstVisibleItemScrollOffset / rampPx).coerceIn(0f, 1f)
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { scrolled }.collect(onScrollStrengthChange)
    }
    LaunchedEffect(active) {
        if (!active) onScrollStrengthChange(0f)
    }
    AnimatedContent(
        targetState = keyword.isEmpty(),
        modifier = Modifier.fillMaxWidth().weight(1f),
        transitionSpec = {
            contentCrossfade().using(SizeTransform(clip = false))
        },
        label = "playlistSearchStage",
    ) { idle ->
        if (idle) {
            Box(modifier = Modifier.fillMaxSize()) {
                LaunchedEffect(Unit) { onScrollStrengthChange(0f) }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                SearchResultBackdrop(wideScreen, wallpaperState.showing)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .padding(start = contentStartPadding, end = contentEndPadding),
                ) {
                    SongResultList(
                        songs = results,
                        loading = false,
                        listState = listState,
                        contentPadding = PaddingValues(
                            top = listTop,
                            bottom = secondaryBottomInset(),
                        ),
                        onPlaySongs = onPlaySongs,
                        onMore = onMore,
                        onLoadMore = {},
                        loadingMore = false,
                        emptyText = "无搜索结果",
                    )
                }
            }
        }
    }
}
