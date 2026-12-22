package moe.megurine.music.ui.components
import moe.megurine.music.ui.actions.AppActions
import moe.megurine.music.ui.actions.LocalAppActions
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.api.ListenMoeController
import moe.megurine.music.music.api.ListenMoeSong
import moe.megurine.music.music.api.ListenMoeState
import moe.megurine.music.music.api.ListenMoeStation
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.music.Song
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.rememberContentFade
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Redo
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.icon.symbol.WorldClock
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.utils.navigationBarsBottomPadding

private val QueueArtworkSize = 48.dp
private val QueueRowHorizontalEndPadding = 12.dp
private val QueueRowIconSize = 24.dp

private val QueueCoverTextGapExtra = 4.dp

private val QueueRowIconBox = 44.dp

private val QueueRowIconHeight = 40.dp
private val QueueRowIconSpacing = 8.dp

private const val QueuePlacementStiffness = 960f
private const val QueueRemovalFadeInMs = 200
private const val QueueRemovalFadeOutMs = 250

private fun LazyItemScope.queueItemAnimationModifier() = Modifier.animateItem(
    fadeInSpec = tween(QueueRemovalFadeInMs),
    placementSpec = spring(dampingRatio = 1f, stiffness = QueuePlacementStiffness),
    fadeOutSpec = tween(QueueRemovalFadeOutMs),
)

private const val QueueRemovalSettleMs = 320

@Composable
private fun Modifier.settlingAppear(settling: Boolean): Modifier {
    val appear = remember { Animatable(if (settling) 0f else 1f) }
    var rowHeightPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        if (appear.value < 1f) {
            appear.animateTo(1f, tween(QueueRemovalSettleMs, easing = FastOutSlowInEasing))
        }
    }
    return this
        .onSizeChanged { size -> if (size.height > 0) rowHeightPx = size.height }
        .graphicsLayer {
            alpha = appear.value
            translationY = (1f - appear.value) * rowHeightPx
        }
}

