package moe.megurine.music.music.api

import java.io.File
import java.util.Collections
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.Song
import moe.megurine.music.music.plugin.MusicFreePlatforms
import moe.megurine.music.music.plugin.MusicFreePlugin
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime
import moe.megurine.music.music.store.LruCacheMap
import moe.megurine.music.music.store.MusicLibrary
import org.json.JSONArray
import org.json.JSONObject

internal data class BoardCacheEntry(
    val sourceId: String,
    val items: List<StreamApi.RankingItem>,
    val sheetRaw: Map<String, String>,
)

internal data class RankingCacheEntry(
    val sourceId: String,
    val items: List<StreamApi.RankingItem>,
)

internal object RankingCacheCodec {
    fun encodeBoard(sourceId: String, items: List<StreamApi.RankingItem>, sheetRaw: Map<String, String>): String {
        val arr = JSONArray()
        val raw = JSONObject()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("cover", it.cover)
            )
            sheetRaw[it.id]?.let { json -> raw.put(it.id, json) }
        }
        return JSONObject()
            .put("sourceId", sourceId)
            .put("savedAt", System.currentTimeMillis())
            .put("items", arr)
            .put("sheetRaw", raw)
            .toString()
    }

    fun decodeBoard(raw: String): BoardCacheEntry? = runCatching {
        val root = JSONObject(raw)
        val arr = root.optJSONArray("items") ?: return null
        val items = decodeItems(arr).ifEmpty { return null }
        val rawObj = root.optJSONObject("sheetRaw")
        val sheets = LinkedHashMap<String, String>()
        if (rawObj != null) {
            val names = rawObj.names()
            if (names != null) {
                for (i in 0 until names.length()) {
                    val sid = names.optString(i)
                    val json = rawObj.optString(sid)
                    if (sid.isNotBlank() && json.isNotBlank()) sheets[sid] = json
                }
            }
        }
        BoardCacheEntry(
            sourceId = root.optString("sourceId"),
            items = items,
            sheetRaw = sheets,
        )
    }.getOrNull()

    fun encodeRanking(sourceId: String, items: List<StreamApi.RankingItem>): String {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("cover", it.cover)
            )
        }
        return JSONObject()
            .put("sourceId", sourceId)
            .put("savedAt", System.currentTimeMillis())
            .put("items", arr)
            .toString()
    }

    fun decodeRanking(raw: String, expectedSourceId: String? = null): RankingCacheEntry? = runCatching {
        val root = JSONObject(raw)
        val sourceId = root.optString("sourceId")
        if (expectedSourceId != null && sourceId != expectedSourceId) return null
        val arr = root.optJSONArray("items") ?: return null
        val items = decodeItems(arr).ifEmpty { return null }
        RankingCacheEntry(sourceId, items)
    }.getOrNull()

    private fun decodeItems(arr: JSONArray): List<StreamApi.RankingItem> =
        (0 until arr.length()).mapNotNull { i ->
            val item = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id")
            if (id.isBlank()) return@mapNotNull null
            StreamApi.RankingItem(
                id = id,
                name = item.optString("name"),
                cover = item.optString("cover"),
            )
        }
}

internal object RankingCache {
    private const val TOP_PREFIX = "#top:"
    private const val RANKING_ID = "#ranking"
    private const val BOARD_CACHE_FILE = "recommend_boards.json"
    private const val BOARD_POOL_SIZE = 120
    private const val RANKING_CACHE_FILE = "ranking_boards.json"
    private const val RANKING_LIMIT = 50

    private val PreferenceTagAliases = mapOf(
        "电音" to listOf("电音", "电子", "DJ"),
        "说唱" to listOf("说唱", "嘻哈", "Rap", "Hip-Hop"),
        "粤语" to listOf("粤语", "港乐"),
    )

    private val tabCache = LruCacheMap<String, List<StreamApi.DiscoverTab>>(16)
    private val boardPoolCache = LruCacheMap<String, List<StreamApi.RankingItem>>(16)
    private val rankingCache = LruCacheMap<String, List<StreamApi.RankingItem>>(16)
    private val sheetRawCache = LruCacheMap<String, String>(256)
    private val topListItems = LruCacheMap<String, JSONObject>(256)

    private fun boardCacheFile(): File = File(MegurineApp.instance.filesDir, BOARD_CACHE_FILE)

    private fun rankingCacheFile(): File = File(MegurineApp.instance.filesDir, RANKING_CACHE_FILE)

    private val boardDiskCache = DiskCache(
        fileProvider = ::boardCacheFile,
        encode = { RankingCacheCodec.encodeBoard(it.sourceId, it.items, it.sheetRaw) },
        decode = { RankingCacheCodec.decodeBoard(it) },
    )

