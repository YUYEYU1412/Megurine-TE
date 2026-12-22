package moe.megurine.music.music.store
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.SongText
import org.json.JSONArray
import org.json.JSONObject

internal fun encodeSongs(list: List<Song>): String {
    val arr = JSONArray()
    list.forEach { arr.put(it.toJson()) }
    return arr.toString()
}

internal data class DecodedList<T>(val items: List<T>, val failed: Boolean)

private fun <T> decodeArray(raw: String?, parse: (JSONArray) -> List<T>): DecodedList<T> {
    if (raw.isNullOrBlank()) return DecodedList(emptyList(), false)
    return try {
        DecodedList(parse(JSONArray(raw)), false)
    } catch (_: Exception) {
        DecodedList(emptyList(), true)
    }
}

internal fun decodeSongsChecked(raw: String?): DecodedList<Song> = decodeArray(raw) { arr ->
    (0 until arr.length()).mapNotNull { i ->
        arr.optJSONObject(i)?.let { songFromJson(it) }
    }
}

internal fun decodeSongs(raw: String?): List<Song> = decodeSongsChecked(raw).items

internal fun encodePlaylists(list: List<Playlist>): String {
    val arr = JSONArray()
    list.forEach { p ->
        arr.put(
            JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("createdAt", p.createdAt)
                if (p.cover.isNotBlank()) put("cover", p.cover)
                put("songs", JSONArray().also { a -> p.songs.forEach { a.put(it.toJson()) } })
            }
        )
    }
    return arr.toString()
}

internal fun encodeFollowedArtists(list: List<FollowedArtist>): String {
    val arr = JSONArray()
    list.forEach { artist ->
        arr.put(
            JSONObject().apply {
                put("name", artist.name)
                if (artist.id.isNotBlank()) put("id", artist.id)
                if (artist.pluginId.isNotBlank()) put("pluginId", artist.pluginId)
                if (artist.avatar.isNotBlank()) put("avatar", artist.avatar)
            }
        )
    }
    return arr.toString()
}

internal fun encodeFavoriteAlbums(list: List<FavoriteAlbum>): String {
    val arr = JSONArray()
    list.forEach { album ->
        arr.put(
            JSONObject().apply {
                put("id", album.id)
                if (album.mid.isNotBlank()) put("mid", album.mid)
                put("name", album.name)
                if (album.artist.isNotBlank()) put("artist", album.artist)
                if (album.cover.isNotBlank()) put("cover", album.cover)
                if (album.pluginId.isNotBlank()) put("pluginId", album.pluginId)
                put("addedAt", album.addedAt)
            }
        )
    }
    return arr.toString()
}

internal fun decodeFavoriteAlbumsChecked(raw: String?): DecodedList<FavoriteAlbum> = decodeArray(raw) { arr ->
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val name = o.optString("name")
        if (name.isBlank()) return@mapNotNull null
        FavoriteAlbum(
            id = o.optString("id"),
            name = name,
            artist = o.optString("artist"),
            cover = o.optString("cover"),
            mid = o.optString("mid"),
            pluginId = o.optString("pluginId"),
            addedAt = o.optLong("addedAt", System.currentTimeMillis()),
        )
    }
}

internal fun decodeFavoriteAlbums(raw: String?): List<FavoriteAlbum> =
    decodeFavoriteAlbumsChecked(raw).items

internal fun decodeFollowedArtistsChecked(raw: String?): DecodedList<FollowedArtist> = decodeArray(raw) { arr ->
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val name = o.optString("name")
        if (name.isBlank()) return@mapNotNull null
        FollowedArtist(
            name = name,
            id = o.optString("id").orEmpty(),
            pluginId = o.optString("pluginId").orEmpty(),
            avatar = o.optString("avatar").orEmpty(),
        )
    }
}

internal fun decodeFollowedArtists(raw: String?): List<FollowedArtist> =
    decodeFollowedArtistsChecked(raw).items

