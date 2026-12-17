package moe.megurine.music

import android.app.Application
import moe.megurine.music.music.AudioFocusMonitor
import moe.megurine.music.music.CoverOverrideStore
import moe.megurine.music.music.FairMemoryGuard
import moe.megurine.music.music.HiddenLibrary
import moe.megurine.music.music.LiveLyricNotifier
import moe.megurine.music.music.LocalLibrary
import moe.megurine.music.music.LyricoPlugins
import moe.megurine.music.music.MusicFreePluginStore
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.SuperIslandNotifier

class HyperApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        MusicLibrary.init(this)

        MusicFreePluginStore.preloadAsync()
        StreamApi.restorePreferredSources(this)
        LyricoPlugins.preloadAsync()

        LocalLibrary.init(this)
        HiddenLibrary.init(this)
        CoverOverrideStore.init(this)
        AudioFocusMonitor.init(this)
        FairMemoryGuard.init(this)
        LiveLyricNotifier.init(this)
        SuperIslandNotifier.init(this)
    }

    companion object {
        lateinit var instance: HyperApp
            private set
    }
}
