package moe.megurine.music.music.api
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import moe.megurine.music.music.CommentPage
import moe.megurine.music.music.Song
import moe.megurine.music.music.SongComment
import moe.megurine.music.music.lyrics.LyricResult
import moe.megurine.music.music.plugin.MusicFreePlatforms
import moe.megurine.music.music.plugin.MusicFreePlugin
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime
import moe.megurine.music.music.store.LruCacheMap
import org.json.JSONArray
import org.json.JSONObject

internal class MediaSource(
    val url: String,
    val size: Long,
    val headers: Map<String, String>,
)

internal object SourceApi {
    private val items = LruCacheMap<String, String>(3000)

    private fun keyOf(pluginId: String, songId: String) = "$pluginId\u0001$songId"

    fun textOf(item: JSONObject, vararg keys: String): String {
        for (key in keys) {
            when (val value = item.opt(key)) {
                is String -> if (value.isNotBlank()) return SongText.decode(value)
                is Number -> return value.toString()
            }
        }
        return ""
    }

    fun asObject(raw: String?): JSONObject? =
        raw?.takeIf { it.trimStart().startsWith("{") }
            ?.let { runCatching { JSONObject(it) }.getOrNull() }

    suspend fun call(plugin: MusicFreePlugin, method: String, vararg args: Any?): JSONObject? =
        asObject(MusicFreeRuntime.call(plugin.id, method, *args))

    suspend fun callArray(plugin: MusicFreePlugin, method: String, vararg args: Any?): JSONArray? {
        val raw = MusicFreeRuntime.call(plugin.id, method, *args) ?: return null
        return raw.takeIf { it.trimStart().startsWith("[") }
            ?.let { runCatching { JSONArray(it) }.getOrNull() }
    }

    fun rememberItem(plugin: MusicFreePlugin, item: JSONObject) {
        val id = textOf(item, "id")
        if (id.isBlank()) return
        items[keyOf(plugin.id, id)] = item.toString()
    }

    fun rememberRaw(plugin: MusicFreePlugin, raw: String) {
        val item = asObject(raw) ?: return
        rememberItem(plugin, item)
    }

    fun cachedItem(pluginId: String, songId: String): JSONObject? =
        items[keyOf(pluginId, songId)]?.let { runCatching { JSONObject(it) }.getOrNull() }

    fun itemFor(id: String, plugin: MusicFreePlugin, title: String = "", artist: String = ""): JSONObject {
        val item = cachedItem(plugin.id, id) ?: JSONObject()
        if (item.optString("id").isBlank()) item.put("id", id)
        if (item.optString("title").isBlank() && title.isNotBlank()) item.put("title", title)
        if (item.optString("artist").isBlank() && artist.isNotBlank()) item.put("artist", artist)
        return item
    }

    fun clear() = items.clear()

    fun enabled(pluginId: String): MusicFreePlugin? =
        MusicFreePluginStore.enabledPlugins().firstOrNull { it.id == pluginId }

    fun platformOf(source: String?): String =
        MusicFreeRuntime.parseSource(source.orEmpty())?.first.orEmpty()

    private fun durationOf(item: JSONObject): Long {
        val raw = textOf(item, "duration")
        if (raw.isBlank()) return 0L
        if (raw.contains(":")) {
            var ms = 0L
            for (part in raw.split(":")) ms = ms * 60 + (part.toLongOrNull() ?: 0L)
            return ms * 1000L
        }
        val value = raw.toLongOrNull() ?: return 0L
        return if (value in 1..10_000) value * 1000L else value
    }

    fun songFrom(item: JSONObject, plugin: MusicFreePlugin): Song? {
        val id = textOf(item, "id")
        if (id.isBlank()) return null
        val platform = MusicFreePlatforms.normalize(textOf(item, "platform").ifBlank { plugin.name })
        val artist = textOf(item, "artist")
        val artists = SongText.splitArtists(artist, platform)
        val artwork = textOf(item, "artwork", "coverImg")
        rememberItem(plugin, item)
        return Song(
            id = id,
            name = textOf(item, "title").ifBlank { "未知歌曲" },
            artists = artists.ifEmpty { listOf("未知艺术家") },
            album = textOf(item, "album"),
            picId = "",
            lyricId = id,
            durationMs = durationOf(item),
            source = MusicFreeRuntime.sourceOf(plugin.id, platform),
            cover = CoverUrls.fromSource(artwork),
            artistIds = listOfNotNull(
                textOf(item, "artistId", "singerId", "singerMID", "artistMid")
                    .takeIf { it.isNotBlank() },
            ),
            popularity = textOf(item, "playCount").toIntOrNull() ?: 0,
            albumId = textOf(item, "albumId", "albumid", "albumID", "albumMID"),
            albumMid = textOf(item, "albumMid", "albummid", "albumMID"),
            songMid = textOf(item, "songmid", "songMid", "mid"),
        )
    }

