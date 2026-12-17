package moe.megurine.music.music

import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import moe.megurine.music.HyperApp
import org.json.JSONArray

object HomeRecommendStore {
    private const val CACHE_FILE = "home_recommend_cache.json"

    private val lock = Any()
    private var loaded = false
    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs

    fun load() {
        synchronized(lock) {
            if (loaded) return
            loaded = true
            val _ = runCatching {
                val file = cacheFile()
                if (file.isFile) {
                    val arr = JSONArray(file.readText())
                    _songs.value = (0 until arr.length()).mapNotNull { index ->
                        arr.optJSONObject(index)?.let { songFromJson(it) }
                    }
                }
            }
        }
    }

    fun update(songs: List<Song>) {
        synchronized(lock) {
            loaded = true
            _songs.value = songs
            val _ = runCatching {
                val arr = JSONArray()
                songs.forEach { arr.put(it.toJson()) }
                val file = cacheFile()
                val temp = File(file.parentFile, "${file.name}.tmp")
                temp.writeText(arr.toString())
                if (!temp.renameTo(file)) {
                    file.delete()
                    temp.renameTo(file)
                }
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            loaded = true
            _songs.value = emptyList()
            val _ = runCatching { cacheFile().delete() }
        }
    }

    private fun cacheFile(): File = File(HyperApp.instance.filesDir, CACHE_FILE)
}
