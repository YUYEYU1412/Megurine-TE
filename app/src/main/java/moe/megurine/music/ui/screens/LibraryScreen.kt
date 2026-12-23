package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.AppActions
import moe.megurine.music.ui.actions.LocalAppActions
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import moe.megurine.music.music.store.HiddenLibrary
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.WebDavApi
import moe.megurine.music.ui.components.AlphabetSideBar
import moe.megurine.music.ui.components.AlphabetSideBarWidth
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.SelectionAction
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.effects.rememberContentFade
import moe.megurine.music.ui.utils.AlphabetSections
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.hasAlphabetSections
import moe.megurine.music.ui.utils.songColumns
import moe.megurine.music.ui.utils.MemoCache
import moe.megurine.music.ui.utils.sortedForLibraryIndexed
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FileDownloads
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val LibraryBottomGap = 12.dp

internal fun downloadFolderPath(actions: AppActions): String {
    val configured = actions.library.settings.value.downloadPath.trim()
    val raw = configured.ifBlank { MusicSettings.DEFAULT_DOWNLOAD_PATH }
    return raw.trimEnd('/').ifBlank { "/storage/emulated/0/Music" }
}

internal fun isDownloadFolder(path: String, actions: AppActions): Boolean =
    path.trimEnd('/').equals(downloadFolderPath(actions), ignoreCase = true)

data class LocalFolder(
    val path: String,
    val songs: List<Song>,

    val isDownload: Boolean = false,
    val isCloud: Boolean = false,
) {
    val name: String
        get() = path.trimEnd('/').substringAfterLast('/').ifBlank { path }

    val displayName: String
        get() = if (isDownload) "下载文件夹" else name

    val key: String get() = if (isCloud) "cloud:$path" else path
}

internal fun localFoldersOf(
    songs: List<Song>,
    downloadPath: String,
    extraFolders: List<String> = emptyList(),
): List<LocalFolder> {
    val target = downloadPath.trimEnd('/').ifBlank { "/storage/emulated/0/Music" }
    val grouped = songs.filter { it.folderPath.isNotBlank() }
        .groupBy { it.folderPath.trimEnd('/') }
    return buildList {
        add(LocalFolder(target, grouped[target].orEmpty(), isDownload = true))
        grouped.forEach { (path, list) ->
            if (!path.equals(target, ignoreCase = true)) add(LocalFolder(path, list))
        }
        extraFolders.forEach { raw ->
            val path = raw.trimEnd('/')
            if (path.isBlank() || path.equals(target, ignoreCase = true)) return@forEach
            if (any { it.path.equals(path, ignoreCase = true) }) return@forEach
            add(LocalFolder(path, emptyList()))
        }
    }.sortedWith(
        compareByDescending<LocalFolder> { it.isDownload }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.path },
    )
}

