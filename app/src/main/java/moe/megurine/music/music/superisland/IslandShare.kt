package moe.megurine.music.music.superisland
import android.app.Notification
import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import moe.megurine.music.music.*
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.ListenMoeController
import moe.megurine.music.music.api.ShareApi
import moe.megurine.music.music.playback.PlaybackController
import org.json.JSONObject

@OptIn(UnstableApi::class)
class IslandShareNotificationProvider(context: Context) : MediaNotification.Provider {
    private val delegate = DefaultMediaNotificationProvider(context).apply {
        // 锁屏/通知媒体卡片封面右下角的应用角标改用 app 的圆形均衡器图标，
        // 而不是 media3 默认的白色音符。
        setSmallIcon(moe.megurine.music.R.drawable.ic_notification)
    }

    override fun createNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val created = delegate.createNotification(
            mediaSession,
            customLayout,
            actionFactory,
            onNotificationChangedCallback,
        )
        IslandShare.attach(created.notification)
        return created
    }

    override fun handleCustomCommand(
        mediaSession: MediaSession,
        action: String,
        extras: Bundle,
    ): Boolean = delegate.handleCustomCommand(mediaSession, action, extras)

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        delegate.getNotificationChannelInfo()
}

object IslandShare {
    const val EXTRA_ISLAND_MEDIA = "miui.focus.param.media"

    fun attach(notification: Notification) {
        val extras = notification.extras
        val song = PlaybackController.currentSong()
        if (song == null || ListenMoeController.state.value.active) {
            extras.remove(EXTRA_ISLAND_MEDIA)
            return
        }
        val link = shareLink(song)
        if (link == null) {
            extras.remove(EXTRA_ISLAND_MEDIA)

            PlaybackController.ensureIslandShare(song)
            return
        }
        val shareData = JSONObject()
            .put("title", song.name)
            .put("content", song.artistText)
            .put("shareContent", link)
        val island = JSONObject()
            .put("param_v2", JSONObject().put("param_island", JSONObject().put("shareData", shareData)))
        extras.putString(EXTRA_ISLAND_MEDIA, island.toString())
    }

    private fun shareLink(song: Song): String? = ShareApi.link(song)
}
