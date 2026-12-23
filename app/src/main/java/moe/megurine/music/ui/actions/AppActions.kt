package moe.megurine.music.ui.actions
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.StateFlow
import moe.megurine.music.music.*
import moe.megurine.music.music.api.*
import moe.megurine.music.music.playback.*
import moe.megurine.music.music.store.*
import moe.megurine.music.music.lyrics.*
import moe.megurine.music.ui.utils.LibrarySortKey
import moe.megurine.music.ui.utils.LibrarySortState
import moe.megurine.music.ui.utils.LibrarySortTarget

interface StreamActions {
    fun adoptSourceMetadata(song: Song, matched: Song) = StreamApi.adoptSourceMetadata(song, matched)
    suspend fun albumInfo(
        albumId: String,
        pluginId: String = "",
        albumMid: String = "",
        albumName: String = "",
        artistName: String = "",
    ) = StreamApi.albumInfo(albumId, pluginId, albumMid, albumName, artistName)
    suspend fun artistAlbums(
        artistId: String,
        page: Int,
        pluginId: String = "",
        artistName: String = "",
    ) = StreamApi.artistAlbums(artistId, page, pluginId, artistName)
    suspend fun artistAvatar(name: String, artistId: String = "", pluginId: String = "") = StreamApi.artistAvatar(name, artistId, pluginId)
    suspend fun artistInfo(
        artistId: String,
        artistName: String = "",
        pluginId: String = "",
    ) = StreamApi.artistInfo(artistId, artistName, pluginId)
    suspend fun artistSongs(
        artistId: String,
        page: Int,
        pluginId: String = "",
        artistName: String = "",
    ) = StreamApi.artistSongs(artistId, page, pluginId, artistName)
    fun cacheLyric(song: Song, result: LyricResult) = StreamApi.cacheLyric(song, result)
    suspend fun cachedBoards() = StreamApi.cachedBoards()
    fun cachedLyric(song: Song) = StreamApi.cachedLyric(song)
    fun commentKey(song: Song) = StreamApi.commentKey(song)
    suspend fun comments(song: Song, page: Int) = StreamApi.comments(song, page)
    fun coverUrl(song: Song, size: Int = CoverResolver.THUMB) = StreamApi.coverUrl(song, size)
    fun entryPluginId(song: Song) = StreamApi.entryPluginId(song)
    fun entrySong(song: Song) = StreamApi.entrySong(song)
    suspend fun findCoverCandidates(song: Song) = StreamApi.findCoverCandidates(song)
    suspend fun fullLyric(song: Song) = StreamApi.fullLyric(song)
    fun invalidateAutoOrder() = StreamApi.invalidateAutoOrder()
    fun lyricTag(song: Song) = StreamApi.lyricTag(song)
    suspend fun matchInPlugin(pluginId: String, song: Song) = StreamApi.matchInPlugin(pluginId, song)
    fun needsSourceRematch(song: Song) = StreamApi.needsSourceRematch(song)
    suspend fun platformOfPlugin(pluginId: String) = StreamApi.platformOfPlugin(pluginId)
    fun playingPlatformKey(song: Song) = StreamApi.playingPlatformKey(song)
    fun playingPlatformLabel(song: Song) = StreamApi.playingPlatformLabel(song)
    suspend fun playlistFirstCover(playlistId: String) = StreamApi.playlistFirstCover(playlistId)
    suspend fun playlistTracks(id: String) = StreamApi.playlistTracks(id)
    fun preferFirstAutoSource(songId: String, br: Int) = StreamApi.preferFirstAutoSource(songId, br)
    suspend fun rankingBoards() = StreamApi.rankingBoards()
    suspend fun refreshBoards() = StreamApi.refreshBoards()
    suspend fun rematchSong(song: Song) = StreamApi.rematchSong(song)
    suspend fun searchAlbums(keyword: String, limit: Int = 20) = StreamApi.searchAlbums(keyword, limit)
    suspend fun searchArtistAlbums(
        pluginId: String,
        artistName: String,
        keyword: String,
        limit: Int = 30,
    ) = StreamApi.searchArtistAlbums(pluginId, artistName, keyword, limit)
    suspend fun searchArtistSongs(
        pluginId: String,
        artistName: String,
        keyword: String,
        limit: Int = 50,
    ) = StreamApi.searchArtistSongs(pluginId, artistName, keyword, limit)
    suspend fun searchArtists(keyword: String, limit: Int = 20) = StreamApi.searchArtists(keyword, limit)
    suspend fun searchPlaylists(
        keyword: String,
        limit: Int = 30,
        offset: Int = 0,
    ) = StreamApi.searchPlaylists(keyword, limit, offset)
    suspend fun searchSongs(
        keyword: String,
        count: Int = 30,
        page: Int = 1,
        onPartial: ((List<Song>) -> Unit)? = null,
    ) = StreamApi.searchSongs(keyword, count, page, onPartial)
    fun selectedSearchPlugin() = StreamApi.selectedSearchPlugin()
    fun setLyricOverride(song: Song, result: LyricResult) = StreamApi.setLyricOverride(song, result)
    fun hasLyricOverride(song: Song) = StreamApi.hasLyricOverride(song)
    fun clearLyricOverride(song: Song) = StreamApi.clearLyricOverride(song)
    fun setPreferredSource(song: Song, pluginId: String, matched: Song? = null) = StreamApi.setPreferredSource(song, pluginId, matched)
    fun sizedCover(url: String, size: Int = CoverResolver.THUMB) = StreamApi.sizedCover(url, size)
    fun streamPluginId(song: Song) = StreamApi.streamPluginId(song)
    suspend fun warmShareUrl(song: Song) = StreamApi.warmShareUrl(song)
}

