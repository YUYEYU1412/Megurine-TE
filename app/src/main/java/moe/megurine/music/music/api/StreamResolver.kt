package moe.megurine.music.music.api

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.CommentPage
import moe.megurine.music.music.Song
import moe.megurine.music.music.StreamInfo
import moe.megurine.music.music.plugin.MusicFreePlatforms
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime
import moe.megurine.music.music.store.LruCacheMap
import moe.megurine.music.music.store.MusicLibrary

internal object StreamResolver {
    private class AutoState(var order: List<String>, var index: Int)

    internal class SourceOverride(val pluginId: String, val matched: Song)

    private val autoStates = LruCacheMap<String, AutoState>(512)
    private val misses = LruCacheMap<String, Boolean>(2048)
    private val actualPlatforms = mutableStateMapOf<String, String>()
    private val streamPlugins = LruCacheMap<String, String>(1024)
    internal val streamItemIds = LruCacheMap<String, String>(1024)
    private val sourceOverrides = LruCacheMap<String, SourceOverride>(512)
    private val commentPlugins = LruCacheMap<String, String>(256)
    private val commentSeen = LruCacheMap<String, MutableSet<Long>>(64)

    private class UrlEntry(val url: String, val at: Long)

    private val urlCache = LruCacheMap<String, UrlEntry>(128)
    private val headerCache = LruCacheMap<String, Map<String, String>>(128)
    private val resolvedSizeCache = LruCacheMap<String, Long>(128)

    private const val URL_TTL_MS = 20 * 60 * 1000L

    private fun urlKey(id: String, br: Int, source: String) = "$source@$id@$br"

    private fun autoKey(id: String, br: Int) = "$id@$br"

    fun restorePreferredSources(context: Context) {
        SourcePreferenceStore.restore(context)
    }

    private fun rememberResolved(id: String, br: Int, source: String, media: MediaSource) {
        val key = urlKey(id, br, source)
        urlCache[key] = UrlEntry(media.url, System.currentTimeMillis())
        if (media.headers.isNotEmpty()) headerCache[key] = media.headers else headerCache.remove(key)
        if (media.size > 0L) resolvedSizeCache[key] = media.size
    }

    fun streamHeaders(id: String, br: Int, source: String): Map<String, String> =
        headerCache[urlKey(id, br, source)].orEmpty()

    fun actualPlatform(songId: String): String = actualPlatforms[songId].orEmpty()

    fun playingPlatformKey(song: Song): String =
        actualPlatforms[song.id]?.takeIf { it.isNotBlank() } ?: song.platformKey

    fun playingPlatformLabel(song: Song): String {
        val fallback = streamPluginId(song)
            ?.let { id -> MusicFreePluginStore.pluginById(id)?.name }
            ?.let { name -> MusicFreePlatforms.label(name) }
            .orEmpty()
        return MusicFreePlatforms.label(playingPlatformKey(song), fallback)
    }

    fun streamPluginId(song: Song): String? {
        sourceOverrides[song.id]?.let { return it.pluginId }
        MusicFreeRuntime.parseSource(song.source)?.second?.takeIf { it.isNotBlank() }?.let { return it }
        return if (song.isAutoSource) streamPlugins[song.id] else null
    }

    fun entrySong(song: Song): Song = sourceOverrides[song.id]?.matched ?: song

    fun entryPluginId(song: Song): String =
        sourceOverrides[song.id]?.pluginId
            ?: MusicFreeRuntime.parseSource(song.source)?.second.orEmpty()

    fun needsSourceRematch(song: Song): Boolean {
        if (!song.isMusicFree) return false
        val pluginId = MusicFreeRuntime.parseSource(song.source)?.second ?: return true
        return SourceApi.enabled(pluginId) == null
    }

    private fun autoOrder(songId: String): List<String> {
        val enabled = MusicFreePluginStore.enabledPlugins().map { it.id }
        if (enabled.isEmpty()) return emptyList()
        val seed = SourcePreferenceStore.pinnedOrder(songId)?.filter { it in enabled }.orEmpty()
        val base = seed + enabled.filterNot { it in seed }
        val preferred = SourcePreferenceStore.preferred(songId)?.takeIf { it in enabled }
        return if (preferred != null) listOf(preferred) + base.filterNot { it == preferred } else base
    }

