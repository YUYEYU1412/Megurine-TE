package moe.megurine.music.ui.activities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import moe.megurine.music.music.Song
import top.yukonga.miuix.kmp.nav.core.NavKey

internal val TAB_TITLES = listOf("首页", "榜单", "曲库", "我的")
internal val LIBRARY_TAB_TITLES = listOf("本地", "云端", "文件夹")

internal const val PlayerPageShrink = 0.15f
internal const val PlayerPageMaxBlurPx = 36f

internal sealed interface MusicRoute : NavKey {
    val navId: Long
    data class Artist(
        val name: String,
        val id: String = "",
        val initialCover: String = "",
        override val navId: Long = 0L,
    ) : MusicRoute
    data class Album(
        val name: String,
        val artist: String,
        val albumId: String = "",
        val albumMid: String = "",
        val initialCover: String = "",
        override val navId: Long = 0L,
    ) : MusicRoute
    data class PlaylistDetail(val playlistId: String, override val navId: Long = 0L) : MusicRoute

    data class FolderSongs(
        val path: String,
        val name: String,
        val isCloud: Boolean = false,
        override val navId: Long = 0L,
    ) : MusicRoute
    data class Playlists(override val navId: Long = 0L) : MusicRoute
    data class SettingsHome(override val navId: Long = 0L) : MusicRoute
    data class OnlinePlaylist(
        val playlistId: String,
        val playlistName: String,
        val initialCover: String = "",
        override val navId: Long = 0L,
    ) : MusicRoute
    data class Favorites(override val navId: Long = 0L) : MusicRoute
    data class FollowedArtists(override val navId: Long = 0L) : MusicRoute

    data class HiddenSongs(override val navId: Long = 0L) : MusicRoute
    data class HiddenFolders(override val navId: Long = 0L) : MusicRoute
    data class Wallpaper(override val navId: Long = 0L) : MusicRoute
    data class PlayerSettings(override val navId: Long = 0L) : MusicRoute
    data class LyricsSettings(override val navId: Long = 0L) : MusicRoute
    data class DesktopLyricSettings(override val navId: Long = 0L) : MusicRoute
    data class PlaybackSettings(override val navId: Long = 0L) : MusicRoute
    data class Equalizer(override val navId: Long = 0L) : MusicRoute
    data class SourceSettings(override val navId: Long = 0L) : MusicRoute
    data class LocalAlbumDetail(val album: String, override val navId: Long = 0L) : MusicRoute
    data class DownloadSettings(override val navId: Long = 0L) : MusicRoute
    data class DataSettings(override val navId: Long = 0L) : MusicRoute
    data class LabSettings(override val navId: Long = 0L) : MusicRoute
    data class ScanMusic(override val navId: Long = 0L) : MusicRoute
    data class CloudServerSettings(override val navId: Long = 0L) : MusicRoute
    data class AboutApp(override val navId: Long = 0L) : MusicRoute
    data class CheckUpdate(override val navId: Long = 0L) : MusicRoute
    data class TagEditor(val song: Song, override val navId: Long = 0L) : MusicRoute
}

internal data object RootRoute : NavKey
