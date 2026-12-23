package moe.megurine.music
import android.app.Application
import android.util.Log
import moe.megurine.music.music.playback.AudioFocusMonitor
import moe.megurine.music.music.PlayStats
import moe.megurine.music.music.store.CoverOverrideStore
import moe.megurine.music.music.store.DetailMetaCache
import moe.megurine.music.music.playback.FairMemoryGuard
import moe.megurine.music.music.store.HiddenLibrary
import moe.megurine.music.music.lyrics.desktop.DesktopLyricService
import moe.megurine.music.music.lyrics.LiveLyricNotifier
import moe.megurine.music.music.store.LocalLibrary
import moe.megurine.music.music.lyrics.LyricoPlugins
import moe.megurine.music.music.plugin.MusicFreePluginStore
import moe.megurine.music.music.store.MusicLibrary
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.superisland.SuperIslandNotifier
import moe.megurine.music.music.tag.TagSettings

class MegurineApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        Log.d("PERF_PROBE", "APP onCreate pkg=${packageName}")
        MusicLibrary.init(this)
        TagSettings.init(this)

        MusicFreePluginStore.preloadAsync()
        StreamApi.restorePreferredSources(this)
        LyricoPlugins.preloadAsync()

        LocalLibrary.init(this)
        PlayStats.init(this)
        HiddenLibrary.init(this)
        CoverOverrideStore.init(this)
        DetailMetaCache.init(this)
        AudioFocusMonitor.init(this)
        FairMemoryGuard.init(this)
        LiveLyricNotifier.init(this)
        DesktopLyricService.sync(this)
        SuperIslandNotifier.init(this)
    }

    companion object {
        lateinit var instance: MegurineApp
            private set
    }
}
