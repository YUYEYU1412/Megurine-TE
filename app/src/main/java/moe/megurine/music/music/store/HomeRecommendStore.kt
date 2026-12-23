package moe.megurine.music.music.store
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.Song
import org.json.JSONArray

object HomeRecommendStore {
    private const val CACHE_FILE = "home_recommend_cache.json"

    /** 艺人推荐随机种子：App 进程启动时生成一次，切页/回首页都不变。 */
    val artistRecommendSeed: Long = kotlin.random.Random.nextLong()

    /** 猜你想听离线随机种子：冷启动阶段稳定，只有主动下拉刷新时才换种子。 */
    @Volatile private var recommendSeedValue: Long = kotlin.random.Random.nextLong()
    val recommendSeed: Long get() = recommendSeedValue
    fun bumpRecommendSeed() {
        recommendSeedValue = kotlin.random.Random.nextLong()
    }

    private val lock = Any()
    private var loaded = false
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs

    fun load() {
        synchronized(lock) {
            if (loaded) return
            loaded = true
            runCatching {
                val file = cacheFile()
                if (file.isFile) {
                    val arr = JSONArray(file.readText())
                    _songs.value = (0 until arr.length()).mapNotNull { index ->
                        arr.optJSONObject(index)?.let { songFromJson(it) }
                    }
                }
            }.let {}
        }
    }

    fun update(songs: List<Song>) {
        synchronized(lock) {
            loaded = true
            _songs.value = songs
            runCatching {
                val arr = JSONArray()
                songs.forEach { arr.put(it.toJson()) }
                val file = cacheFile()
                val temp = File(file.parentFile, "${file.name}.tmp")
                temp.writeText(arr.toString())
                if (!temp.renameTo(file)) {
                    file.delete()
                    temp.renameTo(file)
                }
            }.let {}
        }
    }

    fun clear() {
        synchronized(lock) {
            loaded = true
            _songs.value = emptyList()
            runCatching { cacheFile().delete() }.let {}
        }
    }

    private fun cacheFile(): File = File(MegurineApp.instance.filesDir, CACHE_FILE)
}
