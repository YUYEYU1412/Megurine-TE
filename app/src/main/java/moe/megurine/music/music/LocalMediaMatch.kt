package moe.megurine.music.music

import moe.megurine.music.music.api.CoverResolver
import moe.megurine.music.music.api.SongText
import moe.megurine.music.music.store.CoverSize

/**
 * 本地媒体库与详情页之间的文本匹配与兜底汇总。
 * 仅处理 LocalLibrary.songs 中的本地歌曲，不发起网络请求。
 */
internal object LocalMediaMatch {
    private val UNKNOWN_ARTIST_FOLDS = setOf(
        SongText.fold("未知"),
        SongText.fold("未知艺术家"),
        SongText.fold("unknown"),
        SongText.fold("unknown artist"),
        SongText.fold("various artists"),
    )

    private val UNKNOWN_ALBUM_FOLDS = setOf(
        SongText.fold("未知"),
        SongText.fold("未知专辑"),
        SongText.fold("unknown"),
        SongText.fold("unknown album"),
    )

    // 歌手名 -> 归一化 token 的缓存。splitArtists 会走 ICU 正则（首次编译/匹配很贵），
    // 而首页/详情页会在每次重组时对同一批歌手名反复校验缓存，这里必须记忆化。
    private val artistTokenCache = java.util.concurrent.ConcurrentHashMap<String, List<String>>()

    private fun artistTokens(raw: String): List<String> {
        artistTokenCache[raw]?.let { return it }
        val decoded = SongText.decode(raw).trim()
        if (decoded.isEmpty()) return emptyList()
        val parts = SongText.splitArtists(decoded).ifEmpty { listOf(decoded) }
        val tokens = parts
            .map { SongText.fold(it) }
            .filter { it.isNotEmpty() && it !in UNKNOWN_ARTIST_FOLDS }
            .distinct()
        val result = if (tokens.isNotEmpty()) {
            tokens
        } else {
            val whole = SongText.fold(decoded)
            if (whole.isNotEmpty() && whole !in UNKNOWN_ARTIST_FOLDS) listOf(whole) else emptyList()
        }
        if (artistTokenCache.size > 2048) artistTokenCache.clear()
        artistTokenCache[raw] = result
        return result
    }

    private fun songArtistTokens(song: Song): List<String> {
        val tokens = song.artists
            .flatMap { artistTokens(it) }
            .distinct()
        if (tokens.isNotEmpty()) return tokens
        return artistTokens(song.artistText)
    }

    private fun isUnknownAlbum(raw: String): Boolean {
        val trimmed = SongText.decode(raw).trim()
        if (trimmed.isEmpty()) return true
        val folded = SongText.fold(trimmed)
        return folded.isEmpty() || folded in UNKNOWN_ALBUM_FOLDS
    }

    private fun strictArtistMatch(song: Song, target: List<String>): Boolean {
        val own = songArtistTokens(song)
        if (own.isEmpty()) return false
        return own.any { it in target }
    }

    private fun looseArtistMatch(song: Song, target: List<String>): Boolean {
        val own = songArtistTokens(song)
        if (own.isEmpty()) return false
        return own.any { o ->
            target.any { t ->
                o.length >= 2 && t.length >= 2 && (o.contains(t) || t.contains(o))
            }
        }
    }

    fun songsForArtist(songs: List<Song>, artistName: String): List<Song> {
        val target = artistTokens(artistName)
        if (target.isEmpty()) return emptyList()
        val strict = songs.filter { strictArtistMatch(it, target) }
        if (strict.isNotEmpty()) return strict
        return songs.filter { looseArtistMatch(it, target) }
    }

    /**
     * 按「歌名 + 歌手」在本地曲库里找一首歌，供导入歌单时「本地优先」使用。
     * 歌名严格匹配（`sameTitle`），歌手先严格后宽松；歌手缺失时退回首个同名歌。
     * 只查本地库，不发起网络请求。
     */
    fun findLocalSong(songs: List<Song>, name: String, artist: String): Song? {
        val targetName = SongText.decode(name).trim()
        if (targetName.isBlank()) return null
        val nameMatched = songs.filter { SongText.sameTitle(it.name, targetName) }
        if (nameMatched.isEmpty()) return null
        val target = artistTokens(artist)
        if (target.isEmpty()) return nameMatched.firstOrNull()
        val strict = nameMatched.filter { strictArtistMatch(it, target) }
        if (strict.isNotEmpty()) return strict.firstOrNull()
        val loose = nameMatched.filter { looseArtistMatch(it, target) }
        return loose.firstOrNull() ?: nameMatched.firstOrNull()
    }

    /**
     * 验证联网元数据是否可信：本地曲库里至少有一首歌的「歌名 + 歌手名」与联网歌曲对得上。
     * 歌名用 `sameTitle`（折叠后完全相同），歌手用 `shareArtist`（至少一个歌手交集）。
     * 返回命中的「歌名|歌手」验证 key 列表（折叠后），供缓存记录；列表为空代表验证失败。
     */
    fun verifyByLocalSongs(
        localSongs: List<Song>,
        onlineSongs: List<Song>,
    ): List<String> {
        if (localSongs.isEmpty() || onlineSongs.isEmpty()) return emptyList()
        val keys = LinkedHashSet<String>()
        for (online in onlineSongs) {
            val onlineName = SongText.decode(online.name).trim()
            if (onlineName.isBlank()) continue
            val onlineArtists = songArtistTokens(online)
            for (local in localSongs) {
                if (!SongText.sameTitle(local.name, onlineName)) continue
                val localArtists = songArtistTokens(local)
                // 双方歌手都明确时必须交集；任一方缺失时以歌名相同为准。
                val artistOk = onlineArtists.isEmpty() || localArtists.isEmpty() ||
                    localArtists.any { it in onlineArtists }
                if (!artistOk) continue
                keys += SongText.fold(local.name) + "|" + localArtists.sorted().joinToString(",")
                break
            }
        }
        return keys.toList()
    }