    private suspend fun pick(
        pluginId: String,
        title: String,
        artist: String,
        br: Int,
        durationMs: Long = 0L,
        probe: Boolean = false,
    ): Pair<MediaSource, Song>? {
        if (misses.contains("$pluginId@$title@$artist")) return null
        val target = SourceApi.enabled(pluginId) ?: return null
        val song = SongMatcher.pickMatched(
            candidates = SongMatcher.matchCandidates(target, title, artist),
            title = title,
            artists = SongText.splitArtists(artist),
            durationMs = durationMs,
        )
        if (song == null) {
            rememberMiss(pluginId, title, artist)
            return null
        }
        val item = SourceApi.itemFor(song.id, target, song.name, song.artistText)
        val media = SourceApi.media(target, item, br)
        if (media == null) {
            rememberMiss(pluginId, title, artist)
            return null
        }
        if (probe && !withContext(Dispatchers.IO) { HttpClient.probeMedia(media.url, media.headers) }) {
            rememberMiss(pluginId, title, artist)
            return null
        }
        return media to song
    }

    private fun rememberMiss(pluginId: String, title: String, artist: String) {
        misses.put("$pluginId@$title@$artist", true)
    }

    suspend fun resolveAutoStreamUrl(
        id: String,
        br: Int,
        title: String,
        artist: String,
        album: String,
        force: Boolean = false,
        limit: Int = Int.MAX_VALUE,
    ): String? = withContext(Dispatchers.IO) {
        if (id.isBlank()) return@withContext null
        if (force) invalidateStreamUrl(id, br, StreamApi.AUTO_SOURCE)
        else cachedStreamUrl(id, br, StreamApi.AUTO_SOURCE)?.let { return@withContext it }

        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        val order = autoOrder(id)
        if (order.isEmpty()) return@withContext null

        val key = autoKey(id, br)
        val probe = MusicLibrary.settings.value.fallbackSourceOnFailure
        var index = autoStates[key]?.index ?: 0
        if (index !in order.indices) index = 0

        var tried = 0
        var cursor = index
        while (cursor < order.size && tried < limit) {
            val pluginId = order[cursor]
            cursor++
            tried++
            val hit = pick(pluginId, title, artist, br, probe = probe) ?: continue
            val (media, song) = hit
            autoStates[key] = AutoState(order, cursor - 1)
            streamPlugins[id] = pluginId
            streamItemIds[id] = song.id
            actualPlatforms[id] = song.platformKey.ifBlank { pluginId }
            rememberResolved(id, br, StreamApi.AUTO_SOURCE, media)
            StreamPlugins.setActivePlugin(pluginId)
            return@withContext media.url
        }
        null
    }

    suspend fun resolveStreamUrl(
        id: String,
        br: Int,
        source: String,
        force: Boolean = false,
        title: String = "",
        artist: String = "",
        preferredPlugin: String = "",
    ): String? = withContext(Dispatchers.IO) {
        if (id.isBlank()) return@withContext null
        if (!force) cachedStreamUrl(id, br, source)?.let { return@withContext it }
        val override = sourceOverrides[id]
        val originalPlugin = MusicFreeRuntime.parseSource(source)?.second
        val chosen = preferredPlugin.ifBlank { SourcePreferenceStore.preferred(id).orEmpty() }
        val preferred = chosen.takeIf {
            it.isNotBlank() && it != originalPlugin && override == null && SourceApi.enabled(it) != null
        }
        if (preferred != null && title.isNotBlank()) {
            MusicFreePluginStore.load()
            MusicFreeRuntime.prepare()
            val hit = pick(preferred, title, artist, br)
            if (hit != null) {
                val (media, matched) = hit
                sourceOverrides[id] = SourceOverride(preferred, matched)
                streamPlugins[id] = preferred
                streamItemIds[id] = matched.id
                actualPlatforms[id] = matched.platformKey.ifBlank { preferred }
                rememberResolved(id, br, source, media)
                StreamPlugins.setActivePlugin(preferred)
                return@withContext media.url
            }
        }
        val pluginId = override?.pluginId
            ?: originalPlugin
            ?: return@withContext null
        val target = SourceApi.enabled(pluginId) ?: return@withContext null
        val itemId = override?.matched?.id ?: id
        val item = SourceApi.itemFor(itemId, target)
        val media = SourceApi.media(target, item, br) ?: return@withContext null
        rememberResolved(id, br, source, media)
        media.url
    }

