package moe.megurine.music.music.tags

import android.net.Uri
import android.util.Base64
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * 在线歌曲信息源：网易云音乐、酷狗音乐、QQ 音乐、Apple Music（iTunes Search）、MusicBrainz。
 *
 * 2026-12 实测要点：
 * - 网易云：`/api/cloudsearch/pc`（回退 `/api/search/get`）+ 专辑详情 + 歌词；
 * - QQ 音乐：`u.y.qq.com/cgi-bin/musicu.fcg` 的 `music.search.SearchCgiService`
 *   必须直接用 module 名作为信封 key，且不能带顶层 `comm`，否则返回空数据；
 *   歌词走 `c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg`；
 * - 酷狗：`mobileservice.kugou.com/api/v3/search/song` + 专辑信息 + 歌词
 *   `lyrics.kugou.com/search` → `lyrics.kugou.com/download`（LRC base64）；
 * - Apple Music：`itunes.apple.com/search`（按 cn / hk / tw / us / jp 店面依次回退）；
 * - MusicBrainz：`musicbrainz.org/ws/2/recording`（封面经 Cover Art Archive）。
 */
enum class OnlineMetadataSource(
    val id: String,
    val label: String,
    val shortLabel: String,
    val referer: String,
) {
    NETEASE("netease", "网易云音乐", "网易云", "https://music.163.com/"),
    KUGOU("kugou", "酷狗音乐", "酷狗", "https://www.kugou.com/"),
    QQ_MUSIC("qq_music", "QQ音乐", "QQ", "https://y.qq.com/"),
    APPLE_MUSIC("apple_music", "Apple Music", "Apple", "https://music.apple.com/"),
    MUSICBRAINZ("musicbrainz", "MusicBrainz", "MusicBrainz", "https://musicbrainz.org/"),
}

internal data class OnlineTagCandidate(
    val source: OnlineMetadataSource,
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val albumArtist: String = "",
    val year: String = "",
    val releaseDate: String = "",
    val trackNumber: String = "",
    val composer: String = "",
    val lyricist: String = "",
    val lyrics: String = "",
    val coverUrl: String = "",
    val highResCoverUrl: String = "",
    val durationMs: Long = 0L,
    val extraId: String = "",
    val detailsLoaded: Boolean = false,
) {
    val bestCoverUrl: String get() = highResCoverUrl.ifBlank { coverUrl }

    fun fieldValue(field: AudioTagField): String = when (field) {
        AudioTagField.TITLE -> title
        AudioTagField.ARTIST -> artist
        AudioTagField.ALBUM -> album
        AudioTagField.COMPOSER -> composer
        AudioTagField.LYRICIST -> lyricist
        AudioTagField.YEAR -> year
        AudioTagField.TRACK -> trackNumber.filter { it in '0'..'9' }
        AudioTagField.ALBUM_ARTIST -> albumArtist
        AudioTagField.RELEASE_DATE -> releaseDate
        AudioTagField.COMMENT -> ""
        AudioTagField.LYRICS -> lyrics
    }

    /** 可用字段，歌词固定排在最后。 */
    fun availableFields(): List<AudioTagField> {
        val fields = AudioTagField.entries.filter { fieldValue(it).isNotBlank() }
        return fields.filter { it != AudioTagField.LYRICS } + fields.filter { it == AudioTagField.LYRICS }
    }
}