interface PlaybackActions {
    fun addToQueue(song: Song) = PlaybackController.addToQueue(song)
    fun applyAudioFocus() = PlaybackController.applyAudioFocus()
    fun applySourceSwitch(songId: String, updated: Song, queueSourcePlugin: String = "") = PlaybackController.applySourceSwitch(songId, updated, queueSourcePlugin)
    fun audioSessionId() = PlaybackController.audioSessionId()
    fun clearQueue() = PlaybackController.clearQueue()
    fun currentSong() = PlaybackController.currentSong()
    fun cyclePlayMode() = PlaybackController.cyclePlayMode()
    fun isRadio() = PlaybackController.isRadio()
    fun moveInQueue(from: Int, to: Int) = PlaybackController.moveInQueue(from, to)
    fun next() = PlaybackController.next()
    fun playAt(index: Int) = PlaybackController.playAt(index)
    val playBarLyric: StateFlow<String> get() = PlaybackController.playBarLyric
    val playBarLyricLine: StateFlow<BarLyricLine?> get() = PlaybackController.playBarLyricLine
    val playBarLyricTranslation: StateFlow<String> get() = PlaybackController.playBarLyricTranslation
    fun playNext(song: Song) = PlaybackController.playNext(song)
    fun playSongs(songs: List<Song>, startIndex: Int = 0, startPositionMs: Long = 0L) = PlaybackController.playSongs(songs, startIndex, startPositionMs)
    fun previous() = PlaybackController.previous()
    fun refreshArtwork(song: Song) = PlaybackController.refreshArtwork(song)
    fun refreshLiveLyric() = PlaybackController.refreshLiveLyric()
    fun reloadCurrent() = PlaybackController.reloadCurrent()
    fun removeByLocalUri(uris: Set<String>) = PlaybackController.removeByLocalUri(uris)
    fun removeFromQueue(songId: String) = PlaybackController.removeFromQueue(songId)
    fun saveSession(blocking: Boolean = false) = PlaybackController.saveSession(blocking)
    fun seekTo(positionMs: Long) = PlaybackController.seekTo(positionMs)
    fun setPlayMode(mode: PlayMode) = PlaybackController.setPlayMode(mode)
    fun setPlaybackSpeed(speed: Float) = PlaybackController.setPlaybackSpeed(speed)
    fun setVolume(volume: Float) = PlaybackController.setVolume(volume)
    val state: StateFlow<PlaybackUiState> get() = PlaybackController.state
    fun toggle() = PlaybackController.toggle()
}

