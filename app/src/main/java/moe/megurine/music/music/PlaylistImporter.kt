package moe.megurine.music.music
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject

data class TrackRef(val name: String, val artist: String)

data class PlaylistImportResult(
    val name: String,
    val songs: List<Song>,
    val total: Int,
    val skipped: Int,
    val cover: String = "",
)

object PlaylistImporter {
    suspend fun importFromLink(raw: String): PlaylistImportResult {
        val imported = StreamApi.importPlaylistFromLink(raw)
        return PlaylistImportResult(
            name = imported.name,
            songs = imported.songs,
            total = imported.songs.size,
            skipped = 0,
            cover = imported.cover,
        )
    }

    suspend fun importFromJson(
        text: String,
        onProgress: ((done: Int, total: Int) -> Unit)? = null,
    ): PlaylistImportResult {
        val trimmed = text.trim().trimStart('\uFEFF')
        if (trimmed.isBlank()) throw IllegalArgumentException("文件内容为空")

        val obj = runCatching { JSONObject(trimmed) }.getOrNull()
        if (obj != null) {
            val name = obj.optString("name").ifBlank { obj.optString("title") }.ifBlank { "添加歌单" }
            val arr = obj.optJSONArray("songs") ?: obj.optJSONArray("tracks")
                ?: throw IllegalArgumentException("JSON 中没有找到歌曲列表")
            return collect(name, arr, onProgress)
        }

        val arr = runCatching { JSONArray(trimmed) }.getOrNull()
            ?: throw IllegalArgumentException("无法识别的 JSON 格式")

        val first = arr.optJSONObject(0)
        if (first != null && (first.has("songs") || first.has("tracks"))) {
            val name = first.optString("name").ifBlank { "添加歌单" }
            val nested = first.optJSONArray("songs") ?: first.optJSONArray("tracks")
            return collect(name, nested, onProgress)
        }
        return collect("添加歌单", arr, onProgress)
    }

    private suspend fun collect(
        name: String,
        arr: JSONArray?,
        onProgress: ((Int, Int) -> Unit)?,
    ): PlaylistImportResult {
        if (arr == null || arr.length() == 0) throw IllegalArgumentException("没有可导入的歌曲")
        val direct = ArrayList<Song>()
        val refs = ArrayList<TrackRef>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            if (id.isNotBlank()) {
                direct += songFromJson(o)
            } else {
                val n = o.optString("name").ifBlank { o.optString("title") }.trim()
                if (n.isBlank()) continue
                val a = o.optString("artist").ifBlank {
                    o.optJSONArray("artists")?.let { if (it.length() > 0) it.optString(0) else "" }.orEmpty()
                }
                refs += TrackRef(n, a)
            }
        }
        val (matched, skipped) = matchRefs(refs, onProgress)
        val songs = (direct + matched).distinctBy { it.id }
        return PlaylistImportResult(
            name = name,
            songs = songs,
            total = direct.size + refs.size,
            skipped = skipped,
        )
    }

    fun exportJson(playlist: Playlist): String = JSONObject().apply {
        put("format", "hyper-playlist")
        put("version", 1)
        put("name", playlist.name)
        put("exportedAt", System.currentTimeMillis())
        put("songs", JSONArray().also { a -> playlist.songs.forEach { a.put(it.toJson()) } })
    }.toString(2)

    private suspend fun matchRefs(
        refs: List<TrackRef>,
        onProgress: ((Int, Int) -> Unit)?,
    ): Pair<List<Song>, Int> {
        if (refs.isEmpty()) return emptyList<Song>() to 0
        val out = LinkedHashMap<String, Song>()
        var skipped = 0
        refs.forEachIndexed { index, ref ->

            coroutineContext.ensureActive()
            val song = matchOne(ref)
            if (song != null) out.putIfAbsent(song.id, song) else skipped++
            onProgress?.invoke(index + 1, refs.size)
        }
        return out.values.toList() to skipped
    }

    private suspend fun matchOne(ref: TrackRef): Song? {
        val name = ref.name.trim()
        if (name.isBlank()) return null
        val artist = ref.artist.trim()
        val keyword = if (artist.isBlank()) name else "$name $artist"
        val results = runCatching { StreamApi.searchSongs(keyword, 12) }.getOrDefault(emptyList())
        return results.firstOrNull()
    }
}