@Composable
fun LibraryScreen(
    selectedTab: Int = 0,
    localSortKey: LibrarySortKey = LibrarySortKey.TITLE,
    localSortDescending: Boolean = false,
    cloudSortKey: LibrarySortKey = LibrarySortKey.TITLE,
    cloudSortDescending: Boolean = false,
    playCounts: Map<String, Int> = emptyMap(),
    topInset: Dp = 0.dp,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onBatchAddToPlaylist: (List<Song>) -> Unit = {},
    onBatchAddToQueue: (List<Song>) -> Unit = {},
    onRequestDelete: (List<Song>) -> Unit = {},
    onCloudDelete: (List<Song>) -> Unit = {},

    onOpenFolder: (LocalFolder) -> Unit = {},

    bottomInset: Dp = 0.dp,

    contentStartInset: Dp = 0.dp,
    contentEndInset: Dp = 0.dp,
    scrollBehavior: ScrollBehavior? = null,
    // 每个页签独立折叠状态：切换时顶栏直接读目标页签自己的折叠量，
    // 瞬间到位、不渐变、不打架。由 MainActivity 按 libraryTab 选择传给顶栏。
    pageScrollBehaviors: List<ScrollBehavior>? = null,
    // 顶栏专用 behavior：由本页 pager 的连续滑动位置插值驱动，避免 MainActivity
    // 用独立 Animatable 做二次动画与翻页/拖拽打架造成切换栏回弹抽搐。
    topBarScrollBehavior: ScrollBehavior? = null,
    // 外部（顶栏「多选」按钮）触发进入多选的令牌：数值变化时进入多选态。
    enterSelectionRequest: Int = 0,
) {
    val appActions = LocalAppActions.current
    val context = LocalContext.current
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    var tab by remember { mutableIntStateOf(selectedTab) }

    val localSongs by appActions.local.songs.collectAsStateWithLifecycle()
    val cloudSongs by WebDavApi.songs.collectAsStateWithLifecycle()
    var cloudLoading by remember { mutableStateOf(false) }

    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val cloudTabVisible = settings.showCloudTab
    // 隐藏云端页签时分页器只保留「本地 / 文件夹」两页，避免切换时经过空白云端页
    // 导致顶栏折叠量被插值到 0 再收回（抽搐）。
    fun pagerPageOf(tabIndex: Int): Int = if (cloudTabVisible || tabIndex == 0) tabIndex else 1
    fun tabOfPage(pagerPage: Int): Int = if (cloudTabVisible || pagerPage == 0) pagerPage else 2
    val downloadPath = remember(settings.downloadPath) { downloadFolderPath(appActions) }

    val hiddenSongIds by HiddenLibrary.songIds.collectAsStateWithLifecycle()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsStateWithLifecycle()
    val visibleLocalSongs = MemoCache.get("lib.visibleLocal", arrayOf(localSongs, hiddenSongIds, hiddenFolderPaths)) {
        HiddenLibrary.visibleSongs(localSongs, hiddenSongIds, hiddenFolderPaths)
    }
    val visibleCloudSongs = MemoCache.get("lib.visibleCloud", arrayOf(cloudSongs, hiddenFolderPaths)) {
        cloudSongs.filterNot { HiddenLibrary.isFolderHidden(it.folderPath, hiddenFolderPaths) }
    }

    val customFolderPaths = remember(settings.scanFolders) {
        settings.scanFolders.mapNotNull { raw ->
            customFolderDisplayPath(raw)
                .trimEnd('/')
                .ifBlank { "/storage/emulated/0" }
                .takeIf { it.startsWith("/") }
        }
    }
    val folders = MemoCache.get(
        tag = "lib.folders",
        refs = arrayOf(visibleLocalSongs, hiddenFolderPaths, visibleCloudSongs),
        equalsKeys = arrayOf<Any?>(downloadPath, customFolderPaths),
    ) {
        val local = localFoldersOf(visibleLocalSongs, downloadPath, customFolderPaths)
            .filterNot { HiddenLibrary.isFolderHidden(it.path, hiddenFolderPaths) }
        val cloud = visibleCloudSongs.groupBy { it.folderPath.trimEnd('/') }
            .filterKeys { it.isNotBlank() }
            .map { (path, songs) -> LocalFolder(path, songs, isCloud = true) }
            .sortedBy { it.path }
        local + cloud
    }

    val folderCardShape = rememberSquircleShape(20.dp)
    val folderCardColors = cardGlassColors()

    val pullState = rememberPullToRefreshState()
    val refreshScope = rememberCoroutineScope()
    var localRefreshing by remember { mutableStateOf(false) }

    val pagerCount = if (cloudTabVisible) 3 else 2
    val pagerState = rememberPagerState(pageCount = { pagerCount })
    LaunchedEffect(pagerState, cloudTabVisible) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            val logical = tabOfPage(page)
            if (tab != logical) tab = logical
        }
    }
    LaunchedEffect(selectedTab, cloudTabVisible) {
        val target = pagerPageOf(selectedTab).coerceIn(0, pagerCount - 1)
        if (tab != selectedTab || pagerState.currentPage != target) {
            tab = selectedTab
            pagerState.animateScrollToPage(target)
        }
    }
    // 顶栏折叠量由 pager 连续滑动位置 + 各页折叠量插值直接驱动：
    // 拖动时切换栏跟随手指，松手后随 pager 自身动画无缝到位，无二次动画回弹。
    if (topBarScrollBehavior != null && pageScrollBehaviors != null) {
        LaunchedEffect(pagerState, topBarScrollBehavior, pageScrollBehaviors, cloudTabVisible) {
            val behaviors = if (cloudTabVisible) {
                pageScrollBehaviors
            } else {
                listOf(pageScrollBehaviors[0], pageScrollBehaviors[2])
            }
            snapshotFlow {
                val last = behaviors.lastIndex
                val pos = (pagerState.currentPage.toFloat() + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, last.toFloat())
                val from = pos.toInt().coerceIn(0, last)
                val to = (from + 1).coerceIn(0, last)
                val frac = (pos - from).coerceIn(0f, 1f)
                val fromOffset = behaviors[from].state.heightOffset
                val toOffset = behaviors[to].state.heightOffset
                fromOffset + (toOffset - fromOffset) * frac
            }.collect { offset ->
                topBarScrollBehavior.state.heightOffset = offset
            }
        }
    }

    // 播放统计变化时也要重排；playCounts 用 equalsKeys 比较内容，避免每次重组重新排序。
    val sortPlayCounts = playCounts.takeIf {
        localSortKey == LibrarySortKey.PLAY_COUNT ||
            localSortKey == LibrarySortKey.LESS_PLAYED ||
            cloudSortKey == LibrarySortKey.PLAY_COUNT ||
            cloudSortKey == LibrarySortKey.LESS_PLAYED
    }.orEmpty()
    val localIndex = MemoCache.get(
        tag = "lib.localIndex",
        refs = arrayOf(visibleLocalSongs),
        equalsKeys = arrayOf<Any?>(localSortKey, localSortDescending, sortPlayCounts),
    ) {
        visibleLocalSongs.sortedForLibraryIndexed(localSortKey, localSortDescending, sortPlayCounts)
    }
    val cloudIndex = MemoCache.get(
        tag = "lib.cloudIndex",
        refs = arrayOf(visibleCloudSongs),
        equalsKeys = arrayOf<Any?>(cloudSortKey, cloudSortDescending, sortPlayCounts),
    ) {
        visibleCloudSongs.sortedForLibraryIndexed(cloudSortKey, cloudSortDescending, sortPlayCounts)
    }
    val sortedLocalSongs = localIndex.songs
    val sortedCloudSongs = cloudIndex.songs
    val songs = when (tab) {
        0 -> sortedLocalSongs
        1 -> sortedCloudSongs
        else -> emptyList()
    }
    val libraryColumns = songColumns()

    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val multiSelect = selecting
    fun exitSelect() {
        selecting = false
        selectedIds = emptySet()
    }
    BackHandler(enabled = multiSelect) { exitSelect() }
    // 顶栏「多选」入口：仅在令牌「增大」时进入多选态。
    // 记住已处理值，避免本页重建（导航返回）时因令牌仍 >0 而误入多选。
    val lastHandledSelectionRequest = remember { mutableIntStateOf(enterSelectionRequest) }
    LaunchedEffect(enterSelectionRequest) {
        if (enterSelectionRequest > lastHandledSelectionRequest.intValue) {
            lastHandledSelectionRequest.intValue = enterSelectionRequest
            if (tab != 2) selecting = true
        }
    }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmHideSongs by remember { mutableStateOf(false) }
    var hideFolderTarget by remember { mutableStateOf<LocalFolder?>(null) }

    LaunchedEffect(selectedIds, songs, tab, selecting) {
        if (!selecting) {
            onSelectionChange(null)
            return@LaunchedEffect
        }
        val picked = songs.filter { it.id in selectedIds }
        val hasPicked = picked.isNotEmpty()
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = buildList {
                    add(
                        SelectionAction(
                            label = "添加到",
                            icon = MiuixIcons.Symbol.AddCircle.toImageVector(),
                            enabled = hasPicked,
                        ) { onBatchAddToPlaylist(picked) },
                    )
                    add(
                        SelectionAction(
                            label = "加入队列",
                            icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                            enabled = hasPicked,
                        ) {
                            onBatchAddToQueue(picked)
                            exitSelect()
                        },
                    )

                    if (tab == 0) {
                        add(
                            SelectionAction(
                                label = "隐藏",
                                icon = MiuixIcons.Symbol.Hide.toImageVector(),
                                enabled = hasPicked,
                            ) { confirmHideSongs = true },
                        )
                    }
                    add(
                        SelectionAction(
                            label = "删除",
                            icon = MiuixIcons.Symbol.Delete.toImageVector(),
                            tint = scheme.error,
                            enabled = hasPicked,
                        ) { confirmDelete = true },
                    )
                },
                selectAllAction = SelectionAction(
                    label = if (selectedIds.size >= songs.size && songs.isNotEmpty()) "取消全选" else "全选",
                    icon = MiuixIcons.Symbol.SelectAll.toImageVector(),
                    enabled = songs.isNotEmpty(),
                ) {
                    selectedIds = if (selectedIds.size >= songs.size) emptySet() else songs.map { it.id }.toSet()
                },
                onExit = { exitSelect() },
            ),
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    ConfirmDialog(
        show = confirmDelete,
        title = "删除歌曲",
        summary = if (tab == 1) {
            "确认从云端删除 ${selectedIds.size} 首歌曲吗？"
        } else {
            "确认从下载文件夹中删除 ${selectedIds.size} 首歌曲吗？"
        },
        confirmText = "删除",
        onConfirm = {
            val picked = songs.filter { it.id in selectedIds }
            confirmDelete = false
            exitSelect()
            if (tab == 1) onCloudDelete(picked) else onRequestDelete(picked)
        },
        onDismiss = { confirmDelete = false },
        backdrop = rememberPopupBackdrop(),
    )

    ConfirmDialog(
        show = confirmHideSongs,
        title = "隐藏歌曲",
        summary = "是否要隐藏${selectedIds.size}首歌曲？",
        confirmText = "隐藏",
        onConfirm = {
            val picked = songs.filter { it.id in selectedIds }
            confirmHideSongs = false
            exitSelect()
            HiddenLibrary.hideSongs(picked)
        },
        onDismiss = { confirmHideSongs = false },
        backdrop = rememberPopupBackdrop(),
    )

    val folderToHide = hideFolderTarget
    ConfirmDialog(
        show = folderToHide != null,
        title = "隐藏文件夹",
        summary = "是否隐藏该文件夹及其所有歌曲？",
        confirmText = "隐藏",
        onConfirm = {
            val target = hideFolderTarget
            hideFolderTarget = null
            if (target != null) HiddenLibrary.hideFolder(target.path)
        },
        onDismiss = { hideFolderTarget = null },
        backdrop = rememberPopupBackdrop(),
    )

    val fallbackBehavior0 = MiuixScrollBehavior()
    val fallbackBehavior1 = MiuixScrollBehavior()
    val fallbackBehavior2 = MiuixScrollBehavior()
    val fallbackBehaviors = listOf(fallbackBehavior0, fallbackBehavior1, fallbackBehavior2)
    // 每个页签用自己的折叠状态，切换时顶栏读目标页签的折叠量，瞬间到位、互不干扰。
    val pageBehaviors = pageScrollBehaviors ?: fallbackBehaviors

    // dock 折叠仍监听外层 scrollBehavior 的 contentOffset，把当前页签的滚动量
    // 镜像过去，避免底部导航栏在曲库页上滑不收起。
    if (pageScrollBehaviors != null) {
        LaunchedEffect(tab) {
            val active = pageBehaviors[tab.coerceIn(0, pageBehaviors.lastIndex)]
            snapshotFlow { active.state.contentOffset }.collect { offset ->
                scrollBehavior?.state?.contentOffset = offset
            }
        }
    }

    val pageFade = rememberContentFade(emptyList<Song>())
    LaunchedEffect(tab) {
        pageFade.blink()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PullToRefresh(
            isRefreshing = if (tab == 0) localRefreshing else cloudLoading,
            onRefresh = {
                when (tab) {
                    0 -> {
                        localRefreshing = true
                        refreshScope.launch {
                            val customFolders = (settings.scanFolders + settings.downloadTreeUri)
                                .filter { it.isNotBlank() }
                                .distinct()
                            appActions.local.scan(
                                context = context,
                                skipShortAudio = settings.skipShortAudio,
                                customFolders = customFolders,
                                shortAudioMinSeconds = settings.shortAudioMinSeconds,
                            )
                            localRefreshing = false
                        }
                    }
                    1 -> {
                        cloudLoading = true
                        refreshScope.launch {
                            val result = WebDavApi.refresh()
                            cloudLoading = false
                            result.exceptionOrNull()?.let { error ->
                                Toast.makeText(
                                    context,
                                    error.message ?: "云端歌曲读取失败",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }
                }
            },
            pullToRefreshState = pullState,
            contentPadding = PaddingValues(top = topInset),
            refreshTexts = listOf("下拉刷新", "松开刷新", "正在刷新", "刷新成功"),
        ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()

                .padding(start = contentStartInset, end = contentEndInset)
                .clipToBounds()
                .contentFade(pageFade),
            beyondViewportPageCount = 1,

            userScrollEnabled = false,
        ) { page ->
            val tab = tabOfPage(page)
            val pageBehavior = pageBehaviors[tab.coerceIn(0, pageBehaviors.lastIndex)]
            val pageSongs = when (tab) {
                0 -> sortedLocalSongs
                1 -> sortedCloudSongs
                else -> emptyList()
            }
            val pageIndex = when (tab) {
                0 -> localIndex
                1 -> cloudIndex
                else -> null
            }
            val pageSortKey = if (tab == 1) cloudSortKey else localSortKey
            val pageSortDescending = if (tab == 1) cloudSortDescending else localSortDescending

            val showAlphabetIndex = tab <= 1 &&
                libraryColumns == 1 &&
                pageSortKey.hasAlphabetSections &&
                pageSongs.isNotEmpty() &&
                !multiSelect
            val alphabetSections = remember(pageSortDescending) {
                if (pageSortDescending) AlphabetSections.asReversed() else AlphabetSections
            }

            val rowEndInset = if (libraryColumns == 1) AlphabetSideBarWidth else 0.dp
            val pageLoading = tab == 1 && cloudLoading

            val listFade = rememberContentFade(pageSongs)
            val visibleSongs = listFade.shown

            val rows = if (pageSongs.isNotEmpty()) pageSongs else visibleSongs
            val listSignature = when (tab) {
                0 -> "local-${localSortKey.ordinal}-$localSortDescending"
                1 -> "cloud-${cloudSortKey.ordinal}-$cloudSortDescending"
                else -> "folders"
            }

            var appliedSignature by remember { mutableStateOf(listSignature) }
            SideEffect {
                if (appliedSignature != listSignature) {
                    appliedSignature = listSignature
                    pageBehavior.state.contentOffset = 0f
                    pageBehavior.state.heightOffset = 0f
                }
            }
            Box(modifier = Modifier.fillMaxSize().contentFade(listFade)) {
                key(listSignature) {
                    val pageListState = rememberLazyListState()
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = pageListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .overScrollVertical(onOffsetChanged = { offset ->
                                    pageBehavior.state.overscrollOffset = offset
                                })
                                .nestedScroll(pageBehavior.nestedScrollConnection)
                                .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                            contentPadding = PaddingValues(
                                top = topInset,

                                bottom = bottomInset + LibraryBottomGap,
                            ),
                        ) {
                            if (tab == 2) {
                                folderPage(
                                    folders = folders,
                                    cardShape = folderCardShape,
                                    cardColors = folderCardColors,
                                    onOpenFolder = onOpenFolder,
                                    onLongPressFolder = { hideFolderTarget = it },
                                )
                            } else {
                                libraryPage(
                                    page = tab,
                                    songs = rows,
                                    loading = pageLoading,
                                    columns = libraryColumns,
                                    endInset = rowEndInset,
                                    multiSelect = multiSelect,
                                    selectedIds = selectedIds,
                                    onToggleSelect = { song ->
                                        selectedIds = if (song.id in selectedIds) {
                                            selectedIds - song.id
                                        } else {
                                            selectedIds + song.id
                                        }
                                    },
                                    onPlay = onPlay,
                                    onMore = onMore,
                                    onLongPress = { song ->
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selecting = true
                                        selectedIds = selectedIds + song.id
                                    },
                                )
                            }
                        }
                        if (showAlphabetIndex && pageIndex != null) {
                            AlphabetSideBar(
                                sectionIndexMap = pageIndex.sectionIndexMap,
                                itemCount = rows.size,
                                scrollStateKey = pageListState,
                                isAtTarget = { target ->
                                    pageListState.firstVisibleItemIndex == target &&
                                        pageListState.firstVisibleItemScrollOffset == 0
                                },
                                scrollToItem = { target -> pageListState.scrollToItem(target) },
                                scrollBehavior = pageBehavior,
                                sections = alphabetSections,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(
                                        top = topInset,
                                        bottom = bottomInset + LibraryBottomGap,
                                        end = 2.dp,
                                    ),
                            )
                        }
                    }
                }
                val empty = if (tab == 2) folders.isEmpty() else rows.isEmpty() && !pageLoading
                if (empty) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = topInset,
                                bottom = bottomInset + LibraryBottomGap,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        LibraryEmptyState(
                            icon = when (tab) {
                                0 -> MiuixIcons.Symbol.FileDownloads.toImageVector()
                                1 -> MiuixIcons.Symbol.CloudFill.toImageVector()
                                else -> MiuixIcons.Symbol.FolderFill.toImageVector()
                            },
                            text = when (tab) {
                                0 -> "没有本地歌曲"
                                1 -> "没有云端歌曲"
                                else -> "没有文件夹"
                            },
                        )
                    }
                }
            }
        }
    }
    }
}

