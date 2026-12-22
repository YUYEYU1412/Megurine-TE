package moe.megurine.music.ui.search
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.Song
import moe.megurine.music.music.store.WallpaperManager
import moe.megurine.music.ui.effects.contentCrossfade
import moe.megurine.music.ui.screens.SongResultList
import moe.megurine.music.ui.screens.secondaryBottomInset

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
    val keyword = query.trim()
    val results = remember(songs, keyword) {
        if (keyword.isEmpty()) emptyList() else songs.filter { it.matchesSearchKeyword(keyword) }
    }
    val listState = rememberLazyListState()
    val layout = rememberSearchLayout()
    val wideScreen = layout.wideScreen
    val wallpaperState by WallpaperManager.state.collectAsStateWithLifecycle()
    val contentStartPadding = layout.contentStartPadding
    val contentEndPadding = layout.contentEndPadding
    val listTop = layout.listTop
    val emptyModifier = Modifier
        .fillMaxSize()
        .padding(top = (listTop - SearchTabRowGap).coerceAtLeast(0.dp))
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
                        emptyModifier = emptyModifier,
                    )
                }
            }
        }
    }
}
