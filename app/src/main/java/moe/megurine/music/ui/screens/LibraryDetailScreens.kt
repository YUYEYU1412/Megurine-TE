package moe.megurine.music.ui.screens
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlinx.coroutines.launch
import moe.megurine.music.music.CoverResolver
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.music.LocalFixedWallpaperBackdrop
import moe.megurine.music.music.LocalIsWideScreen
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.LocalRailContentInset
import moe.megurine.music.music.LocalRailObstructionStart
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.PlaylistCoverStore
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongText
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.WallpaperBackground
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.music.WebDavApi
import moe.megurine.music.music.matchesAlbum
import moe.megurine.music.ui.components.AlphabetSideBar
import moe.megurine.music.ui.components.AlphabetSideBarWidth
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.components.EmptyHint
import moe.megurine.music.ui.components.GlassMenuOption
import moe.megurine.music.ui.components.GlassMenuSection
import moe.megurine.music.ui.components.GlassMenuSectionsPopup
import moe.megurine.music.ui.components.GlassTopBarBandDefaults
import moe.megurine.music.ui.components.GlassTopBarBandHost
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.components.LocalSheetContentBottomInset
import moe.megurine.music.ui.components.LocalTrackNumberBadgeColors
import moe.megurine.music.ui.components.LocalTrackNumberBadgeStyle
import moe.megurine.music.ui.components.RefreshIndicator
import moe.megurine.music.ui.components.SelectionAction
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SheetCardAlpha
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.StableTopAppBarInset
import moe.megurine.music.ui.components.TopBarIcon
import moe.megurine.music.ui.components.TopBarSlotGlassButton
import moe.megurine.music.ui.components.TopBarSlotSwap
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.components.rememberGlassTopBarBandStrength
import moe.megurine.music.ui.components.rememberPlaylistCoverPick
import moe.megurine.music.ui.components.stableTopAppBarHorizontalInsets
import moe.megurine.music.ui.components.toTopBarVector
import moe.megurine.music.ui.effects.ContentFadeState
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.LocalActiveBackdrop
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.LocalCardGlassStyle
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.effects.rememberContentFade
import moe.megurine.music.ui.effects.rememberLoadingAlpha
import moe.megurine.music.ui.player.ShuffleIcon
import moe.megurine.music.ui.player.bottomBarAreaHeight
import moe.megurine.music.ui.player.smoothstep
import moe.megurine.music.ui.theme.miuixLocalColors
import moe.megurine.music.ui.utils.AlphabetSections
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortTarget
import moe.megurine.music.ui.utils.hasAlphabetSections
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.songColumns
import moe.megurine.music.ui.utils.sortedForLibraryIndexed
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Cutout
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.FileDownloads
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    onBack: () -> Unit,
    onOpenSearch: (List<Song>) -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song, Boolean) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onExport: (() -> Unit)? = null,
    onBatchAddToPlaylist: (List<Song>) -> Unit = {},
    onBatchAddToQueue: (List<Song>) -> Unit = {},
) {
    val playlists by MusicLibrary.playlists.collectAsState()
    val playlist = playlists.firstOrNull { it.id == playlistId }
    val hiddenSongIds by HiddenLibrary.songIds.collectAsState()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsState()

    val songs = remember(playlist?.songs, hiddenSongIds, hiddenFolderPaths) {
        HiddenLibrary.visibleSongs(playlist?.songs.orEmpty(), hiddenSongIds, hiddenFolderPaths)
    }

    val listFade = rememberContentFade(songs)
    val shownSongs = listFade.shown
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val pickCover = rememberPlaylistCoverPick()
    val columns = songColumns()
    val cover = remember(playlist?.cover, songs) {
        playlist?.cover?.ifBlank { null }
            ?: songs.firstOrNull()?.let { StreamApi.coverUrl(it, CoverSize.SMALL.request) }?.ifBlank { null }
    }

    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val multiSelect = selecting
    fun exitSelect() {
        selecting = false
        selectedIds = emptySet()
    }
    BackHandler(enabled = multiSelect) { exitSelect() }
    var confirmDelete by remember { mutableStateOf(false) }
    val allSelected = songs.isNotEmpty() && songs.all { it.id in selectedIds }
    fun toggleSelectAll() {
        selectedIds = if (allSelected) emptySet() else songs.map { it.id }.toSet()
    }
    LaunchedEffect(selectedIds, songs, selecting) {
        if (!selecting) {
            onSelectionChange(null)
            return@LaunchedEffect
        }
        val picked = songs.filter { it.id in selectedIds }
        val hasPicked = picked.isNotEmpty()
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = listOf(
                    SelectionAction(
                        label = "添加到",
                        icon = MiuixIcons.Symbol.AddCircle.toImageVector(),
                        enabled = hasPicked,
                    ) { onBatchAddToPlaylist(picked) },
                    SelectionAction(
                        label = "加入队列",
                        icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                        enabled = hasPicked,
                    ) {
                        onBatchAddToQueue(picked)
                        exitSelect()
                    },
                    SelectionAction(
                        label = "删除",
                        icon = MiuixIcons.Symbol.Delete.toImageVector(),
                        tint = scheme.error,
                        enabled = hasPicked,
                    ) { confirmDelete = true },
                ),
                selectAllAction = SelectionAction(
                    label = if (allSelected) "取消全选" else "全选",
                    icon = MiuixIcons.Symbol.SelectAll.toTopBarVector(),
                    tint = if (allSelected) scheme.primary else Color.Unspecified,
                ) { toggleSelectAll() },
                onExit = { exitSelect() },
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    val listState = rememberLazyListState()
    var dragOrder by remember(shownSongs) { mutableStateOf<List<Song>?>(null) }
    val displaySongs = dragOrder ?: shownSongs
    val reorderState = rememberReorderableLazyListState(lazyListState = listState, onMove = { from: LazyListItemInfo, to: LazyListItemInfo ->
        val base = dragOrder ?: songs
        val fromIndex = from.index - DetailLeadingItemCount
        val toIndex = to.index - DetailLeadingItemCount
        if (fromIndex in base.indices && toIndex in base.indices && fromIndex != toIndex) {
            val next = base.toMutableList()
            next.add(toIndex, next.removeAt(fromIndex))
            dragOrder = next
        }
    })

    var confirmRemoveCover by remember { mutableStateOf(false) }
    val hasCustomCover = !playlist?.cover.isNullOrBlank()

    val topSelectAllAction: @Composable () -> Unit = {
        TopBarSlotGlassButton(
            onClick = { toggleSelectAll() },
        ) {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.SelectAll,
                contentDescription = if (allSelected) "取消全选" else "全选",
                tint = (if (allSelected) scheme.primary else Color.Unspecified).takeOrElse { MiuixTheme.colorScheme.onSurface },
            )
        }
    }

    val endActionWidth = 44.dp

    val searchAction: @Composable () -> Unit = {
        TopBarSlotGlassButton(onClick = { onOpenSearch(songs) }) {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.Search,
                contentDescription = "搜索歌单歌曲",
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    DetailPage(
        title = playlist?.name ?: "歌单",
        onBack = onBack,
        backdrop = backdrop,
        compactTitle = true,
        autoHideTitle = true,
        autoHideTitleInWideScreen = true,
        listState = listState,

        listModifier = Modifier.contentFade(listFade),
        endAction = searchAction,
        endActionSelecting = topSelectAllAction,
        endActionWidth = endActionWidth,
        multiSelect = multiSelect,
        selectionCount = selectedIds.size,
        onExitMultiSelect = { exitSelect() },
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            pickCover(playlistId)
                        },
                    ),
                ) {
                    if (cover == null) {
                        EmptyCoverCard(
                            icon = MiuixIcons.Symbol.Item.toImageVector(),
                            iconAlpha = 0.35f,
                        )
                    } else {
                        NetCover(
                            url = cover,
                            modifier = Modifier.size(96.dp),
                            corner = 20.dp,
                            maxSize = CoverSize.SMALL.decode,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = playlist?.name ?: "歌单",
                        color = scheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${songs.size} 首歌曲",
                        color = scheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = { if (songs.isNotEmpty()) onPlay(songs, 0) },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                contentDescription = "播放全部",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (songs.isNotEmpty()) onShuffle(songs)
                            },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = ShuffleIcon,
                                contentDescription = "随机播放",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                        if (onExport != null) {
                            IconButton(
                                onClick = { onExport() },
                                minHeight = 35.dp,
                                minWidth = 35.dp,
                                backgroundColor = scheme.secondaryContainer,
                            ) {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    imageVector = MiuixIcons.Symbol.Forward.toImageVector(),
                                    contentDescription = "导出歌单",
                                    tint = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                        if (hasCustomCover) {
                            IconButton(
                                onClick = { confirmRemoveCover = true },
                                minHeight = 35.dp,
                                minWidth = 35.dp,
                                backgroundColor = scheme.secondaryContainer,
                            ) {
                                Icon(
                                    modifier = Modifier.size(20.dp),
                                    imageVector = MiuixIcons.Symbol.Cutout.toImageVector(),
                                    contentDescription = "清除封面",
                                    tint = scheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) {
        if (shownSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 100.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LibraryEmptyState(
                        icon = MiuixIcons.Symbol.Music2.toImageVector(),
                        text = "歌单还没有歌曲",
                    )
                }
            }
        } else {
            songRows(
                songs = displaySongs,
                columns = columns,
                multiSelect = multiSelect,
                selectedIds = selectedIds,
                onToggleSelect = { song ->
                    selectedIds = if (song.id in selectedIds) {
                        selectedIds - song.id
                    } else {
                        selectedIds + song.id
                    }
                },
                onPlayAt = { index -> onPlay(displaySongs, index) },
                onMore = { song -> onMore(song, true) },
                onLongPress = { song ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    selecting = true
                    selectedIds = selectedIds + song.id
                },
                reorderState = if (columns == 1) reorderState else null,
                onReorderSettled = {
                    dragOrder?.let { MusicLibrary.applyPlaylistOrder(playlistId, it) }
                },
            )
        }
    }

    }

    ConfirmDialog(
        show = confirmDelete,
        title = "删除歌曲",
        summary = "是否删除这些歌曲？",
        onConfirm = {
            confirmDelete = false
            val targets = songs.filter { it.id in selectedIds }
            targets.forEach { MusicLibrary.removeSongFromPlaylist(playlistId, it.id) }
            exitSelect()
        },
        onDismiss = { confirmDelete = false },
        backdrop = rememberPopupBackdrop(),
    )

    ConfirmDialog(
        show = confirmRemoveCover,
        title = "删除歌单封面",
        summary = "确认移除歌单封面吗？移除后歌单封面将显示第一首歌曲的专辑封面",
        confirmText = "确定",
        onConfirm = {
            confirmRemoveCover = false
            val old = MusicLibrary.playlist(playlistId)?.cover.orEmpty()
            MusicLibrary.setPlaylistCover(playlistId, "")
            PlaylistCoverStore.delete(old)
            Toast.makeText(context, "已移除歌单封面", Toast.LENGTH_SHORT).show()
        },
        onDismiss = { confirmRemoveCover = false },
        backdrop = rememberPopupBackdrop(),
    )
}

@Composable
fun FolderSongsScreen(
    folderPath: String,
    folderName: String,
    isCloud: Boolean = false,
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onMore: (Song) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onBatchAddToPlaylist: (List<Song>) -> Unit = {},
    onBatchAddToQueue: (List<Song>) -> Unit = {},
    onRequestDelete: (List<Song>) -> Unit = {},
) {
    val localSongs by LocalLibrary.songs.collectAsState()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsState()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsState()
    var cloudFolderSongs by remember { mutableStateOf(emptyList<Song>()) }
    val folderSongs = remember(localSongs, cloudFolderSongs, folderPath, isCloud, hiddenSongIds, hiddenFolderPaths) {
        val target = folderPath.trimEnd('/')
        if (isCloud) {
            cloudFolderSongs.filter { it.folderPath.trimEnd('/').equals(target, ignoreCase = true) }
        } else {
            localSongs.filter {
                it.folderPath.trimEnd('/').equals(target, ignoreCase = true) &&
                    !HiddenLibrary.isHidden(it, hiddenSongIds, hiddenFolderPaths)
            }
        }
    }
    LaunchedEffect(isCloud) {
        if (isCloud) cloudFolderSongs = WebDavApi.listSongs().getOrNull().orEmpty()
    }
    val folderSort by MusicLibrary.librarySort.collectAsState()
    val sortKey = folderSort.folder.key
    val sortDescending = folderSort.folder.descending

    val indexedSongs = remember(folderSongs, sortKey, sortDescending) {
        folderSongs.sortedForLibraryIndexed(sortKey, sortDescending)
    }
    val songs = indexedSongs.songs
    val isDownload = isDownloadFolder(folderPath)

    val listFade = rememberContentFade(songs)
    val shownSongs = listFade.shown
    val columns = songColumns()
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val multiSelect = selecting
    fun exitSelect() {
        selecting = false
        selectedIds = emptySet()
    }
    BackHandler(enabled = multiSelect) { exitSelect() }
    var confirmHide by remember { mutableStateOf(false) }

    val allSelected = songs.isNotEmpty() && songs.all { it.id in selectedIds }
    fun toggleSelectAll() {
        selectedIds = if (allSelected) emptySet() else songs.map { it.id }.toSet()
    }

    LaunchedEffect(selectedIds, songs, selecting) {
        if (!selecting) {
            onSelectionChange(null)
            return@LaunchedEffect
        }
        val picked = songs.filter { it.id in selectedIds }
        val hasPicked = picked.isNotEmpty()
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = listOf(
                    SelectionAction(
                        label = "添加到",
                        icon = MiuixIcons.Symbol.AddCircle.toImageVector(),
                        enabled = hasPicked,
                    ) { onBatchAddToPlaylist(picked) },
                    SelectionAction(
                        label = "加入队列",
                        icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                        enabled = hasPicked,
                    ) {
                        onBatchAddToQueue(picked)
                        exitSelect()
                    },
                    *buildList {
                        if (!isCloud) {
                            add(
                                SelectionAction(
                                    label = "隐藏",
                                    icon = MiuixIcons.Symbol.Hide.toImageVector(),
                                    enabled = hasPicked,
                                ) {
                                    confirmHide = true
                                },
                            )
                            add(
                                SelectionAction(
                                    label = "删除",
                                    icon = MiuixIcons.Symbol.Delete.toImageVector(),
                                    tint = scheme.error,
                                    enabled = hasPicked,
                                ) {
                                    onRequestDelete(picked)
                                    exitSelect()
                                },
                            )
                        }
                    }.toTypedArray(),
                ),
                selectAllAction = SelectionAction(
                    label = if (allSelected) "取消全选" else "全选",
                    icon = MiuixIcons.Symbol.SelectAll.toTopBarVector(),
                    tint = if (allSelected) scheme.primary else Color.Unspecified,
                ) { toggleSelectAll() },
                onExit = { exitSelect() },
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    val listState = rememberLazyListState()
    val sortAnchor = rememberGlassPopupAnchor()
    var sortExpanded by remember { mutableStateOf(false) }

    val showAlphabetIndex = columns == 1 &&
        !multiSelect &&
        songs.isNotEmpty() &&
        sortKey.hasAlphabetSections
    val alphabetSections = remember(sortDescending) {
        if (sortDescending) AlphabetSections.asReversed() else AlphabetSections
    }

    ConfirmDialog(
        show = confirmHide,
        title = "隐藏歌曲",
        summary = "是否要隐藏${selectedIds.size}首歌曲？",
        confirmText = "隐藏",
        onConfirm = {
            val picked = songs.filter { it.id in selectedIds }
            confirmHide = false
            exitSelect()
            HiddenLibrary.hideSongs(picked)
        },
        onDismiss = { confirmHide = false },
        backdrop = rememberPopupBackdrop(),
    )

    val sortAction: (@Composable () -> Unit)? = if (songs.isEmpty()) {
        null
    } else {
        {
            TopBarSlotGlassButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    sortExpanded = !sortExpanded
                },
                modifier = Modifier.glassPopupAnchor(
                    anchor = sortAnchor,
                    cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                    floating = true,
                ),
            ) {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.Tune,
                    contentDescription = "排序方式",
                    modifier = Modifier.glassPopupAnchorContent(sortAnchor),
                    tint = scheme.onSurface,
                )
            }
        }
    }

    DetailPage(
        title = folderName,
        onBack = onBack,
        backdrop = backdrop,
        compactTitle = true,
        autoHideTitle = true,
        autoHideTitleInWideScreen = true,
        listState = listState,
        listModifier = Modifier.contentFade(listFade),
        multiSelect = multiSelect,
        selectionCount = selectedIds.size,
        onExitMultiSelect = { exitSelect() },
        endAction = sortAction,
        endActionSelecting = {
            TopBarSlotGlassButton(
                onClick = { toggleSelectAll() },
            ) {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.SelectAll,
                    contentDescription = if (allSelected) "取消全选" else "全选",
                    tint = (if (allSelected) scheme.primary else Color.Unspecified)
                        .takeOrElse { scheme.onSurface },
                )
            }
        },
        overlay = {
            if (showAlphabetIndex) {
                AlphabetSideBar(
                    sectionIndexMap = indexedSongs.sectionIndexMap,
                    itemCount = shownSongs.size,
                    scrollStateKey = listState,
                    isAtTarget = { target ->
                        listState.firstVisibleItemIndex == target &&
                            listState.firstVisibleItemScrollOffset == 0
                    },
                    scrollToItem = { target -> listState.scrollToItem(target) },
                    sections = alphabetSections,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 2.dp),
                )
            }
        },
        header = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EmptyCoverCard(
                    icon = if (isDownload) {
                        MiuixIcons.Symbol.FileDownloads.toImageVector()
                    } else {
                        MiuixIcons.Symbol.FolderFill.toImageVector()
                    },
                    iconAlpha = 0.45f,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = folderName,
                    color = scheme.onSurface,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${songs.size} 首歌曲",
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = folderPath,
                    color = scheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote2,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(16.dp))
            }
        },
    ) {
        if (shownSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 100.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LibraryEmptyState(
                        icon = if (isDownload) {
                            MiuixIcons.Symbol.FileDownloads.toImageVector()
                        } else {
                            MiuixIcons.Symbol.FolderFill.toImageVector()
                        },
                        text = "文件夹里还没有歌曲",
                    )
                }
            }
        } else {
            songRows(
                songs = shownSongs,
                columns = columns,
                multiSelect = multiSelect,
                endInset = if (columns == 1) AlphabetSideBarWidth else 0.dp,
                selectedIds = selectedIds,
                onToggleSelect = { song ->
                    selectedIds = if (song.id in selectedIds) {
                        selectedIds - song.id
                    } else {
                        selectedIds + song.id
                    }
                },
                onPlayAt = { index -> onPlay(shownSongs, index) },
                onMore = { song -> onMore(song) },
                onLongPress = { song ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    selecting = true
                    selectedIds = selectedIds + song.id
                },
                showLocalBadge = false,
            )
        }
    }

    GlassMenuSectionsPopup(
        expanded = sortExpanded,
        anchor = sortAnchor,
        anchorContent = {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.Tune,
                contentDescription = null,
                tint = scheme.onSurface,
            )
        },
        backdrop = backdrop,
        onDismiss = { sortExpanded = false },
        sections = listOf(
            GlassMenuSection(
                options = LibrarySortKey.values().map { key ->
                    GlassMenuOption(
                        label = key.label,
                        selected = key == sortKey,
                    ) {
                        MusicLibrary.setLibrarySort(
                            target = LibrarySortTarget.FOLDER,
                            key = key,
                            descending = sortDescending,
                        )
                    }
                },
            ),
            GlassMenuSection(
                options = listOf(
                    GlassMenuOption(
                        label = "倒序",
                        selected = sortDescending,
                    ) {
                        MusicLibrary.setLibrarySort(
                            target = LibrarySortTarget.FOLDER,
                            key = sortKey,
                            descending = !sortDescending,
                        )
                    },
                ),
            ),
        ),
    )
}

