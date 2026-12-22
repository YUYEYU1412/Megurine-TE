package moe.megurine.music.music.store
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.plugin.MusicFreePluginStore
import org.json.JSONArray
import org.json.JSONObject

object BackupStore {
    private const val KIND = "megurine-backup"
    private const val VERSION = 1

    data class Payload(
        val playlists: List<Playlist>,
        val favorites: List<Song>,
        val history: List<Song>,
        val followedArtists: List<FollowedArtist> = emptyList(),
        val favoriteAlbums: List<FavoriteAlbum> = emptyList(),
        val settings: JSONObject? = null,
        val musicFreePlugins: JSONArray? = null,
        val cacheSettings: JSONObject? = null,
    )

    fun snapshot(): String {
        val root = JSONObject()
            .put("kind", KIND)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
        root.put(
            "playlists",
            JSONArray().also { arr ->
                MusicLibrary.playlists.value.forEach { p ->
                    arr.put(
                        JSONObject()
                            .put("id", p.id)
                            .put("name", p.name)
                            .put("createdAt", p.createdAt)
                            .put("songs", songsArray(p.songs)),
                    )
                }
            },
        )
        root.put("favorites", songsArray(MusicLibrary.favorites.value))
        root.put("history", songsArray(MusicLibrary.history.value))
        root.put(
            "followedArtists",
            JSONArray().also { arr ->
                MusicLibrary.followedArtists.value.forEach { artist ->
                    arr.put(
                        JSONObject()
                            .put("name", artist.name)
                            .put("id", artist.id)
                            .put("pluginId", artist.pluginId)
                            .put("avatar", artist.avatar),
                    )
                }
            },
        )
        root.put(
            "favoriteAlbums",
            JSONArray().also { arr ->
                MusicLibrary.favoriteAlbums.value.forEach { album ->
                    arr.put(
                        JSONObject()
                            .put("id", album.id)
                            .put("mid", album.mid)
                            .put("name", album.name)
                            .put("artist", album.artist)
                            .put("cover", album.cover)
                            .put("pluginId", album.pluginId)
                            .put("addedAt", album.addedAt),
                    )
                }
            },
        )
        root.put("settings", MusicLibrary.exportSettingsJson())
        root.put("musicFreePlugins", MusicFreePluginStore.exportJson())
        root.put("cacheSettings", AppCache.exportSettingsJson(MegurineApp.instance))
        return root.toString(2)
    }

    suspend fun exportToDownloads(context: Context): String? = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val fileName = "Megurine-$stamp.json"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = runCatching {
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return@withContext null
        val written = runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(snapshot().toByteArray(Charsets.UTF_8))
            } ?: error("open failed")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }.isSuccess
        if (!written) {
            runCatching { resolver.delete(uri, null, null) }.let {}
            return@withContext null
        }
        fileName
    }

    suspend fun read(context: Context, uri: Uri): Payload? = withContext(Dispatchers.IO) {
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull() ?: return@withContext null
        parse(raw)
    }

    fun parse(raw: String): Payload? = runCatching {
        val root = JSONObject(raw)
        val playlistsArr = root.optJSONArray("playlists")
        val favoritesArr = root.optJSONArray("favorites")
        val historyArr = root.optJSONArray("history")
        val followedArr = root.optJSONArray("followedArtists")
        val favoriteAlbumsArr = root.optJSONArray("favoriteAlbums")
        val settingsObj = root.optJSONObject("settings")
        val pluginsArr = root.optJSONArray("musicFreePlugins")
        val cacheObj = root.optJSONObject("cacheSettings")
        if (playlistsArr == null && favoritesArr == null && historyArr == null && followedArr == null &&
            favoriteAlbumsArr == null && settingsObj == null && pluginsArr == null && cacheObj == null
        ) {
            return@runCatching null
        }
        val playlists = playlistsArr ?: JSONArray()
        val favorites = favoritesArr ?: JSONArray()
        val history = historyArr ?: JSONArray()
        val followedArtists = (0 until (followedArr?.length() ?: 0)).mapNotNull { i ->
            val o = followedArr?.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isBlank()) return@mapNotNull null
            FollowedArtist(
                name = name,
                id = o.optString("id").orEmpty(),
                pluginId = o.optString("pluginId").orEmpty(),
                avatar = o.optString("avatar").orEmpty(),
            )
        }
        val favoriteAlbums = (0 until (favoriteAlbumsArr?.length() ?: 0)).mapNotNull { i ->
            val o = favoriteAlbumsArr?.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name").trim()
            if (name.isBlank()) return@mapNotNull null
            FavoriteAlbum(
                id = o.optString("id").orEmpty(),
                name = name,
                artist = o.optString("artist").orEmpty(),
                cover = o.optString("cover").orEmpty(),
                mid = o.optString("mid").orEmpty(),
                pluginId = o.optString("pluginId").orEmpty(),
                addedAt = o.optLong("addedAt", System.currentTimeMillis()),
            )
        }
        Payload(
            playlists = (0 until playlists.length()).mapNotNull { i ->
                val o = playlists.optJSONObject(i) ?: return@mapNotNull null
                val name = o.optString("name").trim()
                if (name.isBlank()) return@mapNotNull null
                val songs = o.optJSONArray("songs") ?: JSONArray()
                Playlist(
                    id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = name,
                    songs = (0 until songs.length()).mapNotNull { j ->
                        songs.optJSONObject(j)?.let { songFromJson(it) }
                    },
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    cover = o.optString("cover").orEmpty(),
                )
            },
            favorites = (0 until favorites.length()).mapNotNull { i ->
                favorites.optJSONObject(i)?.let { songFromJson(it) }
            },
            history = (0 until history.length()).mapNotNull { i ->
                history.optJSONObject(i)?.let { songFromJson(it) }
            },
            followedArtists = followedArtists,
            favoriteAlbums = favoriteAlbums,
            settings = settingsObj,
            musicFreePlugins = pluginsArr,
            cacheSettings = cacheObj,
        )
    }.getOrNull()

    private fun songsArray(list: List<Song>): JSONArray = JSONArray().also { arr ->
        list.forEach { arr.put(it.toJson()) }
    }
}
