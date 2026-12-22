package moe.megurine.music.music.api
import android.net.Uri
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import moe.megurine.music.music.plugin.MusicFreePlatforms
import org.json.JSONArray
import org.json.JSONObject

internal object MetadataApi {
    private const val CONNECT_MS = 8_000
    private const val READ_MS = 12_000

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private const val KG_SALT = "NVPh5oo715z5DIWAeQlhMDsWXXQV4hwt"

    private const val MIGU_SINGLE_ALBUM = "2"

    private const val MAX_CACHE = 256

    data class ArtistHit(
        val id: String,
        val mid: String,
        val name: String,
        val avatar: String,
        val songCount: Int = 0,
        val albumCount: Int = 0,
    )

    data class ArtistProfile(
        val id: String,
        val mid: String,
        val name: String,
        val avatar: String,
        val brief: String,
        val songCount: Int,
        val albumCount: Int,
    )

    private val miguDurations = ConcurrentHashMap<String, Map<String, Long>>()

    private val profiles = ConcurrentHashMap<String, ArtistProfile>()
    private val qqCounts = ConcurrentHashMap<String, Int>()
    private val qqAlbumCounts = ConcurrentHashMap<String, Map<String, Int>>()
    private val albumSizeCache = ConcurrentHashMap<String, Map<String, Int>>()
    private val hits = ConcurrentHashMap<String, List<ArtistHit>>()
    private val covers = ConcurrentHashMap<String, String>()
    private val albumDescriptions = ConcurrentHashMap<String, String>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    fun supports(platform: String?): Boolean = platform in setOf(
        MusicFreePlatforms.NETEASE,
        MusicFreePlatforms.QQ,
        MusicFreePlatforms.KUGOU,
        MusicFreePlatforms.KUWO,
        MusicFreePlatforms.MIGU,
    )

    private suspend fun <T> once(key: String, block: suspend () -> T?): T? {
        if (locks.size > MAX_CACHE) locks.clear()
        val lock = locks.computeIfAbsent(key) { Mutex() }
        return lock.withLock { block() }
    }