    suspend fun search(plugin: MusicFreePlugin, keyword: String, type: String, page: Int): List<JSONObject> {
        val kw = keyword.trim()
        if (kw.isBlank()) return emptyList()
        val arr = searchOnce(plugin, kw, type, page)
        // QQ 音乐搜索接口对无登录态（uin 为空）的请求会间歇性返回 code=2001 空数据，
        // 同一个请求隔几秒重试通常就放行。这里对空结果做一次错峰重试，规避服务端风控。
        // 只针对 QQ 平台，避免因冷启动/并发拥塞导致的「同一个词有时搜不到」。
        val effective = if (arr.isEmpty() && isQq(plugin)) {
            kotlinx.coroutines.delay(RETRY_DELAY_MS + (System.nanoTime() % 300L))
            searchOnce(plugin, kw, type, page)
        } else {
            arr
        }
        return effective.mapNotNull { item ->
            rememberItem(plugin, item)
            item
        }
    }

    private fun isQq(plugin: MusicFreePlugin): Boolean =
        MusicFreePlatforms.normalize(plugin.name) == MusicFreePlatforms.QQ

    private suspend fun searchOnce(
        plugin: MusicFreePlugin,
        kw: String,
        type: String,
        page: Int,
    ): List<JSONObject> {
        val obj = call(plugin, "search", kw, page, type) ?: return emptyList()
        val arr = obj.optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i) }
    }

    private const val RETRY_DELAY_MS = 450L

    suspend fun songs(plugin: MusicFreePlugin, keyword: String, page: Int): List<Song> =
        search(plugin, keyword, "music", page).mapNotNull { songFrom(it, plugin) }.distinctBy { it.id }

    suspend fun media(plugin: MusicFreePlugin, item: JSONObject, br: Int): MediaSource? {
        val obj = call(plugin, "getMediaSource", item, qualityOf(br)) ?: return null
        val url = textOf(obj, "url").trim()
        if (!CoverUrls.isHttp(url)) return null
        val headers = LinkedHashMap<String, String>()
        obj.optJSONObject("headers")?.let { node ->
            val names = node.names()
            if (names != null) {
                for (i in 0 until names.length()) {
                    val key = names.optString(i)
                    val value = node.optString(key)
                    if (key.isNotBlank() && value.isNotBlank()) headers[key] = value
                }
            }
        }
        return MediaSource(url, textOf(obj, "size").toLongOrNull() ?: 0L, headers)
    }

    fun qualityOf(br: Int): String = when {
        br <= 0 -> "high"
        br <= 128 -> "low"
        br <= 192 -> "standard"
        br <= 320 -> "high"
        else -> "super"
    }

    suspend fun lyric(plugin: MusicFreePlugin, item: JSONObject): LyricResult? {
        val obj = call(plugin, "getLyric", item) ?: return null
        val lyric = textOf(obj, "rawLrc")
        if (lyric.isBlank()) return null
        return LyricResult(
            lyric = lyric,
            translation = textOf(obj, "translation"),
            roman = textOf(obj, "romanization"),
        )
    }

    suspend fun comments(plugin: MusicFreePlugin, item: JSONObject, page: Int): CommentPage {
        val obj = call(plugin, "getMusicComments", item, page) ?: return CommentPage(endReached = true)
        val arr = obj.optJSONArray("data")
            ?: obj.optJSONArray("comments")
            ?: return CommentPage(endReached = true)
        val out = ArrayList<SongComment>(arr.length())
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            val content = textOf(c, "comment")
            if (content.isBlank()) continue
            val user = c.optJSONObject("user")
            val time = normalizeTime(c.optLong("createAt", 0L))
            out += SongComment(
                userName = textOf(c, "nickName")
                    .ifBlank { user?.let { textOf(it, "nickname") }.orEmpty() }
                    .ifBlank { "匿名用户" },
                content = content,
                timeMs = time,
                dateText = if (time <= 0L) "" else SimpleDateFormat("yyyy.MM.dd", Locale.getDefault()).format(Date(time)),
                likedCount = c.optInt("like", 0),
                commentId = textOf(c, "id").toLongOrNull() ?: 0L,
                isHot = c.optBoolean("isHot", false),
                location = textOf(c, "location"),
            )
        }
        val end = obj.optBoolean("isEnd", out.isEmpty())
        return CommentPage(comments = out, cursor = page.toLong(), endReached = end)
    }

    private fun normalizeTime(raw: Long): Long =
        if (raw in 1..9_999_999_999L) raw * 1000L else raw
}
