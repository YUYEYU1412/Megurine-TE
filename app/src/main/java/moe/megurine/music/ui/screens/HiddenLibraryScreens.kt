package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.AppActions
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import moe.megurine.music.music.store.HiddenLibrary
import moe.megurine.music.ui.components.EmptyState
import moe.megurine.music.ui.components.SongPairRow
import moe.megurine.music.ui.components.TrackCoverSize
import moe.megurine.music.ui.components.TrackRow
import moe.megurine.music.ui.effects.ContentFadeMillis
import moe.megurine.music.ui.effects.contentFade
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.rememberSquircleShape
import moe.megurine.music.ui.effects.rememberContentFade
import moe.megurine.music.ui.utils.songColumns
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.FileDownloads
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun HiddenSongsScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val appActions = LocalAppActions.current
    val localSongs by appActions.local.songs.collectAsStateWithLifecycle()
    val hiddenSongIds by HiddenLibrary.songIds.collectAsStateWithLifecycle()
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsStateWithLifecycle()
    val songs = remember(localSongs, hiddenSongIds, hiddenFolderPaths) {
        HiddenLibrary.hiddenSongs(localSongs, hiddenSongIds)
            .filterNot { HiddenLibrary.isFolderHidden(it.folderPath, hiddenFolderPaths) }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }
    HiddenEntryPage(
        title = "被隐藏的歌曲",
        onBack = onBack,
        backdrop = backdrop,
        entries = songs,
        key = { it.id },
        emptyIcon = MiuixIcons.Symbol.Music2.toImageVector(),
        emptyText = "没有隐藏的歌曲",
        onRestore = { HiddenLibrary.unhideSong(it.id) },
    ) { song, rowModifier, columns, onLongPress ->

        TrackRow(
            song = song,
            modifier = rowModifier,
            onClick = {},
            onMore = {},
            showMoreButton = false,
            showTrackDuration = false,
            showLocalBadge = false,
            showCloudBadge = false,
            onLongPress = onLongPress,
            contentPadding = if (columns >= 2) {
                PaddingValues(vertical = 8.dp)
            } else {
                PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp)
            },
        )
    }
}

@Composable
fun HiddenFoldersScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val hiddenFolderPaths by HiddenLibrary.folders.collectAsStateWithLifecycle()
    val folders = remember(hiddenFolderPaths) {
        hiddenFolderPaths.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
    HiddenEntryPage(
        title = "被隐藏的文件夹",
        onBack = onBack,
        backdrop = backdrop,
        entries = folders,
        key = { it },
        emptyIcon = MiuixIcons.Symbol.FolderFill.toImageVector(),
        emptyText = "没有隐藏的文件夹",
        onRestore = { HiddenLibrary.unhideFolder(it) },
    ) { path, rowModifier, columns, onLongPress ->
        HiddenFolderRow(
            path = path,
            modifier = rowModifier,
            columns = columns,
            onLongPress = onLongPress,
        )
    }
}

private fun folderDisplayName(path: String, actions: AppActions): String {
    val normalized = path.trimEnd('/')
    if (normalized.equals(downloadFolderPath(actions), ignoreCase = true)) return "下载文件夹"
    return normalized.substringAfterLast('/').ifBlank { normalized }
}

@Composable
private fun <T> HiddenEntryPage(
    title: String,
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    entries: List<T>,
    key: (T) -> String,
    emptyIcon: ImageVector,
    emptyText: String,
    onRestore: (T) -> Unit,
    row: @Composable (item: T, modifier: Modifier, columns: Int, onLongPress: () -> Unit) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val listFade = rememberContentFade(entries)
    val shown = listFade.shown
    val columns = songColumns()

    var fadingKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(fadingKey) {
        val target = fadingKey ?: return@LaunchedEffect
        delay(RestoreFadeMs.toLong())
        val entry = entries.firstOrNull { key(it) == target }
        if (entry != null) onRestore(entry) else fadingKey = null
    }

    val rows = if (entries.isNotEmpty()) entries else shown

    LaunchedEffect(rows) {
        val target = fadingKey ?: return@LaunchedEffect
        if (rows.none { key(it) == target }) fadingKey = null
    }

    val emptyAlpha by animateFloatAsState(
        targetValue = if (rows.isEmpty()) 1f else 0f,
        animationSpec = tween(ContentFadeMillis, easing = FastOutSlowInEasing),
        label = "hiddenEmptyFade",
    )

    DetailPage(
        title = title,
        onBack = onBack,
        backdrop = backdrop,
        listState = listState,
        listModifier = Modifier.contentFade(listFade),
        header = {},

        body = if (rows.isEmpty()) {
            { topInset, _ ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(emptyAlpha)
                        .padding(top = topInset, bottom = secondaryBottomInset()),
                ) {
                    EmptyState(icon = emptyIcon, text = emptyText)
                }
            }
        } else {
            null
        },
    ) {
        if (rows.isNotEmpty()) {
            if (columns > 1) {
                itemsIndexed(
                    rows.chunked(columns),
                    key = { _, group -> key(group.first()) },
                ) { groupIndex, group ->
                    SongPairRow(
                        pair = group,
                        startIndex = groupIndex * columns,
                        columns = columns,
                    ) { _, entry ->
                        HiddenRowCell(
                            entry = entry,
                            columns = columns,
                            fading = fadingKey == key(entry),
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (fadingKey == null) fadingKey = key(entry)
                            },
                            row = row,
                        )
                    }
                }
            } else {
                items(rows, key = { key(it) }) { entry ->
                    HiddenRowCell(
                        entry = entry,
                        columns = columns,

                        modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
                        fading = fadingKey == key(entry),
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (fadingKey == null) fadingKey = key(entry)
                        },
                        row = row,
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> HiddenRowCell(
    entry: T,
    columns: Int,
    fading: Boolean,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable (item: T, modifier: Modifier, columns: Int, onLongPress: () -> Unit) -> Unit,
) {
    val alpha by animateFloatAsState(
        targetValue = if (fading) 0f else 1f,
        animationSpec = tween(RestoreFadeMs),
        label = "hiddenRowFade",
    )
    row(entry, modifier.alpha(alpha), columns, onLongPress)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HiddenFolderRow(
    path: String,
    modifier: Modifier = Modifier,
    columns: Int = 1,
    onLongPress: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scheme = MiuixTheme.colorScheme
    val isDownload = path.trimEnd('/').equals(downloadFolderPath(LocalAppActions.current), ignoreCase = true)
    val tileShape = rememberSquircleShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                },
            )
            .padding(
                start = if (columns >= 2) 0.dp else 16.dp,
                top = 8.dp,
                end = if (columns >= 2) 0.dp else 16.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(TrackCoverSize)
                .cardGlass(tileShape),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                imageVector = if (isDownload) {
                    MiuixIcons.Symbol.FileDownloads.toImageVector()
                } else {
                    MiuixIcons.Symbol.FolderFill.toImageVector()
                },
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(scheme.onSurface),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = folderDisplayName(path, LocalAppActions.current),
                color = scheme.onSurface,
                style = MiuixTheme.textStyles.headline2,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = path,
                color = scheme.onSurfaceVariantSummary,
                style = MiuixTheme.textStyles.footnote1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val RestoreFadeMs = 200
