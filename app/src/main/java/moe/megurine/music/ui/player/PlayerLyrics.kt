package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.LocalAppActions
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.api.CloudTags
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.music.lyrics.LocalLyrics
import moe.megurine.music.music.lyrics.buildLyrics
import moe.megurine.music.music.lyrics.currentLineIndex

private val ParsedLyricCache = object : LruCache<String, List<LyricLine>>(8) {
    override fun sizeOf(key: String, value: List<LyricLine>): Int = 1
}

@Immutable
internal data class PlayerLyricsUi(
    val lines: List<LyricLine>,
    val currentIndex: Int,
    val loading: Boolean,
)

@Composable
internal fun rememberPlayerLyrics(
    state: PlayerState,
    radioActive: Boolean,
    dropEmptyLyricLines: Boolean,
    lyricRomanMode: String = "off",
): PlayerLyricsUi {
    val appActions = LocalAppActions.current
    val context = LocalContext.current
    val playbackSong by remember { derivedStateOf { state.playback.song } }
    val lyricSong = playbackSong

    val lyricKey = lyricSong
        ?.let { "${it.id}@${appActions.stream.lyricTag(it)}" }
        .orEmpty()
    val parsedLyricKey = if (!radioActive && lyricKey.isNotEmpty()) {
        "$lyricKey|$dropEmptyLyricLines|$lyricRomanMode"
    } else {
        ""
    }
    val cachedLyrics = remember(parsedLyricKey) {
        if (parsedLyricKey.isEmpty()) null else ParsedLyricCache.get(parsedLyricKey)
    }

    val loadedLyrics = remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    val loadedSongKey = remember { mutableStateOf("") }

    val retainedLyrics = remember { mutableStateOf<List<LyricLine>>(emptyList()) }

    val lyricFetching = remember { mutableStateOf(false) }
    LaunchedEffect(lyricKey, radioActive, dropEmptyLyricLines, lyricRomanMode) {
        if (radioActive) {
            loadedLyrics.value = emptyList()
            loadedSongKey.value = ""
            lyricFetching.value = false
            return@LaunchedEffect
        }
        val song = lyricSong
        if (song == null) {
            loadedLyrics.value = emptyList()
            loadedSongKey.value = ""
            lyricFetching.value = false
            return@LaunchedEffect
        }
        val cacheKey = "$lyricKey|$dropEmptyLyricLines|$lyricRomanMode"
        ParsedLyricCache.get(cacheKey)?.let {
            loadedLyrics.value = it
            loadedSongKey.value = lyricKey
            lyricFetching.value = false
            return@LaunchedEffect
        }
        lyricFetching.value = true
        val parsed = withContext(Dispatchers.IO) {
            val data = appActions.stream.cachedLyric(song) ?: when {
                song.isLocal -> runCatching {
                    LocalLyrics.read(context, song)
                }.getOrNull()?.also { appActions.stream.cacheLyric(song, it) }
                song.isCloud -> runCatching {
                    CloudTags.lyric(context, song.remotePath)
                }.getOrNull()?.also { appActions.stream.cacheLyric(song, it) }
                else -> runCatching { appActions.stream.fullLyric(song) }.getOrNull()
            }
            if (data == null) {
                null
            } else {
                withContext(Dispatchers.Default) {
                    buildLyrics(
                        data.lyric,
                        data.translation,
                        data.roman,
                        dropEmptyLines = dropEmptyLyricLines,
                        wordByWord = true,
                        romanMode = lyricRomanMode,
                    )
                }
            }
        }
        if (parsed != null) ParsedLyricCache.put(cacheKey, parsed)

        val liveKey = state.playback.song
            ?.let { "${it.id}@${appActions.stream.lyricTag(it)}" }
            .orEmpty()
        if (liveKey == lyricKey) {
            loadedLyrics.value = parsed ?: emptyList()
            loadedSongKey.value = lyricKey
            lyricFetching.value = false
        }
    }

    val lyricReady = cachedLyrics != null ||
        (lyricKey.isNotEmpty() && loadedSongKey.value == lyricKey)
    val shownLyrics = when {
        cachedLyrics != null -> cachedLyrics
        lyricReady -> loadedLyrics.value
        retainedLyrics.value.isNotEmpty() -> retainedLyrics.value
        else -> emptyList()
    }
    SideEffect {
        if (retainedLyrics.value !== shownLyrics) retainedLyrics.value = shownLyrics
    }
    val lyricsLoading = shownLyrics.isEmpty() && (!lyricReady || lyricFetching.value)

    val shownIndex by remember(shownLyrics) {
        derivedStateOf {
            currentLineIndex(shownLyrics, state.positionMs)
        }
    }

    return PlayerLyricsUi(
        lines = shownLyrics,
        currentIndex = shownIndex,
        loading = lyricsLoading,
    )
}