    private val rankingDiskCache = DiskCache(
        fileProvider = ::rankingCacheFile,
        encode = { RankingCacheCodec.encodeRanking(it.sourceId, it.items) },
        decode = { RankingCacheCodec.decodeRanking(it) },
    )

    suspend fun discoverTabs(): List<StreamApi.DiscoverTab> = withContext(Dispatchers.IO) {
        val target = StreamPlugins.defaultPlugin() ?: return@withContext emptyList()
        tabCache[target.id]?.let { return@withContext it }
        val tabs = ArrayList<StreamApi.DiscoverTab>()
        tabs += StreamApi.DiscoverTab(RANKING_ID, "排行榜")
        val root = SourceApi.call(target, "getRecommendSheetTags") ?: return@withContext tabs
        fun addTag(tag: JSONObject?) {
            if (tag == null) return
            val id = SourceApi.textOf(tag, "id")
            val title = SourceApi.textOf(tag, "title")
            if (id.isBlank() || title.isBlank()) return
            if (tabs.any { it.id == id }) return
            tabs += StreamApi.DiscoverTab(id, title, SourceApi.textOf(tag, "digest"))
        }
        val pinned = root.optJSONArray("pinned")
        if (pinned != null) {
            for (i in 0 until pinned.length()) addTag(pinned.optJSONObject(i))
        }
        val groups = root.optJSONArray("data")
        if (groups != null) {
            for (i in 0 until groups.length()) {
                val group = groups.optJSONObject(i) ?: continue
                val list = group.optJSONArray("data") ?: continue
                for (k in 0 until list.length()) addTag(list.optJSONObject(k))
            }
        }
        tabCache[target.id] = tabs
        tabs
    }

    suspend fun cachedBoards(): List<StreamApi.RankingItem> = withContext(Dispatchers.IO) {
        StreamPlugins.defaultPlugin()?.let { target ->
            boardPoolCache[target.id]?.let { return@withContext it }
        }
        boardPoolCache.snapshot().values.firstOrNull()?.let { return@withContext it }
        readBoardCache().orEmpty()
    }

    suspend fun refreshBoards(): List<StreamApi.RankingItem> = withContext(Dispatchers.IO) {
        val target = StreamPlugins.defaultPlugin() ?: return@withContext emptyList()
        fetchBoardPool(target)
    }

    private val rankingLock = Mutex()

    suspend fun rankingBoards(): List<StreamApi.RankingItem> = withContext(Dispatchers.IO) {
        val target = StreamPlugins.defaultPlugin() ?: return@withContext emptyList()
        rankingCache[target.id]?.let { return@withContext it.take(RANKING_LIMIT) }
        rankingLock.withLock {
            rankingCache[target.id]?.let { return@withLock it.take(RANKING_LIMIT) }
            val fresh = fetchRanking(target)
            if (fresh.isNotEmpty()) {
                rankingCache[target.id] = fresh
                rankingDiskCache.write(RankingCacheEntry(target.id, fresh))
                fresh.take(RANKING_LIMIT)
            } else {
                readRankingCache(target.id).orEmpty().take(RANKING_LIMIT)
            }
        }
    }

    private suspend fun fetchRanking(target: MusicFreePlugin): List<StreamApi.RankingItem> {
        val groups = SourceApi.callArray(target, "getTopLists") ?: return emptyList()
        val out = LinkedHashMap<String, StreamApi.RankingItem>()
        for (i in 0 until groups.length()) {
            val group = groups.optJSONObject(i) ?: continue
            val list = group.optJSONArray("data") ?: continue
            for (k in 0 until list.length()) {
                val item = list.optJSONObject(k) ?: continue
                val rawId = SourceApi.textOf(item, "id")
                val name = SourceApi.textOf(item, "title", "name")
                if (rawId.isBlank() || name.isBlank()) continue
                val id = TOP_PREFIX + rawId
                topListItems[id] = item
                out[id] = StreamApi.RankingItem(
                    id = id,
                    name = name,
                    cover = CoverUrls.fromSource(SourceApi.textOf(item, "coverImg", "artwork")),
                )
            }
        }
        return out.values.toList()
    }

