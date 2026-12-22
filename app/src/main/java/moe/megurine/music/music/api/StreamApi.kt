package moe.megurine.music.music.api

import android.content.Context
import moe.megurine.music.music.CommentPage
import moe.megurine.music.music.Song
import moe.megurine.music.music.StreamInfo
import moe.megurine.music.music.lyrics.LyricResult
import moe.megurine.music.music.lyrics.StreamLyricStore
import moe.megurine.music.music.playback.PlaybackController
import moe.megurine.music.music.plugin.MusicFreePlugin

object StreamApi {
    const val NETEASE = "netease"

    const val AUTO_SOURCE = "mfauto"

    data class SearchArtist(
        val id: String,
        val name: String,
        val avatar: String,
        val songCount: Int = 0,
        val mid: String = "",
    )

    data class SearchAlbum(
        val id: String,
        val name: String,
        val artist: String,
        val cover: String,
        val size: Int = 0,
        val mid: String = "",
    )

    data class SearchPlaylist(
        val id: String,
        val name: String,
        val creator: String,
        val trackCount: Int,
        val cover: String = "",
    )

    data class OnlinePlaylistInfo(
        val name: String,
        val cover: String,
        val songs: List<Song>,
    )

    data class ImportedPlaylist(
        val name: String,
        val songs: List<Song>,
        val cover: String = "",
    )

    data class RankingItem(
        val id: String,
        val name: String,
        val cover: String,
    )

    data class DiscoverTab(
        val id: String,
        val title: String,
        val digest: String = "",
    )

    data class ArtistInfo(
        val id: String,
        val name: String,
        val avatar: String,
        val brief: String = "",
        val songCount: Int = 0,
        val albumCount: Int = 0,
        val hotSongs: List<Song> = emptyList(),
        val hasMoreSongs: Boolean = false,
    )

    data class ArtistAlbum(
        val id: String,
        val name: String,
        val cover: String,
        val year: String,
        val size: Int,
        val artist: String,
        val mid: String = "",
    )

    data class AlbumInfo(
        val id: String,
        val name: String,
        val cover: String,
        val artist: String,
        val publishDate: String,
        val songs: List<Song>,
        val description: String = "",
        val mid: String = "",
    )

    data class CoverCandidate(
        val song: Song,
        val plugin: MusicFreePlugin,
    )

    internal val streamItemIds get() = StreamResolver.streamItemIds

    fun setActivePlugin(pluginId: String) = StreamPlugins.setActivePlugin(pluginId)

    fun primaryPlugin(): MusicFreePlugin? = StreamPlugins.primaryPlugin()

    fun activePlugin(): MusicFreePlugin? = StreamPlugins.activePlugin()

    fun selectedSearchPlugin(): MusicFreePlugin? = StreamPlugins.selectedSearchPlugin()

    internal suspend fun resolvePlugin(pluginId: String): MusicFreePlugin? = StreamPlugins.resolvePlugin(pluginId)

    suspend fun searchSongs(
        keyword: String,
        count: Int = 30,
        page: Int = 1,
        onPartial: ((List<Song>) -> Unit)? = null,
    ): List<Song> = SearchRepository.searchSongs(keyword, count, page, onPartial)

    suspend fun searchArtists(keyword: String, limit: Int = 20): List<SearchArtist> =
        SearchRepository.searchArtists(keyword, limit)

    suspend fun searchAlbums(keyword: String, limit: Int = 20): List<SearchAlbum> =
        SearchRepository.searchAlbums(keyword, limit)

    suspend fun searchArtistSongs(
        pluginId: String,
        artistName: String,
        keyword: String,
        limit: Int = 50,
    ): List<Song> = SearchRepository.searchArtistSongs(pluginId, artistName, keyword, limit)

    suspend fun searchArtistAlbums(
        pluginId: String,
        artistName: String,
        keyword: String,
        limit: Int = 30,
    ): List<SearchAlbum> = SearchRepository.searchArtistAlbums(pluginId, artistName, keyword, limit)

    suspend fun platformOfPlugin(pluginId: String): String = SearchRepository.platformOfPlugin(pluginId)

