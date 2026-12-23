package moe.megurine.music.music.api

import moe.megurine.music.music.plugin.MusicFreePlugin
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime
import moe.megurine.music.music.store.MusicLibrary

internal object StreamPlugins {
    /** 默认音源：艺人页、专辑页、榜单/歌单等在线页面的唯一数据源。 */
    fun defaultPlugin(): MusicFreePlugin? {
        MusicFreePluginStore.load()
        val enabled = MusicFreePluginStore.enabledPlugins()
        return enabled.firstOrNull { it.id == MusicLibrary.settings.value.defaultPluginId }
            ?: enabled.firstOrNull()
    }

    fun defaultPluginId(): String = defaultPlugin()?.id.orEmpty()

    /** 搜索音源：仅用于搜索页，与默认音源完全独立。 */
    fun selectedSearchPlugin(): MusicFreePlugin? {
        val enabled = MusicFreePluginStore.enabledPlugins()
        if (enabled.isEmpty()) return null
        val preferred = MusicLibrary.settings.value.searchPluginId
        return enabled.firstOrNull { it.id == preferred } ?: enabled.firstOrNull()
    }

    suspend fun resolvePlugin(pluginId: String): MusicFreePlugin? {
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        return if (pluginId.isBlank()) defaultPlugin() else SourceApi.enabled(pluginId)
    }
}