interface LibraryActions {
    val SHORT_AUDIO_OPTIONS: List<Int> get() = MusicLibrary.SHORT_AUDIO_OPTIONS
    fun addSongToPlaylist(playlistId: String, song: Song) = MusicLibrary.addSongToPlaylist(playlistId, song)
    fun addSongsToPlaylist(playlistId: String, songs: List<Song>) = MusicLibrary.addSongsToPlaylist(playlistId, songs)
    fun applyFavoriteOrder(ordered: List<Song>) = MusicLibrary.applyFavoriteOrder(ordered)
    fun applyPlaylistCardsOrder(ordered: List<Playlist>) = MusicLibrary.applyPlaylistCardsOrder(ordered)
    fun applyPlaylistOrder(playlistId: String, ordered: List<Song>) = MusicLibrary.applyPlaylistOrder(playlistId, ordered)
    fun clearHistory() = MusicLibrary.clearHistory()
    fun createPlaylist(name: String) = MusicLibrary.createPlaylist(name)
    val defaultHomeTab: StateFlow<Int> get() = MusicLibrary.defaultHomeTab
    fun deletePlaylist(id: String) = MusicLibrary.deletePlaylist(id)
    fun deletePlaylists(ids: Collection<String>) = MusicLibrary.deletePlaylists(ids)
    val favoriteAlbums: StateFlow<List<FavoriteAlbum>> get() = MusicLibrary.favoriteAlbums
    val favorites: StateFlow<List<Song>> get() = MusicLibrary.favorites
    val followedArtists: StateFlow<List<FollowedArtist>> get() = MusicLibrary.followedArtists
    val history: StateFlow<List<Song>> get() = MusicLibrary.history
    fun importSettingsJson(json: org.json.JSONObject) = MusicLibrary.importSettingsJson(json)
    val librarySort: StateFlow<LibrarySortState> get() = MusicLibrary.librarySort
    fun playlist(id: String) = MusicLibrary.playlist(id)
    val playlists: StateFlow<List<Playlist>> get() = MusicLibrary.playlists
    fun removeByLocalUri(uris: Set<String>) = MusicLibrary.removeByLocalUri(uris)
    fun removeFavorite(songId: String) = MusicLibrary.removeFavorite(songId)
    fun removeHistory(songId: String) = MusicLibrary.removeHistory(songId)
    fun removeSongFromPlaylist(playlistId: String, songId: String) = MusicLibrary.removeSongFromPlaylist(playlistId, songId)
    fun renamePlaylist(id: String, name: String) = MusicLibrary.renamePlaylist(id, name)
    fun replaceAll(
        playlists: List<Playlist>,
        favorites: List<Song>,
        history: List<Song>,
    ) = MusicLibrary.replaceAll(playlists, favorites, history)
    fun replaceFavoriteAlbums(list: List<FavoriteAlbum>) = MusicLibrary.replaceFavoriteAlbums(list)
    fun replaceFollowedArtists(list: List<FollowedArtist>) = MusicLibrary.replaceFollowedArtists(list)
    fun resetEqualizer() = MusicLibrary.resetEqualizer()
    fun selectEqualizerPreset(index: Int) = MusicLibrary.selectEqualizerPreset(index)
    fun setAdvancedEffect(index: Int) = MusicLibrary.setAdvancedEffect(index)
    fun setAdvancedEffectsEnabled(enabled: Boolean) = MusicLibrary.setAdvancedEffectsEnabled(enabled)
    fun setAdvancedMaterial(enabled: Boolean) = MusicLibrary.setAdvancedMaterial(enabled)
    fun setAllowPlayWithOthers(allowed: Boolean) = MusicLibrary.setAllowPlayWithOthers(allowed)
    fun setAudioFade(enabled: Boolean) = MusicLibrary.setAudioFade(enabled)
    fun setAutoResume(enabled: Boolean) = MusicLibrary.setAutoResume(enabled)
    fun setBufferWaitSeconds(seconds: Int) = MusicLibrary.setBufferWaitSeconds(seconds)
    fun setControllerRightIcon(icon: String) = MusicLibrary.setControllerRightIcon(icon)
    fun setCoverCircular(circular: Boolean) = MusicLibrary.setCoverCircular(circular)
    fun setCoverRotate(enabled: Boolean) = MusicLibrary.setCoverRotate(enabled)
    fun setDefaultHomeTab(tab: Int) = MusicLibrary.setDefaultHomeTab(tab)
    fun setDownloadMetadata(enabled: Boolean) = MusicLibrary.setDownloadMetadata(enabled)
    fun setDownloadNamePattern(pattern: String) = MusicLibrary.setDownloadNamePattern(pattern)
    fun setDownloadPath(path: String, treeUri: String? = null) = MusicLibrary.setDownloadPath(path, treeUri)
    fun setDownloadQuality(quality: AudioQuality) = MusicLibrary.setDownloadQuality(quality)
    fun setDropEmptyLyricLines(enabled: Boolean) = MusicLibrary.setDropEmptyLyricLines(enabled)
    fun setDesktopLyricEnabled(enabled: Boolean) = MusicLibrary.setDesktopLyricEnabled(enabled)
    fun setDesktopLyricLocked(locked: Boolean) = MusicLibrary.setDesktopLyricLocked(locked)
    fun setDesktopLyricFontSize(size: Float) = MusicLibrary.setDesktopLyricFontSize(size)
    fun setDesktopLyricOpacity(opacity: Float) = MusicLibrary.setDesktopLyricOpacity(opacity)
    fun resetDesktopLyricPosition() = MusicLibrary.resetDesktopLyricPosition()
    fun setDesktopLyricBackground(mode: String) = MusicLibrary.setDesktopLyricBackground(mode)
    fun setDesktopLyricBackgroundOpacity(value: Int) = MusicLibrary.setDesktopLyricBackgroundOpacity(value)
    fun setDesktopLyricCornerRadius(value: Int) = MusicLibrary.setDesktopLyricCornerRadius(value)
    fun setDesktopLyricWidthPercent(value: Int) = MusicLibrary.setDesktopLyricWidthPercent(value)
    fun setDesktopLyricTextColor(color: String) = MusicLibrary.setDesktopLyricTextColor(color)
    fun setDesktopLyricFontWeight(weight: Int) = MusicLibrary.setDesktopLyricFontWeight(weight)
    fun setDesktopLyricAlign(align: String) = MusicLibrary.setDesktopLyricAlign(align)
    fun setDesktopLyricGradient(enabled: Boolean) = MusicLibrary.setDesktopLyricGradient(enabled)
    fun setDesktopLyricGradientEnd(color: String) = MusicLibrary.setDesktopLyricGradientEnd(color)
    fun setDesktopLyricGradientVertical(enabled: Boolean) = MusicLibrary.setDesktopLyricGradientVertical(enabled)
    fun setDesktopLyricTranslationMode(mode: String) = MusicLibrary.setDesktopLyricTranslationMode(mode)
    fun setDesktopLyricContextBefore(count: Int) = MusicLibrary.setDesktopLyricContextBefore(count)
    fun setDesktopLyricContextAfter(count: Int) = MusicLibrary.setDesktopLyricContextAfter(count)
    fun setDesktopLyricAutoHideMenu(enabled: Boolean) = MusicLibrary.setDesktopLyricAutoHideMenu(enabled)
    fun setDesktopLyricClickThrough(enabled: Boolean) = MusicLibrary.setDesktopLyricClickThrough(enabled)
    fun setDynamicColor(enabled: Boolean) = MusicLibrary.setDynamicColor(enabled)
    fun setDynamicColorSource(source: String) = MusicLibrary.setDynamicColorSource(source)
    fun setEqualizerGain(band: Int, gain: Float) = MusicLibrary.setEqualizerGain(band, gain)
    fun applyAutoEqProfile(profileName: String, gains: List<Float>) =
        MusicLibrary.applyAutoEqProfile(profileName, gains)
    fun setFallbackSourceOnFailure(enabled: Boolean) = MusicLibrary.setFallbackSourceOnFailure(enabled)
    fun setFlowStyle(style: String) = MusicLibrary.setFlowStyle(style)
    fun setHideControllerIcons(hide: Boolean) = MusicLibrary.setHideControllerIcons(hide)
    fun setHideSongDuration(hide: Boolean) = MusicLibrary.setHideSongDuration(hide)
    fun setHighPrecisionOutput(enabled: Boolean) = MusicLibrary.setHighPrecisionOutput(enabled)
    fun setImmersiveCover(enabled: Boolean) = MusicLibrary.setImmersiveCover(enabled)
    fun setKaraokeEnabled(enabled: Boolean) = MusicLibrary.setKaraokeEnabled(enabled)
    fun setKaraokeStrength(strength: Float) = MusicLibrary.setKaraokeStrength(strength)
    fun setLibrarySort(
        target: LibrarySortTarget,
        key: LibrarySortKey,
        descending: Boolean,
    ) = MusicLibrary.setLibrarySort(target, key, descending)
    fun setLiveLyric(enabled: Boolean) = MusicLibrary.setLiveLyric(enabled)
    fun setLiveLyricNotification(enabled: Boolean) = MusicLibrary.setLiveLyricNotification(enabled)
    fun setLiveLyricNotificationTranslation(enabled: Boolean) = MusicLibrary.setLiveLyricNotificationTranslation(enabled)
    fun setLyricCentered(centered: Boolean) = MusicLibrary.setLyricCentered(centered)
    fun setLyricFontSize(size: Float) = MusicLibrary.setLyricFontSize(size)
    fun setLyricFontWeight(weight: Int) = MusicLibrary.setLyricFontWeight(weight)
    fun setLyricRomanMode(mode: String) = MusicLibrary.setLyricRomanMode(mode)
    fun setModernStandby(enabled: Boolean) = MusicLibrary.setModernStandby(enabled)
    fun setNativePreviousSwitch(enabled: Boolean) = MusicLibrary.setNativePreviousSwitch(enabled)
    fun setPlayBarLyrics(enabled: Boolean) = MusicLibrary.setPlayBarLyrics(enabled)
    fun setPlayBarLyricsTranslation(enabled: Boolean) = MusicLibrary.setPlayBarLyricsTranslation(enabled)
    fun setPlaybackSpeed(speed: Float) = MusicLibrary.setPlaybackSpeed(speed)
    fun setPlayerBackground(mode: String) = MusicLibrary.setPlayerBackground(mode)
    fun setPlaylistCover(id: String, cover: String) = MusicLibrary.setPlaylistCover(id, cover)
    fun setPlaylistPreferenceEnabled(enabled: Boolean) = MusicLibrary.setPlaylistPreferenceEnabled(enabled)
    fun setProfileLayout(layout: List<ProfileSectionItem>) = MusicLibrary.setProfileLayout(layout)
    fun setPlaylistPreferences(values: List<String>) = MusicLibrary.setPlaylistPreferences(values)
    fun setPredictiveBack(enabled: Boolean) = MusicLibrary.setPredictiveBack(enabled)
    fun setQuality(quality: AudioQuality) = MusicLibrary.setQuality(quality)
    fun setScanFolders(folders: List<String>) = MusicLibrary.setScanFolders(folders)
    fun setSearchPluginId(id: String) = MusicLibrary.setSearchPluginId(id)
    fun setShortAudioMinSeconds(seconds: Int) = MusicLibrary.setShortAudioMinSeconds(seconds)
    fun setShowLyricsTranslation(show: Boolean) = MusicLibrary.setShowLyricsTranslation(show)
    fun setShowSourceTags(show: Boolean) = MusicLibrary.setShowSourceTags(show)
    fun setSkipShortAudio(enabled: Boolean) = MusicLibrary.setSkipShortAudio(enabled)
    fun setSkipShortPreview(enabled: Boolean) = MusicLibrary.setSkipShortPreview(enabled)
    fun setTitleCentered(centered: Boolean) = MusicLibrary.setTitleCentered(centered)
    fun setVolume(volume: Float) = MusicLibrary.setVolume(volume)
    fun setWebDavCacheWhileListening(enabled: Boolean) = MusicLibrary.setWebDavCacheWhileListening(enabled)
    fun setWebDavConfig(url: String, username: String, password: String) = MusicLibrary.setWebDavConfig(url, username, password)
    fun setWebDavFullScan(enabled: Boolean) = MusicLibrary.setWebDavFullScan(enabled)
    fun setXiaomiSuperIslandCover(enabled: Boolean) = MusicLibrary.setXiaomiSuperIslandCover(enabled)
    fun setXiaomiSuperIslandEnabled(enabled: Boolean) = MusicLibrary.setXiaomiSuperIslandEnabled(enabled)
    fun setXiaomiSuperIslandMode(mode: Int) = MusicLibrary.setXiaomiSuperIslandMode(mode)
    fun setXiaomiSuperIslandThemeColor(enabled: Boolean) = MusicLibrary.setXiaomiSuperIslandThemeColor(enabled)
    val settings: StateFlow<MusicSettings> get() = MusicLibrary.settings
    fun toggleFavorite(song: Song) = MusicLibrary.toggleFavorite(song)
    fun toggleFavoriteAlbum(album: FavoriteAlbum) = MusicLibrary.toggleFavoriteAlbum(album)
    fun toggleFollowedArtist(artist: FollowedArtist) = MusicLibrary.toggleFollowedArtist(artist)
}