    suspend fun searchPlaylists(
        keyword: String,
        limit: Int = 30,
        offset: Int = 0,
    ): List<SearchPlaylist> = SearchRepository.searchPlaylists(keyword, limit, offset)

    suspend fun discoverTabs(): List<DiscoverTab> = RankingCache.discoverTabs()

    suspend fun cachedBoards(): List<RankingItem> = RankingCache.cachedBoards()

    suspend fun refreshBoards(): List<RankingItem> = RankingCache.refreshBoards()

    suspend fun rankingBoards(): List<RankingItem> = RankingCache.rankingBoards()

    suspend fun playlistTracks(id: String): OnlinePlaylistInfo = RankingCache.playlistTracks(id)

    suspend fun playlistFirstCover(playlistId: String): String = RankingCache.playlistFirstCover(playlistId)

    fun detectPlaylistPlatform(raw: String): String? = RankingCache.detectPlaylistPlatform(raw)

    suspend fun importPlaylistFromLink(raw: String): ImportedPlaylist = RankingCache.importPlaylistFromLink(raw)

    suspend fun artistInfo(
        artistId: String,
        artistName: String = "",
        pluginId: String = "",
    ): ArtistInfo? = SourceArtist.info(artistId, artistName, pluginId)

    suspend fun artistSongs(
        artistId: String,
        page: Int,
        pluginId: String = "",
        artistName: String = "",
    ): Pair<List<Song>, Boolean> = SourceArtist.songs(artistId, page, pluginId, artistName)

    suspend fun artistAlbums(
        artistId: String,
        page: Int,
        pluginId: String = "",
        artistName: String = "",
    ): Pair<List<ArtistAlbum>, Boolean> = SourceArtist.albums(artistId, page, pluginId, artistName)

    suspend fun artistAvatar(name: String, artistId: String = "", pluginId: String = ""): String =
        SourceArtist.avatar(name, artistId, pluginId)

    suspend fun albumInfo(
        albumId: String,
        pluginId: String = "",
        albumMid: String = "",
        albumName: String = "",
        artistName: String = "",
    ): AlbumInfo? = SourceAlbum.info(albumId, albumMid, pluginId, albumName, artistName)

    fun restorePreferredSources(context: Context) = StreamResolver.restorePreferredSources(context)

    fun streamHeaders(id: String, br: Int, source: String): Map<String, String> =
        StreamResolver.streamHeaders(id, br, source)

    fun actualPlatform(songId: String): String = StreamResolver.actualPlatform(songId)

    fun playingPlatformKey(song: Song): String = StreamResolver.playingPlatformKey(song)

    fun playingPlatformLabel(song: Song): String = StreamResolver.playingPlatformLabel(song)

    fun streamPluginId(song: Song): String? = StreamResolver.streamPluginId(song)

    fun entrySong(song: Song): Song = StreamResolver.entrySong(song)

    fun entryPluginId(song: Song): String = StreamResolver.entryPluginId(song)

    fun needsSourceRematch(song: Song): Boolean = StreamResolver.needsSourceRematch(song)

    suspend fun resolveAutoStreamUrl(
        id: String,
        br: Int,
        title: String,
        artist: String,
        album: String,
        force: Boolean = false,
        limit: Int = Int.MAX_VALUE,
    ): String? = StreamResolver.resolveAutoStreamUrl(id, br, title, artist, album, force, limit)

    suspend fun resolveStreamUrl(
        id: String,
        br: Int,
        source: String,
        force: Boolean = false,
        title: String = "",
        artist: String = "",
        preferredPlugin: String = "",
    ): String? = StreamResolver.resolveStreamUrl(id, br, source, force, title, artist, preferredPlugin)

    suspend fun resolveStream(song: Song, br: Int, force: Boolean = false): StreamInfo? =
        StreamResolver.resolveStream(song, br, force)

    suspend fun prefetch(song: Song?, br: Int) = StreamResolver.prefetch(song, br)

    suspend fun rematchSong(song: Song): Song? = SongMatcher.rematchSong(song)