    suspend fun resolveStream(song: Song, br: Int, force: Boolean = false): StreamInfo? {
        if (song.isLocal || song.isCloud || song.id.isBlank()) return null
        val title = SongMatcher.switchTitle(song)
        if (song.isMusicFree) {
            resolveStreamUrl(song.id, br, song.source, force, title, song.artistText)
                ?.let { return StreamInfo(it) }
            return null
        }
        val url = resolveAutoStreamUrl(song.id, br, title, song.artistText, song.album, force)
            ?: return null
        return StreamInfo(url)
    }

    suspend fun prefetch(song: Song?, br: Int) {
        if (song == null || song.isLocal || song.isCloud || song.id.isBlank()) return
        if (song.isMusicFree) {
            if (cachedStreamUrl(song.id, br, song.source) == null) {
                runCatching { resolveStreamUrl(song.id, br, song.source) }.let {}
            }
            return
        }
        if (cachedStreamUrl(song.id, br, StreamApi.AUTO_SOURCE) == null) {
            val title = SongMatcher.switchTitle(song)
            runCatching {
                resolveAutoStreamUrl(song.id, br, title, song.artistText, song.album, limit = 1)
            }.let {}
        }
    }

    suspend fun fallbackPlaybackSource(song: Song, br: Int): Song? = withContext(Dispatchers.IO) {
        if (!song.isOnline) return@withContext null
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        val order = MusicFreePluginStore.enabledPlugins().map { it.id }
        if (order.isEmpty()) return@withContext null
        val current = streamPluginId(song).orEmpty()
        val from = order.indexOf(current)
        val chain = if (from < 0) order else order.drop(from + 1) + order.take(from)
        val title = SongMatcher.switchTitle(song)
        for (pluginId in chain) {
            val hit = pick(pluginId, title, song.artistText, br, song.durationMs, probe = true) ?: continue
            val (media, matched) = hit
            sourceOverrides[song.id] = SourceOverride(pluginId, matched)
            streamPlugins[song.id] = pluginId
            streamItemIds[song.id] = matched.id
            actualPlatforms[song.id] = matched.platformKey.ifBlank { pluginId }
            rememberResolved(song.id, br, song.source, media)
            StreamPlugins.setActivePlugin(pluginId)
            return@withContext matched
        }
        null
    }

    fun setPreferredSource(song: Song, pluginId: String, matched: Song? = null) {
        val songId = song.id
        if (songId.isBlank() || pluginId.isBlank()) return
        SourcePreferenceStore.setPreferred(songId, pluginId)
        SourcePreferenceStore.persist()
        if (song.isMusicFree && matched != null) {
            sourceOverrides[songId] = SourceOverride(pluginId, matched)
            streamPlugins[songId] = pluginId
            streamItemIds[songId] = matched.id
            actualPlatforms[songId] = matched.platformKey.ifBlank { pluginId }
        } else {
            streamPlugins.remove(songId)
            streamItemIds.remove(songId)
            actualPlatforms.remove(songId)
        }
        autoStates.removeIf { it.startsWith("$songId@") }
        invalidateSongStream(songId)
    }

    fun preferFirstAutoSource(songId: String, br: Int) {
        if (songId.isBlank()) return
        val seed = MusicFreePluginStore.enabledPlugins().map { it.id }
        if (seed.isNotEmpty()) SourcePreferenceStore.setPinnedOrder(songId, seed)
        SourcePreferenceStore.removePreferred(songId)
        SourcePreferenceStore.persist()
        sourceOverrides.remove(songId)
        autoStates.remove(autoKey(songId, br))
        streamPlugins.remove(songId)
        streamItemIds.remove(songId)
        actualPlatforms.remove(songId)
        invalidateSongStream(songId)
    }

