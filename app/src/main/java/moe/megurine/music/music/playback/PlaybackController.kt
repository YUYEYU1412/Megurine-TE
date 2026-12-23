package moe.megurine.music.music.playback
import android.net.Uri
import android.util.Log
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.PlayStats
import android.os.SystemClock
import android.widget.Toast
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.CloudTags
import moe.megurine.music.music.api.ListenMoeController
import moe.megurine.music.music.api.ListenMoeSong
import moe.megurine.music.music.api.ListenMoeStation
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.api.WebDavApi
import moe.megurine.music.music.lyrics.BarLyricLine
import moe.megurine.music.music.lyrics.LocalLyrics
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.music.lyrics.buildLyrics
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.LocalArtwork
import moe.megurine.music.music.store.LocalLibrary
import moe.megurine.music.music.store.MusicLibrary

enum class PlayMode { ORDER, SHUFFLE, REPEAT_ONE }

data class PlaybackUiState(
    val song: Song? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val positionUpdateElapsedRealtimeMs: Long = 0L,
    val queue: List<Song> = emptyList(),
    val index: Int = -1,

    val trackChangeDirection: Int = 1,
    val mode: PlayMode = PlayMode.ORDER,
    val volume: Float = 1f,
    val error: String? = null,

    val radio: Boolean = false,
) {
    val hasSong: Boolean get() = song != null
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

object PlaybackController {

    private const val TAG = "PlaybackController"
    private const val ERROR_RETRY_LIMIT = 3

    private const val POSITION_JUMP_TOLERANCE_MS = 15_000L
    private const val POSITION_JUMP_FRESH_MS = 2_500L
    private const val POSITION_JUMP_SUPPRESS_MS = 3_000L

    private const val SeekEndGuardMs = 500L

    private var player: Player? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var ticker: Job? = null
    private var metadataSyncJob: Job? = null

    private var queue: List<Song> = emptyList()
    private var queuePreferredPlugin = ""
    private var previewSongId = ""
    private var previewAttempts = 0

    @Volatile private var radioActive = false
    @Volatile private var uiPausePending = false
    private var radioOffsetMs = 0L
    private var radioWasPlaying = false

    private var liveLyricLines: List<LyricLine> = emptyList()

    private var lastSyncedIndex = -1
    private var trackDirection = 1

    private var bufferWatchSongId = ""
    private var bufferWatchStartMs = 0L
    private var bufferWatchFired = false

    private var watchPosMs = -1L
    private var watchAtMs = 0L
    private var watchSuppressUntilMs = 0L
    private var jumpRecovering = false
    private var jumpStrikes = 0

    private var errorRetryCount = 0

    private val _playBarLyric = MutableStateFlow("")
    val playBarLyric: StateFlow<String> = _playBarLyric
    private val _playBarLyricTranslation = MutableStateFlow("")
    val playBarLyricTranslation: StateFlow<String> = _playBarLyricTranslation
    private val _playBarLyricLine = MutableStateFlow<BarLyricLine?>(null)
    val playBarLyricLine: StateFlow<BarLyricLine?> = _playBarLyricLine
    private val _desktopLyricPrev = MutableStateFlow("")
    val desktopLyricPrev: StateFlow<String> = _desktopLyricPrev
    private val _desktopLyricNext = MutableStateFlow("")
    val desktopLyricNext: StateFlow<String> = _desktopLyricNext
    private val _liveLyricLinesState = MutableStateFlow<List<moe.megurine.music.music.lyrics.LyricLine>>(emptyList())
    val liveLyricLinesState: StateFlow<List<moe.megurine.music.music.lyrics.LyricLine>> = _liveLyricLinesState
    private var liveLyricSongId: String = ""
    private var lastPublishedTitle: String? = null
    private var lyricLoadJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            sync()
        }
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            AudioFocusMonitor.onPlaybackIntentChanged(playWhenReady)
        }
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                resetBufferWatch()
                errorRetryCount = 0
                player?.let { detectShortPreview(it) }
                prefetchNext()
            }
            if (playbackState == Player.STATE_ENDED) {
                val p = player
                if (p != null && p.mediaItemCount > 0) {
                    p.seekTo(0, 0L)
                    p.play()
                }
            }
            sync()
        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            resetBufferWatch()
            watchPosMs = -1L
            watchAtMs = 0L
            errorRetryCount = 0
            sync()
            if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT && !radioActive) {
                _state.value.song?.let { song ->
                    MusicLibrary.addHistory(song)
                    // 仅统计本应用内发生的播放；电台/单曲循环不计入。
                    PlayStats.record(song)
                }
            }
            _state.value.song?.let { warmShare(it) }
            _state.value.song?.takeIf { it.isCloud }?.let { song ->
                scope.launch { WebDavApi.ensureOffline(MegurineApp.instance, song) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(error = error.message ?: "播放失败", isLoading = false) }
            if (radioActive) {
                scope.launch {
                    delay(2500)
                    if (radioActive) player?.let { p ->
                        p.prepare()
                        p.play()
                    }
                }
                return
            }
            val song = _state.value.song ?: return
            if (!song.isOnline) {
                scope.launch {
                    delay(1_000)
                    val p = player ?: return@launch
                    if (radioActive || !p.playWhenReady) return@launch
                    if (errorRetryCount >= ERROR_RETRY_LIMIT) return@launch
                    errorRetryCount++
                    val resumeAt = p.currentPosition.takeIf { it > 0L } ?: _state.value.positionMs
                    invalidateCurrentCache(p)
                    markExternalSeek(resumeAt)
                    p.seekTo(resumeAt.coerceAtLeast(0L))
                    p.prepare()
                    p.play()
                }
                return
            }
            scope.launch {
                delay(600)
                val p = player ?: return@launch
                if (radioActive || !p.playWhenReady) return@launch
                recoverPlaybackFailure(p, song)
            }
        }
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK &&
                oldPosition.positionMs != newPosition.positionMs
            ) {
                markExternalSeek(newPosition.positionMs)
            }
            sync()
        }

        override fun onVolumeChanged(volume: Float) {
            _state.update { it.copy(volume = volume) }
        }
    }

    fun attach(exo: Player) {
        if (player === exo) return
        player?.removeListener(listener)
        player = exo
        exo.addListener(listener)
        AudioFocusMonitor.onPlaybackIntentChanged(exo.playWhenReady)
        exo.volume = MusicLibrary.settings.value.volume
        exo.playbackParameters = PlaybackParameters(MusicLibrary.settings.value.playbackSpeed)

        (exo as? ExoPlayer)?.setAudioAttributes(audioAttributes(), false)
        applyMode(exo, _state.value.mode)
        errorRetryCount = 0
        watchPosMs = -1L
        watchAtMs = 0L
        if (radioActive) {
            startRadio(ListenMoeController.state.value.station)
        } else if (!ListenMoeController.restorePersistedSession()) {
            restoreSession(exo)
        }
        sync()
        startTicker()
        if (metadataSyncJob?.isActive != true) {
            metadataSyncJob = scope.launch {
                LocalLibrary.songs.collect { songs ->
                    if (songs.isNotEmpty()) refreshLocalQueueMetadata(songs)
                }
            }
        }
    }

    /** 曲库异步修复标签后（如 MediaStore 读不到 TPE1），同步刷新已恢复播放队列中的旧元数据。 */
    private fun refreshLocalQueueMetadata(songs: List<Song>) {
        if (radioActive || songs.isEmpty()) return
        val byId = songs.associateBy { it.id }
        val p = player
        val count = if (p != null) minOf(queue.size, p.mediaItemCount) else 0
        var changed = false
        val refreshed = queue.mapIndexed { index, song ->
            if (!song.isLocal) return@mapIndexed song
            val fresh = byId[song.id] ?: return@mapIndexed song
            if (fresh == song) return@mapIndexed song
            changed = true
            if (p != null && index < count) {
                val item = p.getMediaItemAt(index)
                val artwork = ArtworkProvider.artworkUri(fresh, CoverSize.LARGE.request)
                    ?: ArtworkProvider.placeholderUri()
                val metadata = item.mediaMetadata.buildUpon()
                    .setTitle(fresh.name)
                    .setArtist(fresh.artistText)
                    .setAlbumTitle(fresh.albumText)
                    .setArtworkUri(artwork)
                    .build()
                p.replaceMediaItem(index, item.buildUpon().setMediaMetadata(metadata).build())
            }
            fresh
        }
        if (!changed) return
        queue = refreshed
        val currentIndex = p?.currentMediaItemIndex ?: _state.value.index
        _state.update { it.copy(queue = refreshed, song = refreshed.getOrNull(currentIndex) ?: it.song) }
        PlaybackService.refreshNotification()
    }

    fun detach(keepRadio: Boolean = false) {
        saveSession()
        fadeJob?.cancel()
        uiPausePending = false
        if (!keepRadio) {
            ListenMoeController.exit(keepSession = true)
            radioActive = false
        }
        AudioFocusMonitor.onPlaybackIntentChanged(false)
        player?.removeListener(listener)
        player = null
        ticker?.cancel()
        ticker = null
        metadataSyncJob?.cancel()
        metadataSyncJob = null
        lyricLoadJob?.cancel()
        liveLyricLines = emptyList()
        liveLyricSongId = ""
    }

    fun audioSessionId(): Int = (player as? ExoPlayer)?.audioSessionId ?: 0

    fun saveSession(blocking: Boolean = false) {
        if (radioActive) return
        val songs = queue
        if (songs.isEmpty()) return
        val p = player
        val index = (p?.currentMediaItemIndex ?: _state.value.index).coerceIn(0, songs.lastIndex)
        val position = (p?.currentPosition ?: _state.value.positionMs).coerceAtLeast(0L)
        MusicLibrary.saveSession(songs, index, position, _state.value.mode, blocking)
    }

    private fun restoreSession(p: Player) {
        if (queue.isNotEmpty() || radioActive) return
        val saved = MusicLibrary.loadSession() ?: return
        if (saved.songs.isEmpty()) return
        val index = saved.index.coerceIn(0, saved.songs.lastIndex)
        queue = saved.songs
        _state.value = PlaybackUiState(
            song = saved.songs[index],
            isPlaying = false,
            isLoading = false,
            positionMs = saved.positionMs,
            durationMs = saved.songs[index].durationMs,
            queue = saved.songs,
            index = index,
            mode = saved.mode,
            volume = _state.value.volume,
        )
        applyMode(p, saved.mode)
        p.setMediaItems(saved.songs.map { it.toMediaItem(currentBr) }, index, saved.positionMs)
        if (MusicLibrary.settings.value.autoResume) {
            p.prepare()
            p.play()
        }
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                val p = player
                if (radioActive) {
                    val playing = p?.isPlaying == true
                    if (playing) {
                        val raw = ListenMoeController.positionMs()
                        if (!radioWasPlaying) radioOffsetMs = _state.value.positionMs - raw
                        val song = ListenMoeController.state.value.song
                        _state.update {
                            it.copy(
                                positionMs = (raw + radioOffsetMs).coerceAtLeast(0L),
                                durationMs = song?.durationMs?.takeIf { d -> d > 0L } ?: it.durationMs,
                                positionUpdateElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                            )
                        }
                    }
                    radioWasPlaying = playing
                } else if (p != null && p.isPlaying) {
                    watchPositionJump(p)

                    val duration = p.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L }
                        ?: queue.getOrNull(p.currentMediaItemIndex)?.durationMs
                        ?: 0L
                    _state.update {
                        it.copy(
                            positionMs = p.currentPosition.coerceAtLeast(0L),
                            durationMs = duration,
                            positionUpdateElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                        )
                    }
                    publishCurrentLyric()
                }
                p?.let { watchBufferTimeout(it) }
                delay(if (radioActive) 200 else 400)
            }
        }
    }

    private fun resetBufferWatch() {
        bufferWatchSongId = ""
        bufferWatchStartMs = 0L
        bufferWatchFired = false
    }

    private fun watchPositionJump(p: Player) {
        val now = SystemClock.elapsedRealtime()
        val pos = p.currentPosition.coerceAtLeast(0L)
        if (radioActive || p.playbackState != Player.STATE_READY) return
        if (jumpRecovering || now < watchSuppressUntilMs) {
            watchPosMs = pos
            watchAtMs = now
            return
        }
        val prev = watchPosMs
        val fresh = watchAtMs > 0L && now - watchAtMs <= POSITION_JUMP_FRESH_MS
        if (prev >= 0L && fresh && pos - prev > POSITION_JUMP_TOLERANCE_MS) {
            jumpStrikes++
            if (jumpStrikes >= 2) {
                jumpStrikes = 0
                recoverFromPositionJump(p, prev)
                return
            }
            watchAtMs = now
            return
        }
        jumpStrikes = 0
        watchPosMs = pos
        watchAtMs = now
    }

    private fun recoverFromPositionJump(p: Player, resumeAt: Long) {
        val song = _state.value.song ?: return
        if (song.isLocal) return
        jumpRecovering = true
        watchPosMs = resumeAt
        watchAtMs = SystemClock.elapsedRealtime()
        watchSuppressUntilMs = watchAtMs + POSITION_JUMP_SUPPRESS_MS
        invalidateCurrentCache(p)

        p.seekTo(resumeAt.coerceAtLeast(0L))
        p.play()
        sync()
        scope.launch {
            delay(1_500)
            jumpRecovering = false
        }
    }

    private fun markExternalSeek(positionMs: Long) {
        jumpStrikes = 0
        watchPosMs = positionMs.coerceAtLeast(0L)
        watchAtMs = SystemClock.elapsedRealtime()
        watchSuppressUntilMs = watchAtMs + POSITION_JUMP_SUPPRESS_MS
    }

    private fun invalidateCurrentCache(p: Player, dropCachedBytes: Boolean = false) {
        val uri = p.currentMediaItem?.localConfiguration?.uri?.toString() ?: return
        if (!uri.contains("types=url", ignoreCase = true)) return
        val parsed = runCatching { Uri.parse(uri) }.getOrNull() ?: return
        val id = parsed.getQueryParameter("id")
        val br = parsed.getQueryParameter("br")?.toIntOrNull()
        val source = parsed.getQueryParameter("source")
        if (id.isNullOrBlank() || br == null || source.isNullOrBlank()) return
        if (dropCachedBytes) {
            MediaCache.removeVirtualKey(MegurineApp.instance, uri)
            MediaCache.markSuspect(MegurineApp.instance, uri)
        }
        StreamApi.invalidateStreamUrl(id, br, source)
    }

    private fun watchBufferTimeout(p: Player) {
        val song = _state.value.song
        val waiting = !radioActive && p.playWhenReady &&
            p.playbackState == Player.STATE_BUFFERING
        if (!waiting || song == null || song.isLocal) {
            if (!waiting) resetBufferWatch()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (bufferWatchSongId != song.id) {
            bufferWatchSongId = song.id
            bufferWatchStartMs = now
            bufferWatchFired = false
            return
        }
        if (bufferWatchStartMs == 0L) {
            bufferWatchStartMs = now
            return
        }
        if (bufferWatchFired) return
        val limitMs = MusicLibrary.settings.value.bufferWaitSeconds * 1_000L
        if (now - bufferWatchStartMs >= limitMs) {
            bufferWatchFired = true

            skipAfterBufferTimeout()
        }
    }

    private fun detectShortPreview(p: Player) {
        if (!MusicLibrary.settings.value.skipShortPreview) return
        val song = _state.value.song ?: return
        if (!song.isOnline || song.id.isBlank()) return
        if (previewSongId != song.id) {
            previewSongId = song.id
            previewAttempts = 0
        }
        val duration = p.duration
        if (duration <= 0L || duration !in 20_000L..35_000L) return
        if (song.durationMs in 1L..60_000L) return
        if (previewAttempts >= MusicFreePluginStore.enabledPlugins().size) return
        previewAttempts++
        scope.launch {
            val matched = StreamApi.fallbackPlaybackSource(song, currentBr)
            if (matched != null) {
                applySourceSwitch(song.id, StreamApi.adoptSourceMetadata(song, matched))
            }
        }
    }

    private suspend fun recoverPlaybackFailure(p: Player, song: Song) {
        val resumeAt = p.currentPosition.takeIf { it > 0L } ?: _state.value.positionMs
        if (MusicLibrary.settings.value.fallbackSourceOnFailure) {
            invalidateCurrentCache(p, dropCachedBytes = true)
            val matched = StreamApi.fallbackPlaybackSource(song, currentBr)
            if (matched != null) {
                applySourceSwitch(song.id, StreamApi.adoptSourceMetadata(song, matched))
                bufferWatchSongId = song.id
                bufferWatchStartMs = SystemClock.elapsedRealtime()
                bufferWatchFired = false
                markExternalSeek(resumeAt)
                p.seekTo(resumeAt.coerceAtLeast(0L))
                p.prepare()
                p.play()
                sync()
                return
            }
        }
        skipAfterBufferTimeout()
    }

    private fun skipAfterBufferTimeout() {
        val p = player ?: return
        val index = p.currentMediaItemIndex.coerceAtLeast(0)
        if (queue.size <= 1) {
            Toast.makeText(MegurineApp.instance, "加载失败", Toast.LENGTH_SHORT).show()
            p.pause()
            return
        }
        Toast.makeText(MegurineApp.instance, "加载失败，已切换到下一首", Toast.LENGTH_SHORT).show()
        val target = (index + 1) % queue.size
        p.seekTo(target, 0L)
        p.prepare()
        p.play()
        sync()
    }

    private fun sync() {
        val p = player ?: return
        val index = p.currentMediaItemIndex
        val current = (
            queue.getOrNull(index)
                ?: p.currentMediaItem?.mediaId?.let { id -> queue.firstOrNull { it.id == id } }
            )?.let { song ->
                if (!song.isCloud) {
                    song
                } else {
                    CloudTags.read(MegurineApp.instance, song.remotePath)
                        ?.let { CloudTags.apply(song, it) } ?: song
                }
            }
        val radio = radioActive

        if (current != null && index in queue.indices && queue[index] != current) {
            queue = queue.toMutableList().also { it[index] = current }
            MusicLibrary.patchSongMetadata(current)
        }

        if (index != lastSyncedIndex && lastSyncedIndex >= 0) {
            trackDirection = if (index > lastSyncedIndex) 1 else -1
        }
        lastSyncedIndex = index
        _state.update {
            it.copy(
                song = current ?: it.song,
                isPlaying = if (uiPausePending) false else p.isPlaying,
                isLoading = p.playbackState == Player.STATE_BUFFERING,
                positionMs = if (radio) {
                    radioPositionMs()
                } else {
                    p.currentPosition.coerceAtLeast(0L)
                },
                positionUpdateElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                durationMs = if (radio) {
                    ListenMoeController.state.value.song?.durationMs
                        ?.takeIf { d -> d > 0L } ?: it.durationMs
                } else {
                    p.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L }
                        ?: current?.durationMs
                        ?: 0L
                },
                queue = queue,
                index = index,
                trackChangeDirection = trackDirection,
                mode = it.mode,
                error = null,
                radio = radio,
            )
        }
        if (current?.id != liveLyricSongId) loadLiveLyrics(current)
        saveSession()
    }

    private val currentBr: Int get() = MusicLibrary.settings.value.quality.br

    private fun prefetchNext() {
        if (radioActive) return
        val p = player ?: return
        if (queue.isEmpty()) return
        val next = p.nextMediaItemIndex
        if (next !in queue.indices) return
        val song = queue[next]
        if (song.isLocal || song.isCloud) return
        scope.launch {
            StreamApi.prefetch(song, currentBr)
        }
    }

    private fun warmShare(song: Song) {
        if (song.isLocal || song.isCloud || song.isRadio || song.id.isBlank()) return
        scope.launch {
            val link = StreamApi.warmShareUrl(song) ?: return@launch
            if (link.isBlank()) return@launch
            if (_state.value.song?.id == song.id) PlaybackService.refreshNotification()
        }
    }

    fun ensureIslandShare(song: Song) = warmShare(song)

    fun playSongs(songs: List<Song>, startIndex: Int = 0, startPositionMs: Long = 0L) {
        if (songs.isEmpty()) return
        val requested = songs[startIndex.coerceIn(0, songs.lastIndex)]
        if (!requested.isLocal && !requested.isCloud && MusicFreePluginStore.enabledPlugins().isEmpty()) {
            Toast.makeText(MegurineApp.instance, "没有可用音源，请在设置中导入", Toast.LENGTH_SHORT).show()
            return
        }
        leaveRadio()
        queuePreferredPlugin = ""
        val index = startIndex.coerceIn(0, songs.lastIndex)
        _state.update {
            it.copy(
                queue = songs,
                index = index,
                song = songs[index],
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = songs[index].durationMs,
                positionUpdateElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                error = null,
                isLoading = true,
            )
        }
        MusicLibrary.addHistory(songs[index])
        warmShare(songs[index])

        lastSyncedIndex = -1
        trackDirection = 1
        scope.launch { prepareAndPlay(songs, index, startPositionMs) }
    }

    fun isRadio(): Boolean = radioActive

    fun radioPositionMs(): Long =
        if (radioActive) (ListenMoeController.positionMs() + radioOffsetMs).coerceAtLeast(0L) else 0L

    fun startRadio(station: ListenMoeStation, autoPlay: Boolean = true) {
        radioActive = true
        radioOffsetMs = 0L
        radioWasPlaying = false
        queue = emptyList()

        val p = player
        if (p == null) {
            _state.value = PlaybackUiState(
                song = radioPlaceholder(station),
                isLoading = autoPlay,
                queue = emptyList(),
                index = 0,
                mode = _state.value.mode,
                volume = _state.value.volume,
                radio = true,
            )
            return
        }

        p.volume = MusicLibrary.settings.value.volume
        errorRetryCount = 0
        val item = MediaItem.Builder()
            .setMediaId("listenmoe:${station.key}")
            .setUri(station.streamUrl)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("LISTEN.moe ${station.shortLabel}")
                    .setArtist("LISTEN.moe")
                    .setAlbumTitle(station.label)
                    .setArtworkUri(Uri.parse("https://listen.moe/images/share.jpg"))
                    .build(),
            )
            .build()
        p.setMediaItem(item)
        p.repeatMode = Player.REPEAT_MODE_OFF

        p.prepare()
        if (autoPlay) play()
        val known = ListenMoeController.state.value.song
        _state.value = PlaybackUiState(
            song = known?.toSong() ?: radioPlaceholder(station),
            isPlaying = autoPlay && p.isPlaying,
            isLoading = known == null,
            positionMs = if (autoPlay) ListenMoeController.positionMs() else 0L,
            durationMs = known?.durationMs ?: 0L,
            queue = emptyList(),
            index = 0,
            mode = _state.value.mode,
            volume = _state.value.volume,
            radio = true,
        )
        sync()
    }

    fun onRadioSong(song: ListenMoeSong) {
        if (!radioActive) return
        radioOffsetMs = 0L
        radioWasPlaying = false
        _state.update {
            it.copy(
                song = song.toSong(),
                durationMs = song.durationMs,
                positionMs = ListenMoeController.positionMs(),
                isLoading = false,
                error = null,
            )
        }
    }

    private fun leaveRadio() {
        if (!radioActive) return
        radioActive = false
        radioOffsetMs = 0L
        radioWasPlaying = false
        ListenMoeController.exit()
        _state.update { it.copy(radio = false) }
    }

    private fun radioPlaceholder(station: ListenMoeStation) = Song(
        id = "listenmoe:${station.key}:loading",
        name = "LISTEN.moe ${station.shortLabel}",
        artists = listOf("正在连接"),
        album = station.label,
        picId = "",
        lyricId = "",
        source = ListenMoeSong.SOURCE,
    )

    private suspend fun prepareAndPlay(songs: List<Song>, index: Int, startPositionMs: Long = 0L) {
        val br = currentBr
        val p = player ?: return
        queue = songs
        errorRetryCount = 0
        val items = songs.map { it.toMediaItem(br) }
        val duration = songs[index].durationMs
        val start = when {
            startPositionMs <= 0L -> 0L
            duration > 5_000L -> startPositionMs.coerceIn(0L, duration - 3_000L)
            else -> startPositionMs.coerceAtLeast(0L)
        }
        p.setMediaItems(items, index, start)
        applyMode(p, _state.value.mode)
        p.prepare()
        play()
        sync()
    }

    fun toggle() {
        val p = player ?: return
        if (p.isPlaying) pause() else play()
    }

    private val fadeSteps = 15
    private val fadeStepMs = 20L
    private var fadeJob: Job? = null
    private var duckJob: Job? = null
    private var duckActive = false

    private const val DUCK_VOLUME_FACTOR = 0.2f

    private fun audioAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    fun applyAudioFocus() {
        AudioFocusMonitor.setEnabled(!MusicLibrary.settings.value.allowPlayWithOthers)
    }

    fun play() {
        val p = player ?: return
        if (p.playbackState == Player.STATE_IDLE) p.prepare()
        val target = MusicLibrary.settings.value.volume
        fadeJob?.cancel()
        duckJob?.cancel()
        duckActive = false
        uiPausePending = false
        sync()
        if (!MusicLibrary.settings.value.audioFade) {
            p.volume = target
            p.play()
            return
        }
        p.volume = 0f
        p.play()
        fadeJob = scope.launch {
            for (i in 1..fadeSteps) {
                delay(fadeStepMs)
                p.volume = target * i / fadeSteps
            }
            p.volume = target
        }
    }

    fun pause() {
        val p = player ?: return
        val target = MusicLibrary.settings.value.volume
        fadeJob?.cancel()
        duckJob?.cancel()
        duckActive = false

        uiPausePending = true
        sync()
        if (!MusicLibrary.settings.value.audioFade) {
            uiPausePending = false
            p.pause()
            return
        }
        val start = p.volume
        fadeJob = scope.launch {
            for (i in 1..fadeSteps) {
                delay(fadeStepMs)
                p.volume = start * (1f - i.toFloat() / fadeSteps)
            }
            p.pause()
            p.volume = target
            uiPausePending = false
            sync()
        }
    }

    fun duckVolume() {
        val p = player ?: return
        if (duckActive) return
        duckActive = true
        fadeJob?.cancel()
        duckJob?.cancel()
        val start = p.volume
        val end = MusicLibrary.settings.value.volume * DUCK_VOLUME_FACTOR
        duckJob = scope.launch {
            for (i in 1..fadeSteps) {
                delay(fadeStepMs)
                p.volume = start + (end - start) * i / fadeSteps
            }
            p.volume = end
        }
    }

    fun unduckVolume() {
        if (!duckActive) return
        duckActive = false
        val p = player ?: return
        duckJob?.cancel()
        val start = p.volume
        val target = MusicLibrary.settings.value.volume
        duckJob = scope.launch {
            for (i in 1..fadeSteps) {
                delay(fadeStepMs)
                p.volume = start + (target - start) * i / fadeSteps
            }
            p.volume = target
        }
    }

    fun next() {
        if (radioActive) return
        val p = player ?: return
        if (queue.isEmpty()) return
        when (_state.value.mode) {
            PlayMode.SHUFFLE -> p.seekToNextMediaItem()
            else -> {
                val idx = p.currentMediaItemIndex.coerceAtLeast(0)
                val target = if (idx < queue.lastIndex) idx + 1 else 0
                markExternalSeek(0L)
                p.seekTo(target, 0L)
            }
        }
        p.play()
        sync()
    }

    fun playAt(index: Int) {
        if (radioActive) return
        val p = player ?: return
        if (index !in queue.indices) return
        markExternalSeek(0L)
        p.seekTo(index, 0L)
        p.play()
        sync()
    }

    fun previous() {
        if (radioActive) return
        val p = player ?: return
        if (queue.isEmpty()) return
        if (MusicLibrary.settings.value.nativePreviousSwitch) {
            if (p.currentPosition > 3000L) {
                markExternalSeek(0L)
                p.seekTo(0L)
            } else {
                val idx = p.currentMediaItemIndex
                val target = if (idx > 0) idx - 1 else queue.lastIndex
                if (target in queue.indices) p.seekTo(target, 0L) else p.seekTo(0L)
            }
            p.play()
            sync()
            return
        }

        if (_state.value.mode == PlayMode.SHUFFLE) {
            p.seekToPreviousMediaItem()
            sync()
            return
        }

        val idx = p.currentMediaItemIndex.coerceAtLeast(0)
        val target = if (idx > 0) idx - 1 else queue.lastIndex
        markExternalSeek(0L)
        if (target in queue.indices) p.seekTo(target, 0L) else p.seekTo(0L)
        p.play()
        sync()
    }

    fun seekTo(positionMs: Long) {
        if (radioActive) return
        val p = player ?: return
        val duration = p.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: _state.value.durationMs.takeIf { it > 0L }

        val upper = duration?.let { (it - SeekEndGuardMs).coerceAtLeast(0L) } ?: Long.MAX_VALUE
        val target = positionMs.coerceIn(0L, upper)
        markExternalSeek(target)
        p.seekTo(target)

        _state.update {
            it.copy(
                positionMs = target,
                positionUpdateElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            )
        }
    }

    fun cyclePlayMode() {
        if (radioActive) return
        val next = when (_state.value.mode) {
            PlayMode.ORDER -> PlayMode.SHUFFLE
            PlayMode.SHUFFLE -> PlayMode.REPEAT_ONE
            PlayMode.REPEAT_ONE -> PlayMode.ORDER
        }
        setPlayMode(next)
    }

    fun setPlayMode(mode: PlayMode) {
        if (radioActive) return
        _state.update { it.copy(mode = mode) }
        player?.let { applyMode(it, mode) }
    }

    private fun applyMode(p: Player, mode: PlayMode) {
        p.shuffleModeEnabled = mode == PlayMode.SHUFFLE
        p.repeatMode = if (mode == PlayMode.REPEAT_ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
    }

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        player?.volume = v
        _state.update { it.copy(volume = v) }
    }

    fun setPlaybackSpeed(speed: Float) {
        player?.playbackParameters = PlaybackParameters(speed)
    }

    fun reloadCurrent() {
        if (radioActive) return
        val p = player ?: return
        val idx = p.currentMediaItemIndex
        val song = queue.getOrNull(idx) ?: return
        val pos = p.currentPosition
        p.replaceMediaItem(idx, song.toMediaItem(currentBr))
        p.seekTo(idx, pos)
        sync()
    }

    fun applySourceSwitch(songId: String, updated: Song, queueSourcePlugin: String = "") {
        if (queueSourcePlugin.isNotBlank()) queuePreferredPlugin = queueSourcePlugin
        if (radioActive) return
        val index = queue.indexOfFirst { it.id == songId }
        if (index < 0) return
        val changed = queue[index] != updated

        if (changed) StreamApi.dropLyricCache(songId)
        if (changed) {
            queue = queue.toMutableList().also { it[index] = updated }
            _state.update { it.copy(queue = queue) }
        }
        if (queueSourcePlugin.isNotBlank()) {
            val p = player
            if (p != null) {
                for (i in index + 1 until p.mediaItemCount) {
                    queue.getOrNull(i)?.let { p.replaceMediaItem(i, it.toMediaItem(currentBr)) }
                }
            }
        }
        if (player?.currentMediaItemIndex != index) return
        reloadCurrent()
        if (changed) refreshLiveLyric()
    }

    fun playNext(song: Song) {
        if (radioActive) return
        val p = player ?: return
        if (queue.isEmpty()) {
            playSongs(listOf(song), 0)
            return
        }
        val insertAt = (p.currentMediaItemIndex + 1).coerceIn(0, queue.size)
        queue = insertAfterCurrent(queue, p.currentMediaItemIndex, song)
        p.addMediaItem(insertAt, song.toMediaItem(currentBr))
        _state.update { it.copy(queue = queue) }
    }

    fun addToQueue(song: Song) {
        if (radioActive) return
        val p = player ?: return
        if (queue.isEmpty()) {
            playSongs(listOf(song), 0)
            return
        }
        queue = appendQueueItem(queue, song)
        p.addMediaItem(song.toMediaItem(currentBr))
        _state.update { it.copy(queue = queue) }
    }

    fun removeFromQueue(songId: String) {
        if (radioActive) return
        val p = player ?: return
        val index = queue.indexOfFirst { it.id == songId }
        if (index < 0) return
        queue = removeQueueItemAt(queue, index) ?: return
        p.removeMediaItem(index)
        _state.update { it.copy(queue = queue) }
        sync()
    }

    fun moveInQueue(from: Int, to: Int) {
        if (radioActive) return
        val p = player ?: return
        queue = moveQueueItem(queue, from, to) ?: return
        p.moveMediaItem(from, to)
        _state.update { it.copy(queue = queue) }
        sync()
    }

    fun removeByLocalUri(uris: Set<String>) {
        val p = player ?: return
        if (uris.isEmpty() || queue.isEmpty()) return
        val matched: (Song) -> Boolean = { it.isLocal && it.localUri in uris }

        val removeIndexes = queue.mapIndexedNotNull { i, s -> if (matched(s)) i else null }
        if (removeIndexes.isEmpty()) return

        for (i in removeIndexes.sortedDescending()) {
            runCatching { p.removeMediaItem(i) }.let {}
        }
        queue = queue.filterNot(matched)
        if (queue.isEmpty()) {
            clearQueue()
            return
        }
        _state.update { it.copy(queue = queue) }
        sync()
    }

    fun clearQueue() {
        val p = player ?: return
        leaveRadio()
        queue = emptyList()
        MusicLibrary.clearSession()
        errorRetryCount = 0
        p.clearMediaItems()
        p.stop()
        _state.value = PlaybackUiState(mode = _state.value.mode)
        lyricLoadJob?.cancel()
        liveLyricLines = emptyList()
        liveLyricSongId = ""
        lastPublishedTitle = null
    }

    fun refreshLiveLyric() {
        loadLiveLyrics(_state.value.song)
    }

    private fun loadLiveLyrics(song: Song?) {
        lyricLoadJob?.cancel()
        liveLyricLines = emptyList()
        _playBarLyric.value = ""
        _playBarLyricTranslation.value = ""
        _playBarLyricLine.value = null
        _desktopLyricPrev.value = ""
        _desktopLyricNext.value = ""
        lastPublishedTitle = null
        liveLyricSongId = song?.id.orEmpty()
        if (song == null) return

        if (song.source == ListenMoeSong.SOURCE) {
            _playBarLyric.value = ""
            return
        }

        val settings = MusicLibrary.settings.value

        if (song.isLocal || song.isCloud) {
            if (!settings.liveLyric && !settings.playBarLyrics && !settings.liveLyricNotification && !settings.xiaomiSuperIslandEnabled && !settings.desktopLyricEnabled) {
                publishTitle(song.name)
                return
            }

            lyricLoadJob = scope.launch {
                val result = StreamApi.cachedLyric(song) ?: withContext(Dispatchers.IO) {
                    if (song.isLocal) {
                        LocalLyrics.read(MegurineApp.instance, song)
                    } else {
                        CloudTags.lyric(MegurineApp.instance, song.remotePath)
                    }
                }?.also { StreamApi.cacheLyric(song, it) }
                liveLyricLines = result?.let {
                    // Kuromoji 词典首次加载较重，切到 Default 池避免阻塞 Main。
                    withContext(Dispatchers.Default) {
                        // P0 加固：歌词解析异常绝不能杀主线程 scope（冷启动 restoreSession
                        // → 同一首歌 → 解析崩 → 闪退循环）；失败降级为空歌词并记日志。
                        runCatching {
                            buildLyrics(
                                it.lyric,
                                it.translation,
                                dropEmptyLines = settings.dropEmptyLyricLines,
                                wordByWord = true,
                                // 这条路径只喂桌面歌词/通知/播放条，消费者只用 text/translation，
                                // roman 数据无人使用；传 off 避免每次切歌白加载词典 + 逐行分词。
                                romanMode = "off",
                            )
                        }.onFailure { t ->
                            Log.w(TAG, "buildLyrics failed (local/cloud branch), fallback to empty lyric", t)
                        }.getOrDefault(emptyList())
                    }
                } ?: emptyList()
                publishCurrentLyric()
            }
            return
        }

        if (!settings.liveLyric && !settings.playBarLyrics && !settings.liveLyricNotification && !settings.xiaomiSuperIslandEnabled && !settings.desktopLyricEnabled) {
            publishTitle(song.name)
            return
        }
        lyricLoadJob = scope.launch {
            val result = runCatching { StreamApi.fullLyric(song) }.getOrNull()
            liveLyricLines = result?.let {
                // 同上：Kuromoji 首次加载切到 Default 池，避免阻塞 Main。
                withContext(Dispatchers.Default) {
                    // P0 加固：同上，解析异常降级为空歌词，不杀主线程 scope。
                    runCatching {
                        buildLyrics(
                            it.lyric,
                            it.translation,
                            dropEmptyLines = settings.dropEmptyLyricLines,
                            wordByWord = true,
                            // 同 local/cloud 分支：这条路径的 roman 无人消费，传 off 省去词典加载与分词。
                            romanMode = "off",
                        )
                    }.onFailure { t ->
                        Log.w(TAG, "buildLyrics failed (online branch), fallback to empty lyric", t)
                    }.getOrDefault(emptyList())
                }
            } ?: emptyList()
            publishCurrentLyric()
        }
    }

    private fun publishCurrentLyric() {
        val p = player ?: return
        val song = _state.value.song ?: return
        val offsetMs = 0
        val projection = projectLiveLyric(liveLyricLines, p.currentPosition - offsetMs)
        if (_playBarLyric.value != projection.text) _playBarLyric.value = projection.text
        if (_playBarLyricTranslation.value != projection.translation) {
            _playBarLyricTranslation.value = projection.translation
        }
        if (_playBarLyricLine.value != projection.barLine) _playBarLyricLine.value = projection.barLine
        if (_desktopLyricPrev.value != projection.prev) _desktopLyricPrev.value = projection.prev
        if (_desktopLyricNext.value != projection.next) _desktopLyricNext.value = projection.next
        if (_liveLyricLinesState.value != liveLyricLines) _liveLyricLinesState.value = liveLyricLines
        if (!MusicLibrary.settings.value.liveLyric) return
        publishTitle(projection.text.takeIf { it.isNotBlank() } ?: song.name)
    }

    private fun publishTitle(title: String?) {
        if (title == lastPublishedTitle) return
        lastPublishedTitle = title
        val p = player ?: return
        val index = p.currentMediaItemIndex
        val item = p.currentMediaItem ?: return
        val song = queue.getOrNull(index) ?: return
        val metadata = item.mediaMetadata.buildUpon()
            .setTitle(title ?: song.name)
            .build()
        p.replaceMediaItem(index, item.buildUpon().setMediaMetadata(metadata).build())
    }

    fun refreshArtwork(song: Song) {
        val p = player ?: return
        val count = minOf(queue.size, p.mediaItemCount)
        for (index in 0 until count) {
            if (queue[index].id != song.id) continue
            val item = p.getMediaItemAt(index)
            val artwork = ArtworkProvider.artworkUri(queue[index], CoverSize.LARGE.request)
                ?: ArtworkProvider.placeholderUri()
            val metadata = item.mediaMetadata.buildUpon().setArtworkUri(artwork).build()
            p.replaceMediaItem(index, item.buildUpon().setMediaMetadata(metadata).build())
        }
    }

    fun currentSong(): Song? = _state.value.song

    private fun Song.toMediaItem(br: Int): MediaItem {
        val song = if (isCloud) {
            CloudTags.read(MegurineApp.instance, remotePath)?.let { CloudTags.apply(this, it) } ?: this
        } else {
            this
        }
        val uri: String = when {
            song.isCloud -> WebDavApi.streamUrl(song)
            song.isLocal -> song.localUri
            else -> StreamApi.streamEndpoint(
                song.id,
                br,
                song.source,
                title = song.name,
                artist = song.artistText,
                album = song.album,
                preferredPlugin = if (song.isMusicFree) queuePreferredPlugin else "",
            )
        }
        val artwork: Uri = when {
            song.cover.isBlank() -> if (song.isLocal) {
                ArtworkProvider.placeholderUri()
            } else {
                ArtworkProvider.artworkUri(song, CoverSize.LARGE.request)
                    ?: ArtworkProvider.placeholderUri()
            }
            // 本地曲库的封面是 localart: 私有地址，转成 content URI 系统通知才能加载。
            LocalArtwork.isLocalArt(song.cover) ->
                ArtworkProvider.artworkUri(song, CoverSize.LARGE.request)
                    ?: ArtworkProvider.placeholderUri()
            song.cover.startsWith("file://") || song.cover.startsWith("content://") ->
                runCatching { Uri.parse(song.cover) }.getOrNull() ?: ArtworkProvider.placeholderUri()
            song.cover.startsWith("/") ->
                runCatching { Uri.fromFile(File(song.cover)) }.getOrNull() ?: ArtworkProvider.placeholderUri()
            else -> ArtworkProvider.artworkUri(song, CoverSize.LARGE.request)
                ?: ArtworkProvider.placeholderUri()
        }
        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.name)
                    .setArtist(song.artistText)
                    .setAlbumTitle(song.albumText)
                    .setArtworkUri(artwork)
                    .build()
            )
            .build()
    }
}
