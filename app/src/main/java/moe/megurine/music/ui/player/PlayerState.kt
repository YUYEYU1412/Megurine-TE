package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.AppActions
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.CoverResolver
import moe.megurine.music.music.playback.PlayMode
import moe.megurine.music.music.playback.PlaybackUiState
import moe.megurine.music.music.store.CoverOverrideStore

data class PlayerTrack(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val coverUrl: String?,

    val coverUrlSmall: String? = coverUrl,
    val lyricId: String = "",
    val hasSong: Boolean,
) {
    val coverKey: String
        get() = listOf(lyricId, title, artist, album, coverUrl.orEmpty()).joinToString("\u0000")
}

class PlayerState(
    private val coroutineScope: CoroutineScope,
    private val actions: AppActions,
) {
    internal val sheet = PlayerSheetState(coroutineScope)

    var isExpanded: Boolean
        get() = sheet.targetOpen
        private set(value) {
            if (value) sheet.open() else sheet.close()
        }

    var immersiveMode: Boolean by mutableStateOf(false)
        private set

    var playback: PlaybackUiState by mutableStateOf(PlaybackUiState())

    var onPickCover: (() -> Unit)? = null

    /** 播放页标题/歌手点击跳转，由 MainActivity 注入。 */
    var onOpenAlbum: ((Song) -> Unit)? = null
    var onOpenArtist: ((Song) -> Unit)? = null

    var coverActionsVisible: Boolean by mutableStateOf(false)

    val canPickCover: Boolean
        get() {
            val song = playback.song ?: return false
            return !playback.radio && song.isOnline
        }

    val hasCoverOverride: Boolean
        get() {
            val song = playback.song ?: return false
            if (!playback.radio && song.isOnline) {
                return CoverOverrideStore.get(song).isNotBlank()
            }
            return false
        }

    fun resetCoverOverride() {
        val song = playback.song ?: return
        if (playback.radio || !song.isOnline) return
        CoverOverrideStore.remove(song)
        actions.playback.refreshArtwork(song)
    }

    val track: PlayerTrack
        get() {
            val song = playback.song
            return PlayerTrack(
                title = song?.name ?: "未播放歌曲",
                artist = song?.artistText ?: "快去邂逅合拍的节奏吧",
                album = song?.albumText ?: "",
                durationMs = if (playback.durationMs > 0) playback.durationMs else (song?.durationMs ?: 0L),
                coverUrl = song?.let {
                    CoverResolver.forSong(it, CoverResolver.DETAIL).ifBlank { null }
                },
                coverUrlSmall = song?.let {
                    CoverResolver.forSong(it, CoverResolver.THUMB).ifBlank { null }
                },
                lyricId = song?.lyricId.orEmpty(),
                hasSong = song != null,
            )
        }

    val isPlaying: Boolean get() = playback.isPlaying
    val positionMs: Long get() = playback.positionMs

    fun togglePlayPause() = actions.playback.toggle()
    fun previous() = actions.playback.previous()
    fun next() = actions.playback.next()
    fun seekTo(ms: Long) = actions.playback.seekTo(ms)
    fun cyclePlayMode() = actions.playback.cyclePlayMode()

    fun toggleImmersiveMode(): Boolean {
        immersiveMode = !immersiveMode
        return immersiveMode
    }

    fun exitImmersiveMode() {
        immersiveMode = false
    }

    val playMode: PlayMode get() = playback.mode

    fun expand() {
        coverActionsVisible = false
        sheet.open()
    }

    fun collapse() {
        coverActionsVisible = false
        sheet.close()
    }
}

@Composable
fun rememberPlayerState(): PlayerState {
    val scope = rememberCoroutineScope()
    val appActions = LocalAppActions.current
    val state = remember(scope, appActions) { PlayerState(scope, appActions) }

    val playback by appActions.playback.state.collectAsStateWithLifecycle()
    state.playback = playback

    val currentSong = playback.song
    LaunchedEffect(currentSong?.id) {
        state.coverActionsVisible = false
        if (currentSong != null) CoverResolver.warm(currentSong)
    }

    return state
}

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = (ms / 1000f).roundToLong()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
}
