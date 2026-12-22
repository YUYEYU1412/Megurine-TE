package moe.megurine.music.music.superisland
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.music.*
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.playback.PlaybackController
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.MusicLibrary

private data class SuperIslandInput(
    val settings: MusicSettings,
    val song: Song?,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val lyric: String,
    val translation: String,
)

object SuperIslandNotifier {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var bridge: SuperIslandLyricBridge? = null
    private var started = false
    private var lastCoverKey = ""
    private var lastCover: Bitmap? = null
    private var lastEnabled = false
    private var lastConfig = SuperIslandLyricBridge.Config(
        mode = SuperIslandLyricBridge.MODE_SPLIT,
        showCover = false,
        themeColor = false,
    )
    private var lastSongId = ""
    private var lastPlaying = false

    fun init(context: Context) {
        if (started) return
        started = true
        val appContext = context.applicationContext
        bridge = SuperIslandLyricBridge(appContext, scope)
        scope.launch {
            combine(
                MusicLibrary.settings,
                PlaybackController.state,
                PlaybackController.playBarLyric,
                PlaybackController.playBarLyricTranslation,
            ) { settings, state, lyric, translation ->
                SuperIslandInput(
                    settings = settings,
                    song = state.song,
                    isPlaying = state.isPlaying,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    lyric = lyric,
                    translation = translation,
                )
            }.conflate().collect { input -> consume(input) }
        }
    }

    private suspend fun consume(input: SuperIslandInput) {
        val activeBridge = bridge ?: return
        val enabled = input.settings.xiaomiSuperIslandEnabled && isXiaomi
        val config = SuperIslandLyricBridge.Config(
            mode = input.settings.xiaomiSuperIslandMode,
            showCover = input.settings.xiaomiSuperIslandCover,
            themeColor = input.settings.xiaomiSuperIslandThemeColor,
        )
        if (!enabled) {
            if (lastEnabled || lastPlaying) {
                activeBridge.setEnabled(false)
                lastEnabled = false
                lastPlaying = false
                lastSongId = ""
            }
            return
        }
        if (!lastEnabled) {
            activeBridge.setEnabled(true)
            lastEnabled = true
        }
        if (config != lastConfig) {
            activeBridge.setConfig(config)
            lastConfig = config
        }
        val song = input.song
        if (song == null) {
            if (lastPlaying) {
                activeBridge.onPlaybackPaused()
                lastPlaying = false
                lastSongId = ""
            }
            return
        }
        if (song.id != lastSongId) lastSongId = song.id
        if (!input.isPlaying) {
            if (lastPlaying) {
                activeBridge.onPlaybackPaused()
                lastPlaying = false
            }
            return
        }
        lastPlaying = true
        val cover = coverFor(song)
        val subText = song.artistText
        activeBridge.sendLyric(
            song = song,
            original = input.lyric,
            translation = input.translation,
            subText = subText,
            positionMs = input.positionMs,
            durationMs = input.durationMs,
            artwork = cover,
        )
    }

    private suspend fun coverFor(song: Song): Bitmap? {
        if (song.isRadio) return null
        val url = StreamApi.coverUrl(song, CoverSize.MEDIUM.request).ifBlank { return null }
        if (url == lastCoverKey) return lastCover
        val image = withContext(Dispatchers.IO) {
            CoverLoader.load(url, CoverSize.MEDIUM.decode, foreground = true)
        } ?: return null
        val bitmap = image.asAndroidBitmap()
        lastCoverKey = url
        lastCover = bitmap
        return bitmap
    }
}
