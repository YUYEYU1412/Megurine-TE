package moe.megurine.music.music.store

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.Song
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

object HomeRecommendStore {
    private const val ONLINE_POOL_FILE = "home_online_recommend_pool.json"
    private const val ONLINE_POOL_LIMIT = 48
    private const val BATCH_SIZE = 10
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** 艺人推荐随机种子：App 进程启动时生成一次，切页/回首页都不变。 */
    val artistRecommendSeed: Long = Random.nextLong()

    /** 猜你想听离线随机种子：进程启动时生成一次，仅手动下拉刷新时换种子。 */
    @Volatile private var recommendSeedValue: Long = Random.nextLong()
    val recommendSeed: Long get() = recommendSeedValue
    fun bumpRecommendSeed() {
        recommendSeedValue = Random.nextLong()
    }

    /**
     * 在线推荐与离线推荐分开存放，避免切换在线开关时短暂混用另一模式的批次。
     * onlineSongs 只放纯在线歌曲批次；为空表示在线池尚未就绪，由首页用本地兜底。
     */
    private val _onlineSongs = MutableStateFlow<List<Song>>(emptyList())
    val onlineSongs: StateFlow<List<Song>> = _onlineSongs

    private val _offlineSongs = MutableStateFlow<List<Song>>(emptyList())
    val offlineSongs: StateFlow<List<Song>> = _offlineSongs

    /**
     * 纯在线歌曲候选池（不含本地歌曲），持久化在 filesDir：
     * 上次联网拿到的在线歌曲可供下次冷启动首帧直接抽样，既保证一进 App 就有「猜你想听」，
     * 又保证在线模式下展示的是在线歌曲，且每次冷启动按进程种子抽一批新的。
     */
    @Volatile private var onlinePool: List<Song> = emptyList()

    /** 进程内在线预热是否已触发，避免切页/曲库分批加载重复联网。 */
    @Volatile private var onlinePreheatTriggered: Boolean = false

    /**
     * 进程内已锁定的猜你想听批次（普通变量，不在组合期写 Compose State）：
     * 每次冷启动（新进程）为空，首帧有候选池时立刻随机生成并锁定，
     * 同一次启动内切页/回首页/曲库分批加载都不会二次换批。
     */
    private var processBatch: List<Song> = emptyList()

    /** 在线模式进程级批次：仅在纯在线候选池可用时锁定，避免与离线批次串用。 */
    private var onlineProcessBatch: List<Song> = emptyList()

    private fun poolFileOrNull(): File? =
        runCatching { MegurineApp.instance.filesDir }.getOrNull()?.let { File(it, ONLINE_POOL_FILE) }

    /** 启动时同步读取上次保存的在线候选池，保证在线模式首帧即显示在线歌曲。 */
    fun load() = synchronized(this) {
        val file = poolFileOrNull() ?: return@synchronized
        if (!file.isFile) return@synchronized
        val songs = runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                .mapNotNull { runCatching { songFromJson(it) }.getOrNull() }
                .filter { !it.isLocal && !it.isRadio && it.id.isNotBlank() }
                .distinctBy { it.id }
                .take(ONLINE_POOL_LIMIT)
        }.getOrDefault(emptyList())
        if (songs.isNotEmpty()) onlinePool = songs
    }

    private fun persistPool(songs: List<Song>) {
        ioScope.launch {
            runCatching {
                val arr = JSONArray()
                songs.forEach { arr.put(it.toJson()) }
                val file = poolFileOrNull() ?: return@launch
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(arr.toString(), Charsets.UTF_8)
                if (!tmp.renameTo(file)) {
                    file.delete()
                    if (!tmp.renameTo(file)) tmp.delete()
                }
            }.let {}
        }
    }

    /** 组合期可安全调用：首帧有候选池即生成并锁定，之后同进程内始终返回同一批。 */
    fun ensureProcessBatch(pool: List<Song>): List<Song> = synchronized(this) {
        if (processBatch.isNotEmpty()) return processBatch
        if (pool.isEmpty()) return emptyList()
        val batch = pool.shuffled(Random(recommendSeed)).take(BATCH_SIZE)
        processBatch = batch
        batch
    }

    /** 手动下拉刷新离线推荐：换种子并更新离线批次，同时通过 StateFlow 通知 UI。 */
    fun refreshWith(pool: List<Song>): List<Song> = synchronized(this) {
        bumpRecommendSeed()
        val batch = pool.shuffled(Random(recommendSeed)).take(BATCH_SIZE)
        processBatch = batch
        _offlineSongs.value = batch
        batch
    }

    /** 组合期可安全调用：在线模式只从纯在线候选池抽样并锁定。 */
    fun ensureOnlineBatch(): List<Song> = synchronized(this) {
        if (onlineProcessBatch.isNotEmpty()) return onlineProcessBatch
        if (onlinePool.isEmpty()) return emptyList()
        val batch = onlinePool.shuffled(Random(recommendSeed)).take(BATCH_SIZE)
        onlineProcessBatch = batch
        batch
    }

    /** 进程内只触发一次在线推荐预热；返回 true 表示本次调用负责预热。 */
    fun tryBeginOnlinePreheat(): Boolean = synchronized(this) {
        if (onlinePreheatTriggered) return false
        onlinePreheatTriggered = true
        true
    }

    /** 预热失败时允许下次进入首页重试。 */
    fun resetOnlinePreheat() = synchronized(this) {
        onlinePreheatTriggered = false
    }

    /** 在线后台预热写入候选池并持久化；若当前还是本地兜底，立刻替换为在线批次。 */
    fun warmOnlinePool(songs: List<Song>) = synchronized(this) {
        val online = songs.filter { !it.isLocal && !it.isRadio && it.id.isNotBlank() }
            .distinctBy { it.id }
            .take(ONLINE_POOL_LIMIT)
        if (online.isEmpty()) return@synchronized
        onlinePool = online
        if (onlineProcessBatch.isEmpty() && _onlineSongs.value.isEmpty()) {
            val batch = online.shuffled(Random(recommendSeed)).take(BATCH_SIZE)
            onlineProcessBatch = batch
            _onlineSongs.value = batch
        }
        persistPool(online)
    }

    /** 在线模式写入纯在线歌曲并立即换一批；不影响离线已锁定的批次。 */
    fun update(songs: List<Song>): List<Song> = synchronized(this) {
        bumpRecommendSeed()
        val online = songs.filter { !it.isLocal && !it.isRadio && it.id.isNotBlank() }
            .distinctBy { it.id }
            .take(ONLINE_POOL_LIMIT)
        if (online.isEmpty()) return@synchronized emptyList()
        onlinePool = online
        val batch = online.take(BATCH_SIZE)
        onlineProcessBatch = batch
        _onlineSongs.value = batch
        persistPool(online)
        batch
    }

    fun clear() = synchronized(this) {
        processBatch = emptyList()
        onlineProcessBatch = emptyList()
        _onlineSongs.value = emptyList()
        _offlineSongs.value = emptyList()
        onlinePool = emptyList()
        onlinePreheatTriggered = false
        runCatching { poolFileOrNull()?.delete() }.let {}
    }
}