    /**
     * 网易艺人头像首选源：按名字严格匹配（优先完全一致，其次 sameTitle 折叠一致），
     * 返回其 picUrl。网易 API 的 picUrl 可直接加载，覆盖比默认搜索源更全。
     * 只取头像，不拉歌曲列表，供首页艺人推荐等轻量场景使用。
     */
    suspend fun neteaseAvatar(name: String, refresh: Boolean = false): String? =
        withContext(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isBlank()) return@withContext null
            // refresh=true 用于详情页「每次进入都后台核对一次」：绕过内存搜索缓存，
            // 直接向网易发起请求；首页秒开仍走缓存，避免一次性打太多请求。
            val found = if (refresh) neteaseArtists(clean, 8) else searchArtists(MusicFreePlatforms.NETEASE, clean, 8)
            val hit = found.firstOrNull { it.name.trim() == clean }
                ?: found.firstOrNull { SongText.sameTitle(it.name, clean) }
            hit?.avatar?.takeIf { it.isNotBlank() }
        }

    suspend fun searchArtists(
        platform: String,
        keyword: String,
        limit: Int = 10,
    ): List<ArtistHit> = withContext(Dispatchers.IO) {
        val word = keyword.trim()
        if (word.isBlank() || !supports(platform)) return@withContext emptyList()
        val cap = limit.coerceIn(1, 30)
        val key = "$platform\u0001$word\u0001$cap"
        hits[key]?.let { return@withContext it }
        val result = once(key) {
            val list = when (platform) {
                MusicFreePlatforms.NETEASE -> neteaseArtists(word, cap)
                MusicFreePlatforms.QQ -> qqArtists(word, cap)
                MusicFreePlatforms.KUGOU -> kugouArtists(word, cap)
                MusicFreePlatforms.KUWO -> kuwoArtists(word, cap)
                MusicFreePlatforms.MIGU -> miguArtists(word, cap)
                else -> emptyList()
            }
            list.takeIf { it.isNotEmpty() }
        }.orEmpty()
        if (result.isNotEmpty()) {
            if (hits.size > MAX_CACHE) hits.clear()
            hits[key] = result
        }
        result
    }

    private fun neteaseArtists(keyword: String, limit: Int): List<ArtistHit> {
        val url = "https://music.163.com/api/search/get?s=" + Uri.encode(keyword) +
            "&type=100&limit=$limit&offset=0"
        val root = json(url, mapOf("Referer" to "https://music.163.com/")) ?: return emptyList()
        val arr = root.optJSONObject("result")?.optJSONArray("artists") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val item = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = text(item, "id")
            val name = text(item, "name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            // 网易 App 艺人头像展示的是 img1v1Url（1v1 头像，如 TOPKINGCREAM 的紫发动漫人物），
            // 而 picUrl 往往是专辑涂鸦/风景图，与网易 App 不一致。img1v1Url 为默认歌手剪影时回退 picUrl。
            val avatar = text(item, "img1v1Url")
                .takeIf { it.isNotBlank() && !it.contains("6y-UleORITEDbvrOLV0Q8A") }
                ?: text(item, "picUrl")
            ArtistHit(
                id = id,
                mid = "",
                name = name,
                avatar = avatar,
                songCount = item.optInt("musicSize", 0),
                albumCount = item.optInt("albumSize", 0),
            )
        }
    }

    private fun qqArtists(keyword: String, limit: Int): List<ArtistHit> {
        val url = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?key=" +
            Uri.encode(keyword) + "&format=json"
        val root = json(url, mapOf("Referer" to "https://y.qq.com/")) ?: return emptyList()
        val arr = root.optJSONObject("data")
            ?.optJSONObject("singer")
            ?.optJSONArray("itemlist")
            ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val item = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = text(item, "id")
            val mid = text(item, "mid")
            val name = text(item, "name")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            ArtistHit(
                id = id,
                mid = mid,
                name = name,
                avatar = if (mid.isBlank()) "" else "https://y.gtimg.cn/music/photo_new/T001R1200x1200M000$mid.jpg",
            )
        }.take(limit)
    }

    private fun kugouArtists(keyword: String, limit: Int): List<ArtistHit> {
        val url = "http://mobilecdn.kugou.com/api/v3/search/singer?keyword=" +
            Uri.encode(keyword) + "&page=1&pagesize=$limit&plat=0&version=8000"
        val root = json(url) ?: return emptyList()
        val arr = root.optJSONArray("data") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val item = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = text(item, "singerid")
            val name = text(item, "singername")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            ArtistHit(
                id = id,
                mid = "",
                name = name,
                avatar = "",
                songCount = item.optInt("songcount", item.optInt("song_count", 0)),
                albumCount = item.optInt("albumcount", item.optInt("album_count", 0)),
            )
        }
    }

    private fun kuwoArtists(keyword: String, limit: Int): List<ArtistHit> {
        val blocks = kuwoArtistBlocks(keyword, limit.coerceIn(1, 30))
        return blocks.mapNotNull { block ->
            val id = field(block, "ARTISTID")
            val name = field(block, "ARTIST")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            ArtistHit(
                id = id,
                mid = "",
                name = name,
                avatar = kuwoPicture(block),
                songCount = field(block, "SONGNUM").toIntOrNull() ?: 0,
                albumCount = field(block, "ALBUMNUM").toIntOrNull() ?: 0,
            )
        }.take(limit)
    }

    private fun miguArtists(keyword: String, limit: Int): List<ArtistHit> {
        val url = "https://app.c.nf.migu.cn/bmw/search/singer/v2.0?pageNo=1&text=" +
            Uri.encode(keyword)
        val root = json(url) ?: return emptyList()
        val items = root.optJSONObject("data")?.optJSONArray("items") ?: return emptyList()
        return (0 until items.length()).mapNotNull { i ->
            val singer = items.optJSONObject(i)?.optJSONObject("singer") ?: return@mapNotNull null
            val id = text(singer, "singerId")
            val name = text(singer, "singer")
            if (id.isBlank() || name.isBlank()) return@mapNotNull null
            ArtistHit(
                id = id,
                mid = "",
                name = name,
                avatar = miguTopImage(singer.optJSONArray("imgs")),
                songCount = singer.optInt("songNum", 0),
                albumCount = singer.optInt("albumNum", 0),
            )
        }.take(limit)
    }

    private fun miguTopImage(items: JSONArray?): String {
        if (items == null) return ""
        var best = ""
        var bestRank = -1
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val img = text(item, "img")
            if (img.isBlank()) continue
            val rank = text(item, "imgSizeType").toIntOrNull() ?: -1
            if (rank <= bestRank) continue
            bestRank = rank
            best = img
        }
        return best
    }

    private fun kuwoArtistBlocks(keyword: String, limit: Int): List<String> {
        val url = "http://search.kuwo.cn/r.s?client=kt&all=" + Uri.encode(keyword) +
            "&pn=0&rn=$limit&ft=artist&rformat=json&encoding=utf8"
        val raw = HttpClient.text(url, CONNECT_MS, READ_MS, mapOf("User-Agent" to UA))
            ?: return emptyList()
        return lenientArray(raw, "abslist")
    }

    private fun kuwoPicture(block: String): String {
        val full = field(block, "hts_PICPATH")
        if (full.isNotBlank()) return full
        val base = field(block, "BASEPICPATH")
        val path = field(block, "PICPATH")
        if (path.isBlank()) return ""
        if (base.isBlank()) return path
        return base + path
    }

    suspend fun enrichArtists(platform: String, list: List<ArtistHit>): List<ArtistHit> =
        withContext(Dispatchers.IO) {
            when (platform) {
                MusicFreePlatforms.KUGOU -> fillKugou(list)
                MusicFreePlatforms.QQ -> fillQq(list)
                else -> list
            }
        }

    private suspend fun fillKugou(list: List<ArtistHit>): List<ArtistHit> {
        val pending = list.filter { it.songCount <= 0 || it.avatar.isBlank() }
        if (pending.isEmpty()) return list
        val filled = ConcurrentHashMap<String, ArtistProfile>()
        coroutineScope {
            val gate = Semaphore(4)
            pending.forEach { hit ->
                launch {
                    gate.withPermit {
                        val profile = kugouProfile(hit.id) ?: return@withPermit
                        filled[hit.id] = profile
                    }
                }
            }
        }
        if (filled.isEmpty()) return list
        return list.map { hit ->
            val profile = filled[hit.id]
            if (profile == null) {
                hit
            } else {
                hit.copy(
                    songCount = if (hit.songCount > 0) hit.songCount else profile.songCount,
                    albumCount = if (hit.albumCount > 0) hit.albumCount else profile.albumCount,
                    avatar = hit.avatar.ifBlank { profile.avatar },
                )
            }
        }
    }

    private suspend fun fillQq(list: List<ArtistHit>): List<ArtistHit> {
        val counts = qqArtistCounts(list.map { it.mid })
        if (counts.isEmpty()) return list
        return list.map { hit ->
            hit.copy(songCount = hit.songCount.takeIf { it > 0 } ?: counts[hit.mid] ?: 0)
        }
    }

    suspend fun qqArtistCounts(mids: List<String>): Map<String, Int> = withContext(Dispatchers.IO) {
        val wanted = mids.filter { it.isNotBlank() }.distinct()
        if (wanted.isEmpty()) return@withContext emptyMap()
        val out = ConcurrentHashMap<String, Int>()
        for (mid in wanted) qqCounts[mid]?.let { out[mid] = it }
        val missing = wanted.filterNot { out.containsKey(it) }
        if (missing.isNotEmpty()) {
            coroutineScope {
                val gate = Semaphore(4)
                missing.forEach { mid ->
                    launch {
                        gate.withPermit {
                            val total = qqSingerSongCount(mid)
                            if (total > 0) {
                                if (qqCounts.size > MAX_CACHE) qqCounts.clear()
                                qqCounts[mid] = total
                                out[mid] = total
                            }
                        }
                    }
                }
            }
        }
        out.toMap()
    }

    suspend fun qqAlbumCounts(keyword: String, limit: Int = 30): Map<String, Int> =
        withContext(Dispatchers.IO) {
            val word = keyword.trim()
            if (word.isBlank()) return@withContext emptyMap()
            qqAlbumCounts[word]?.let { return@withContext it }
            val url = "https://c.y.qq.com/soso/fcgi-bin/client_search_cp?p=1&n=" +
                limit.coerceIn(1, 30) + "&w=" + Uri.encode(word) + "&t=8&format=json"
            val root = json(url, mapOf("Referer" to "https://y.qq.com/")) ?: return@withContext emptyMap()
            val arr = root.optJSONObject("data")
                ?.optJSONObject("album")
                ?.optJSONArray("list")
                ?: return@withContext emptyMap()
            val map = LinkedHashMap<String, Int>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val mid = text(item, "albumMID")
                if (mid.isBlank()) continue
                map[mid] = item.optInt("song_count", 0)
            }
            if (map.isNotEmpty()) {
                if (qqAlbumCounts.size > MAX_CACHE) qqAlbumCounts.clear()
                qqAlbumCounts[word] = map
            }
            map
        }

    suspend fun artistProfile(
        platform: String,
        id: String,
        mid: String = "",
        name: String = "",
    ): ArtistProfile? = withContext(Dispatchers.IO) {
        if (!supports(platform) || id.isBlank()) return@withContext null
        val key = "$platform\u0001$id\u0001$mid\u0001${name.trim().lowercase()}"
        profiles[key]?.let { return@withContext it }
        val profile = once(key) {
            when (platform) {
                MusicFreePlatforms.NETEASE -> neteaseProfile(id)
                MusicFreePlatforms.QQ -> qqProfile(id, mid)
                MusicFreePlatforms.KUGOU -> kugouProfile(id)
                MusicFreePlatforms.KUWO -> kuwoProfile(id, name)
                MusicFreePlatforms.MIGU -> miguProfile(id)
                else -> null
            }
        } ?: return@withContext null
        if (profiles.size > MAX_CACHE) profiles.clear()
        profiles[key] = profile
        profile
    }

    private fun neteaseProfile(id: String): ArtistProfile? {
        val url = "https://music.163.com/api/v1/artist/$id?ext=true&top=0&id=$id"
        val root = json(url, mapOf("Referer" to "https://music.163.com/")) ?: return null
        val artist = root.optJSONObject("artist") ?: return null
        return ArtistProfile(
            id = id,
            mid = "",
            name = text(artist, "name"),
            avatar = text(artist, "picUrl", "img1v1Url"),
            brief = text(artist, "briefDesc"),
            songCount = artist.optInt("musicSize", 0),
            albumCount = artist.optInt("albumSize", 0),
        )
    }

    private fun qqProfile(id: String, mid: String): ArtistProfile? {
        if (mid.isBlank()) return null
        val payload = JSONObject()
            .put("comm", JSONObject().put("ct", 24).put("qq", "0"))
            .put(
                "req_0",
                JSONObject()
                    .put("module", "music.musichallSinger.SingerInfoInter")
                    .put("method", "GetSingerDetail")
                    .put(
                        "param",
                        JSONObject()
                            .put("singer_mids", JSONArray().put(mid))
                            .put("ex_singer", 1)
                            .put("wiki_singer", 1)
                            .put("group_singer", 1),
                    ),
            )
        val root = json(
            "https://u.y.qq.com/cgi-bin/musicu.fcg?format=json&data=" + Uri.encode(payload.toString()),
            mapOf("Referer" to "https://y.qq.com/"),
        ) ?: return null
        val singer = root.optJSONObject("req_0")
            ?.optJSONObject("data")
            ?.optJSONArray("singer_list")
            ?.optJSONObject(0)
            ?: return null
        val basic = singer.optJSONObject("basic_info") ?: return null
        val ex = singer.optJSONObject("ex_info")
        val resolvedMid = text(basic, "singer_mid").ifBlank { mid }
        return ArtistProfile(
            id = text(basic, "singer_id").ifBlank { id },
            mid = resolvedMid,
            name = text(basic, "name"),
            avatar = if (resolvedMid.isBlank()) "" else
                "https://y.gtimg.cn/music/photo_new/T001R1200x1200M000$resolvedMid.jpg",
            brief = ex?.let { text(it, "desc") }.orEmpty(),
            songCount = qqSingerSongCount(resolvedMid),
            albumCount = qqSingerAlbumCount(resolvedMid),
        )
    }

    private fun qqSingerSongCount(mid: String): Int {
        if (mid.isBlank()) return 0
        val payload = JSONObject()
            .put("comm", JSONObject().put("ct", 24).put("qq", "0"))
            .put(
                "req_0",
                JSONObject()
                    .put("module", "musichall.song_list_server")
                    .put("method", "GetSingerSongList")
                    .put(
                        "param",
                        JSONObject()
                            .put("singerMid", mid)
                            .put("begin", 0)
                            .put("num", 1)
                            .put("order", 1),
                    ),
            )
        val root = json(
            "https://u.y.qq.com/cgi-bin/musicu.fcg?format=json&data=" + Uri.encode(payload.toString()),
            mapOf("Referer" to "https://y.qq.com/"),
        ) ?: return 0
        return root.optJSONObject("req_0")
            ?.optJSONObject("data")
            ?.optInt("totalNum", 0) ?: 0
    }

    private fun qqSingerAlbumCount(mid: String): Int {
        if (mid.isBlank()) return 0
        val payload = JSONObject()
            .put("comm", JSONObject().put("ct", 24).put("qq", "0"))
            .put(
                "req_0",
                JSONObject()
                    .put("module", "music.musichallAlbum.AlbumListServer")
                    .put("method", "GetAlbumList")
                    .put(
                        "param",
                        JSONObject()
                            .put("singerMid", mid)
                            .put("page", 0)
                            .put("num", 1),
                    ),
            )
        val root = json(
            "https://u.y.qq.com/cgi-bin/musicu.fcg?format=json&data=" + Uri.encode(payload.toString()),
            mapOf("Referer" to "https://y.qq.com/"),
        ) ?: return 0
        return root.optJSONObject("req_0")
            ?.optJSONObject("data")
            ?.optInt("total", 0) ?: 0
    }

    suspend fun neteaseAlbumSizes(artistId: String, limit: Int = 50): Map<String, Int> =
        withContext(Dispatchers.IO) {
            if (artistId.isBlank()) return@withContext emptyMap()
            albumSizeCache[artistId]?.let { return@withContext it }
            val url = "https://music.163.com/api/artist/albums/$artistId?limit=" +
                limit.coerceIn(1, 50) + "&offset=0"
            val root = json(url, mapOf("Referer" to "https://music.163.com/"))
                ?: return@withContext emptyMap()
            val arr = root.optJSONArray("hotAlbums") ?: return@withContext emptyMap()
            val map = LinkedHashMap<String, Int>()
            for (i in 0 until arr.length()) {
                val album = arr.optJSONObject(i) ?: continue
                val id = text(album, "id")
                if (id.isBlank()) continue
                val size = album.optInt("size", 0)
                if (size > 0) map[id] = size
            }
            if (map.isNotEmpty()) {
                if (albumSizeCache.size > MAX_CACHE) albumSizeCache.clear()
                albumSizeCache[artistId] = map
            }
            map
        }

    private fun kugouProfile(id: String): ArtistProfile? {        val params = sortedMapOf("singerid" to id, "plat" to "0", "version" to "8000")
        val query = params.entries.joinToString("&") { "${it.key}=${it.value}" }
        val sign = md5(KG_SALT + query + KG_SALT)
        val url = "http://mobilecdn.kugou.com/api/v3/singer/info?$query&signature=$sign"
        val root = json(url) ?: return null
        val data = root.optJSONObject("data") ?: return null
        val avatar = text(data, "imgurl").replace("{size}", "1200")
        return ArtistProfile(
            id = id,
            mid = "",
            name = text(data, "singername"),
            avatar = avatar,
            brief = text(data, "profile", "intro"),
            songCount = data.optInt("songcount", 0),
            albumCount = data.optInt("albumcount", 0),
        )
    }

    private fun kuwoProfile(id: String, name: String): ArtistProfile? {
        val word = name.trim()
        if (word.isBlank()) return null
        val block = kuwoArtistBlocks(word, 20).firstOrNull { field(it, "ARTISTID") == id }
            ?: return null
        return ArtistProfile(
            id = id,
            mid = "",
            name = field(block, "ARTIST").ifBlank { word },
            avatar = kuwoPicture(block),
            brief = kuwoBrief(field(block, "desc")),
            songCount = field(block, "SONGNUM").toIntOrNull() ?: 0,
            albumCount = field(block, "ALBUMNUM").toIntOrNull() ?: 0,
        )
    }

    private fun kuwoBrief(raw: String): String = raw
        .replace("\\n", "\n")
        .replace("\n;", "\n")
        .replace("\r", "")
        .split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")

    private fun miguProfile(id: String): ArtistProfile? {
        val url = "https://app.c.nf.migu.cn/bmw/singer/info/v1.0?singerId=$id"
        val root = json(url) ?: return null
        val blocks = root.optJSONObject("data")?.optJSONArray("contents") ?: return null
        var name = ""
        var avatar = ""
        var songCount = 0
        var albumCount = 0
        for (i in 0 until blocks.length()) {
            val block = blocks.optJSONObject(i) ?: continue
            val rows = block.optJSONArray("contents") ?: continue
            when (block.optString("view")) {
                "ZJ-SingerDetail-Scroll" -> {
                    val item = rows.optJSONObject(0) ?: continue
                    name = text(item, "txt")
                    avatar = text(item, "img3", "img2", "img")
                }
                "ZJ-Tab-Scroll" -> {
                    for (j in 0 until rows.length()) {
                        val tab = rows.optJSONObject(j) ?: continue
                        val count = text(tab, "txt2").toIntOrNull() ?: 0
                        when (text(tab, "action")) {
                            "song" -> songCount = count
                            "album" -> albumCount = count
                        }
                    }
                }
            }
        }
        if (name.isBlank()) return null
        return ArtistProfile(
            id = id,
            mid = "",
            name = name,
            avatar = avatar,
            brief = miguBrief(id),
            songCount = songCount,
            albumCount = albumCount,
        )
    }

    private fun miguBrief(id: String): String {
        val url = "https://app.c.nf.migu.cn/bmw/singer/index/v1.0?singerId=$id"
        val root = json(url) ?: return ""
        val blocks = root.optJSONObject("data")?.optJSONArray("contents") ?: return ""
        for (i in 0 until blocks.length()) {
            val block = blocks.optJSONObject(i) ?: continue
            if (block.optString("view") != "ZJ-Singer-Intro-Scroll") continue
            val first = block.optJSONArray("contents")?.optJSONObject(0) ?: continue
            return text(first, "txt2")
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        }
        return ""
    }

    suspend fun albumCover(platform: String, albumId: String, albumMid: String = ""): String =
        withContext(Dispatchers.IO) {
            if (albumId.isBlank() || !supports(platform)) return@withContext ""
            val key = "$platform\u0001$albumId\u0001$albumMid"
            covers[key]?.let { return@withContext it }
            val cover = once("cover:$key") {
                when (platform) {
                    MusicFreePlatforms.NETEASE -> neteaseAlbumCover(albumId)
                    MusicFreePlatforms.QQ -> if (albumMid.isBlank()) "" else
                        "https://y.gtimg.cn/music/photo_new/T002R1200x1200M000$albumMid.jpg"
                    MusicFreePlatforms.KUGOU -> kugouAlbumCover(albumId)
                    MusicFreePlatforms.MIGU -> miguAlbumCover(albumId)
                    else -> ""
                }?.takeIf { it.isNotBlank() }
            } ?: return@withContext ""
            if (covers.size > MAX_CACHE) covers.clear()
            covers[key] = cover
            cover
        }

    /**
     * 按「专辑名 + 歌手名」从网易取专辑介绍（description）。
     * 网易 /api/v1/album/{id} 的 description 字段才有简介内容（/api/album 的 briefDesc 多为空）。
     * 严格匹配：专辑名折叠后相同或互相包含，歌手名有交集（双方都明确时）。
     */
    suspend fun neteaseAlbumDescription(
        albumName: String,
        artistName: String,
        refresh: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
            val name = albumName.trim()
            if (name.isBlank()) return@withContext ""
            val key = "albumDesc\u0001$name\u0001$artistName"
            // refresh=true 用于详情页每次进入后台核对，绕过内存缓存；普通调用直接复用。
            if (!refresh) albumDescriptions[key]?.let { return@withContext it }
            val url = "https://music.163.com/api/search/get?s=" + Uri.encode(name) +
                "&type=10&limit=12&offset=0"
            val root = json(url, mapOf("Referer" to "https://music.163.com/")) ?: return@withContext ""
            val arr = root.optJSONObject("result")?.optJSONArray("albums") ?: return@withContext ""
            val nameFold = SongText.fold(name)
            val artistFold = SongText.fold(artistName)
            var id = ""
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val albumTitle = SongText.fold(text(item, "name"))
                val nameOk = albumTitle.isNotEmpty() &&
                    (albumTitle == nameFold || albumTitle.contains(nameFold) || nameFold.contains(albumTitle))
                if (!nameOk) continue
                if (artistFold.isNotEmpty()) {
                    val albumArtist = SongText.fold(text(item, "artist", "artists"))
                    if (albumArtist.isNotEmpty() && !albumArtist.contains(artistFold) &&
                        !artistFold.contains(albumArtist)
                    ) continue
                }
                id = text(item, "id")
                if (id.isNotBlank()) break
            }
            if (id.isBlank()) return@withContext ""
            val detail = json(
                "https://music.163.com/api/v1/album/$id",
                mapOf("Referer" to "https://music.163.com/"),
            ) ?: return@withContext ""
            val albumNode = detail.optJSONObject("album") ?: return@withContext ""
            val desc = text(albumNode, "description", "briefDesc").trim()
            if (desc.isNotBlank()) {
                if (albumDescriptions.size > MAX_CACHE) albumDescriptions.clear()
                albumDescriptions[key] = desc
            }
            desc
        }

    private fun neteaseAlbumCover(albumId: String): String? {
        val url = "https://music.163.com/api/v1/album/$albumId"
        val root = json(url, mapOf("Referer" to "https://music.163.com/")) ?: return null
        root.optJSONObject("album")?.let { album ->
            text(album, "picUrl").takeIf { it.isNotBlank() }?.let { return it }
        }
        val songs = root.optJSONArray("songs") ?: return null
        for (i in 0 until songs.length()) {
            val al = songs.optJSONObject(i)?.optJSONObject("al") ?: continue
            val pic = text(al, "picUrl")
            if (pic.isNotBlank()) return pic
        }
        return null
    }

    private fun kugouAlbumCover(albumId: String): String? {
        val url = "http://mobilecdn.kugou.com/api/v3/album/info?albumid=$albumId&plat=0&version=8000"
        val root = json(url) ?: return null
        val data = root.optJSONObject("data") ?: return null
        return text(data, "imgurl").replace("{size}", "1200").takeIf { it.isNotBlank() }
    }

    private fun miguAlbumCover(albumId: String): String? {
        if (albumId == MIGU_SINGLE_ALBUM) return null
        val url = "https://app.c.nf.migu.cn/MIGUM3.0/resource/album/v2.0?albumId=$albumId"
        val root = json(url) ?: return null
        val items = root.optJSONObject("data")?.optJSONArray("imgItems") ?: return null
        return miguTopImage(items).takeIf { it.isNotBlank() }
    }

    private fun parseMiguDuration(raw: String): Long {
        if (raw.isBlank()) return 0L
        raw.toLongOrNull()?.let { return it }
        val parts = raw.split(':')
        val total = when (parts.size) {
            3 -> (parts[0].toLongOrNull() ?: 0L) * 3600L +
                (parts[1].toLongOrNull() ?: 0L) * 60L +
                (parts[2].toLongOrNull() ?: 0L)
            2 -> (parts[0].toLongOrNull() ?: 0L) * 60L + (parts[1].toLongOrNull() ?: 0L)
            else -> 0L
        }
        return total
    }

    suspend fun miguAlbumDurations(albumId: String): Map<String, Long> = withContext(Dispatchers.IO) {
        if (albumId.isBlank()) return@withContext emptyMap<String, Long>()
        miguDurations[albumId]?.let { return@withContext it }
        val out = HashMap<String, Long>()
        for (page in 1..8) {
            val url = "https://app.c.nf.migu.cn/MIGUM3.0/resource/album/song/v2.0" +
                "?albumId=$albumId&pageNo=$page"
            val data = json(url)?.optJSONObject("data") ?: break
            val list = data.optJSONArray("songList") ?: break
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                val id = text(item, "contentId").ifBlank { text(item, "songId") }
                val seconds = parseMiguDuration(text(item, "duration", "length"))
                if (id.isNotBlank() && seconds > 0L) out[id] = seconds * 1000L
            }
            if (!data.optBoolean("hasNext", false)) break
        }
        if (out.isNotEmpty() && miguDurations.size < MAX_CACHE) miguDurations[albumId] = out
        out
    }

    fun shareLink(platform: String, id: String, mid: String = ""): String? = when (platform) {
        MusicFreePlatforms.NETEASE ->
            id.takeIf { it.isNotBlank() && it.all { ch -> ch.isDigit() } }
                ?.let { "https://music.163.com/song?id=$it" }
        MusicFreePlatforms.QQ ->
            mid.takeIf { it.isNotBlank() }?.let { "https://y.qq.com/n/ryqq/songDetail/$it" }
        MusicFreePlatforms.KUWO ->
            id.takeIf { it.isNotBlank() && it.all { ch -> ch.isDigit() } }
                ?.let { "https://www.kuwo.cn/play_detail/$it" }
        MusicFreePlatforms.QISHUI ->
            id.takeIf { it.isNotBlank() && it.all { ch -> ch.isDigit() } }
                ?.let { "https://music.douyin.com/qishui/share/track?track_id=$it" }
        else -> null
    }

    fun clear() {
        profiles.clear()
        hits.clear()
        qqCounts.clear()
        qqAlbumCounts.clear()
        albumSizeCache.clear()
        miguDurations.clear()
        covers.clear()
        albumDescriptions.clear()
        locks.clear()
    }

    private fun json(url: String, headers: Map<String, String> = emptyMap()): JSONObject? {
        val raw = HttpClient.text(
            url, CONNECT_MS, READ_MS,
            headers + ("User-Agent" to UA) + ("Accept" to "application/json, text/plain, */*"),
        ) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun text(node: JSONObject, vararg keys: String): String {
        for (key in keys) {
            when (val value = node.opt(key)) {
                is String -> if (value.isNotBlank()) return value
                is Number -> return value.toString()
            }
        }
        return ""
    }

    private fun lenientArray(raw: String, key: String): List<String> {
        val keyAt = raw.indexOf("'$key':")
        if (keyAt < 0) return emptyList()
        val open = raw.indexOf('[', keyAt)
        if (open < 0) return emptyList()
        val out = ArrayList<String>()
        var depth = 0
        var start = -1
        var quoted = false
        for (i in open + 1 until raw.length) {
            val ch = raw[i]
            if (quoted) {
                if (ch == '\'') quoted = false
                continue
            }
            when (ch) {
                '\'' -> quoted = true
                '{' -> {
                    if (depth == 0) start = i
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && start >= 0) {
                        out += raw.substring(start, i + 1)
                        start = -1
                    }
                }
                ']' -> if (depth == 0) return out
            }
        }
        return out
    }

    private fun field(block: String, key: String): String {
        val match = Regex("""'$key'\s*:\s*'([^']*)'""").find(block) ?: return ""
        return unescape(match.groupValues[1])
    }

    private fun unescape(raw: String): String = raw
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .let { SongText.decode(it) }

    private fun md5(raw: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