interface LocalActions {
    val lastScanAt: StateFlow<Long> get() = LocalLibrary.lastScanAt
    fun removeByUris(context: Context, uris: Set<String>) = LocalLibrary.removeByUris(context, uris)
    suspend fun scan(
        context: Context,
        skipShortAudio: Boolean = false,
        customFolders: List<String> = emptyList(),
        shortAudioMinSeconds: Int = 30,
    ) = LocalLibrary.scan(context, skipShortAudio, customFolders, shortAudioMinSeconds)
    val scannedCount: StateFlow<Int> get() = LocalLibrary.scannedCount
    val scanning: StateFlow<Boolean> get() = LocalLibrary.scanning
    fun songFromUri(context: Context, uri: Uri) = LocalLibrary.songFromUri(context, uri)
    val songs: StateFlow<List<Song>> get() = LocalLibrary.songs
}

internal object DefaultAppActions : AppActions {
    override val stream: StreamActions get() = DefaultStreamActions
    override val playback: PlaybackActions get() = DefaultPlaybackActions
    override val library: LibraryActions get() = DefaultLibraryActions
    override val local: LocalActions get() = DefaultLocalActions
}
private object DefaultStreamActions : StreamActions
private object DefaultPlaybackActions : PlaybackActions
private object DefaultLibraryActions : LibraryActions
private object DefaultLocalActions : LocalActions

interface AppActions {
    val stream: StreamActions
    val playback: PlaybackActions
    val library: LibraryActions
    val local: LocalActions
}

val LocalAppActions = staticCompositionLocalOf<AppActions> { DefaultAppActions }