@Composable
fun FavoritesScreen(
    onBack: () -> Unit,
    onOpenSearch: (List<Song>) -> Unit,
    backdrop: LayerBackdrop,
    onPlay: (List<Song>, Int) -> Unit,
    onShuffle: (List<Song>) -> Unit = {},
    onMore: (Song) -> Unit,
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onBatchAddToPlaylist: (List<Song>) -> Unit = {},
    onBatchAddToQueue: (List<Song>) -> Unit = {},
) {
    val favorites by MusicLibrary.favorites.collectAsState()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsState()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsState()

    val songs = remember(favorites, hiddenSongIds, hiddenFolderPaths) {
        HiddenLibrary.visibleSongs(favorites, hiddenSongIds, hiddenFolderPaths)
    }

    val listFade = rememberContentFade(songs)
    val shownSongs = listFade.shown
    val favoriteColumns = songColumns()
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val multiSelect = selecting
    fun exitSelect() {
        selecting = false
        selectedIds = emptySet()
    }
    BackHandler(enabled = multiSelect) { exitSelect() }

    val allSelected = songs.isNotEmpty() && songs.all { it.id in selectedIds }
    fun toggleSelectAll() {
        selectedIds = if (allSelected) emptySet() else songs.map { it.id }.toSet()
    }

    var confirmUnfavorite by remember { mutableStateOf(false) }
    LaunchedEffect(selectedIds, songs, selecting) {
        if (!selecting) {
            onSelectionChange(null)
            return@LaunchedEffect
        }
        val picked = songs.filter { it.id in selectedIds }
        val hasPicked = picked.isNotEmpty()
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = listOf(
                    SelectionAction(
                        label = "添加到",
                        icon = MiuixIcons.Symbol.AddCircle.toImageVector(),
                        enabled = hasPicked,
                    ) { onBatchAddToPlaylist(picked) },
                    SelectionAction(
                        label = "加入队列",
                        icon = MiuixIcons.Symbol.Playlist.toImageVector(),
                        enabled = hasPicked,
                    ) {
                        onBatchAddToQueue(picked)
                        exitSelect()
                    },
                    SelectionAction(
                        label = "删除",
                        icon = MiuixIcons.Symbol.Delete.toImageVector(),
                        tint = scheme.error,
                        enabled = hasPicked,
                    ) { confirmUnfavorite = true },
                ),
                selectAllAction = SelectionAction(
                    label = if (allSelected) "取消全选" else "全选",
                    icon = MiuixIcons.Symbol.SelectAll.toTopBarVector(),
                    tint = if (allSelected) scheme.primary else Color.Unspecified,
                ) { toggleSelectAll() },
                onExit = { exitSelect() },
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    val listState = rememberLazyListState()
    var dragOrder by remember(shownSongs) { mutableStateOf<List<Song>?>(null) }
    val displaySongs = dragOrder ?: shownSongs
    val reorderState = rememberReorderableLazyListState(lazyListState = listState, onMove = { from: LazyListItemInfo, to: LazyListItemInfo ->
        val base = dragOrder ?: songs
        val fromIndex = from.index - DetailLeadingItemCount
        val toIndex = to.index - DetailLeadingItemCount
        if (fromIndex in base.indices && toIndex in base.indices && fromIndex != toIndex) {
            val next = base.toMutableList()
            next.add(toIndex, next.removeAt(fromIndex))
            dragOrder = next
        }
    })

    val endActionWidth = 44.dp
    val searchAction: @Composable () -> Unit = {
        TopBarSlotGlassButton(onClick = { onOpenSearch(songs) }) {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.Search,
                contentDescription = "搜索收藏歌曲",
            )
        }
    }

    DetailPage(
        title = "我喜欢的歌曲",
        onBack = onBack,
        backdrop = backdrop,
        compactTitle = true,
        autoHideTitle = true,
        autoHideTitleInWideScreen = true,
        multiSelect = multiSelect,
        selectionCount = selectedIds.size,
        onExitMultiSelect = { exitSelect() },
        listState = listState,

        listModifier = Modifier.contentFade(listFade),
        endAction = searchAction,
        endActionWidth = endActionWidth,
        endActionSelecting = {
            TopBarSlotGlassButton(
                onClick = { toggleSelectAll() },
            ) {
                TopBarIcon(
                    symbol = MiuixIcons.Symbol.SelectAll,
                    contentDescription = if (allSelected) "取消全选" else "全选",
                    tint = (if (allSelected) scheme.primary else Color.Unspecified)
                        .takeOrElse { scheme.onSurface },
                )
            }
        },
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmptyCoverCard(
                    icon = MiuixIcons.Symbol.FavoritesFill.toImageVector(),
                    iconAlpha = 0.55f,
                )
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "我喜欢的歌曲",
                        color = scheme.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${songs.size} 首歌曲",
                        color = scheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (songs.isNotEmpty()) onPlay(songs, 0)
                            },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                contentDescription = "播放全部",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (songs.isNotEmpty()) onShuffle(songs)
                            },
                            minHeight = 35.dp,
                            minWidth = 35.dp,
                            backgroundColor = scheme.secondaryContainer,
                        ) {
                            Icon(
                                modifier = Modifier.size(20.dp),
                                imageVector = ShuffleIcon,
                                contentDescription = "随机播放",
                                tint = scheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        },
    ) {
        if (shownSongs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 100.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LibraryEmptyState(
                        icon = MiuixIcons.Symbol.FavoritesFill.toImageVector(),
                        text = "暂无收藏的歌曲",
                    )
                }
            }
        } else {
            songRows(
                songs = displaySongs,
                columns = favoriteColumns,
                multiSelect = multiSelect,
                selectedIds = selectedIds,
                onToggleSelect = { song ->
                    selectedIds = if (song.id in selectedIds) {
                        selectedIds - song.id
                    } else {
                        selectedIds + song.id
                    }
                },
                onPlayAt = { index -> onPlay(displaySongs, index) },
                onMore = { song -> onMore(song) },
                onLongPress = { song ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    selecting = true
                    selectedIds = selectedIds + song.id
                },
                reorderState = if (favoriteColumns == 1) reorderState else null,
                onReorderSettled = {
                    dragOrder?.let { MusicLibrary.applyFavoriteOrder(it) }
                },
            )
        }
    }

    ConfirmDialog(
        show = confirmUnfavorite,
        title = "取消收藏",
        summary = "是否取消收藏这些歌曲？",
        confirmText = "取消收藏",
        onConfirm = {
            confirmUnfavorite = false
            val targets = songs.filter { it.id in selectedIds }
            targets.forEach { MusicLibrary.removeFavorite(it.id) }
            exitSelect()
        },
        onDismiss = { confirmUnfavorite = false },
        backdrop = rememberPopupBackdrop(),
    )
}