internal fun decodePlaylistsChecked(raw: String?): DecodedList<Playlist> = decodeArray(raw) { arr ->
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val songsArr = o.optJSONArray("songs")
        val songs = if (songsArr == null) emptyList() else
            (0 until songsArr.length()).mapNotNull { j ->
                songsArr.optJSONObject(j)?.let { songFromJson(it) }
            }
        Playlist(
            id = o.optString("id"),
            name = o.optString("name"),
            songs = songs,
            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
            cover = o.optString("cover").orEmpty(),
        )
    }
}

internal fun decodePlaylists(raw: String?): List<Playlist> = decodePlaylistsChecked(raw).items

internal fun Song.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("name", name)
    put("artists", JSONArray().also { a -> artists.forEach { a.put(it) } })
    put("album", album)
    put("picId", picId)
    put("lyricId", lyricId)
    put("duration", durationMs)
    put("source", source)
    put("cover", cover)
    put("localUri", localUri)
    put("remotePath", remotePath)
    if (folderPath.isNotEmpty()) put("folderPath", folderPath)
    if (albumId.isNotEmpty()) put("albumId", albumId)
    if (albumMid.isNotEmpty()) put("albumMid", albumMid)
    if (songMid.isNotEmpty()) put("songMid", songMid)
    if (artistIds.isNotEmpty()) put("artistIds", JSONArray().also { a -> artistIds.forEach { a.put(it) } })
    if (popularity != 0) put("popularity", popularity)
    if (bitrateKbps != 0) put("bitrateKbps", bitrateKbps)
    if (sampleRateHz != 0) put("sampleRateHz", sampleRateHz)
    if (bitDepth != 0) put("bitDepth", bitDepth)
    if (qualityLabel.isNotEmpty()) put("qualityLabel", qualityLabel)
    if (fileSizeBytes > 0L) put("fileSizeBytes", fileSizeBytes)
    if (addedAtMs > 0L) put("addedAtMs", addedAtMs)
}

internal fun songFromJson(o: JSONObject): Song {
    val artistsArr = o.optJSONArray("artists")
    val rawArtists = if (artistsArr == null) emptyList() else
        (0 until artistsArr.length()).mapNotNull { artistsArr.optString(it).ifBlank { null } }

    val artists = rawArtists.flatMap { SongText.splitArtists(it) }.distinct()
    val artistIdsArr = o.optJSONArray("artistIds")
    val rawIds = if (artistIdsArr == null) emptyList() else
        (0 until artistIdsArr.length()).mapNotNull { artistIdsArr.optString(it).ifBlank { null } }

    val artistIds = if (artists.size == rawArtists.size) rawIds else emptyList()
    val source = o.optString("source", "netease").ifBlank { "netease" }
    val localUri = o.optString("localUri")
    val cover = o.optString("cover")
    return Song(
        id = o.optString("id"),
        name = o.optString("name"),
        artists = artists,
        album = o.optString("album"),
        picId = o.optString("picId"),
        lyricId = o.optString("lyricId"),
        durationMs = o.optLong("duration", 0L),
        source = source,
        cover = if (source == "local" && localUri.isNotBlank()) {
            LocalArtwork.uriFor(localUri)
        } else {
            cover
        },
        artistIds = artistIds,
        popularity = o.optInt("popularity", 0),
        albumId = o.optString("albumId"),
        albumMid = o.optString("albumMid"),
        songMid = o.optString("songMid"),
        localUri = localUri,
        remotePath = o.optString("remotePath"),
        folderPath = o.optString("folderPath"),
        bitrateKbps = o.optInt("bitrateKbps", 0),
        sampleRateHz = o.optInt("sampleRateHz", 0),
        bitDepth = o.optInt("bitDepth", 0),
        qualityLabel = o.optString("qualityLabel"),
        fileSizeBytes = o.optLong("fileSizeBytes", 0L),
        addedAtMs = o.optLong("addedAtMs", 0L),
    )
}
