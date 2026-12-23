package moe.megurine.music.ui.activities

import android.content.IntentSender
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.Song
import moe.megurine.music.music.playback.MediaCache
import moe.megurine.music.music.playback.PlayMode
import moe.megurine.music.music.plugin.PlayerBridge
import moe.megurine.music.music.store.LocalSongs
import moe.megurine.music.ui.actions.AppActions
import moe.megurine.music.ui.utils.AnimationBooster
import top.yukonga.miuix.kmp.nav.core.navBackStackOf

// 只覆盖"双击两下同一列表的两个不同入口"的极短窗口（人手双击通常 100~200ms）。
// 不能取转场时长(500ms)：用户进入设置页后 0.3~0.4s 内点子项会被误判成连点，
// 导致把刚 push 的设置页替换掉（返回直接跳过设置页，转场还要中途改栈而卡顿）。
private const val PUSH_COLLAPSE_MS = 200L

@Stable
internal class MainAppState(
    private val context: android.content.Context,
    private val haptic: HapticFeedback,
    private val scope: CoroutineScope,
    private val actions: AppActions,
) {
    val navBackStack = navBackStackOf(RootRoute)
    private var routeSeq = 0L
    private var lastPushedNavId = -1L
    private var lastPushAt = 0L
    var suppressDimNavId by mutableStateOf(-1L)
    var rematchRequest by mutableStateOf<SourceRematchRequest?>(null)
    var pendingDirectDelete by mutableStateOf<List<Song>>(emptyList())
    var pendingMediaDelete by mutableStateOf<List<Song>>(emptyList())
    var downloadDeleteConfirm by mutableStateOf<List<Song>?>(null)

    val route: MusicRoute? get() = navBackStack.lastOrNull() as? MusicRoute

    /** 判断两个路由是否指向同一个页面（忽略每次 push 生成的 navId）。 */
    private fun isSamePage(a: MusicRoute, b: MusicRoute): Boolean {
        if (a::class != b::class) return false
        return when (a) {
            is MusicRoute.Artist -> {
                b as MusicRoute.Artist
                a.name == b.name && a.id == b.id && a.pluginId == b.pluginId
            }
            is MusicRoute.Album -> {
                b as MusicRoute.Album
                a.name == b.name && a.artist == b.artist && a.albumId == b.albumId && a.albumMid == b.albumMid
            }
            is MusicRoute.PlaylistDetail -> a.playlistId == (b as MusicRoute.PlaylistDetail).playlistId
            is MusicRoute.FolderSongs -> {
                b as MusicRoute.FolderSongs
                a.path == b.path && a.isCloud == b.isCloud
            }
            is MusicRoute.OnlinePlaylist -> a.playlistId == (b as MusicRoute.OnlinePlaylist).playlistId
            is MusicRoute.LocalAlbumDetail -> a.album == (b as MusicRoute.LocalAlbumDetail).album
            else -> true
        }
    }

    fun pushRoute(target: MusicRoute) {
        val t0 = System.nanoTime()
        val top = navBackStack.lastOrNull() as? MusicRoute
        // 仅对「同一目标页」去重：连点同一个选项不会叠出两层同页，
        // 不同目标照常立即跳转（不做时间防抖，避免点了没反应）。
        if (top != null && isSamePage(top, target)) {
            Log.d("PERF_PROBE", "NAV push ignored dup ${target::class.simpleName}")
            return
        }
        val now = SystemClock.uptimeMillis()
        // 上一次 push 的转场还没走完又点了别的入口：直接替换栈顶，避免叠出两层。
        if (top != null && top.navId == lastPushedNavId && lastPushAt != 0L &&
            now - lastPushAt < PUSH_COLLAPSE_MS
        ) {
            navBackStack.removeLastOrNull()
            Log.d("PERF_PROBE", "NAV push replace -> ${target::class.simpleName}")
        }
        Log.d("PERF_PROBE", "NAV push -> ${target::class.simpleName}")
        val stamped = when (target) {
            is MusicRoute.Artist -> target.copy(navId = ++routeSeq)
            is MusicRoute.Album -> target.copy(navId = ++routeSeq)
            is MusicRoute.PlaylistDetail -> target.copy(navId = ++routeSeq)
            is MusicRoute.FolderSongs -> target.copy(navId = ++routeSeq)
            is MusicRoute.Playlists -> target.copy(navId = ++routeSeq)
            is MusicRoute.SettingsHome -> target.copy(navId = ++routeSeq)
            is MusicRoute.OnlinePlaylist -> target.copy(navId = ++routeSeq)
            is MusicRoute.Favorites -> target.copy(navId = ++routeSeq)
            is MusicRoute.FollowedArtists -> target.copy(navId = ++routeSeq)
            is MusicRoute.HiddenSongs -> target.copy(navId = ++routeSeq)
            is MusicRoute.HiddenFolders -> target.copy(navId = ++routeSeq)
            is MusicRoute.Wallpaper -> target.copy(navId = ++routeSeq)
            is MusicRoute.PlayerSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.LyricsSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.DesktopLyricSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.PlaybackSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.Equalizer -> target.copy(navId = ++routeSeq)
            is MusicRoute.SourceSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.LocalAlbumDetail -> target.copy(navId = ++routeSeq)
            is MusicRoute.DownloadSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.DataSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.LabSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.ScanMusic -> target.copy(navId = ++routeSeq)
            is MusicRoute.CloudServerSettings -> target.copy(navId = ++routeSeq)
            is MusicRoute.AboutApp -> target.copy(navId = ++routeSeq)
            is MusicRoute.CheckUpdate -> target.copy(navId = ++routeSeq)
        }
        AnimationBooster.elevated()
        navBackStack.add(stamped)
        lastPushedNavId = stamped.navId
        lastPushAt = now
        Log.d("PERF_PROBE", "NAV push done ${target::class.simpleName} cost=${(System.nanoTime() - t0) / 1_000_000L}ms")
    }

    fun popRoute() {
        if (navBackStack.size > 1) {
            lastPushedNavId = -1L
            val leaving = navBackStack.lastOrNull()
            Log.d("PERF_PROBE", "NAV pop <- ${leaving?.let { it::class.simpleName }}")
            val t0 = System.nanoTime()
            AnimationBooster.elevated()
            navBackStack.removeLastOrNull()
            Log.d("PERF_PROBE", "NAV pop done cost=${(System.nanoTime() - t0) / 1_000_000L}ms")
        }
    }

    fun openMatchedArtist(
        name: String,
        fallbackId: String = "",
        pluginId: String = "",
        clearOverlays: () -> Unit,
    ) {
        if (name.isBlank()) return
        clearOverlays()
        val before = navBackStack.lastOrNull()
        pushRoute(MusicRoute.Artist(name, fallbackId, pluginId))
        val top = navBackStack.lastOrNull()
        if (top !== before) suppressDimNavId = (top as? MusicRoute)?.navId ?: -1L
    }

    fun openMatchedAlbum(
        name: String,
        artist: String,
        fallbackId: String = "",
        pluginId: String = "",
        albumMid: String = "",
        clearOverlays: () -> Unit,
    ) {
        if (name.isBlank()) return
        clearOverlays()
        val before = navBackStack.lastOrNull()
        pushRoute(
            MusicRoute.Album(
                name = name,
                artist = artist,
                albumId = fallbackId,
                pluginId = pluginId,
                albumMid = albumMid,
            ),
        )
        val top = navBackStack.lastOrNull()
        if (top !== before) suppressDimNavId = (top as? MusicRoute)?.navId ?: -1L
    }

    fun contentPlayable(uri: Uri): Boolean {
        uri.getQueryParameter("path")?.let { path ->
            val file = File(path)
            return file.isFile && file.canRead()
        }
        PlayerBridge.resolveFile(context, uri)?.let { return true }
        val fd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
        if (fd != null) {
            fd.close()
            return true
        }
        return false
    }

    fun localSongPlayable(raw: String): Boolean = runCatching {
        val uri = Uri.parse(raw)
        when (uri?.scheme?.lowercase()) {
            "file" -> uri.path?.let { File(it) }?.let { it.isFile && it.canRead() } == true
            "content" -> contentPlayable(uri)
            else -> false
        }
    }.getOrDefault(false)

    fun playList(
        songs: List<Song>,
        index: Int,
        hapticFeedback: Boolean = true,
        preferFirstSource: Boolean = false,
        onUnavailableSource: ((Song) -> Unit)? = null,
    ) {
        if (songs.isEmpty()) return
        val target = songs.getOrNull(index) ?: return
        if (onUnavailableSource != null && actions.stream.needsSourceRematch(target)) {
            rematchRequest = SourceRematchRequest(songs, index, target, onUnavailableSource)
            return
        }
        if (preferFirstSource && target.isAutoSource) {
            actions.stream.preferFirstAutoSource(
                target.id,
                actions.library.settings.value.quality.br,
            )
        }
        if (target.isLocal && !localSongPlayable(target.localUri)) {
            Toast.makeText(context, "无法播放该歌曲", Toast.LENGTH_SHORT).show()
            return
        }
        actions.playback.playSongs(songs, index)
        if (hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    fun shuffleList(
        songs: List<Song>,
        preferFirstSource: Boolean = false,
        onUnavailableSource: ((Song) -> Unit)? = null,
    ) {
        if (songs.isEmpty()) return
        actions.playback.setPlayMode(PlayMode.SHUFFLE)
        playList(
            songs = songs,
            index = songs.indices.random(),
            preferFirstSource = preferFirstSource,
            onUnavailableSource = onUnavailableSource,
        )
    }

    fun finishDownloadDelete(mediaSongs: List<Song>, mediaOk: Boolean) {
        scope.launch {
            val directDeleted = withContext(Dispatchers.IO) {
                LocalSongs.deleteDirect(context, pendingDirectDelete)
            }
            val actuallyDeleted = directDeleted.toMutableList()
            if (mediaOk) actuallyDeleted.addAll(mediaSongs)
            val uris = actuallyDeleted.mapNotNull { it.localUri.ifBlank { null } }.toSet()
            if (uris.isNotEmpty()) {
                actions.library.removeByLocalUri(uris)
                actions.playback.removeByLocalUri(uris)
                MediaCache.removeByLocalUris(context, uris)
                LocalSongs.notifyChanged()
                actions.local.removeByUris(context, uris)
            }
            pendingDirectDelete = emptyList()
            pendingMediaDelete = emptyList()
            downloadDeleteConfirm = null
            val total = actuallyDeleted.size
            Toast.makeText(
                context,
                if (total > 0) "已删除 $total 首歌曲" else "删除失败",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun startDownloadDelete(targets: List<Song>, launchDelete: (IntentSender) -> Unit) {
        val plan = LocalSongs.deletePlan(targets)
        if (plan.mediaStoreSongs.isNotEmpty()) {
            pendingDirectDelete = plan.directSongs
            pendingMediaDelete = plan.mediaStoreSongs
            try {
                val req = MediaStore.createDeleteRequest(
                    context.contentResolver,
                    plan.mediaStoreSongs.map { Uri.parse(it.localUri) },
                )
                launchDelete(req.intentSender)
            } catch (_: Throwable) {
                pendingDirectDelete = plan.directSongs + plan.mediaStoreSongs
                pendingMediaDelete = emptyList()
                finishDownloadDelete(emptyList(), false)
            }
        } else {
            pendingDirectDelete = plan.directSongs + plan.mediaStoreSongs
            pendingMediaDelete = emptyList()
            finishDownloadDelete(emptyList(), false)
        }
    }
}