internal object OnlineTagMetadataClient {
    private const val WEB_UA =
        "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Mobile Safari/537.36"
    private const val MB_UA = "MegurineTE/1.0 (https://github.com/YUYEYU1412/Megurine-TE)"
    private val ITUNES_STOREFRONTS = listOf("cn", "hk", "tw", "us", "jp")
    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val CREDIT_LINE_REGEX = Regex(
        """^(?:\[\d{1,3}:\d{2}(?:\.\d{1,3})?]\s*)*(作词|作词人|词|填词|作曲|作曲人|曲|编曲|lyricist|lyrics|composer)\s*[:：]\s*(.+)$""",
        RegexOption.IGNORE_CASE,
    )

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun search(source: OnlineMetadataSource, rawQuery: String): List<OnlineTagCandidate> =
        withContext(Dispatchers.IO) {
            val query = rawQuery.trim()
            if (query.isEmpty()) return@withContext emptyList()
            val found = runCatching {
                when (source) {
                    OnlineMetadataSource.NETEASE -> searchNetease(query)
                    OnlineMetadataSource.KUGOU -> searchKugou(query)
                    OnlineMetadataSource.QQ_MUSIC -> searchQqMusic(query)
                    OnlineMetadataSource.APPLE_MUSIC -> searchAppleMusic(query)
                    OnlineMetadataSource.MUSICBRAINZ -> searchMusicBrainz(query)
                }
            }.getOrDefault(emptyList())
            rankCandidates(query, found)
        }

    suspend fun enrichDetails(candidate: OnlineTagCandidate): OnlineTagCandidate =
        withContext(Dispatchers.IO) {
            if (candidate.detailsLoaded) return@withContext candidate
            runCatching {
                when (candidate.source) {
                    OnlineMetadataSource.NETEASE -> enrichNetease(candidate)
                    OnlineMetadataSource.KUGOU -> enrichKugou(candidate)
                    OnlineMetadataSource.QQ_MUSIC -> enrichQq(candidate)
                    OnlineMetadataSource.APPLE_MUSIC,
                    OnlineMetadataSource.MUSICBRAINZ -> candidate.copy(detailsLoaded = true)
                }
            }.getOrElse { candidate.copy(detailsLoaded = true) }
        }

