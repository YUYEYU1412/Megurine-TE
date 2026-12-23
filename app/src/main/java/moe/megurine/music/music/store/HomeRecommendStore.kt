package moe.megurine.music.music.store

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import moe.megurine.music.music.Song
import kotlin.random.Random

object HomeRecommendStore {
    /** 艺人推荐随机种子：App 进程启动时生成一次，切页/回首页都不变。 */
    val artistRecommendSeed: Long = Random.nextLong()

    /** 猜你想听离线随机种子：进程启动时生成一次，仅手动下拉刷新时换种子。 */
    @Volatile private var recommendSeedValue: Long = Random.nextLong()
    val recommendSeed: Long get() = recommendSeedValue
    fun bumpRecommendSeed() {
        recommendSeedValue = Random.nextLong()
    }

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs

    /**
     * 进程内已锁定的猜你想听批次（普通变量，不在组合期写 Compose State）：
     * 每次冷启动（新进程）为空，首帧有候选池时立刻随机生成并锁定，
     * 同一次启动内切页/回首页/曲库分批加载都不会二次换批。
     */
    private var processBatch: List<Song> = emptyList()

    /** 兼容旧调用点；进程级内存态在启动时天然为空，无需读磁盘缓存。 */
    fun load() = Unit

    /** 组合期可安全调用：首帧有候选池即生成并锁定，之后同进程内始终返回同一批。 */
    fun ensureProcessBatch(pool: List<Song>): List<Song> = synchronized(this) {
        if (processBatch.isNotEmpty()) return processBatch
        if (pool.isEmpty()) return emptyList()
        val batch = pool.shuffled(Random(recommendSeed)).take(10)
        processBatch = batch
        batch
    }

    /** 手动下拉刷新：换种子并更新批次，同时通过 StateFlow 通知 UI。 */
    fun refreshWith(pool: List<Song>): List<Song> = synchronized(this) {
        bumpRecommendSeed()
        val batch = pool.shuffled(Random(recommendSeed)).take(10)
        processBatch = batch
        _songs.value = batch
        batch
    }

    /** 在线模式直接写入快照。 */
    fun update(songs: List<Song>) = synchronized(this) {
        processBatch = songs
        _songs.value = songs
    }

    fun clear() = synchronized(this) {
        processBatch = emptyList()
        _songs.value = emptyList()
    }
}
