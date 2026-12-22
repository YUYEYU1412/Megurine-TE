package moe.megurine.music.music.store
import android.content.Context
import java.io.File
import moe.megurine.music.music.api.ListenMoeController
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.api.WebDavApi
import moe.megurine.music.music.playback.ArtworkProvider
import moe.megurine.music.music.playback.MediaCache
import org.json.JSONObject

object AppCache {
    private const val PREFS = "cache_prefs"
    private const val KEY_MAX_CACHE_MB = "max_cache_mb"
    private const val KEY_MAX_HISTORY_COUNT = "max_history_count"

    const val DEFAULT_MAX_CACHE_MB = 512
    const val DEFAULT_MAX_HISTORY_COUNT = 200

    val MAX_CACHE_OPTIONS_MB = listOf(256, 512, 1024, 2048, 4096)
    val MAX_HISTORY_OPTIONS = listOf(100, 200, 500, 1000, 2000)

    fun maxCacheMb(context: Context): Int {
        val stored = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_MAX_CACHE_MB, DEFAULT_MAX_CACHE_MB)
        return if (stored in MAX_CACHE_OPTIONS_MB) stored else DEFAULT_MAX_CACHE_MB
    }

    fun setMaxCacheMb(context: Context, mb: Int) {
        val value = if (mb in MAX_CACHE_OPTIONS_MB) mb else DEFAULT_MAX_CACHE_MB
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MAX_CACHE_MB, value)
            .apply()
        MediaCache.setLimit(context, value * 1024L * 1024L)
    }

    fun maxBytes(context: Context): Long = maxCacheMb(context) * 1024L * 1024L

    fun maxHistoryCount(context: Context): Int {
        val stored = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_MAX_HISTORY_COUNT, DEFAULT_MAX_HISTORY_COUNT)
        return if (stored in MAX_HISTORY_OPTIONS) stored else DEFAULT_MAX_HISTORY_COUNT
    }

    fun setMaxHistoryCount(context: Context, count: Int) {
        val value = if (count in MAX_HISTORY_OPTIONS) count else DEFAULT_MAX_HISTORY_COUNT
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MAX_HISTORY_COUNT, value)
            .apply()
        MusicLibrary.trimHistory()
    }

    fun exportSettingsJson(context: Context): JSONObject = JSONObject()
        .put(KEY_MAX_CACHE_MB, maxCacheMb(context))
        .put(KEY_MAX_HISTORY_COUNT, maxHistoryCount(context))

    fun importSettingsJson(context: Context, json: JSONObject?) {
        if (json == null) return
        if (json.has(KEY_MAX_CACHE_MB)) {
            setMaxCacheMb(context, json.optInt(KEY_MAX_CACHE_MB, DEFAULT_MAX_CACHE_MB))
            MediaCache.reloadForNewLimit(context)
        }
        if (json.has(KEY_MAX_HISTORY_COUNT)) {
            setMaxHistoryCount(
                context,
                json.optInt(KEY_MAX_HISTORY_COUNT, DEFAULT_MAX_HISTORY_COUNT),
            )
        }
    }

    internal const val MEDIA_DIR = "media_cache"
    internal const val COVER_DIR = "cover_cache"
    internal const val LYRIC_DIR = "lyric_cache"
    internal const val ARTWORK_DIR = "artwork"

    fun usageBytes(context: Context): Long = MediaCache.usageBytes(context.applicationContext)

    fun matchedDataBytes(): Long = StreamApi.lyricOverrideBytes() + CoverOverrideStore.storedBytes()

    fun clearMatchedData(context: Context) {
        CoverOverrideStore.clear()
        StreamApi.clearLyricOverrides()
        ListenMoeController.clearMatchCache()
    }

    fun clear(context: Context) {
        val app = context.applicationContext
        MediaCache.clear(app)
        CoverLoader.clearMemory()
        CoverLoader.clearDisk()
        ArtworkProvider.clearFailures()
        StreamApi.clearCaches()
        HomeRecommendStore.clear()
        ListenMoeController.clearMatchCache()
        FollowedArtistAvatarCache.clear(app)

        if (!MusicLibrary.settings.value.webdavCacheWhileListening) {
            WebDavApi.clearOfflineCache(app)
        }

        val mediaDir = File(app.cacheDir, MEDIA_DIR).canonicalFile
        app.cacheDir.listFiles()?.forEach { entry ->
            if (entry.canonicalFile == mediaDir) return@forEach
            deleteDir(entry)
        }
    }

    internal fun deleteDir(dir: File) {
        runCatching { dir.deleteRecursively() }.let {}
    }
}
