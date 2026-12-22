package moe.megurine.music.music.lyrics
import androidx.compose.runtime.mutableIntStateOf
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.SourceApi
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.plugin.MusicFreeRuntime
import moe.megurine.music.music.store.AppCache
import moe.megurine.music.music.store.LruCacheMap
import org.json.JSONObject

internal object StreamLyricStore {
private val lyricCache = LruCacheMap<String, LyricResult>(64)
private val lyricTags = LruCacheMap<String, String>(64)
private val lyricOverrides = ConcurrentHashMap<String, LyricResult>()
private val lyricOverrideScanned = ConcurrentHashMap.newKeySet<String>()
private val overrideRevision = mutableIntStateOf(0)

private fun currentOverride(song: Song): LyricResult? {
    val revision = overrideRevision.intValue
    return if (revision >= 0) lyricOverrides[lyricOverrideKey(song)] else null
}

fun lyricTag(song: Song): String {
    val base = if (song.isLocal || song.isCloud || song.isRadio) {
        song.lyricId.ifBlank { song.id }
    } else {
        val plugin = StreamApi.streamPluginId(song).orEmpty()
        val item = song.lyricId.ifBlank { song.id }
        if (plugin.isBlank()) item else "$plugin@$item"
    }
    val override = currentOverride(song) ?: return base
    return base + "@lyrico" + override.lyric.hashCode()
}

fun cachedLyric(song: Song): LyricResult? = lyricOverrideOf(song) ?: lyricCache[lyricTag(song)]

fun hasLyricOverride(song: Song): Boolean = song.id.isNotBlank() && lyricOverrideOf(song) != null

fun clearLyricOverride(song: Song) {
    if (song.id.isBlank()) return
    val key = lyricOverrideKey(song)
    lyricOverrides.remove(key)
    lyricOverrideScanned.remove(key)
    runCatching { lyricOverrideFile(song).delete() }.let {}
    overrideRevision.intValue++
}

fun setLyricOverride(song: Song, result: LyricResult) {
    if (song.id.isBlank() || result.lyric.isBlank()) return
    val key = lyricOverrideKey(song)
    lyricOverrides[key] = result
    lyricOverrideScanned.add(key)
    overrideRevision.intValue++
    runCatching {
        val payload = JSONObject()
            .put("lyric", result.lyric)
            .put("translation", result.translation)
            .put("roman", result.roman)
        val file = lyricOverrideFile(song)
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeText(payload.toString())
        if (!temp.renameTo(file)) {
            file.delete()
            temp.renameTo(file)
        }
    }.let {}
}

private fun lyricOverrideKey(song: Song): String = song.source + "@" + song.id

private fun lyricOverrideDir(): File =
    File(MegurineApp.instance.filesDir, "lyric_override").apply { if (!exists()) mkdirs() }

private fun lyricOverrideFile(song: Song): File {
    val digest = MessageDigest.getInstance("MD5").digest(lyricOverrideKey(song).toByteArray())
    val name = buildString {
        digest.forEach { byte -> append(((byte.toInt() and 0xff) + 0x100).toString(16).substring(1)) }
    }
    return File(lyricOverrideDir(), name)
}

private fun lyricOverrideOf(song: Song): LyricResult? {
    if (song.id.isBlank()) return null
    val key = lyricOverrideKey(song)
    lyricOverrides[key]?.let { return it }
    if (!lyricOverrideScanned.add(key)) return null
    val file = lyricOverrideFile(song)
    if (!file.isFile) return null
    val payload = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return null
    val lyric = payload.optString("lyric")
    if (lyric.isBlank()) return null
    val result = LyricResult(lyric, payload.optString("translation"), payload.optString("roman"))
    lyricOverrides[key] = result
    return result
}

fun dropLyricCache(songId: String) {
    if (songId.isBlank()) return
    lyricTags.remove(songId)?.let { lyricCache.remove(it) }
}

fun cacheLyric(song: Song, result: LyricResult) = putLyricMemory(song, result)

suspend fun fullLyric(song: Song): LyricResult? = withContext(Dispatchers.IO) {
    if (song.isLocal || song.isCloud || song.isRadio) return@withContext null
    cachedLyric(song)?.let { return@withContext it }
    readLyricDisk(song)?.let {
        putLyricMemory(song, it)
        return@withContext it
    }
    val pluginId = StreamApi.streamPluginId(song) ?: MusicFreeRuntime.parseSource(song.source)?.second
        ?: return@withContext null
    val target = SourceApi.enabled(pluginId) ?: return@withContext null
    val item = SourceApi.itemFor(StreamApi.streamItemIds[song.id] ?: song.id, target, song.name, song.artistText)
    val fetched = SourceApi.lyric(target, item) ?: return@withContext null
    putLyricMemory(song, fetched)
    writeLyricDisk(song, fetched)
    fetched
}

private fun putLyricMemory(song: Song, result: LyricResult) {
    lyricCache[lyricTag(song)] = result
    lyricTags[song.id] = lyricTag(song)
}

private fun lyricDiskDir(): File =
    File(MegurineApp.instance.cacheDir, AppCache.LYRIC_DIR).apply { if (!exists()) mkdirs() }

private fun lyricDiskFile(song: Song): File {
    val key = song.source + "@" + lyricTag(song)
    val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray())
    val name = buildString {
        digest.forEach { b -> append(((b.toInt() and 0xff) + 0x100).toString(16).substring(1)) }
    }
    return File(lyricDiskDir(), name)
}

private fun readLyricDisk(song: Song): LyricResult? {
    val file = lyricDiskFile(song)
    if (!file.isFile || file.length() <= 0L) return null
    val obj = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return null
    val lyric = obj.optString("lyric")
    if (lyric.isBlank()) return null
    runCatching { file.setLastModified(System.currentTimeMillis()) }.let {}
    return LyricResult(lyric, obj.optString("translation"), obj.optString("roman"))
}

private fun writeLyricDisk(song: Song, result: LyricResult) {
    runCatching {
        val obj = JSONObject()
            .put("lyric", result.lyric)
            .put("translation", result.translation)
            .put("roman", result.roman)
        lyricDiskFile(song).writeText(obj.toString())
    }.let {}
}

fun clearLyricCache() {
    lyricCache.clear()
    lyricTags.clear()
    runCatching { AppCache.deleteDir(lyricDiskDir()) }.let {}
}

fun clearLyricOverrides() {
    lyricOverrides.clear()
    lyricOverrideScanned.clear()
    overrideRevision.intValue++
    runCatching { AppCache.deleteDir(lyricOverrideDir()) }.let {}
}

fun lyricOverrideBytes(): Long {
    val dir = File(MegurineApp.instance.filesDir, "lyric_override")
    if (!dir.isDirectory) return 0L
    return runCatching { dir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L }
        .getOrDefault(0L)
}
}