@Composable
fun PlaybackQueueSheet(
    visible: Boolean,
    onDismiss: () -> Unit,

    backdrop: Backdrop,
) {
    val appActions = LocalAppActions.current
    val state by appActions.playback.state.collectAsStateWithLifecycle()
    val radio by ListenMoeController.state.collectAsStateWithLifecycle()
    val history by appActions.library.history.collectAsStateWithLifecycle()

    val uiState = state
    val radioState = radio

    val queueFade = rememberContentFade(uiState.queue)
    val historyFade = rememberContentFade(history)
    val shownQueue = queueFade.shown
    val shownHistory = historyFade.shown
    val queueIds = shownQueue.map { it.id }
    val historyIds = shownHistory.map { it.id }
    val radioQueues = listOf(
        radioState.queueFor(ListenMoeStation.JPOP),
        radioState.queueFor(ListenMoeStation.KPOP),
    )
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val radioListStates = listOf(rememberLazyListState(), rememberLazyListState())
    val historyListState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { 2 })
    var selectedTab by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var switchingId by remember { mutableStateOf<String?>(null) }

    var settleRemovals by remember { mutableStateOf(false) }

    var settleTick by remember { mutableIntStateOf(0) }

    val listMaxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.75f
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    LaunchedEffect(visible, radioState.active) {
        if (visible && !radioState.active && uiState.index in uiState.queue.indices) {
            listState.scrollToItem(uiState.index)
        }
    }
    LaunchedEffect(visible) {
        if (visible) {
            val startPage = if (radioState.active && radioState.station == ListenMoeStation.KPOP) 1 else 0
            selectedTab = startPage
            pagerState.scrollToPage(startPage)
        }
    }
    LaunchedEffect(visible, radioState.active) {
        if (visible && radioState.active) ListenMoeController.ensureStationGateways()
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.collect { selectedTab = it }
    }

    LaunchedEffect(settleTick) {
        if (settleTick == 0) return@LaunchedEffect
        settleRemovals = true
        delay(QueueRemovalSettleMs.toLong())
        settleRemovals = false
    }

    val scrollOffsetForPage = { page: Int ->
        when {
            radioState.active -> {
                val items = radioQueues.getOrNull(page).orEmpty()
                val stateForPage = radioListStates[page]
                when {
                    items.isEmpty() -> 0f
                    stateForPage.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                    else -> stateForPage.firstVisibleItemScrollOffset.toFloat()
                }
            }
            page == 0 -> when {
                uiState.queue.isEmpty() -> 0f
                listState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                else -> listState.firstVisibleItemScrollOffset.toFloat()
            }
            else -> when {
                history.isEmpty() -> 0f
                historyListState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                else -> historyListState.firstVisibleItemScrollOffset.toFloat()
            }
        }
    }
    val activeScrollOffset by derivedStateOf { scrollOffsetForPage(pagerState.currentPage) }

    val tabLabels = when {
        radioState.active -> listOf("日语流行歌曲", "韩语流行歌曲")
        else -> listOf(
            "列表 ${if (uiState.queue.isEmpty()) 0 else uiState.index + 1}/${uiState.queue.size}",
            "历史 ${history.size}",
        )
    }

    AppSheet(
        visible = visible,
        onDismiss = onDismiss,
        backdrop = backdrop,
        insideMargin = DpSize(0.dp, 0.dp),
        immersive = true,

        progressiveBlur = true,

        scrollOffset = { activeScrollOffset },

        title = "播放队列",
        startAction = {
            TopBarGlassAction(imageVector = MiuixIcons.Symbol.Close1.toTopBarVector(),
                description = "关闭",
                onClick = onDismiss,
                modifier = Modifier.padding(start = 12.dp),
            )
        },
        endAction = {
            if (!radioState.active) {
                Row(
                    modifier = Modifier.padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectedTab == 0) {
                        TopBarGlassAction(imageVector = MiuixIcons.Symbol.DigitalStatistics.toTopBarVector(),
                            description = "定位当前歌曲",
                            enabled = uiState.index in uiState.queue.indices,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                scope.launch { listState.animateScrollToItem(uiState.index) }
                            },
                        )
                        TopBarGlassAction(imageVector = MiuixIcons.Symbol.Delete.toTopBarVector(),
                            description = "清空队列",
                            enabled = uiState.queue.isNotEmpty(),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                confirmClear = true
                            },
                        )
                    } else {
                        TopBarGlassAction(imageVector = MiuixIcons.Symbol.Delete.toTopBarVector(),
                            description = "清空历史记录",
                            enabled = history.isNotEmpty(),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                confirmClearHistory = true
                            },
                        )
                    }
                }
            }
        },
        headerBottomContent = {
            GlassSegmentedTabRow(
                tabs = tabLabels,
                selectedIndex = selectedTab,
                onSelect = { index ->
                    if (index != selectedTab) {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        scope.launch { pagerState.animateScrollToPage(index) }
                    }
                },
                backdrop = backdrop,
                surfaceAlpha = if (advancedMaterial && activeScrollOffset > 0f) 1f else 0f,
                trackColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            )
        },
    ) { innerPadding ->

        val listTopPadding = innerPadding.calculateTopPadding()

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            when {
                radioState.active -> RadioQueuePage(
                    page = page,
                    radioState = radioState,
                    radioQueues = radioQueues,
                    listStates = radioListStates,
                    topPadding = listTopPadding,
                    maxHeight = listMaxHeight,
                    switchingId = switchingId,
                    haptic = haptic,
                    onSwitchOnline = { item ->
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        if (switchingId == null) {
                            switchingId = item.id
                            scope.launch {
                                try {
                                    switchRadioToOnline(context, item, radioState.song?.id, onDismiss, appActions)
                                } finally {
                                    switchingId = null
                                }
                            }
                        }
                    },
                    onSelectStation = { station -> ListenMoeController.enter(station) },
                    onDismiss = onDismiss,
                )
                page == 0 -> {
                    if (shownQueue.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .contentFade(queueFade)
                                .padding(top = listTopPadding)
                                .height(listMaxHeight),
                        ) {
                            EmptyHint(
                                text = "队列还是空的",
                                icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                                centered = true,
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .contentFade(queueFade)
                                .height(listMaxHeight + listTopPadding),
                            contentPadding = PaddingValues(
                                top = listTopPadding + QueueListVerticalPadding,
                                bottom = QueueListBottomPadding,
                            ),
                        ) {
                            itemsIndexed(
                                shownQueue,
                                key = { index, song -> queueSlotKeyAt(queueIds, index, song.id) },
                            ) { index, song ->
                                val isCurrent = index == uiState.index
                                QueueRow(
                                    song = song,
                                    modifier = queueItemAnimationModifier()
                                        .settlingAppear(settleRemovals),
                                    isCurrent = isCurrent,
                                    moveAction = when {
                                        isCurrent -> null
                                        index > uiState.index -> QueueMoveAction.Up
                                        else -> QueueMoveAction.Down
                                    },
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        appActions.playback.playAt(index)
                                    },
                                    onMove = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val target = if (index > uiState.index) index - 1 else index + 1
                                        appActions.playback.moveInQueue(index, target)
                                    },
                                    onRemove = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        settleRemovals = true
                                        settleTick++
                                        appActions.playback.removeFromQueue(song.id)
                                    },
                                )
                            }
                        }
                    }
                }
                else -> {
                    if (shownHistory.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .contentFade(historyFade)
                                .padding(top = listTopPadding)
                                .height(listMaxHeight),
                        ) {
                            EmptyHint(
                                text = "没有历史记录",
                                icon = MiuixIcons.Symbol.WorldClock.toImageVector(),
                                centered = true,
                            )
                        }
                    } else {
                        LazyColumn(
                            state = historyListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .contentFade(historyFade)
                                .height(listMaxHeight + listTopPadding),
                            contentPadding = PaddingValues(
                                top = listTopPadding + QueueListVerticalPadding,
                                bottom = QueueListBottomPadding,
                            ),
                        ) {
                            itemsIndexed(
                                shownHistory,
                                key = { index, song -> queueSlotKeyAt(historyIds, index, song.id) },
                            ) { index, song ->
                                QueueRow(
                                    song = song,
                                    modifier = queueItemAnimationModifier()
                                        .settlingAppear(settleRemovals),
                                    isCurrent = false,
                                    removeIcon = MiuixIcons.Symbol.Close1.toImageVector(),
                                    removeDescription = "从历史记录中删除",
                                    enqueueAction = {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        appActions.playback.addToQueue(song)
                                    },
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        appActions.playback.playSongs(history, index)
                                    },
                                    onRemove = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        settleRemovals = true
                                        settleTick++
                                        appActions.library.removeHistory(song.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    ConfirmDialog(
        show = confirmClear,
        title = "清空播放列表",
        summary = "确定要清空播放列表吗？此操作会终止当前播放的歌曲",
        confirmText = "清空",
        onConfirm = {
            confirmClear = false
            appActions.playback.clearQueue()
            onDismiss()
        },
        onDismiss = { confirmClear = false },
    )

    ConfirmDialog(
        show = confirmClearHistory,
        title = "清空历史记录",
        summary = "确定要清空全部历史播放记录吗？",
        confirmText = "清空",
        onConfirm = {
            confirmClearHistory = false
            appActions.library.clearHistory()
        },
        onDismiss = { confirmClearHistory = false },
        backdrop = backdrop,
    )
}

private suspend fun switchRadioToOnline(
    context: Context,
    item: ListenMoeSong,
    currentSongId: String?,
    onDismiss: () -> Unit,
    actions: AppActions,
) {
    val match = runCatching { ListenMoeController.findSourceMatch(item) }.getOrNull()
    if (match == null) {
        Toast.makeText(context, "未找到同名歌曲", Toast.LENGTH_SHORT).show()
        return
    }
    val startAt = if (item.id == currentSongId) ListenMoeController.positionMs() else 0L
    actions.playback.playSongs(listOf(match), 0, startAt)
    onDismiss()
}

@Composable
private fun RadioQueuePage(
    page: Int,
    radioState: ListenMoeState,
    radioQueues: List<List<ListenMoeSong>>,
    listStates: List<LazyListState>,
    topPadding: Dp,
    maxHeight: Dp,
    switchingId: String?,
    haptic: HapticFeedback,
    onSwitchOnline: (ListenMoeSong) -> Unit,
    onSelectStation: (ListenMoeStation) -> Unit,
    onDismiss: () -> Unit,
) {
    val station = if (page == 0) ListenMoeStation.JPOP else ListenMoeStation.KPOP
    val items = radioQueues[page]
    val listState = listStates[page]

    if (items.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topPadding)
                .height(maxHeight),
        ) {
            EmptyHint(
                text = if (radioState.station == station && radioState.loading) {
                    "正在获取播放队列"
                } else {
                    "队列还是空的"
                },
                icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                centered = true,
            )
        }
        return
    }

    val ids = items.map { it.id }
    val currentId = if (radioState.station == station) {
        radioState.song?.id ?: items.firstOrNull()?.id
    } else {
        items.firstOrNull()?.id
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .height(maxHeight + topPadding),
        contentPadding = PaddingValues(
            top = topPadding + QueueListVerticalPadding,
            bottom = QueueListBottomPadding,
        ),
    ) {
        itemsIndexed(items, key = { index, item -> queueSlotKeyAt(ids, index, item.id) }) { index, item ->
            val isCurrent = currentId != null && item.id == currentId
            QueueRow(
                song = item.toSong(),
                modifier = queueItemAnimationModifier(),
                isCurrent = isCurrent,
                showCurrentMarker = isCurrent,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    if (index == 0 && station != radioState.station) {
                        onSelectStation(station)
                    } else {
                        onDismiss()
                    }
                },
                onRemove = {},
                showRemove = false,
                switchingOnline = switchingId == item.id,
                onSwitchOnline = { onSwitchOnline(item) },
            )
        }
    }
}

