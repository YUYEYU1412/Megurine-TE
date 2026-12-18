package moe.megurine.music.ui.screens
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.NetCover
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.StreamApi
import moe.megurine.music.ui.basic.chipBounce
import moe.megurine.music.ui.basic.rememberChipBounce
import moe.megurine.music.ui.components.EmptyState
import moe.megurine.music.ui.components.MusicCoverPlaceholder
import moe.megurine.music.ui.components.SelectionAction
import moe.megurine.music.ui.components.SelectionBarState
import moe.megurine.music.ui.components.SharedViewDestination
import moe.megurine.music.ui.components.sharedViewSource
import moe.megurine.music.ui.components.rememberPlaylistCoverPick
import moe.megurine.music.ui.components.toTopBarVector
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.rememberContentFade
import moe.megurine.music.ui.utils.playlistColumns
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Rename
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun PlaylistScreen(
    onOpen: (Playlist) -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    scrollBehavior: ScrollBehavior? = null,
    onRename: (Playlist) -> Unit = {},
    onSelectionChange: (SelectionBarState?) -> Unit = {},
    onBatchDelete: (List<Playlist>) -> Unit = {},
) {
    val playlists by MusicLibrary.playlists.collectAsState()
    val scheme = MiuixTheme.colorScheme
    val playlistCols = playlistColumns()
    val haptic = LocalHapticFeedback.current
    val pickCover = rememberPlaylistCoverPick()

    val contentFade = rememberContentFade(playlists)
    val shownPlaylists = contentFade.shown

    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var deleteAnchor by remember { mutableIntStateOf(-1) }
    val motionScope = rememberCoroutineScope()

    var editing by remember { mutableStateOf(false) }
    val multiSelect = editing
    fun exitEdit() {
        editing = false
        selectedIds = emptySet()

        onSelectionChange(null)
    }
    BackHandler(enabled = multiSelect) { exitEdit() }

    LaunchedEffect(selectedIds, playlists, editing) {
        if (!editing) return@LaunchedEffect
        val picked = playlists.filter { it.id in selectedIds }
        val allSelected = playlists.isNotEmpty() && picked.size == playlists.size
        onSelectionChange(
            SelectionBarState(
                count = picked.size,
                actions = listOf(
                    SelectionAction(
                        label = "设置封面",
                        icon = MiuixIcons.Symbol.Image.toImageVector(),
                        enabled = picked.size == 1,
                    ) {
                        picked.singleOrNull()?.let { pickCover(it.id) }
                        exitEdit()
                    },
                    SelectionAction(
                        label = "重命名",
                        icon = MiuixIcons.Symbol.Rename.toImageVector(),
                        enabled = picked.size == 1,
                    ) {
                        picked.singleOrNull()?.let { onRename(it) }
                        exitEdit()
                    },
                    SelectionAction(
                        label = "删除",
                        icon = MiuixIcons.Symbol.Delete.toImageVector(),
                        tint = scheme.error,
                        enabled = picked.isNotEmpty(),
                    ) {
                        val removed = picked.map { it.id }.toSet()
                        val anchor = playlists.indexOfFirst { it.id in removed }
                        deleteAnchor = if (anchor >= 0) anchor else 0
                        onBatchDelete(picked)
                        exitEdit()

                        motionScope.launch {
                            delay(600)
                            deleteAnchor = -1
                        }
                    },
                ),
                selectAllAction = SelectionAction(
                    label = if (allSelected) "取消全选" else "全选",
                    icon = MiuixIcons.Symbol.SelectAll.toTopBarVector(),
                    tint = if (allSelected) scheme.primary else Color.Unspecified,
                ) {
                    selectedIds = if (allSelected) emptySet() else playlists.map { it.id }.toSet()
                },
                onExit = { exitEdit() },
            )
        )
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionChange(null) }
    }

    val gridState = rememberLazyGridState()

    var dragOrder by remember(shownPlaylists) { mutableStateOf<List<Playlist>?>(null) }
    val displayPlaylists = dragOrder ?: shownPlaylists
    val reorderBottomInset = secondaryBottomInset()
    val reorderThresholdPadding = remember(topInset, reorderBottomInset) {
        PaddingValues(top = topInset, bottom = reorderBottomInset)
    }
    val reorderState = rememberReorderableLazyGridState(
        lazyGridState = gridState,
        scrollThresholdPadding = reorderThresholdPadding,
        scrollThreshold = ReorderScrollThreshold,
    ) { from, to ->
        val base = dragOrder ?: shownPlaylists
        if (from.index in base.indices && to.index in base.indices && from.index != to.index) {
            val next = base.toMutableList()
            next.add(to.index, next.removeAt(from.index))
            dragOrder = next
        }
    }
    val insetModifier = modifier

    if (displayPlaylists.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            LibraryEmptyState(
                icon = MiuixIcons.Symbol.Item.toImageVector(),
                text = "没有歌单",
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(playlistCols),
        modifier = insetModifier
            .fillMaxSize()
            .contentFade(contentFade)
            .overScrollVertical(onOffsetChanged = { offset -> scrollBehavior?.state?.overscrollOffset = offset })
            .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove)
            .then(
                scrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) }
                    ?: Modifier
            ),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topInset,
            bottom = secondaryBottomInset(),
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(displayPlaylists, key = { _, p -> p.id }) { index, playlist ->
            ReorderableItem(
                state = reorderState,
                key = playlist.id,
                animateItemModifier = Modifier.animateItem(
                    fadeInSpec = tween(200),
                    placementSpec = if (deleteAnchor >= 0) {
                        tween<IntOffset>(
                            durationMillis = 260,
                            delayMillis = (abs(index - deleteAnchor) * 20).coerceAtMost(100),
                            easing = FastOutSlowInEasing,
                        )
                    } else {
                        spring<IntOffset>(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        )
                    },
                    fadeOutSpec = tween(260),
                ),
            ) {
                PlaylistCard(
                    playlist = playlist,
                    selected = playlist.id in selectedIds,
                    selectionMode = multiSelect,
                    dragModifier = Modifier.longPressDraggableHandle(
                        enabled = multiSelect,
                        onDragStopped = {
                            dragOrder?.let { MusicLibrary.applyPlaylistCardsOrder(it) }
                        },
                    ),
                    onClick = {
                        if (multiSelect) {
                            selectedIds = if (playlist.id in selectedIds) {
                                selectedIds - playlist.id
                            } else {
                                selectedIds + playlist.id
                            }
                        } else {
                            onOpen(playlist)
                        }
                    },
                    onLongPress = if (multiSelect) null else {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectedIds = setOf(playlist.id)
                            editing = true
                        }
                    },
                )
            }
        }
    }
    }
}