    private suspend fun fetchBoardPool(target: MusicFreePlugin): List<StreamApi.RankingItem> {
        val allTabs = discoverTabs().filterNot { it.id == RANKING_ID }
        if (allTabs.isEmpty()) return emptyList()
        val settings = MusicLibrary.settings.value
        val selected = settings.playlistPreferences
        val tabs = if (settings.playlistPreferenceEnabled && selected.isNotEmpty()) {
            val matched = allTabs.filter { tab ->
                selected.any { pref ->
                    PreferenceTagAliases[pref].orEmpty().ifEmpty { listOf(pref) }.any { key ->
                        tab.title.contains(key, ignoreCase = true) ||
                            key.contains(tab.title, ignoreCase = true)
                    }
                }
            }
            matched.ifEmpty { allTabs }
        } else {
            allTabs
        }
        val pool = Collections.synchronizedMap(LinkedHashMap<String, StreamApi.RankingItem>())
        val gates = Semaphore(4)
        coroutineScope {
            tabs.forEach { tab ->
                launch {
                    gates.withPermit {
                        val tag = JSONObject()
                            .put("id", tab.id)
                            .put("title", tab.title)
                            .put("digest", tab.digest)
                        val root = SourceApi.call(target, "getRecommendSheetsByTag", tag, 1)
                            ?: return@withPermit
                        val data = root.optJSONArray("data")
                        sheetItems(target, data).forEach { pool[it.id] = it }
                        if (data != null) {
                            for (i in 0 until data.length()) {
                                val raw = data.optJSONObject(i) ?: continue
                                val sid = SourceApi.textOf(raw, "id")
                                if (sid.isNotBlank()) sheetRawCache[sid] = raw.toString()
                            }
                        }
                    }
                }
            }
        }
        val all = pool.values.toList()
        if (all.isEmpty()) return emptyList()
        val picked = all.shuffled().take(BOARD_POOL_SIZE)
        boardPoolCache[target.id] = picked
        writeBoardCache(target.id, picked)
        return picked
    }

    private suspend fun readBoardCache(): List<StreamApi.RankingItem>? {
        val entry = boardDiskCache.read() ?: return null
        val plugin = SourceApi.enabled(entry.sourceId)
        entry.sheetRaw.forEach { (sid, json) ->
            sheetRawCache[sid] = json
            plugin?.let { SourceApi.rememberRaw(it, json) }
        }
        val items = entry.items.ifEmpty { return null }
        if (entry.sourceId.isNotBlank()) boardPoolCache[entry.sourceId] = items
        return items
    }

    private suspend fun writeBoardCache(sourceId: String, items: List<StreamApi.RankingItem>) {
        val raw = LinkedHashMap<String, String>()
        items.forEach { item -> sheetRawCache[item.id]?.let { raw[item.id] = it } }
        boardDiskCache.write(BoardCacheEntry(sourceId, items, raw))
    }

    private suspend fun readRankingCache(sourceId: String): List<StreamApi.RankingItem>? {
        val entry = rankingDiskCache.read() ?: return null
        if (entry.sourceId != sourceId) return null
        return entry.items.ifEmpty { null }
    }