private fun LazyListScope.libraryPage(
    page: Int,
    songs: List<Song>,
    loading: Boolean,
    columns: Int,
    endInset: Dp,
    multiSelect: Boolean,
    selectedIds: Set<String>,
    onToggleSelect: (Song) -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onLongPress: (Song) -> Unit,
) {
    if (songs.isNotEmpty()) {
        itemsIndexed(
            songs.chunked(columns),
            key = { _, group -> "$page-${group.first().id}" },
        ) { groupIndex, group ->

            val haptic = LocalHapticFeedback.current
            SongPairRow(
                pair = group,
                startIndex = groupIndex * columns,
                columns = columns,

            ) { index, song ->
                TrackRow(
                    song = song,
                    highlightCurrentSong = true,
                    onClick = {
                        if (multiSelect) {
                            onToggleSelect(song)
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onPlay(songs, index)
                        }
                    },
                    onMore = { onMore(song) },
                    selectionMode = multiSelect,
                    showLocalBadge = false,
                    showCloudBadge = false,
                    selected = song.id in selectedIds,
                    onLongPress = { onLongPress(song) },
                    contentPadding = if (columns >= 2) {
                        PaddingValues(vertical = 8.dp)
                    } else {
                        PaddingValues(start = 16.dp, top = 8.dp, end = endInset, bottom = 8.dp)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.folderPage(
    folders: List<LocalFolder>,
    cardShape: Shape,
    cardColors: CardColors,
    onOpenFolder: (LocalFolder) -> Unit,
    onLongPressFolder: (LocalFolder) -> Unit,
) {
    if (folders.isEmpty()) return
    itemsIndexed(folders, key = { _, folder -> folder.key }) { _, folder ->
        val entry = folder
        val haptic = LocalHapticFeedback.current
        Card(
            cornerRadius = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp)
                .cardGlass(cardShape),
            insideMargin = PaddingValues(0.dp),
            colors = cardColors,
        ) {
            BasicComponent(
                modifier = Modifier.combinedClickable(
                    onClick = { onOpenFolder(entry) },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressFolder(entry)
                    },
                ),
                title = entry.displayName,
                summary = if (entry.isCloud) "云端 · ${entry.path}" else entry.path,
                startAction = {
                    Image(
                        imageVector = when {
                            entry.isCloud -> MiuixIcons.Symbol.CloudFill.toImageVector()
                            entry.isDownload -> MiuixIcons.Symbol.FileDownloads.toImageVector()
                            else -> MiuixIcons.Symbol.FolderFill.toImageVector()
                        },
                        contentDescription = null,
                        modifier = Modifier.padding(end = 10.dp).size(24.dp),
                        colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                    )
                },
            )
        }
    }
}
