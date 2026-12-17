package moe.megurine.music.ui.screens
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.rememberContentFade
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.Song
import moe.megurine.music.music.WebDavApi
import moe.megurine.music.ui.components.AlphabetSideBar
import moe.megurine.music.ui.components.AlphabetSideBarWidth
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.SelectionAction
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.utils.AlphabetSections
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.hasAlphabetSections
import moe.megurine.music.ui.utils.songColumns
import moe.megurine.music.ui.utils.sortedForLibraryIndexed
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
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
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val LibraryBottomGap = 12.dp

private var cloudBootScanKey: String? = null

internal fun downloadFolderPath(): String {
    val configured = MusicLibrary.settings.value.downloadPath.trim()
    val raw = configured.ifBlank { MusicSettings.DEFAULT_DOWNLOAD_PATH }
    return raw.trimEnd('/').ifBlank { "/storage/emulated/0/Music" }
}

internal fun isDownloadFolder(path: String): Boolean =
    path.trimEnd('/').equals(downloadFolderPath(), ignoreCase = true)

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
    downloadPath: String = downloadFolderPath(),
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
    topInset: Dp = 0.dp,
    active: Boolean = true,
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
) {
    val context = LocalContext.current
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    var tab by remember { mutableIntStateOf(selectedTab) }

    val localSongs by LocalLibrary.songs.collectAsState()
    var cloudSongs by remember { mutableStateOf(emptyList<Song>()) }
    var cloudLoading by remember { mutableStateOf(true) }
    var cloudSignal by remember { mutableIntStateOf(0) }

    val settings by MusicLibrary.settings.collectAsState()
    val downloadPath = remember(settings.downloadPath) { downloadFolderPath() }

    val hiddenSongIds by HiddenLibrary.songIds.collectAsState()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsState()
    val visibleLocalSongs = remember(localSongs, hiddenSongIds, hiddenFolderPaths) {
        HiddenLibrary.visibleSongs(localSongs, hiddenSongIds, hiddenFolderPaths)
    }
    val visibleCloudSongs = remember(cloudSongs, hiddenFolderPaths) {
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
    val folders = remember(
        visibleLocalSongs,
        downloadPath,
        hiddenFolderPaths,
        customFolderPaths,
        visibleCloudSongs,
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

    val pagerState = rememberPagerState(pageCount = { 3 })
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (tab != page) tab = page
        }
    }
    LaunchedEffect(selectedTab) {
        if (tab != selectedTab) {
            tab = selectedTab
            pagerState.animateScrollToPage(selectedTab)
        }
    }

    LaunchedEffect(active, cloudSignal, WebDavApi.configured(), settings.webdavFullScan) {
        if (!active) return@LaunchedEffect
        if (!WebDavApi.configured()) {
            cloudSongs = emptyList()
            cloudLoading = false
            cloudBootScanKey = null
            return@LaunchedEffect
        }
        val scanKey = settings.webdavFullScan.toString()
        if (cloudSignal == 0 && cloudBootScanKey == scanKey) {
            cloudLoading = false
            return@LaunchedEffect
        }
        cloudBootScanKey = scanKey
        cloudLoading = true
        val result = WebDavApi.listSongs()
        val loaded = result.getOrNull()
        if (loaded != null) {
            cloudSongs = loaded
        } else {
            cloudSongs = emptyList()
            if (cloudSignal > 0) {
                Toast.makeText(
                    context,
                    result.exceptionOrNull()?.message ?: "云端歌曲读取失败",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        cloudLoading = false

        if (loaded != null) WebDavApi.enrichSongs(loaded) { cloudSongs = it }
    }

    val localIndex = remember(visibleLocalSongs, localSortKey, localSortDescending) {
        visibleLocalSongs.sortedForLibraryIndexed(localSortKey, localSortDescending)
    }
    val cloudIndex = remember(visibleCloudSongs, cloudSortKey, cloudSortDescending) {
        visibleCloudSongs.sortedForLibraryIndexed(cloudSortKey, cloudSortDescending)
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

    val ownScrollBehavior = MiuixScrollBehavior()
    val resolvedScrollBehavior = scrollBehavior ?: ownScrollBehavior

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
                            LocalLibrary.scan(
                                context = context,
                                skipShortAudio = settings.skipShortAudio,
                                customFolders = customFolders,
                                shortAudioMinSeconds = settings.shortAudioMinSeconds,
                            )
                            localRefreshing = false
                        }
                    }
                    1 -> cloudSignal++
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
            val pageSongs = when (page) {
                0 -> sortedLocalSongs
                1 -> sortedCloudSongs
                else -> emptyList()
            }
            val pageIndex = when (page) {
                0 -> localIndex
                1 -> cloudIndex
                else -> null
            }
            val pageSortKey = if (page == 1) cloudSortKey else localSortKey
            val pageSortDescending = if (page == 1) cloudSortDescending else localSortDescending

            val showAlphabetIndex = page <= 1 &&
                libraryColumns == 1 &&
                pageSortKey.hasAlphabetSections &&
                pageSongs.isNotEmpty() &&
                !multiSelect
            val alphabetSections = remember(pageSortDescending) {
                if (pageSortDescending) AlphabetSections.asReversed() else AlphabetSections
            }

            val rowEndInset = if (libraryColumns == 1) AlphabetSideBarWidth else 0.dp
            val pageLoading = page == 1 && cloudLoading

            val listFade = rememberContentFade(pageSongs)
            val visibleSongs = listFade.shown

            val rows = if (pageSongs.isNotEmpty()) pageSongs else visibleSongs
            val listSignature = when (page) {
                0 -> "local-${localSortKey.ordinal}-$localSortDescending"
                1 -> "cloud-${cloudSortKey.ordinal}-$cloudSortDescending"
                else -> "folders"
            }

            var appliedSignature by remember { mutableStateOf(listSignature) }
            SideEffect {
                if (appliedSignature != listSignature) {
                    appliedSignature = listSignature
                    resolvedScrollBehavior.state.contentOffset = 0f
                    resolvedScrollBehavior.state.heightOffset = 0f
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
                                    resolvedScrollBehavior.state.overscrollOffset = offset
                                })
                                .nestedScroll(resolvedScrollBehavior.nestedScrollConnection)
                                .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove),
                            contentPadding = PaddingValues(
                                top = topInset,

                                bottom = bottomInset + LibraryBottomGap,
                            ),
                        ) {
                            if (page == 2) {
                                folderPage(
                                    folders = folders,
                                    cardShape = folderCardShape,
                                    cardColors = folderCardColors,
                                    onOpenFolder = onOpenFolder,
                                    onLongPressFolder = { hideFolderTarget = it },
                                )
                            } else {
                                libraryPage(
                                    page = page,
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
                                scrollBehavior = resolvedScrollBehavior,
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
                val empty = if (page == 2) folders.isEmpty() else rows.isEmpty() && !pageLoading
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
                            icon = when (page) {
                                0 -> MiuixIcons.Symbol.FileDownloads.toImageVector()
                                1 -> MiuixIcons.Symbol.CloudFill.toImageVector()
                                else -> MiuixIcons.Symbol.FolderFill.toImageVector()
                            },
                            text = when (page) {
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