internal fun LazyListScope.songRows(
    songs: List<Song>,
    columns: Int,
    multiSelect: Boolean,

    endInset: Dp = 0.dp,
    selectedIds: Set<String>,
    onToggleSelect: (Song) -> Unit,
    onPlayAt: (Int) -> Unit,
    onMore: (Song) -> Unit,
    onLongPress: (Song) -> Unit,

    reorderState: ReorderableLazyListState? = null,
    onReorderSettled: () -> Unit = {},

    showLocalBadge: Boolean = true,
) {
    if (columns > 1) {
        itemsIndexed(
            songs.chunked(columns),
            key = { _, group -> group.first().id },
        ) { groupIndex, group ->
            SongPairRow(
                pair = group,
                startIndex = groupIndex * columns,
                columns = columns,
            ) { index, song ->
                TrackRow(
                    song = song,
                    highlightCurrentSong = true,
                    onClick = { if (multiSelect) onToggleSelect(song) else onPlayAt(index) },
                    onMore = { onMore(song) },
                    selectionMode = multiSelect,
                    selected = song.id in selectedIds,
                    contentPadding = PaddingValues(vertical = 8.dp),
                    onLongPress = if (multiSelect) null else ({ onLongPress(song) }),
                    showLocalBadge = showLocalBadge,
                )
            }
        }
    } else {
        itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
            val row: @Composable (Modifier) -> Unit = { rowModifier ->
                TrackRow(
                    song = song,
                    modifier = rowModifier,
                    highlightCurrentSong = true,
                    onClick = { if (multiSelect) onToggleSelect(song) else onPlayAt(index) },
                    onMore = { onMore(song) },
                    selectionMode = multiSelect,
                    selected = song.id in selectedIds,
                    contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = endInset, bottom = 8.dp),
                    onLongPress = if (multiSelect) null else ({ onLongPress(song) }),
                    showLocalBadge = showLocalBadge,
                )
            }
            if (reorderState != null) {
                ReorderableItem(state = reorderState, key = song.id) {
                    row(
                        Modifier.longPressDraggableHandle(
                            enabled = multiSelect,
                            onDragStopped = onReorderSettled,
                        ),
                    )
                }
            } else {
                row(Modifier)
            }
        }
    }
}
