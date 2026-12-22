package moe.megurine.music.music.api

import android.content.Context
import android.content.SharedPreferences
import moe.megurine.music.music.store.LruCacheMap
import org.json.JSONObject

internal object SourcePreferenceStore {
    private const val PREFERRED_PREFS = "preferred_source"
    private const val PREFERRED_KEY = "plugins"
    @Volatile private var preferredPrefs: SharedPreferences? = null
    private val preferredLock = Any()
    private val preferredPlugins = LruCacheMap<String, String>(512)
    private val pinnedOrders = LruCacheMap<String, List<String>>(256)

    private fun prefs(): SharedPreferences {
        preferredPrefs?.let { return it }
        synchronized(preferredLock) {
            preferredPrefs?.let { return it }
            val created = moe.megurine.music.MegurineApp.instance.applicationContext
                .getSharedPreferences(PREFERRED_PREFS, Context.MODE_PRIVATE)
            preferredPrefs = created
            return created
        }
    }

    fun restore(context: Context) {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFERRED_PREFS, Context.MODE_PRIVATE)
        preferredPrefs = prefs
        loadFromPrefs(prefs)
    }

    private fun loadFromPrefs(prefs: SharedPreferences) {
        val raw = prefs.getString(PREFERRED_KEY, null).orEmpty()
        if (raw.isBlank()) return
        runCatching {
            val obj = JSONObject(raw)
            val names = obj.names() ?: return@runCatching
            for (i in 0 until names.length()) {
                val songId = names.optString(i)
                val pluginId = obj.optString(songId)
                if (songId.isNotBlank() && pluginId.isNotBlank()) preferredPlugins[songId] = pluginId
            }
        }.let {}
    }

    fun persist() {
        val obj = JSONObject()
        preferredPlugins.snapshot().forEach { (songId, pluginId) -> obj.put(songId, pluginId) }
        runCatching {
            prefs().edit().putString(PREFERRED_KEY, obj.toString()).apply()
        }.let {}
    }

    fun preferred(songId: String): String? = preferredPlugins[songId]

    fun setPreferred(songId: String, pluginId: String) {
        preferredPlugins[songId] = pluginId
    }

    fun removePreferred(songId: String) {
        preferredPlugins.remove(songId)
    }

    fun clearPreferred() {
        preferredPlugins.clear()
    }

    fun pinnedOrder(songId: String): List<String>? = pinnedOrders[songId]

    fun setPinnedOrder(songId: String, order: List<String>) {
        pinnedOrders[songId] = order
    }

    fun clearPinned() {
        pinnedOrders.clear()
    }
}
