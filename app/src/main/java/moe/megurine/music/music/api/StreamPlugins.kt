package moe.megurine.music.music.api

import moe.megurine.music.music.plugin.MusicFreePlugin
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.plugin.MusicFreeRuntime
import moe.megurine.music.music.store.MusicLibrary

internal object StreamPlugins {
    @Volatile
    private var activePluginId: String = ""

    fun setActivePlugin(pluginId: String) {
        if (pluginId.isNotBlank()) activePluginId = pluginId
    }

    fun primaryPlugin(): MusicFreePlugin? = MusicFreePluginStore.enabledPlugins().firstOrNull()

    fun activePlugin(): MusicFreePlugin? {
        MusicFreePluginStore.load()
        val enabled = MusicFreePluginStore.enabledPlugins()
        return enabled.firstOrNull { it.id == activePluginId } ?: enabled.firstOrNull()
    }

    fun selectedSearchPlugin(): MusicFreePlugin? {
        val enabled = MusicFreePluginStore.enabledPlugins()
        if (enabled.isEmpty()) return null
        val preferred = MusicLibrary.settings.value.searchPluginId
        return enabled.firstOrNull { it.id == preferred } ?: enabled.firstOrNull()
    }

    suspend fun resolvePlugin(pluginId: String): MusicFreePlugin? {
        MusicFreePluginStore.load()
        MusicFreeRuntime.prepare()
        return if (pluginId.isBlank()) activePlugin() else SourceApi.enabled(pluginId)
    }
}