    suspend fun fallbackPlaybackSource(song: Song, br: Int): Song? =
        StreamResolver.fallbackPlaybackSource(song, br)

    suspend fun matchInPlugin(pluginId: String, song: Song): Song? = SongMatcher.matchInPlugin(pluginId, song)

    suspend fun findCoverCandidates(song: Song): List<CoverCandidate> = SongMatcher.findCoverCandidates(song)

    suspend fun matchInEnabledSources(
        title: String,
        artist: String,
        album: String = "",
        durationMs: Long = 0L,
    ): Song? = SongMatcher.matchInEnabledSources(title, artist, album, durationMs)

    fun setPreferredSource(song: Song, pluginId: String, matched: Song? = null) =
        StreamResolver.setPreferredSource(song, pluginId, matched)

    fun adoptSourceMetadata(song: Song, matched: Song): Song = SongMatcher.adoptSourceMetadata(song, matched)

    fun preferFirstAutoSource(songId: String, br: Int) = StreamResolver.preferFirstAutoSource(songId, br)

    fun streamEndpoint(
        id: String,
        br: Int,
        source: String = NETEASE,
        title: String = "",
        artist: String = "",
        album: String = "",
        preferredPlugin: String = "",
    ): String = StreamResolver.streamEndpoint(id, br, source, title, artist, album, preferredPlugin)

    fun cachedStreamUrl(id: String, br: Int, source: String): String? =
        StreamResolver.cachedStreamUrl(id, br, source)

    fun storedStreamSizeFor(id: String, br: Int, source: String): Long =
        StreamResolver.storedStreamSizeFor(id, br, source)

    fun rememberStreamSize(id: String, br: Int, source: String, size: Long) =
        StreamResolver.rememberStreamSize(id, br, source, size)

    fun invalidateStreamUrl(id: String, br: Int, source: String) =
        StreamResolver.invalidateStreamUrl(id, br, source)

    fun clearHttpCache() = StreamResolver.clearHttpCache()

    fun invalidateAutoOrder() {
        StreamResolver.resetAutoOrderState()
        clearLyricCache()
        PlaybackController.refreshLiveLyric()
    }

    fun lyricTag(song: Song): String = StreamLyricStore.lyricTag(song)
    fun cachedLyric(song: Song): LyricResult? = StreamLyricStore.cachedLyric(song)
    fun setLyricOverride(song: Song, result: LyricResult) = StreamLyricStore.setLyricOverride(song, result)
    fun hasLyricOverride(song: Song) = StreamLyricStore.hasLyricOverride(song)
    fun clearLyricOverride(song: Song) = StreamLyricStore.clearLyricOverride(song)
    fun dropLyricCache(songId: String) = StreamLyricStore.dropLyricCache(songId)
    fun cacheLyric(song: Song, result: LyricResult) = StreamLyricStore.cacheLyric(song, result)
    suspend fun fullLyric(song: Song): LyricResult? = StreamLyricStore.fullLyric(song)
    fun clearLyricCache() = StreamLyricStore.clearLyricCache()
    fun clearLyricOverrides() = StreamLyricStore.clearLyricOverrides()
    fun lyricOverrideBytes(): Long = StreamLyricStore.lyricOverrideBytes()

    suspend fun comments(song: Song, page: Int): CommentPage = StreamResolver.comments(song, page)

    fun commentKey(song: Song): String = StreamResolver.commentKey(song)

    fun coverUrl(song: Song, size: Int = CoverResolver.THUMB): String =
        CoverResolver.forSong(song, size)

    fun sizedCover(url: String, size: Int = CoverResolver.THUMB): String =
        CoverResolver.forUrl(url, size)

    suspend fun warmShareUrl(song: Song): String? = ShareApi.link(song)

    fun clearCaches() {
        SourceApi.clear()
        SourceArtist.clear()
        CoverResolver.clear()
        ShareApi.clear()
        MetadataApi.clear()
        RankingCache.clear()
        StreamResolver.clearRuntimeCaches()
        clearLyricCache()
    }
}
