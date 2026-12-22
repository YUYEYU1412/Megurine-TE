package moe.megurine.music.music.api
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import moe.megurine.music.music.LocalMediaMatch
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import moe.megurine.music.music.store.songFromJson
import moe.megurine.music.music.store.toJson
import org.json.JSONArray
import org.json.JSONObject

data class PlaylistImportResult(
    val name: String,
    val songs: List<Song>,
    val total: Int,
    val skipped: Int,
    val cover: String = "",
)

object PlaylistImporter {
    /**
     * 链接导入。
     * - 本地优先：每首歌先按「歌名+歌手」在本地曲库匹配，命中就用本地歌。
     * - 关闭在线模式：本地没有的歌直接跳过，不产生在线歌曲。
     */
    suspend fun importFromLink(
        raw: String,
        localSongs: List<Song>,
        onlineEnabled: Boolean,
    ): PlaylistImportResult {
        val imported = StreamApi.importPlaylistFromLink(raw)
        val out = LinkedHashMap<String, Song>()
        imported.songs.forEach { song ->
            coroutineContext.ensureActive()
            val resolved = resolve(song.name, song.artistText, song, localSongs, onlineEnabled)
            if (resolved != null) out.putIfAbsent(resolved.id, resolved)
        }
        return PlaylistImportResult(
            name = imported.name,
            songs = out.values.toList(),
            total = imported.songs.size,
            skipped = imported.songs.size - out.size,
            cover = imported.cover,
        )
    }

    /**
     * JSON 文件导入。参数含义同上。
     */
    suspend fun importFromJson(
        text: String,
        localSongs: List<Song>,
        onlineEnabled: Boolean,
        onProgress: ((done: Int, total: Int) -> Unit)? = null,
    ): PlaylistImportResult {
        val trimmed = text.trim().trimStart('\uFEFF')
        if (trimmed.isBlank()) throw IllegalArgumentException("文件内容为空")

        val obj = runCatching { JSONObject(trimmed) }.getOrNull()
        if (obj != null) {
            val name = obj.optString("name").ifBlank { obj.optString("title") }.ifBlank { "添加歌单" }
            val arr = obj.optJSONArray("songs") ?: obj.optJSONArray("tracks")
                ?: throw IllegalArgumentException("JSON 中没有找到歌曲列表")
            return collect(name, arr, onProgress, localSongs, onlineEnabled)
        }

        val arr = runCatching { JSONArray(trimmed) }.getOrNull()
            ?: throw IllegalArgumentException("无法识别的 JSON 格式")

        val first = arr.optJSONObject(0)
        if (first != null && (first.has("songs") || first.has("tracks"))) {
            val name = first.optString("name").ifBlank { "添加歌单" }
            val nested = first.optJSONArray("songs") ?: first.optJSONArray("tracks")
            return collect(name, nested, onProgress, localSongs, onlineEnabled)
        }
        return collect("添加歌单", arr, onProgress, localSongs, onlineEnabled)
    }

    private suspend fun collect(
        name: String,
        arr: JSONArray?,
        onProgress: ((Int, Int) -> Unit)?,
        localSongs: List<Song>,
        onlineEnabled: Boolean,
    ): PlaylistImportResult {
        if (arr == null || arr.length() == 0) throw IllegalArgumentException("没有可导入的歌曲")
        val entries = ArrayList<Triple<String, String, Song?>>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            val direct = if (id.isNotBlank()) runCatching { songFromJson(o) }.getOrNull() else null
            val n = (direct?.name ?: o.optString("name").ifBlank { o.optString("title") }).trim()
            if (n.isBlank()) continue
            val a = if (direct != null) {
                direct.artistText
            } else {
                o.optString("artist").ifBlank {
                    o.optJSONArray("artists")?.let {
                        if (it.length() > 0) it.optString(0) else ""
                    }.orEmpty()
                }
            }
            entries += Triple(n, a, direct)
        }
        val out = LinkedHashMap<String, Song>()
        var skipped = 0
        entries.forEachIndexed { index, (n, a, direct) ->
            coroutineContext.ensureActive()
            val song = resolve(n, a, direct, localSongs, onlineEnabled)
            if (song != null) out.putIfAbsent(song.id, song) else skipped++
            onProgress?.invoke(index + 1, entries.size)
        }
        return PlaylistImportResult(
            name = name,
            songs = out.values.toList(),
            total = entries.size,
            skipped = skipped,
        )
    }

    /**
     * 单条解析：本地优先 → 在线兜底（受在线模式开关控制）。
     */
    private suspend fun resolve(
        name: String,
        artist: String,
        direct: Song?,
        localSongs: List<Song>,
        onlineEnabled: Boolean,
    ): Song? {
        // 1. 本地优先：无论在线模式开或关，本地有就直接复用本地歌
        LocalMediaMatch.findLocalSong(localSongs, name, artist)?.let { return it }
        // 2. 关闭在线模式：本地没有就跳过，不产生在线歌曲
        if (!onlineEnabled) return null
        // 3. 打开在线模式：带完整信息的导出歌曲原样保留，否则在线搜索
        if (direct != null) return direct
        val keyword = if (artist.isBlank()) name else "$name $artist"
        return runCatching { StreamApi.searchSongs(keyword, 12) }.getOrDefault(emptyList()).firstOrNull()
    }

    fun exportJson(playlist: Playlist): String = JSONObject().apply {
        put("format", "megurine-playlist")
        put("version", 1)
        put("name", playlist.name)
        put("exportedAt", System.currentTimeMillis())
        put("songs", JSONArray().also { a -> playlist.songs.forEach { a.put(it.toJson()) } })
    }.toString(2)
}