@Composable
internal fun LibraryEmptyState(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    EmptyState(icon = icon, text = text, modifier = modifier)
}

private val PlaylistCoverCorner = 12.dp

private val ReorderScrollThreshold = 64.dp

@Composable
internal fun PlaylistCard(
    playlist: Playlist,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    dragModifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val cover = remember(playlist.cover, playlist.songs) {
        playlist.cover.ifBlank {
            playlist.songs.firstOrNull()?.let {
                StreamApi.coverUrl(it, CoverSize.MEDIUM.request)
            }.orEmpty()
        }.ifBlank { null }
    }
    val cardShape = RoundedCornerShape(20.dp)
    val interaction = remember { MutableInteractionSource() }
    val bounce = rememberChipBounce(interaction)

    val cardModifier = dragModifier
        .fillMaxWidth()
        .then(if (selectionMode) Modifier else Modifier.chipBounce(bounce))
        .sharedViewSource(
            destination = SharedViewDestination.Playlist(playlist.id),
            sourceKey = "playlist:${playlist.id}",
            cornerRadius = 20.dp,
            shape = cardShape,
            enabled = !selectionMode,
            previewCover = cover,
        )
        .cardGlass(cardShape)
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
            onLongClick = onLongPress,
        )

    Card(
        cornerRadius = 20.dp,
        modifier = cardModifier,
        insideMargin = PaddingValues(8.dp),
        colors = cardGlassColors(),
    ) {
        Column(modifier = Modifier.alpha(if (selectionMode && !selected) 0.68f else 1f)) {
            Box {
                if (cover != null) {
                    NetCover(
                        url = cover,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(3f / 2f),
                        corner = PlaylistCoverCorner,
                        maxSize = CoverSize.MEDIUM.decode,
                    )
                } else {
                    PlaylistCoverPlaceholder(corner = PlaylistCoverCorner)
                }
                if (selectionMode) {
                    Checkbox(
                        state = if (selected) ToggleableState.On else ToggleableState.Off,
                        onClick = null,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(22.dp),
                    )
                }
            }
            Text(
                text = playlist.name,
                modifier = Modifier.padding(start = 6.dp, top = 12.dp),
                color = scheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${playlist.songs.size} 首",
                modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 6.dp),
                color = scheme.onSurfaceSecondary,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun PlaylistCoverPlaceholder(corner: Dp) {
    MusicCoverPlaceholder(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(3f / 2f),
        corner = corner,
        iconFraction = 0.5f,
    )
}