private val QueueListVerticalPadding = 4.dp

private val QueueListBottomPadding
    @Composable get() = navigationBarsBottomPadding() + 12.dp

private enum class QueueMoveAction { Up, Down }

private fun queueSlotKeyAt(ids: List<String>, index: Int, id: String): String {
    var seen = 0
    for (i in 0 until index.coerceAtMost(ids.size)) {
        if (ids[i] == id) seen++
    }
    return "$id#$seen"
}

@Composable
private fun QueueRow(
    song: Song,
    modifier: Modifier = Modifier,
    isCurrent: Boolean,
    moveAction: QueueMoveAction? = null,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onMove: () -> Unit = {},
    showRemove: Boolean = true,
    removeIcon: ImageVector = MiuixIcons.Symbol.Close1.toImageVector(),
    removeDescription: String = "从播放列表移除",
    onSwitchOnline: (() -> Unit)? = null,
    switchingOnline: Boolean = false,
    enqueueAction: (() -> Unit)? = null,
    showCurrentMarker: Boolean = false,
) {
    val appActions2 = LocalAppActions.current
    val scheme = MiuixTheme.colorScheme

    BasicComponent(
        modifier = modifier.fillMaxWidth(),
        holdDownState = isCurrent,
        startAction = {
            Box(modifier = Modifier.padding(end = QueueCoverTextGapExtra)) {
                NetCover(
                    url = appActions2.stream.coverUrl(song, CoverSize.SMALL.request).ifBlank { null },
                    modifier = Modifier.size(QueueArtworkSize),
                    corner = 100.dp,
                    maxSize = CoverSize.SMALL.decode,
                    contentDescription = song.name,
                )
            }
        },
        endActions = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(QueueRowIconSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showCurrentMarker) {
                    Box(
                        modifier = Modifier.size(QueueRowIconBox, QueueRowIconHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.SoundWave.toImageVector(),
                            contentDescription = "正在播放",
                            modifier = Modifier.size(22.dp),
                            tint = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
                if (onSwitchOnline != null) {
                    QueueRowIcon(
                        icon = MiuixIcons.Symbol.Forward.toImageVector(),
                        description = "从音源中搜索对应歌曲",
                        onClick = onSwitchOnline,
                        dimmed = switchingOnline,
                    )
                }
                if (moveAction != null) {
                    QueueRowIcon(
                        icon = if (moveAction == QueueMoveAction.Up) MiuixIcons.Symbol.Undo.toImageVector() else MiuixIcons.Symbol.Redo.toImageVector(),
                        description = if (moveAction == QueueMoveAction.Up) {
                            "上移播放位置"
                        } else {
                            "下移播放位置"
                        },
                        onClick = onMove,
                    )
                }
                if (enqueueAction != null) {
                    QueueRowIcon(
                        icon = MiuixIcons.Symbol.Add.toImageVector(),
                        description = "加入播放列表",
                        onClick = enqueueAction,
                    )
                }
                if (showRemove) {
                    QueueRowIcon(
                        icon = removeIcon,
                        description = removeDescription,
                        onClick = onRemove,
                    )
                }
            }
        },
        insideMargin = PaddingValues(
            start = 16.dp,
            top = 8.dp,
            end = QueueRowHorizontalEndPadding,
            bottom = 8.dp,
        ),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = song.name,
                color = scheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.artistText,
                color = scheme.onSurfaceVariantSummary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun QueueRowIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    dimmed: Boolean = false,
) {
    val tint = if (dimmed) {
        MiuixTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    } else {
        MiuixTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    }
    Box(
        modifier = Modifier
            .size(QueueRowIconBox, QueueRowIconHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(QueueRowIconSize),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}
