package moe.megurine.music.music.store

import android.content.Context
import android.content.SharedPreferences
import moe.megurine.music.music.api.SongText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 歌手头像 / 简介、专辑封面 / 介绍的**持久化**元数据缓存。
 *
 * 与图片字节缓存（NetCover，存 cacheDir 会被系统清理）不同，这里缓存的是
 * 「哪个歌手 / 专辑对应哪个头像、封面 URL、文字介绍」这个映射关系，
 * 写入 SharedPreferences，重启 App 后仍在。
 *
 * 只有经过「本地至少一首歌的歌名 + 歌手名都对得上」严格验证的联网结果才会被采信并缓存，
 * 避免同名歌手 / 同名专辑张冠李戴。读取时不做网络请求；网络获取与验证由调用方负责。
 */
internal object DetailMetaCache {
    private const val PREFS = "detail_meta_cache"
    private const val KEY_ARTISTS = "artists"
    private const val KEY_ALBUMS = "albums"

    private var prefs: SharedPreferences? = null

    // 内存索引：旧实现每次 loadArtist/loadAlbum 都要把整份 JSON 重新解析一遍，
    // 首页/专辑页在组合期逐个调用会反复解析上百 KB JSON，主线程直接卡几十毫秒。
    // 这里启动后只解析一次，之后全部走 O(1) 内存查表。
    private val artistEntries = java.util.concurrent.ConcurrentHashMap<String, ArtistEntry>()
    private val albumEntries = java.util.concurrent.ConcurrentHashMap<String, AlbumEntry>()
    @Volatile
    private var loaded = false

    /** 缓存写入版本号：详情页写入后，首页等订阅方立即重组刷新，无需重启 App。 */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    fun init(context: Context) {
        synchronized(this) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            artistEntries.clear()
            albumEntries.clear()
            loaded = false
        }
    }

    private fun ensureLoaded() {
        if (loaded) return
        synchronized(this) {
            if (loaded || prefs == null) return
            readRoot(KEY_ARTISTS).let { root ->
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val item = root.optJSONObject(k) ?: continue
                    artistEntries[k] = ArtistEntry(
                        avatar = item.optString("avatar"),
                        brief = item.optString("brief"),
                        verifiedSongKeys = stringList(item.optJSONArray("songs")),
                        updatedAt = item.optLong("ts"),
                    )
                }
            }
            readRoot(KEY_ALBUMS).let { root ->
                val keys = root.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val item = root.optJSONObject(k) ?: continue
                    albumEntries[k] = AlbumEntry(
                        cover = item.optString("cover"),
                        description = item.optString("desc"),
                        publishDate = item.optString("date"),
                        verifiedSongKeys = stringList(item.optJSONArray("songs")),
                        updatedAt = item.optLong("ts"),
                    )
                }
            }
            loaded = true
        }
    }

    data class ArtistEntry(
        val avatar: String,
        val brief: String,
        val verifiedSongKeys: List<String>,
        val updatedAt: Long,
    )

    data class AlbumEntry(
        val cover: String,
        val description: String,
        val publishDate: String,
        val verifiedSongKeys: List<String>,
        val updatedAt: Long,
    )

    private fun artistKey(name: String): String = SongText.fold(name.trim())
    private fun albumKey(name: String, artist: String): String =
        SongText.fold(name.trim()) + "\u0001" + SongText.fold(artist.trim())

    private fun readRoot(key: String): JSONObject {
        val raw = prefs?.getString(key, null).orEmpty()
        if (raw.isBlank()) return JSONObject()
        return runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    private fun writeRoot(key: String, root: JSONObject) {
        prefs?.edit()?.putString(key, root.toString())?.apply()
    }

    private fun stringList(arr: JSONArray?): List<String> =
        if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { arr.optString(it).ifBlank { null } }

    // ---------- 歌手 ----------

    fun loadArtist(name: String): ArtistEntry? {
        val key = artistKey(name)
        if (key.isEmpty()) return null
        ensureLoaded()
        return artistEntries[key]
    }

    fun saveArtist(name: String, avatar: String, brief: String, verifiedSongKeys: List<String>) {
        val key = artistKey(name)
        if (key.isEmpty()) return
        ensureLoaded()
        val entry = ArtistEntry(
            avatar = avatar,
            brief = brief,
            verifiedSongKeys = verifiedSongKeys,
            updatedAt = System.currentTimeMillis(),
        )
        artistEntries[key] = entry
        val root = readRoot(KEY_ARTISTS)
        root.put(
            key,
            JSONObject().apply {
                put("avatar", entry.avatar)
                put("brief", entry.brief)
                put("songs", JSONArray().also { a -> entry.verifiedSongKeys.forEach(a::put) })
                put("ts", entry.updatedAt)
            },
        )
        writeRoot(KEY_ARTISTS, root)
        _revision.value++
    }

    // ---------- 专辑 ----------

    fun loadAlbum(name: String, artist: String): AlbumEntry? {
        val key = albumKey(name, artist)
        if (key.isEmpty() || key == "\u0001") return null
        ensureLoaded()
        return albumEntries[key]
    }

    fun saveAlbum(
        name: String,
        artist: String,
        cover: String,
        description: String,
        publishDate: String,
        verifiedSongKeys: List<String>,
    ) {
        val key = albumKey(name, artist)
        if (key.isEmpty() || key == "\u0001") return
        ensureLoaded()
        val entry = AlbumEntry(
            cover = cover,
            description = description,
            publishDate = publishDate,
            verifiedSongKeys = verifiedSongKeys,
            updatedAt = System.currentTimeMillis(),
        )
        albumEntries[key] = entry
        val root = readRoot(KEY_ALBUMS)
        root.put(
            key,
            JSONObject().apply {
                put("cover", entry.cover)
                put("desc", entry.description)
                put("date", entry.publishDate)
                put("songs", JSONArray().also { a -> entry.verifiedSongKeys.forEach(a::put) })
                put("ts", entry.updatedAt)
            },
        )
        writeRoot(KEY_ALBUMS, root)
        _revision.value++
    }

    /** 清空全部持久化元数据缓存。 */
    fun clear() {
        synchronized(this) {
            artistEntries.clear()
            albumEntries.clear()
            loaded = true
        }
        prefs?.edit()?.remove(KEY_ARTISTS)?.remove(KEY_ALBUMS)?.apply()
        _revision.value++
    }
}
