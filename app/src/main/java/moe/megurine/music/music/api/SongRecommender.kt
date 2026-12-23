package moe.megurine.music.music.api
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.Song
import moe.megurine.music.music.plugin.MusicFreePlatforms
import moe.megurine.music.music.plugin.MusicFreePlugin
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime

internal object SongRecommender {
    private const val SEED_LIMIT = 12
    private const val KEYWORD_LIMIT = 6
    private const val ARTIST_RESULT_LIMIT = 8
    private const val ALBUM_RESULT_LIMIT = 8
    private const val GENRE_RESULT_LIMIT = 10
    private const val RESULT_LIMIT = 24

    private val GenreKeywords = listOf(
        "华语",
        "粤语",
        "欧美",
        "日语",
        "韩语",
        "流行",
        "ACG",
        "网络",
        "影视",
        "民谣",
        "电音",
        "摇滚",
        "说唱",
        "校园",
        "金属",
        "后摇",
        "R&B",
        "古风",
        "轻音乐",
        "爵士",
        "古典",
    )

    private data class Keyword(
        val query: String,
        val raw: String,
        val limit: Int,
    )

    private fun inferGenre(seeds: List<Song>): String? {
        val text = seeds.joinToString(" ") { song ->
            "${song.name} ${song.album} ${song.artists.joinToString(" ")}"
        }
        return GenreKeywords.firstOrNull { text.contains(it, ignoreCase = true) }
    }

    private suspend fun searchFor(
        plugins: List<MusicFreePlugin>,
        keyword: Keyword,
    ): List<Song> {
        for (plugin in plugins) {
            val platform = MusicFreePlatforms.normalize(plugin.name)
            
            
            val query = if (platform == MusicFreePlatforms.KUWO) keyword.raw else keyword.query
            val songs = runCatching { SourceApi.songs(plugin, query, 1) }.getOrDefault(emptyList())
            if (songs.isNotEmpty()) return songs
        }
        return emptyList()
    }

    suspend fun recommend(
        seeds: List<Song>,
        followed: List<FollowedArtist>,
        preferences: List<String>,
        preferenceEnabled: Boolean,
    ): List<Song> = withContext(Dispatchers.IO) {
        if (seeds.isEmpty() && followed.isEmpty()) return@withContext emptyList()
        val plugins = MusicFreePluginStore.enabledPlugins()
        if (plugins.isEmpty()) return@withContext emptyList()
        MusicFreeRuntime.prepare()

        val keywords = LinkedHashMap<String, Keyword>()
        fun addKeyword(query: String, limit: Int, raw: String = query) {
            keywords.putIfAbsent(query, Keyword(query = query, raw = raw, limit = limit))
        }

        followed.asReversed().forEach { artist ->
            if (keywords.size >= KEYWORD_LIMIT) return@forEach
            val name = artist.name.trim()
            if (name.isNotBlank()) addKeyword(name, ARTIST_RESULT_LIMIT)
        }
        seeds.take(SEED_LIMIT).forEach { song ->
            if (keywords.size >= KEYWORD_LIMIT) return@forEach
            song.artists.firstOrNull { it.isNotBlank() && it != "未知艺术家" }?.let { name ->
                addKeyword(name.trim(), ARTIST_RESULT_LIMIT)
            }
        }
        seeds.take(SEED_LIMIT).forEach { song ->
            if (keywords.size >= KEYWORD_LIMIT) return@forEach
            if (song.album.isNotBlank() && song.album != "未知专辑") {
                addKeyword(song.album.trim(), ALBUM_RESULT_LIMIT)
            }
        }
        if (preferenceEnabled && preferences.isNotEmpty()) {
            preferences.take(2).forEach { keyword ->
                if (keyword.isNotBlank()) {
                    addKeyword("$keyword 歌曲", GENRE_RESULT_LIMIT, raw = keyword)
                }
            }
        } else {
            inferGenre(seeds.take(SEED_LIMIT))?.let { keyword ->
                addKeyword("$keyword 歌曲", GENRE_RESULT_LIMIT, raw = keyword)
            }
        }

        // 只排除在线种子的 id；本地 MediaStore 数字 id 可能与在线平台 id 撞号，不能据此过滤在线歌曲。
        val seedOnlineIds = seeds.filterNot { it.isLocal }.map { it.id }.toHashSet()
        val result = LinkedHashMap<String, Song>()
        suspend fun collect(keyword: Keyword) {
            searchFor(plugins, keyword).take(keyword.limit).forEach { song ->
                if (song.id.isNotBlank() && song.id !in seedOnlineIds && !song.isRadio) {
                    result.putIfAbsent(song.id, song)
                }
            }
        }
        for (keyword in keywords.values) collect(keyword)
        // 种子关键词全都搜不到时，用偏好或常见曲风兜底，确保在线模式能拿到在线歌曲。
        if (result.isEmpty()) {
            val fallbackWords = if (preferenceEnabled && preferences.isNotEmpty()) {
                preferences.take(3)
            } else {
                listOf("流行", "华语", "日语")
            }
            fallbackWords.forEach { word ->
                if (result.size >= 12) return@forEach
                collect(Keyword(query = "$word 歌曲", raw = word, limit = GENRE_RESULT_LIMIT))
            }
        }
        result.values.shuffled().take(RESULT_LIMIT)
    }
}
