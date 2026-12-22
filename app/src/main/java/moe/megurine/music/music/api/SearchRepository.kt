package moe.megurine.music.music.api

import moe.megurine.music.music.Song
import moe.megurine.music.music.plugin.MusicFreePlatforms

internal object SearchRepository {
    suspend fun searchSongs(
        keyword: String,
        count: Int = 30,
        page: Int = 1,
        onPartial: ((List<Song>) -> Unit)? = null,
    ): List<Song> {
        if (keyword.isBlank()) return emptyList()
        val target = StreamPlugins.selectedSearchPlugin() ?: return emptyList()
        StreamPlugins.setActivePlugin(target.id)
        val result = SourceApi.songs(target, keyword, page).take(count)
        if (result.isNotEmpty()) onPartial?.invoke(result)
        return result
    }

    suspend fun searchArtists(keyword: String, limit: Int = 20): List<StreamApi.SearchArtist> {
        val target = StreamPlugins.selectedSearchPlugin() ?: return emptyList()
        val platform = MusicFreePlatforms.normalize(target.name)
        if (MetadataApi.supports(platform)) {
            val hits = MetadataApi.enrichArtists(platform, MetadataApi.searchArtists(platform, keyword, limit))
            return hits.map { hit ->
                StreamApi.SearchArtist(
                    id = hit.id,
                    name = hit.name,
                    avatar = CoverResolver.forArtist(platform, hit.avatar, CoverResolver.DETAIL),
                    songCount = hit.songCount,
                    mid = hit.mid,
                )
            }
        }
        return SourceApi.search(target, keyword, "artist", 1).take(limit).mapNotNull { item ->
            val id = SourceApi.textOf(item, "id")
            val name = SourceApi.textOf(item, "title", "name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            StreamApi.SearchArtist(
                id = id,
                name = name,
                avatar = CoverUrls.fromSource(SourceApi.textOf(item, "avatar", "artwork")),
                songCount = SourceApi.textOf(item, "worksNum").toIntOrNull() ?: 0,
                mid = SourceApi.textOf(item, "singerMID", "mid"),
            )
        }
    }

    suspend fun searchAlbums(keyword: String, limit: Int = 20): List<StreamApi.SearchAlbum> {
        val target = StreamPlugins.selectedSearchPlugin() ?: return emptyList()
        val platform = MusicFreePlatforms.normalize(target.name)
        val items = SourceApi.search(target, keyword, "album", 1).take(limit)
        val qqCounts = if (platform == MusicFreePlatforms.QQ) {
            MetadataApi.qqAlbumCounts(keyword, limit)
        } else {
            emptyMap()
        }
        return items.mapNotNull { item ->
            val id = SourceApi.textOf(item, "id")
            val name = SourceApi.textOf(item, "title", "name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            SourceAlbum.rememberItem(target.id, id, item)
            val mid = SourceApi.textOf(item, "albumMID", "albumMid", "albummid")
            StreamApi.SearchAlbum(
                id = id,
                name = name,
                artist = SourceApi.textOf(item, "artist"),
                cover = CoverUrls.fromSource(SourceApi.textOf(item, "artwork", "coverImg")),
                size = SourceApi.textOf(item, "worksNum").toIntOrNull()
                    ?: qqCounts[mid] ?: 0,
                mid = mid,
            )
        }
    }

    suspend fun searchArtistSongs(
        pluginId: String,
        artistName: String,
        keyword: String,
        limit: Int = 50,
    ): List<Song> {
        val word = keyword.trim()
        if (word.isBlank()) return emptyList()
        val target = StreamPlugins.resolvePlugin(pluginId) ?: return emptyList()
        val platform = MusicFreePlatforms.normalize(target.name)
        val names = SongMatcher.artistMatchNames(platform, artistName)
        val query = "${artistName.trim()} $word".trim()
        val all = SourceApi.songs(target, query, 1).take(limit)
        val filtered = all.filter { SongMatcher.belongsToArtist(it.artistText, platform, names) }
        return filtered.ifEmpty { all }
    }

    suspend fun searchArtistAlbums(
        pluginId: String,
        artistName: String,
        keyword: String,
        limit: Int = 30,
    ): List<StreamApi.SearchAlbum> {
        val word = keyword.trim()
        if (word.isBlank()) return emptyList()
        val target = StreamPlugins.resolvePlugin(pluginId) ?: return emptyList()
        val platform = MusicFreePlatforms.normalize(target.name)
        val names = SongMatcher.artistMatchNames(platform, artistName)
        val query = "${artistName.trim()} $word".trim()
        val items = SourceApi.search(target, query, "album", 1).take(limit)
        val counts = if (platform == MusicFreePlatforms.QQ) {
            MetadataApi.qqAlbumCounts(query, limit)
        } else {
            emptyMap()
        }
        val mapped = items.mapNotNull { item ->
            val id = SourceApi.textOf(item, "id")
            val name = SourceApi.textOf(item, "title", "name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            SourceAlbum.rememberItem(target.id, id, item)
            val mid = SourceApi.textOf(item, "albumMID", "albumMid", "albummid")
            StreamApi.SearchAlbum(
                id = id,
                name = name,
                artist = SourceApi.textOf(item, "artist", "singer", "artistName", "singerName", "author"),
                cover = CoverUrls.fromSource(SourceApi.textOf(item, "artwork", "coverImg")),
                size = SourceApi.textOf(item, "worksNum").toIntOrNull()
                    ?: counts[mid] ?: 0,
                mid = mid,
            )
        }
        return mapped
            .filter { SongMatcher.belongsToArtist(it.artist, platform, names) }
            .distinctBy { it.id }
    }

    suspend fun platformOfPlugin(pluginId: String): String =
        StreamPlugins.resolvePlugin(pluginId)?.let { MusicFreePlatforms.normalize(it.name) }.orEmpty()

    suspend fun searchPlaylists(
        keyword: String,
        limit: Int = 30,
        offset: Int = 0,
    ): List<StreamApi.SearchPlaylist> {
        val target = StreamPlugins.selectedSearchPlugin() ?: return emptyList()
        val page = offset / limit.coerceAtLeast(1) + 1
        return SourceApi.search(target, keyword, "sheet", page).take(limit).mapNotNull { item ->
            val id = SourceApi.textOf(item, "id")
            val name = SourceApi.textOf(item, "title", "name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            StreamApi.SearchPlaylist(
                id = id,
                name = name,
                creator = SourceApi.textOf(item, "artist"),
                trackCount = SourceApi.textOf(item, "worksNum").toIntOrNull() ?: 0,
                cover = CoverUrls.fromSource(SourceApi.textOf(item, "artwork", "coverImg")),
            )
        }
    }
}