    /**
     * 专辑级元数据验证：本地专辑名 + 歌手名与联网专辑对得上即可采信封面/介绍/日期。
     * 专辑百科/简介是专辑级信息，本地曲库的曲目名常与在线版本不同（如本地中文名 vs 在线原文名），
     * 用单曲歌名验证会误杀。这里改为「专辑名相同 + 歌手名有交集」的严格匹配，
     * 生成的 key 仍取本地专辑歌曲的「歌名|歌手」，保证 [cacheStillValid] 兼容。
     * 返回空列表代表验证失败。
     */
    fun verifyAlbumMetadata(
        localAlbumSongs: List<Song>,
        localAlbumName: String,
        localArtistName: String,
        onlineAlbumName: String,
        onlineArtistName: String,
    ): List<String> {
        if (localAlbumSongs.isEmpty()) return emptyList()
        val localFold = SongText.fold(localAlbumName)
        val onlineFold = SongText.fold(onlineAlbumName)
        val albumOk = localFold.isNotEmpty() && onlineFold.isNotEmpty() &&
            (localFold == onlineFold || localFold.contains(onlineFold) || onlineFold.contains(localFold))
        if (!albumOk) return emptyList()
        val localArtists = artistTokens(localArtistName)
        val onlineArtists = artistTokens(onlineArtistName)
        // 双方都明确时必须交集；任一方缺失时以专辑名相同为准。
        val artistOk = localArtists.isEmpty() || onlineArtists.isEmpty() ||
            localArtists.any { it in onlineArtists }
        if (!artistOk) return emptyList()
        return localAlbumSongs.take(3).map { song ->
            SongText.fold(song.name) + "|" + songArtistTokens(song).sorted().joinToString(",")
        }
    }

    /**
     * 缓存是否仍有效：本地曲库里仍有任意一首歌命中缓存记录过的验证 key。
     * 本地曲库变化（删歌/换歌）导致所有 key 都不存在时，缓存失效、需重新联网验证。
     */
    // 本地曲库 key 集合按列表实例缓存：一次扫描的结果可被多个艺人/多次重组复用。
    @Volatile
    private var cachedLocalKeysSongs: List<Song>? = null
    @Volatile
    private var cachedLocalKeys: Set<String> = emptySet()

    @Synchronized
    private fun localKeysOf(localSongs: List<Song>): Set<String> {
        val cachedRef = cachedLocalKeysSongs
        if (cachedRef === localSongs) return cachedLocalKeys
        val keys = HashSet<String>(localSongs.size * 2)
        for (song in localSongs) {
            keys += SongText.fold(song.name) + "|" + songArtistTokens(song).sorted().joinToString(",")
        }
        cachedLocalKeysSongs = localSongs
        cachedLocalKeys = keys
        return keys
    }

    fun cacheStillValid(localSongs: List<Song>, verifiedSongKeys: List<String>): Boolean {
        if (verifiedSongKeys.isEmpty()) return false
        if (localSongs.isEmpty()) return false
        val localKeys = localKeysOf(localSongs)
        return verifiedSongKeys.any { it in localKeys }
    }

    fun songsForAlbum(songs: List<Song>, albumName: String, artistName: String): List<Song> {
        val targetRaw = SongText.decode(albumName).trim()
        if (isUnknownAlbum(targetRaw)) return emptyList()
        val albumFold = SongText.fold(targetRaw)
        if (albumFold.isEmpty()) return emptyList()

        val strictAlbum = songs.filter {
            !isUnknownAlbum(it.album) && SongText.sameTitle(it.album, targetRaw)
        }
        val matched = if (strictAlbum.isNotEmpty()) {
            strictAlbum
        } else {
            songs.filter { song ->
                if (isUnknownAlbum(song.album)) return@filter false
                val folded = SongText.fold(song.album)
                folded.length >= 2 && albumFold.length >= 2 &&
                    (folded.contains(albumFold) || albumFold.contains(folded))
            }
        }
        if (matched.isEmpty()) return emptyList()
        if (artistName.isBlank()) return matched
        val target = artistTokens(artistName)
        if (target.isEmpty()) return matched
        val strictArtist = matched.filter { strictArtistMatch(it, target) }
        if (strictArtist.isNotEmpty()) return strictArtist
        val looseArtist = matched.filter { looseArtistMatch(it, target) }
        return looseArtist.ifEmpty { matched }
    }

    private fun resolveSongCover(song: Song, size: Int): String =
        CoverResolver.forSong(song, size).ifBlank { song.cover }

    fun albumCover(songs: List<Song>): String =
        songs.firstOrNull { it.cover.isNotBlank() }
            ?.let { resolveSongCover(it, CoverResolver.DETAIL) }
            .orEmpty()
}
