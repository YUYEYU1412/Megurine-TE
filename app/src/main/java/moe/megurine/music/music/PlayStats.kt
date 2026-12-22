package moe.megurine.music.music

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/**
 * 软件内播放统计：只统计本应用内实际发生的播放，不读在线平台的播放量。
 * 每首歌按 song.id 记录播放次数与累计时长（次数 × 歌曲时长）。
 */
object PlayStats {
    data class Stat(val count: Int, val totalMs: Long)

    private const val PREFS = "play_stats_prefs"
    private const val KEY_STATS = "stats"

    private val _state = MutableStateFlow<Map<String, Stat>>(emptyMap())
    val state: StateFlow<Map<String, Stat>> = _state

    private lateinit var prefs: android.content.SharedPreferences

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val root = runCatching { JSONObject(prefs.getString(KEY_STATS, "{}").orEmpty()) }.getOrNull()
            ?: JSONObject()
        val loaded = HashMap<String, Stat>()
        root.keys().forEach { id ->
            val obj = root.optJSONObject(id) ?: return@forEach
            val count = obj.optInt("count", 0)
            val ms = obj.optLong("ms", 0L)
            if (count > 0) loaded[id] = Stat(count, ms)
        }
        _state.value = loaded
    }

    /** 播放一首歌时调用一次。 */
    fun record(song: Song) {
        if (!::prefs.isInitialized || song.id.isBlank()) return
        val current = _state.value.toMutableMap()
        val old = current[song.id]
        current[song.id] = Stat(
            count = (old?.count ?: 0) + 1,
            totalMs = (old?.totalMs ?: 0L) + song.durationMs.coerceAtLeast(0L),
        )
        _state.value = current
        save(current)
    }

    fun clear() {
        if (!::prefs.isInitialized) return
        _state.value = emptyMap()
        prefs.edit().remove(KEY_STATS).apply()
    }

    private fun save(map: Map<String, Stat>) {
        val root = JSONObject()
        map.forEach { (id, stat) ->
            root.put(id, JSONObject().put("count", stat.count).put("ms", stat.totalMs))
        }
        prefs.edit().putString(KEY_STATS, root.toString()).apply()
    }
}
