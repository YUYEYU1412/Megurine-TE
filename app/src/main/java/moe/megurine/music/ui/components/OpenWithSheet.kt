package moe.megurine.music.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.Song
import moe.megurine.music.music.plugin.PlayerBridge
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.OverseasMusic
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.symbol.toImageVector

/** 本地歌曲跳转到第三方播放器的入口（保留 v2.6.0 之前的功能）。 */
@Composable
internal fun OpenWithSheet(
    visible: Boolean,
    song: Song?,
    onDismiss: () -> Unit,
    backdrop: Backdrop? = null,
) {
    val context = LocalContext.current
    PickerSheet(
        visible = visible,
        title = "在其他播放器中打开",
        onDismiss = onDismiss,
        backdrop = backdrop,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        val target = song
        AppEntry(
            icon = MiuixIcons.Symbol.OverseasMusic.toImageVector(),
            text = "Melox",
            iconSize = AppIconSize * 1.18f,
        ) {
            onDismiss()
            if (target != null) PlayerBridge.launch(context, target, PlayerBridge.PACKAGE, "Melox")
        }
        AppEntry(
            icon = MiuixIcons.Symbol.Playlist.toImageVector(),
            text = "Halcyon",
        ) {
            onDismiss()
            if (target != null) PlayerBridge.launch(context, target, PlayerBridge.HALCYON_PACKAGE, "Halcyon")
        }
        AppEntry(
            icon = MiuixIcons.Symbol.Music1.toImageVector(),
            text = "椒盐音乐",
        ) {
            onDismiss()
            if (target != null) PlayerBridge.launch(context, target, PlayerBridge.SALT_PACKAGE, "椒盐音乐")
        }
    }
}