    suspend fun downloadCover(url: String, fallbackUrl: String = ""): TagCover =
        withContext(Dispatchers.IO) {
            val candidates = listOf(url, fallbackUrl).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            var lastError: Exception? = null
            for (target in candidates) {
                try {
                    val req = Request.Builder()
                        .url(target)
                        .header("User-Agent", userAgentFor(target))
                        .header("Referer", refererFor(target))
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code()}")
                        val bytes = resp.body()?.bytes() ?: throw IOException("EMPTY_BODY")
                        return@withContext LocalAudioTags.importCoverBytes(bytes)
                    }
                } catch (e: Exception) {
                    lastError = e
                }
            }
            throw lastError ?: IOException("COVER_DOWNLOAD_FAILED")
        }

    private fun userAgentFor(target: String): String =
        if (target.contains("musicbrainz") || target.contains("coverartarchive")) MB_UA else WEB_UA

    private fun refererFor(target: String): String = when {
        target.contains("gtimg.cn") || target.contains("qq.com") -> "https://y.qq.com/"
        target.contains("126.net") || target.contains("163.com") -> "https://music.163.com/"
        target.contains("kugou.com") -> "https://www.kugou.com/"
        target.contains("mzstatic.com") || target.contains("apple.com") -> "https://music.apple.com/"
        target.contains("musicbrainz") || target.contains("coverartarchive") -> "https://musicbrainz.org/"
        else -> ""
    }

    /**
     * 按关键词与「标题 + 歌手」的重合度做轻量排序：
     * 三个源的原始结果常混入翻唱/伴奏/同名曲，把最匹配的放在前面更符合预期。
     */
    private fun rankCandidates(query: String, list: List<OnlineTagCandidate>): List<OnlineTagCandidate> {
        if (list.size <= 1) return list
        val tokens = query.lowercase(Locale.ROOT)
            .split(Regex("[\\s\\-_/·、，,。]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return list
        return list.withIndex().sortedWith(
            compareByDescending<IndexedValue<OnlineTagCandidate>> { (_, c) ->
                val hay = (c.title + " " + c.artist).lowercase(Locale.ROOT)
                tokens.count { hay.contains(it) }
            }.thenByDescending { (_, c) -> c.title.length }
                .thenBy { (i, _) -> i },
        ).map { it.value }
    }

    // ------------------------------------------------------------------ 网易云音乐

    private fun searchNetease(query: String): List<OnlineTagCandidate> {
        val form = FormBody.Builder()
            .add("s", query)
            .add("type", "1")
            .add("limit", "20")
            .add("offset", "0")
            .build()
        val post = Request.Builder()
            .url("https://music.163.com/api/cloudsearch/pc")
            .post(form)
            .header("User-Agent", WEB_UA)
            .header("Referer", "https://music.163.com/")
            .build()
        val cloud = runCatching { executeText(post) }.getOrNull()
        val songs = cloud?.let {
            runCatching { JSONObject(it).optJSONObject("result")?.optJSONArray("songs") }.getOrNull()
        }
        if (songs != null && songs.length() > 0) return parseNeteaseCloudSongs(songs)

        val get = Request.Builder()
            .url("https://music.163.com/api/search/get?s=${encode(query)}&type=1&limit=20")
            .header("User-Agent", WEB_UA)
            .header("Referer", "https://music.163.com/")
            .build()
        val legacy = executeText(get) ?: return emptyList()
        val legacySongs = runCatching {
            JSONObject(legacy).optJSONObject("result")?.optJSONArray("songs")
        }.getOrNull() ?: return emptyList()
        return parseNeteaseLegacySongs(legacySongs)
    }

    private fun parseNeteaseCloudSongs(songs: JSONArray): List<OnlineTagCandidate> {
        val out = ArrayList<OnlineTagCandidate>(songs.length())
        for (i in 0 until songs.length()) {
            val s = songs.optJSONObject(i) ?: continue
            val id = s.optLong("id", 0L).takeIf { it > 0L }?.toString() ?: continue
            val title = s.optString("name", "").trim()
            if (title.isEmpty()) continue
            val artist = joinNames(s.optJSONArray("ar"), "name")
            val al = s.optJSONObject("al")
            val album = al?.optString("name", "").orEmpty().trim()
            val albumId = al?.optLong("id", 0L)?.takeIf { it > 0L }?.toString().orEmpty()
            val picUrl = al?.optString("picUrl", "").orEmpty().trim().toHttps()
            val thumb = if (picUrl.isNotEmpty()) "$picUrl?param=300y300" else ""
            val (year, releaseDate) = formatEpochDate(s.optLong("publishTime", 0L))
            out += OnlineTagCandidate(
                source = OnlineMetadataSource.NETEASE,
                id = id,
                title = title,
                artist = artist,
                album = album,
                year = year,
                releaseDate = releaseDate,
                trackNumber = s.optInt("no", 0).takeIf { it > 0 }?.toString().orEmpty(),
                coverUrl = thumb,
                highResCoverUrl = picUrl,
                durationMs = s.optLong("dt", 0L),
                extraId = albumId,
                detailsLoaded = false,
            )
        }
        return out
    }

    private fun parseNeteaseLegacySongs(songs: JSONArray): List<OnlineTagCandidate> {
        val out = ArrayList<OnlineTagCandidate>(songs.length())
        for (i in 0 until songs.length()) {
            val s = songs.optJSONObject(i) ?: continue
            val id = s.optLong("id", 0L).takeIf { it > 0L }?.toString() ?: continue
            val title = s.optString("name", "").trim()
            if (title.isEmpty()) continue
            val artist = joinNames(s.optJSONArray("artists"), "name")
            val al = s.optJSONObject("album")
            val album = al?.optString("name", "").orEmpty().trim()
            val albumId = al?.optLong("id", 0L)?.takeIf { it > 0L }?.toString().orEmpty()
            val picUrl = al?.optString("picUrl", "").orEmpty().trim().toHttps()
            val thumb = if (picUrl.isNotEmpty()) "$picUrl?param=300y300" else ""
            val (year, releaseDate) = formatEpochDate(al?.optLong("publishTime", 0L) ?: 0L)
            out += OnlineTagCandidate(
                source = OnlineMetadataSource.NETEASE,
                id = id,
                title = title,
                artist = artist,
                album = album,
                year = year,
                releaseDate = releaseDate,
                coverUrl = thumb,
                highResCoverUrl = picUrl,
                durationMs = s.optLong("duration", 0L),
                extraId = albumId,
                detailsLoaded = false,
            )
        }
        return out
    }

    private fun enrichNetease(candidate: OnlineTagCandidate): OnlineTagCandidate {
        var updated = candidate
        if (updated.extraId.isNotBlank()) {
            val albumReq = Request.Builder()
                .url("https://music.163.com/api/v1/album/${updated.extraId}")
                .header("User-Agent", WEB_UA)
                .header("Referer", "https://music.163.com/")
                .build()
            runCatching { executeText(albumReq) }.getOrNull()?.let { text ->
                runCatching {
                    val albumObj = JSONObject(text).optJSONObject("album") ?: return@runCatching
                    val (year, releaseDate) = formatEpochDate(albumObj.optLong("publishTime", 0L))
                    val albumArtist = albumObj.optJSONObject("artist")?.optString("name", "").orEmpty().trim()
                    val picUrl = albumObj.optString("picUrl", "").trim().toHttps()
                    updated = updated.copy(
                        year = updated.year.ifBlank { year },
                        releaseDate = updated.releaseDate.ifBlank { releaseDate },
                        albumArtist = updated.albumArtist.ifBlank { albumArtist },
                        coverUrl = updated.coverUrl.ifBlank { if (picUrl.isNotEmpty()) "$picUrl?param=300y300" else "" },
                        highResCoverUrl = updated.highResCoverUrl.ifBlank { picUrl },
                    )
                }.let {}
            }
        }
        val lyricReq = Request.Builder()
            .url("https://music.163.com/api/song/lyric?id=${updated.id}&lv=1&tv=-1")
            .header("User-Agent", WEB_UA)
            .header("Referer", "https://music.163.com/")
            .build()
        runCatching { executeText(lyricReq) }.getOrNull()?.let { text ->
            runCatching {
                val lrc = JSONObject(text).optJSONObject("lrc")?.optString("lyric", "").orEmpty().trim()
                if (lrc.isNotEmpty()) {
                    val (composer, lyricist) = parseCreditsFromLrc(lrc)
                    updated = updated.copy(
                        lyrics = lrc,
                        composer = updated.composer.ifBlank { composer },
                        lyricist = updated.lyricist.ifBlank { lyricist },
                    )
                }
            }.let {}
        }
        return updated.copy(detailsLoaded = true)
    }

    // ------------------------------------------------------------------ 酷狗音乐

    private fun searchKugou(query: String): List<OnlineTagCandidate> {
        val url = "https://mobileservice.kugou.com/api/v3/search/song" +
            "?version=9108&plat=0&pagesize=20&showtype=0&keyword=${encode(query)}"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", WEB_UA)
            .header("Referer", "https://www.kugou.com/")
            .build()
        val body = executeText(req) ?: return emptyList()
        val arr = runCatching {
            JSONObject(body).optJSONObject("data")?.optJSONArray("info")
        }.getOrNull() ?: return emptyList()
        val out = ArrayList<OnlineTagCandidate>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val hash = s.optString("hash", "").trim()
            val title = cleanText(s.optString("songname", ""))
            if (hash.isEmpty() || title.isEmpty()) continue
            val coverRaw = s.optJSONObject("trans_param")
                ?.optString("union_cover", "")
                .orEmpty()
                .trim()
                .toHttps()
            val thumb = if (coverRaw.isNotEmpty()) coverRaw.replace("{size}", "400") else ""
            val high = if (coverRaw.isNotEmpty()) coverRaw.replace("{size}", "1000") else ""
            out += OnlineTagCandidate(
                source = OnlineMetadataSource.KUGOU,
                id = hash,
                title = title,
                artist = cleanText(s.optString("singername", "")),
                album = cleanText(s.optString("album_name", "")),
                coverUrl = thumb,
                highResCoverUrl = high,
                durationMs = s.optLong("duration", 0L) * 1000L,
                extraId = s.optString("album_id", "").trim(),
                detailsLoaded = false,
            )
        }
        return out
    }

    private fun enrichKugou(candidate: OnlineTagCandidate): OnlineTagCandidate {
        var updated = candidate
        if (updated.extraId.isNotBlank() && updated.extraId != "0") {
            val albumReq = Request.Builder()
                .url("https://mobilecdn.kugou.com/api/v3/album/info?albumid=${encode(updated.extraId)}")
                .header("User-Agent", WEB_UA)
                .header("Referer", "https://www.kugou.com/")
                .build()
            runCatching { executeText(albumReq) }.getOrNull()?.let { text ->
                runCatching {
                    val data = JSONObject(text).optJSONObject("data") ?: return@runCatching
                    val publishTime = data.optString("publishtime", "").trim()
                    val releaseDate = if (publishTime.length >= 10) publishTime.substring(0, 10) else ""
                    val year = if (publishTime.length >= 4) publishTime.substring(0, 4) else ""
                    val albumArtist = data.optString("singername", "").trim()
                    val img = data.optString("imgurl", "").trim().toHttps()
                    updated = updated.copy(
                        year = updated.year.ifBlank { year },
                        releaseDate = updated.releaseDate.ifBlank { releaseDate },
                        albumArtist = updated.albumArtist.ifBlank { albumArtist },
                        coverUrl = updated.coverUrl.ifBlank { if (img.isNotEmpty()) img.replace("{size}", "400") else "" },
                        highResCoverUrl = updated.highResCoverUrl.ifBlank { if (img.isNotEmpty()) img.replace("{size}", "1000") else "" },
                    )
                }.let {}
            }
        }
        val lyrics = fetchKugouLyrics(updated.id, updated.durationMs, updated.title, updated.artist)
        if (lyrics.isNotBlank()) {
            val (composer, lyricist) = parseCreditsFromLrc(lyrics)
            updated = updated.copy(
                lyrics = lyrics,
                composer = updated.composer.ifBlank { composer },
                lyricist = updated.lyricist.ifBlank { lyricist },
            )
        }
        return updated.copy(detailsLoaded = true)
    }

    /** 酷狗歌词：先按 hash 找候选，再下载 LRC（base64 解码）。 */
    private fun fetchKugouLyrics(hash: String, durationMs: Long, title: String, artist: String): String {
        if (hash.isBlank()) return ""
        val searchQuery = buildString {
            append("https://lyrics.kugou.com/search?ver=1&man=yes&client=pc")
            append("&hash=").append(encode(hash))
            if (durationMs > 0L) append("&duration=").append(durationMs)
            val keyword = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
            if (keyword.isNotBlank()) append("&keyword=").append(encode(keyword))
        }
        val searchReq = Request.Builder()
            .url(searchQuery)
            .header("User-Agent", WEB_UA)
            .header("Referer", "https://www.kugou.com/")
            .build()
        val candidate = runCatching {
            val body = executeText(searchReq) ?: return ""
            val arr = JSONObject(body).optJSONArray("candidates") ?: return ""
            if (arr.length() == 0) return ""
            arr.optJSONObject(0)
        }.getOrNull() ?: return ""
        val id = candidate.optString("id", "").trim()
        val accessKey = candidate.optString("accesskey", "").trim()
        if (id.isBlank() || accessKey.isBlank()) return ""
        val downloadReq = Request.Builder()
            .url("https://lyrics.kugou.com/download?ver=1&client=pc&id=${encode(id)}&accesskey=${encode(accessKey)}&fmt=lrc&charset=utf8")
            .header("User-Agent", WEB_UA)
            .header("Referer", "https://www.kugou.com/")
            .build()
        return runCatching {
            val body = executeText(downloadReq) ?: return ""
            val encoded = JSONObject(body).optString("content", "").trim()
            if (encoded.isEmpty()) return ""
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            cleanText(String(bytes, Charsets.UTF_8))
        }.getOrDefault("")
    }

    // ------------------------------------------------------------------ QQ 音乐

    private fun searchQqMusic(query: String): List<OnlineTagCandidate> {
        // 注意：QQ 搜索模块必须直接把 module 名作为顶层 key，且不能带 comm，
        // 否则接口返回 code=2001 或空列表。
        val payload = JSONObject().put(
            "music.search.SearchCgiService",
            JSONObject()
                .put("module", "music.search.SearchCgiService")
                .put("method", "DoSearchForQQMusicDesktop")
                .put("param", JSONObject()
                    .put("num_per_page", 20)
                    .put("page_num", 1)
                    .put("query", query)
                    .put("search_type", 0)),
        )
        val req = Request.Builder()
            .url("https://u.y.qq.com/cgi-bin/musicu.fcg")
            .post(RequestBody.create(MediaType.parse("application/json; charset=utf-8"), payload.toString()))
            .header("User-Agent", WEB_UA)
            .header("Referer", "https://y.qq.com/")
            .build()
        val body = executeText(req) ?: return emptyList()
        val arr = runCatching {
            JSONObject(body)
                .optJSONObject("music.search.SearchCgiService")
                ?.optJSONObject("data")
                ?.optJSONObject("body")
                ?.optJSONObject("song")
                ?.optJSONArray("list")
        }.getOrNull() ?: return emptyList()
        val out = ArrayList<OnlineTagCandidate>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val mid = s.optString("mid", "").trim()
            val title = s.optString("title", "").trim()
            if (mid.isEmpty() || title.isEmpty()) continue
            val artist = joinNames(s.optJSONArray("singer"), "name")
            val al = s.optJSONObject("album")
            val album = al?.optString("name", "").orEmpty().trim()
            val albumMid = al?.optString("mid", "").orEmpty().trim()
            val thumb = if (albumMid.isNotEmpty()) {
                "https://y.gtimg.cn/music/photo_new/T002R300x300M000$albumMid.jpg"
            } else ""
            val high = if (albumMid.isNotEmpty()) {
                "https://y.gtimg.cn/music/photo_new/T002R800x800M000$albumMid.jpg"
            } else ""
            val timePublic = s.optString("time_public", "").trim()
                .ifBlank { al?.optString("time_public", "").orEmpty().trim() }
            val releaseDate = if (timePublic.length >= 10) timePublic.substring(0, 10) else ""
            val year = if (timePublic.length >= 4) timePublic.substring(0, 4) else ""
            out += OnlineTagCandidate(
                source = OnlineMetadataSource.QQ_MUSIC,
                id = mid,
                title = title,
                artist = artist,
                album = album,
                year = year,
                releaseDate = releaseDate,
                trackNumber = s.optInt("index_album", 0).takeIf { it > 0 }?.toString().orEmpty(),
                coverUrl = thumb,
                highResCoverUrl = high,
                durationMs = s.optLong("interval", 0L) * 1000L,
                extraId = albumMid,
                detailsLoaded = false,
            )
        }
        return out
    }

    private fun enrichQq(candidate: OnlineTagCandidate): OnlineTagCandidate {
        var updated = candidate.copy(albumArtist = candidate.albumArtist.ifBlank { candidate.artist })
        if (candidate.id.isBlank()) return updated.copy(detailsLoaded = true)
        val req = Request.Builder()
            .url("https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=${encode(candidate.id)}&format=json&nobase64=1")
            .header("User-Agent", WEB_UA)
            .header("Referer", "https://y.qq.com/")
            .build()
        runCatching { executeText(req) }.getOrNull()?.let { text ->
            runCatching {
                val root = JSONObject(text)
                val lrc = cleanHtml(root.optString("lyric", "").trim())
                if (lrc.isNotEmpty()) {
                    val (composer, lyricist) = parseCreditsFromLrc(lrc)
                    updated = updated.copy(
                        lyrics = lrc,
                        composer = updated.composer.ifBlank { composer },
                        lyricist = updated.lyricist.ifBlank { lyricist },
                    )
                }
            }.let {}
        }
        return updated.copy(detailsLoaded = true)
    }

    // ------------------------------------------------------------------ Apple Music（iTunes Search）

    /**
     * iTunes Search 各店面曲库独立：大陆（cn）常返回空，因此按 cn → hk → tw → us → jp
     * 依次尝试，取第一个有结果的店面（港台店面保留中文曲名/歌手名）。
     */
    private fun searchAppleMusic(query: String): List<OnlineTagCandidate> {
        for (storefront in ITUNES_STOREFRONTS) {
            val found = queryItunes(query, storefront)
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }

    private fun queryItunes(query: String, country: String): List<OnlineTagCandidate> {
        val req = Request.Builder()
            .url("https://itunes.apple.com/search?term=${encode(query)}&media=music&entity=song&country=$country&limit=20")
            .header("User-Agent", WEB_UA)
            .header("Accept", "application/json")
            .build()
        val body = executeText(req) ?: return emptyList()
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return emptyList()
        val out = ArrayList<OnlineTagCandidate>(results.length())
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val trackId = item.optLong("trackId", 0L).takeIf { it > 0L }?.toString() ?: continue
            val title = item.optString("trackName", "").trim()
            if (title.isEmpty()) continue
            val artist = item.optString("artistName", "").trim()
            val album = item.optString("collectionName", "").trim()
            val albumArtist = item.optString("collectionArtistName", "").trim()
            val art100 = item.optString("artworkUrl100", "").trim().toHttps()
            val thumb = art100.replace("100x100bb", "300x300bb")
            val highRes = art100.replace("100x100bb", "1200x1200bb")
            val rawDate = item.optString("releaseDate", "").trim()
            val releaseDate = if (rawDate.length >= 10) rawDate.substring(0, 10) else ""
            val year = if (releaseDate.length >= 4) releaseDate.substring(0, 4) else ""
            val trackNo = item.optInt("trackNumber", 0).takeIf { it > 0 }?.toString().orEmpty()
            out += OnlineTagCandidate(
                source = OnlineMetadataSource.APPLE_MUSIC,
                id = trackId,
                title = title,
                artist = artist,
                album = album,
                albumArtist = albumArtist,
                year = year,
                releaseDate = releaseDate,
                trackNumber = trackNo,
                coverUrl = thumb,
                highResCoverUrl = highRes,
                durationMs = item.optLong("trackTimeMillis", 0L),
                detailsLoaded = true,
            )
        }
        return out
    }

    // ------------------------------------------------------------------ MusicBrainz + Cover Art Archive

    private fun searchMusicBrainz(query: String): List<OnlineTagCandidate> {
        val req = Request.Builder()
            .url("https://musicbrainz.org/ws/2/recording?query=${encode(query)}&fmt=json&limit=15")
            .header("User-Agent", MB_UA)
            .header("Accept", "application/json")
            .build()
        val body = executeText(req) ?: return emptyList()
        val recordings = runCatching { JSONObject(body).optJSONArray("recordings") }.getOrNull() ?: return emptyList()
        val out = ArrayList<OnlineTagCandidate>(recordings.length())
        for (i in 0 until recordings.length()) {
            val rec = recordings.optJSONObject(i) ?: continue
            val id = rec.optString("id", "").trim()
            val title = rec.optString("title", "").trim()
            if (id.isEmpty() || title.isEmpty()) continue
            val artist = parseMbArtists(rec.optJSONArray("artist-credit"))
            val release = rec.optJSONArray("releases")?.optJSONObject(0)
            val releaseId = release?.optString("id", "").orEmpty().trim()
            val album = release?.optString("title", "").orEmpty().trim()
            val rawDate = release?.optString("date", "").orEmpty().trim()
                .ifBlank { rec.optString("first-release-date", "").trim() }
            val releaseDate = if (rawDate.length >= 10) rawDate.substring(0, 10) else rawDate
            val year = if (rawDate.length >= 4) rawDate.substring(0, 4) else ""
            val trackNo = release?.optJSONArray("media")
                ?.optJSONObject(0)
                ?.optJSONArray("track")
                ?.optJSONObject(0)
                ?.optString("number", "")
                .orEmpty()
                .filter { it in '0'..'9' }
            val thumb = if (releaseId.isNotEmpty()) "https://coverartarchive.org/release/$releaseId/front-500" else ""
            val highRes = if (releaseId.isNotEmpty()) "https://coverartarchive.org/release/$releaseId/front-1200" else ""
            out += OnlineTagCandidate(
                source = OnlineMetadataSource.MUSICBRAINZ,
                id = id,
                title = title,
                artist = artist,
                album = album,
                year = year,
                releaseDate = releaseDate,
                trackNumber = trackNo,
                coverUrl = thumb,
                highResCoverUrl = highRes,
                durationMs = rec.optLong("length", 0L),
                detailsLoaded = true,
            )
        }
        return out
    }

    // ------------------------------------------------------------------ 公共工具

    private fun executeText(request: Request): String? {
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code()}")
            return resp.body()?.string()
        }
    }

    private fun encode(value: String): String = Uri.encode(value)

    private fun String.toHttps(): String =
        if (startsWith("http://")) "https://" + substring(7) else this

    private fun cleanText(raw: String): String =
        cleanHtml(raw).removePrefix("\uFEFF").trim()

    private fun cleanHtml(raw: String): String = raw
        .replace("&apos;", "'")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .replace(Regex("<[^>]+>"), "")

    private fun joinNames(array: JSONArray?, key: String): String {
        if (array == null) return ""
        val names = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val name = array.optJSONObject(i)?.optString(key, "").orEmpty().trim()
            if (name.isNotEmpty()) names += name
        }
        return names.joinToString(" / ")
    }

    private fun parseMbArtists(credits: JSONArray?): String {
        if (credits == null) return ""
        val sb = StringBuilder()
        for (i in 0 until credits.length()) {
            val item = credits.optJSONObject(i) ?: continue
            val name = item.optString("name", "").trim()
                .ifBlank { item.optJSONObject("artist")?.optString("name", "").orEmpty().trim() }
            if (name.isEmpty()) continue
            sb.append(name)
            sb.append(item.optString("joinphrase", ""))
        }
        return sb.toString().trim()
    }

    private fun formatEpochDate(epochMs: Long): Pair<String, String> {
        if (epochMs <= 0L) return "" to ""
        return runCatching {
            val date = Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).toLocalDate()
            date.year.toString() to DATE_FORMATTER.format(date)
        }.getOrDefault("" to "")
    }

    private fun parseCreditsFromLrc(lrc: String): Pair<String, String> {
        var composer = ""
        var lyricist = ""
        for (line in lrc.lineSequence()) {
            val match = CREDIT_LINE_REGEX.matchEntire(line.trim()) ?: continue
            val label = match.groupValues[1].lowercase(Locale.ROOT)
            val value = match.groupValues[2].trim()
            if (label.startsWith("作曲") || label == "曲" || label == "composer") {
                if (composer.isBlank()) composer = value
            } else if (label.startsWith("作词") || label == "词" || label == "填词" ||
                label == "lyricist" || label == "lyrics"
            ) {
                if (lyricist.isBlank()) lyricist = value
            }
        }
        return composer to lyricist
    }
}
