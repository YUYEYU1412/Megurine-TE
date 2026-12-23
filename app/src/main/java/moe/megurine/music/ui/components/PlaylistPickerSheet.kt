package moe.megurine.music.ui.components
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.NetCover
import moe.megurine.music.ui.screens.LibraryEmptyState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme


@Composable
fun PlaylistPickerSheet(
    songs: List<Song>,
    onDismiss: () -> Unit,
    onPick: (List<Song>, Playlist) -> Unit,
    onCreateNew: (List<Song>) -> Unit,
) {
    val appActions = LocalAppActions.current
    var lastSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    if (songs.isNotEmpty()) lastSongs = songs
    val list by appActions.library.playlists.collectAsStateWithLifecycle()
    val scheme = MiuixTheme.colorScheme

    PickerSheet(
        visible = songs.isNotEmpty(),
        title = "加入歌单",
        onDismiss = onDismiss,
        contentPadding = PaddingValues(vertical = 8.dp),
        endAction = {
            TopBarGlassAction(
                imageVector = MiuixIcons.Symbol.Add.toTopBarVector(),
                description = "新建歌单",
                onClick = {
                    onCreateNew(lastSongs)
                    onDismiss()
                },
            )
        },
    ) {
        val target = lastSongs
        if (list.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                LibraryEmptyState(
                    icon = MiuixIcons.Symbol.Item.toImageVector(),
                    text = "没有歌单",
                )
            }
        } else {
            list.forEach { playlist ->
                val cover = remember(playlist.cover, playlist.songs) {
                    playlist.cover.ifBlank {
                        playlist.songs.firstOrNull()?.let {
                            appActions.stream.coverUrl(it, CoverSize.SMALL.request)
                        }.orEmpty()
                    }.ifBlank { null }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onPick(target, playlist); onDismiss() }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (cover != null) {
                        NetCover(
                            url = cover,
                            modifier = Modifier.size(44.dp),
                            corner = 6.dp,
                            maxSize = CoverSize.SMALL.decode,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(scheme.surfaceContainerHighest),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = playlist.name,
                            color = scheme.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${playlist.songs.size} 首歌曲",
                            color = scheme.onSurfaceVariantSummary,
                            fontSize = 13.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

