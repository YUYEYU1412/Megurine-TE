package moe.megurine.music.music.api

import kotlin.math.abs
import moe.megurine.music.music.Song
import moe.megurine.music.music.plugin.MusicFreePlugin
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime

internal object SongMatcher {
    private const val MATCH_DURATION_TOLERANCE_MS = 3000L

    fun switchTitle(song: Song): String = SongText.stripTrailingChineseBrackets(song.name)

    fun matchedName(song: Song): String = SongText.stripTrailingChineseBrackets(song.name)

    fun durationClose(left: Long, right: Long): Boolean =
        left <= 0L || right <= 0L || abs(left - right) <= MATCH_DURATION_TOLERANCE_MS

    fun pickMatched(
        candidates: List<Song>,
        title: String,
        artists: List<String>,
        durationMs: Long,
    ): Song? {
        val normTitle = SongText.stripTrailingChineseBrackets(title)
        val named = candidates.filter { SongText.sameTitle(matchedName(it), normTitle) }
        if (named.isEmpty()) return null
        val artistHit = named.filter { SongText.shareArtist(it.artists, artists) }
        if (artistHit.isNotEmpty()) {
            return artistHit.firstOrNull { durationClose(it.durationMs, durationMs) }
        }
        if (named.size != 1) return null
        return named.first().takeIf { durationClose(it.durationMs, durationMs) }
    }

    suspend fun artistMatchNames(platform: String, artistName: String): Set<String> {
        val base = artistName.trim()
        if (base.isBlank()) return emptySet()
        val names = LinkedHashSet<String>()
        names += base
        if (MetadataApi.supports(platform)) {
            MetadataApi.searchArtists(platform, base, 5)
                .filter { SongText.sameTitle(it.name, base) }
                .forEach { names += it.name }
        }
        return names
    }

    fun belongsToArtist(field: String, platform: String, names: Set<String>): Boolean {
        if (names.isEmpty()) return true
        if (field.isBlank()) return false
        val targets = names.map { SongText.fold(it) }.filter { it.isNotEmpty() }.toSet()
        if (targets.isEmpty()) return true
        val parts = (SongText.splitArtists(field, platform) + SongText.splitArtists(field, "")).distinct()
        if (parts.any { part -> SongText.fold(part) in targets }) return true
        val foldedField = SongText.fold(field)
        if (foldedField.isEmpty()) return false
        return targets.any { target ->
            foldedField == target ||
                foldedField.startsWith(target) ||
                foldedField.endsWith(target) ||
                (target.length >= 3 && target.any { it.code > 0x2E7F } && foldedField.contains(target))
        }
    }

    suspend fun matchCandidates(
        target: MusicFreePlugin,
        title: String,
        artist: String,
    ): List<Song> {
        if (title.isBlank()) return emptyList()
        val merged = LinkedHashMap<String, Song>()
        SourceApi.songs(target, title, 1).forEach { merged.putIfAbsent(it.id, it) }
        if (artist.isNotBlank()) {
            SourceApi.songs(target, "$title $artist", 1).forEach { merged.putIfAbsent(it.id, it) }
        }
        return merged.values.toList()
    }

    suspend fun rematchSong(song: Song): Song? {
        if (!song.isOnline) return null
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        val title = switchTitle(song)
        for (plugin in MusicFreePluginStore.enabledPlugins()) {
            val hit = pickMatched(
                candidates = matchCandidates(plugin, title, song.artistText),
                title = title,
                artists = song.artists,
                durationMs = song.durationMs,
            ) ?: continue
            StreamPlugins.setActivePlugin(plugin.id)
            return hit
        }
        return null
    }

    suspend fun matchInPlugin(pluginId: String, song: Song): Song? {
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        val target = SourceApi.enabled(pluginId) ?: return null
        val title = switchTitle(song)
        return pickMatched(
            candidates = matchCandidates(target, title, song.artistText),
            title = title,
            artists = song.artists,
            durationMs = song.durationMs,
        )
    }

    suspend fun findCoverCandidates(song: Song): List<StreamApi.CoverCandidate> {
        val baseName = song.name
            .replace(Regex("""[（(【\[].*?[）)】\]]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .ifBlank { song.name.trim() }
        if (baseName.isBlank()) return emptyList()
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        val preferred = ArrayList<StreamApi.CoverCandidate>()
        val fallback = ArrayList<StreamApi.CoverCandidate>()
        for (plugin in MusicFreePluginStore.enabledPlugins()) {
            val hits = SourceApi.songs(plugin, baseName, 1)
            val titled = hits.filter { hit ->
                SongText.sameTitle(
                    hit.name.replace(Regex("""[（(【\[].*?[）)】\]]"""), " ").trim(),
                    baseName,
                ) && hit.cover.isNotBlank()
            }
            val matched = titled.firstOrNull { SongText.shareArtist(it.artists, song.artists) }
                ?: titled.firstOrNull()
                ?: continue
            val candidate = StreamApi.CoverCandidate(matched, plugin)
            if (SongText.shareArtist(matched.artists, song.artists)) {
                preferred += candidate
            } else {
                fallback += candidate
            }
        }
        return (preferred + fallback).distinctBy { it.song.cover }
    }

    suspend fun matchInEnabledSources(
        title: String,
        artist: String,
        album: String = "",
        durationMs: Long = 0L,
    ): Song? {
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        val artists = SongText.splitArtists(artist)
        for (plugin in MusicFreePluginStore.enabledPlugins()) {
            val hit = pickMatched(
                candidates = matchCandidates(plugin, title, artist),
                title = title,
                artists = artists,
                durationMs = durationMs,
            ) ?: continue
            StreamPlugins.setActivePlugin(plugin.id)
            return hit
        }
        return null
    }

    fun adoptSourceMetadata(song: Song, matched: Song): Song {
        if (!song.isMusicFree) return song
        return song.copy(
            name = matched.name.ifBlank { song.name },
            artists = matched.artists.ifEmpty { song.artists },
            album = matched.album.ifBlank { song.album },
            cover = matched.cover.ifBlank { song.cover },
            source = matched.source,
            lyricId = matched.lyricId.ifBlank { matched.id },
            artistIds = matched.artistIds,
            albumId = matched.albumId,
        )
    }
}