    fun streamEndpoint(
        id: String,
        br: Int,
        source: String = StreamApi.NETEASE,
        title: String = "",
        artist: String = "",
        album: String = "",
        preferredPlugin: String = "",
    ): String {
        val builder = Uri.Builder()
            .scheme("https")
            .authority("musicfree.local")
            .appendPath("api.php")
            .appendQueryParameter("types", "url")
            .appendQueryParameter("source", source)
            .appendQueryParameter("id", id)
            .appendQueryParameter("br", br.toString())
        if (title.isNotBlank()) builder.appendQueryParameter("title", title)
        if (artist.isNotBlank()) builder.appendQueryParameter("artist", artist)
        if (album.isNotBlank()) builder.appendQueryParameter("album", album)
        if (source != StreamApi.AUTO_SOURCE && preferredPlugin.isNotBlank()) {
            builder.appendQueryParameter("sp", preferredPlugin)
        }
        return builder.build().toString()
    }

    fun cachedStreamUrl(id: String, br: Int, source: String): String? {
        val key = urlKey(id, br, source)
        val entry = urlCache[key] ?: return null
        if (System.currentTimeMillis() - entry.at >= URL_TTL_MS) {
            urlCache.remove(key)
            return null
        }
        return entry.url
    }

    fun storedStreamSizeFor(id: String, br: Int, source: String): Long =
        resolvedSizeCache[urlKey(id, br, source)] ?: 0L

    fun rememberStreamSize(id: String, br: Int, source: String, size: Long) {
        if (size > 0L) resolvedSizeCache[urlKey(id, br, source)] = size
    }

    fun invalidateStreamUrl(id: String, br: Int, source: String) {
        urlCache.remove(urlKey(id, br, source))
    }

    private fun invalidateSongStream(songId: String) {
        val marker = "@$songId@"
        urlCache.removeIf { it.contains(marker) }
        resolvedSizeCache.removeIf { it.contains(marker) }
    }

    fun clearHttpCache() {
        urlCache.clear()
        headerCache.clear()
        resolvedSizeCache.clear()
    }

    fun resetAutoOrderState() {
        autoStates.clear()
        misses.clear()
        SourcePreferenceStore.clearPinned()
        SourcePreferenceStore.clearPreferred()
        SourcePreferenceStore.persist()
    }

    suspend fun comments(song: Song, page: Int): CommentPage = withContext(Dispatchers.IO) {
        if (song.isLocal || song.isCloud || song.isRadio || song.id.isBlank()) {
            return@withContext CommentPage(endReached = true)
        }
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        val safePage = page.coerceAtLeast(1)
        val pluginId = commentPlugin(song) ?: return@withContext CommentPage(endReached = true)
        val target = SourceApi.enabled(pluginId) ?: return@withContext CommentPage(endReached = true)
        val item = SourceApi.itemFor(streamItemIds[song.id] ?: song.id, target, song.name, song.artistText)
        val result = SourceApi.comments(target, item, safePage)
        if (safePage <= 1) {
            commentSeen[song.id] = HashSet()
            result.comments.forEach { commentSeen[song.id]?.add(it.commentId) }
            if (result.comments.isNotEmpty()) commentPlugins[song.id] = target.id
            return@withContext result
        }
        val seen = commentSeen.getOrPut(song.id) { HashSet() }
        val fresh = result.comments.count { seen.add(it.commentId) }
        result.copy(endReached = result.endReached || fresh == 0)
    }

    fun commentKey(song: Song): String {
        val entry = entrySong(song)
        val pluginId = commentPlugin(song).orEmpty()
        return "${SongKey(entry.platformKey, pluginId, entry.id)}|${song.id}"
    }

    private fun commentPlugin(song: Song): String? {
        sourceOverrides[song.id]?.pluginId?.let { if (SourceApi.enabled(it) != null) return it }
        MusicFreeRuntime.parseSource(song.source)?.second?.let { if (SourceApi.enabled(it) != null) return it }
        streamPlugins[song.id]?.let { if (SourceApi.enabled(it) != null) return it }
        commentPlugins[song.id]?.let { if (SourceApi.enabled(it) != null) return it }
        return null
    }

    fun clearRuntimeCaches() {
        streamPlugins.clear()
        streamItemIds.clear()
        sourceOverrides.clear()
        autoStates.clear()
        actualPlatforms.clear()
        misses.clear()
        commentPlugins.clear()
        commentSeen.clear()
        clearHttpCache()
    }
}