    private fun sheetItems(plugin: MusicFreePlugin, arr: JSONArray?): List<StreamApi.RankingItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val item = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = SourceApi.textOf(item, "id")
            val title = SourceApi.textOf(item, "title")
            if (id.isBlank() || title.isBlank()) return@mapNotNull null
            SourceApi.rememberItem(plugin, item)
            StreamApi.RankingItem(
                id = id,
                name = title,
                cover = CoverUrls.fromSource(SourceApi.textOf(item, "artwork", "coverImg")),
            )
        }
    }

    private suspend fun playlistInfo(plugin: MusicFreePlugin, id: String, pages: Int): StreamApi.OnlinePlaylistInfo {
        val songs = ArrayList<Song>()
        var name = ""
        var cover = ""
        sheetRawCache[id]?.let { SourceApi.rememberRaw(plugin, it) }
        val payload = playlistPayload(plugin, id)
        for (page in 1..pages) {
            val root = runCatching { SourceApi.call(plugin, "getMusicSheetInfo", payload, page) }
                .getOrNull() ?: break
            val sheet = root.optJSONObject("sheetItem")
            if (name.isBlank()) name = sheet?.let { SourceApi.textOf(it, "title") }.orEmpty()
            if (cover.isBlank()) {
                cover = sheet?.let { SourceApi.textOf(it, "artwork", "coverImg") }.orEmpty()
            }
            val list = root.optJSONArray("musicList") ?: break
            for (i in 0 until list.length()) {
                val song = list.optJSONObject(i)?.let { SourceApi.songFrom(it, plugin) } ?: continue
                songs += song
            }
            if (root.optBoolean("isEnd", true)) break
        }
        val distinct = songs.distinctBy { it.id }
        return StreamApi.OnlinePlaylistInfo(
            name = name,
            cover = CoverUrls.fromSource(cover).ifBlank { distinct.firstOrNull()?.cover.orEmpty() },
            songs = distinct,
        )
    }

    private fun playlistPayload(plugin: MusicFreePlugin, id: String): JSONObject {
        val payload = SourceApi.itemFor(id, plugin)
        val platform = SourceApi.textOf(payload, "platform").ifBlank {
            id.substringBefore("~").takeIf { it.isNotBlank() && it != id }
                ?: MusicFreePlatforms.normalize(plugin.name)
        }
        if (SourceApi.textOf(payload, "platform").isBlank()) payload.put("platform", platform)
        if (!payload.has("_ssrc")) {
            val raw = id.substringAfterLast("~")
            if (raw.isNotBlank() && platform.isNotBlank()) {
                payload.put("_ssrc", JSONObject().put(platform, JSONObject().put("listId", raw)))
            }
        }
        return payload
    }

    suspend fun playlistTracks(id: String): StreamApi.OnlinePlaylistInfo = withContext(Dispatchers.IO) {
        val target = StreamPlugins.defaultPlugin()
            ?: return@withContext StreamApi.OnlinePlaylistInfo("", "", emptyList())
        if (id.startsWith(TOP_PREFIX)) {
            return@withContext topListInfo(target, id.removePrefix(TOP_PREFIX), 6)
        }
        playlistInfo(target, id, 8)
    }

    private suspend fun topListInfo(
        plugin: MusicFreePlugin,
        id: String,
        pages: Int,
    ): StreamApi.OnlinePlaylistInfo {
        val songs = ArrayList<Song>()
        for (page in 1..pages) {
            val payload = topListItems["$TOP_PREFIX$id"]?.let { runCatching { JSONObject(it.toString()) }.getOrNull() }
                ?: JSONObject().put("id", id)
            val root = SourceApi.call(plugin, "getTopListDetail", payload, page)
                ?: break
            val list = root.optJSONArray("musicList") ?: break
            for (i in 0 until list.length()) {
                list.optJSONObject(i)?.let { SourceApi.songFrom(it, plugin) }?.let { songs += it }
            }
            if (root.optBoolean("isEnd", true)) break
        }
        val distinct = songs.distinctBy { it.id }
        return StreamApi.OnlinePlaylistInfo("", distinct.firstOrNull()?.cover.orEmpty(), distinct)
    }

    suspend fun playlistFirstCover(playlistId: String): String =
        playlistTracks(playlistId).cover

    fun detectPlaylistPlatform(raw: String): String? {
        val u = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE).find(raw)?.value
            ?: raw.trim()
        val lower = u.lowercase()
        return when {
            lower.contains("music.163.com") || lower.contains("163cn.tv") -> MusicFreePlatforms.NETEASE
            lower.contains("y.qq.com") || lower.contains("qq.com") -> MusicFreePlatforms.QQ
            lower.contains("kugou.com") -> MusicFreePlatforms.KUGOU
            lower.contains("kuwo.cn") || lower.contains("kuwo.com") -> MusicFreePlatforms.KUWO
            lower.contains("migu.cn") -> MusicFreePlatforms.MIGU
            lower.contains("qishui.com") || lower.contains("douyin.com") -> MusicFreePlatforms.QISHUI
            else -> null
        }
    }

    private fun playlistIdFromUrl(url: String): String =
        Regex("""[?&](?:id|pid|playlistId|specialid)=([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
            .find(url)?.groupValues?.getOrNull(1).orEmpty()

    suspend fun importPlaylistFromLink(raw: String): StreamApi.ImportedPlaylist = withContext(Dispatchers.IO) {
        val platform = detectPlaylistPlatform(raw)
            ?: throw IllegalStateException("暂无可用音源，请导入该平台对应的音源")
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        val target = MusicFreePluginStore.enabledPlugins().firstOrNull {
            MusicFreePlatforms.normalize(it.name) == platform
        } ?: throw IllegalStateException("暂无可用音源，请导入该平台对应的音源")

        val url = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE).find(raw)?.value ?: raw.trim()
        val input = playlistIdFromUrl(url).ifBlank { url }
        val json = MusicFreeRuntime.call(target.id, "importMusicSheet", input)
            ?: throw IllegalStateException("歌单获取失败，请稍后重试")
        val arr = runCatching { JSONArray(json) }.getOrNull()
            ?: throw IllegalStateException("歌单解析失败")
        val songs = (0 until arr.length()).mapNotNull { i ->
            arr.optJSONObject(i)?.let { SourceApi.songFrom(it, target) }
        }.distinctBy { it.id }
        if (songs.isEmpty()) throw IllegalStateException("歌单为空或获取失败")
        val sheet = playlistInfo(target, input, 1)
        StreamApi.ImportedPlaylist(
            name = sheet.name.ifBlank { "添加歌单" },
            songs = songs,
            cover = sheet.cover,
        )
    }

    fun clear() {
        tabCache.clear()
        boardPoolCache.clear()
        rankingCache.clear()
        topListItems.clear()
        sheetRawCache.clear()
        runCatching { boardCacheFile().delete() }.let {}
        runCatching { rankingCacheFile().delete() }.let {}
    }
}
