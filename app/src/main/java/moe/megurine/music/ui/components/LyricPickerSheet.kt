package moe.megurine.music.ui.components
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.lyrics.LyricResult
import moe.megurine.music.music.lyrics.LyricoCandidate
import moe.megurine.music.music.lyrics.LyricoPlugin
import moe.megurine.music.music.lyrics.LyricoPlugins
import moe.megurine.music.music.lyrics.LyricoRuntime
import moe.megurine.music.music.Song
import moe.megurine.music.ui.actions.LocalAppActions
import moe.megurine.music.ui.effects.ContentFadeMillis
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.NotesFill
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.utils.navigationBarsBottomPadding

private val PickerRowStart = 20.dp
private val PickerRowEnd = 16.dp
private val PickerRowVertical = 10.dp

@Composable
fun LyricPickerSheet(
    visible: Boolean,
    song: Song?,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onPicked: (LyricResult) -> Unit,
) {
    val appActions = LocalAppActions.current
    val plugins = LyricoPlugins.state.collectAsStateWithLifecycle().value.plugins
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var fetching by remember { mutableStateOf(false) }
    var hasOverride by remember(song?.id) { mutableStateOf(false) }
    val results = remember(song?.id) { mutableStateMapOf<String, List<LyricoCandidate>>() }
    val pending = remember(song?.id) { mutableStateMapOf<String, Boolean>() }
    val reveals = remember(song?.id) { mutableMapOf<String, Animatable<Float, *>>() }
    val listStates = plugins.map { rememberLazyListState() }
    val pagerState = rememberPagerState(pageCount = { plugins.size.coerceAtLeast(1) })

    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.75f
    val listBottomPadding = navigationBarsBottomPadding() + 12.dp

    LaunchedEffect(visible) {
        if (visible) {
            selectedTab = 0
            fetching = false
            pagerState.scrollToPage(0)
        }
    }

    LaunchedEffect(song?.id, visible) {
        hasOverride = if (!visible || song == null) {
            false
        } else {
            withContext(Dispatchers.IO) {
                runCatching { appActions.stream.hasLyricOverride(song) }.getOrDefault(false)
            }
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.collect { selectedTab = it }
    }

    val activeScrollOffset by derivedStateOf { scrollOffsetOf(listStates, pagerState.currentPage) }

    val pick: (LyricoPlugin, LyricoCandidate) -> Unit = { plugin, candidate ->
        if (!fetching) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            fetching = true
            scope.launch {
                val result = runCatching { LyricoRuntime.lyrics(plugin, candidate) }.getOrNull()
                fetching = false
                if (result != null) {
                    onPicked(result)
                    onDismiss()
                }
            }
        }
    }

    AppSheet(
        visible = visible,
        onDismiss = onDismiss,
        backdrop = backdrop,
        insideMargin = DpSize(0.dp, 0.dp),
        immersive = true,
        progressiveBlur = true,
        scrollOffset = { activeScrollOffset },
        title = "选择歌词",
        startAction = {
            TopBarGlassAction(
                imageVector = MiuixIcons.Symbol.Close1.toTopBarVector(),
                description = "关闭",
                onClick = onDismiss,
                modifier = Modifier.padding(start = 12.dp),
            )
        },
        endAction = {
            Box(modifier = Modifier.padding(end = 12.dp)) {
                TopBarGlassAction(
                    imageVector = MiuixIcons.Symbol.Reset.toTopBarVector(),
                    description = "重置歌词",
                    enabled = hasOverride && !fetching,
                    onClick = {
                        val target = song
                        if (hasOverride && !fetching && target != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    appActions.stream.clearLyricOverride(target)
                                }
                                hasOverride = false
                                appActions.playback.refreshLiveLyric()
                            }
                        }
                    },
                )
            }
        },
        headerBottomContent = {
            if (plugins.isNotEmpty()) {
                PickerTabRow(
                    labels = plugins.map { it.label },
                    selectedIndex = selectedTab,
                    backdrop = backdrop,
                    onSelect = { index ->
                        if (index != pagerState.targetPage) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        val topPadding = innerPadding.calculateTopPadding()
        val boxHeight = maxHeight + topPadding

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val plugin = plugins.getOrNull(page)
            if (plugin == null) {
                EmptyHint(
                    text = "未导入歌词插件，请在设置中导入",
                    icon = MiuixIcons.Symbol.NotesFill.toImageVector(),
                    centered = true,
                    modifier = Modifier.fillMaxWidth().height(boxHeight),
                )
            } else {
                LyricPluginPage(
                    plugin = plugin,
                    song = song,
                    visible = visible,
                    listState = listStates[page],
                    results = results,
                    pending = pending,
                    reveals = reveals,
                    topPadding = topPadding,
                    boxHeight = boxHeight,
                    bottomPadding = listBottomPadding,
                    onPick = { candidate -> pick(plugin, candidate) },
                )
            }
        }
    }
}

@Composable
private fun PickerTabRow(
    labels: List<String>,
    selectedIndex: Int,
    backdrop: Backdrop?,
    onSelect: (Int) -> Unit,
) {
    GlassScrollableTabRow(
        tabs = labels,
        selectedIndex = selectedIndex.coerceIn(0, labels.lastIndex),
        onSelect = onSelect,
        backdrop = backdrop,
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
    )
}

@Composable
private fun LyricPluginPage(
    plugin: LyricoPlugin,
    song: Song?,
    visible: Boolean,
    listState: LazyListState,
    results: MutableMap<String, List<LyricoCandidate>>,
    pending: MutableMap<String, Boolean>,
    reveals: MutableMap<String, Animatable<Float, *>>,
    topPadding: Dp,
    boxHeight: Dp,
    bottomPadding: Dp,
    onPick: (LyricoCandidate) -> Unit,
) {
    val items = results[plugin.platform].orEmpty()
    val loading = pending[plugin.platform] == true
    val reveal = remember(plugin.platform) {
        reveals.getOrPut(plugin.platform) { Animatable(0f) }
    }

    LaunchedEffect(visible, plugin.id, song?.id) {
        if (!visible || song == null) return@LaunchedEffect
        if (results.containsKey(plugin.platform)) return@LaunchedEffect
        pending[plugin.platform] = true
        val found = runCatching { LyricoRuntime.search(plugin, song) }.getOrDefault(emptyList())
        results[plugin.platform] = found
        pending.remove(plugin.platform)
    }

    LaunchedEffect(loading, items.size) {
        if (loading) return@LaunchedEffect
        if (reveal.value < 1f) {
            reveal.animateTo(1f, tween(ContentFadeMillis, easing = FastOutSlowInEasing))
        }
    }

    Box(modifier = Modifier.fillMaxWidth().height(boxHeight)) {
        when {
            loading -> RefreshIndicator(
                text = "正在加载歌词",
                modifier = Modifier.align(Alignment.Center),
            )
            items.isEmpty() -> PickerFade(reveal) {
                EmptyHint(
                    text = "无搜索结果",
                    icon = MiuixIcons.Symbol.NotesFill.toImageVector(),
                    centered = true,
                    modifier = Modifier.fillMaxWidth().height(boxHeight),
                )
            }
            else -> PickerFade(reveal) {
                PickerList(
                    items = items,
                    listState = listState,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    boxHeight = boxHeight,
                    onPick = onPick,
                )
            }
        }
    }
}

@Composable
private fun PickerFade(
    reveal: Animatable<Float, *>,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.graphicsLayer { alpha = reveal.value }) {
        content()
    }
}

@Composable
private fun PickerList(
    items: List<LyricoCandidate>,
    listState: LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    boxHeight: Dp,
    onPick: (LyricoCandidate) -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().height(boxHeight),
        contentPadding = PaddingValues(top = topPadding + 4.dp, bottom = bottomPadding),
    ) {
        items(items, key = { it.platform + "#" + it.payload.hashCode() }) { candidate ->
            PickerRow(candidate = candidate, onClick = { onPick(candidate) })
        }
    }
}

private fun scrollOffsetOf(states: List<LazyListState>, page: Int): Float {
    val state = states.getOrNull(page) ?: return 0f
    return if (state.firstVisibleItemIndex > 0) {
        Float.MAX_VALUE
    } else {
        state.firstVisibleItemScrollOffset.toFloat()
    }
}

@Composable
private fun PickerRow(
    candidate: LyricoCandidate,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    BasicComponent(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(
            start = PickerRowStart,
            top = PickerRowVertical,
            end = PickerRowEnd,
            bottom = PickerRowVertical,
        ),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = candidate.title,
                color = scheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = candidate.subtitle,
                color = scheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
