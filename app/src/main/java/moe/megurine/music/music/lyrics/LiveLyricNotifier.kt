package moe.megurine.music.music.lyrics
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.R
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.Song
import moe.megurine.music.music.api.StreamApi
import moe.megurine.music.music.playback.PlaybackController
import moe.megurine.music.music.store.CoverLoader
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.store.MusicLibrary
import moe.megurine.music.ui.activities.MainActivity

private data class LyricNotificationInput(
    val settings: MusicSettings,
    val song: Song?,
    val lyric: String,
    val translation: String,
)

object LiveLyricNotifier {
    private const val CHANNEL_ID = "live_lyric"
    private const val NOTIFICATION_ID = 20261211
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false
    private var lastCoverKey = ""
    private var lastCover: Bitmap? = null

    fun init(context: Context) {
        if (started) return
        started = true
        createChannel(context)
        scope.launch {
            combine(
                MusicLibrary.settings,
                PlaybackController.state.map { it.song }.distinctUntilChanged(),
                PlaybackController.playBarLyric,
                PlaybackController.playBarLyricTranslation,
            ) { settings, song, lyric, translation ->
                LyricNotificationInput(settings, song, lyric, translation)
            }
                .collectLatest { input ->
                    val settings = input.settings
                    val song = input.song
                    if (!settings.liveLyricNotification) {
                        cancel(context)
                        return@collectLatest
                    }
                    if (song == null || !canPost(context)) {
                        cancel(context)
                        return@collectLatest
                    }
                    val cover = coverFor(song)
                    val showTranslation =
                        settings.liveLyricNotificationTranslation && settings.showLyricsTranslation
                    post(context, song.name, input.lyric, input.translation, showTranslation, cover)
                }
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "实时通知歌词",
            NotificationManager.IMPORTANCE_HIGH,
        )
        manager.createNotificationChannel(channel)
    }

    private fun canPost(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

    private suspend fun coverFor(song: Song): Bitmap? {
        val url = StreamApi.coverUrl(song, CoverSize.MEDIUM.request).ifBlank { return null }
        if (url == lastCoverKey) return lastCover
        val image = withContext(Dispatchers.IO) {
            CoverLoader.load(url, CoverSize.MEDIUM.decode, foreground = true)
        } ?: return null
        val bitmap = image.asAndroidBitmap()
        lastCoverKey = url
        lastCover = bitmap
        return bitmap
    }

    private fun post(
        context: Context,
        title: String,
        lyric: String,
        translation: String,
        showTranslation: Boolean,
        cover: Bitmap?,
    ) {
        val primary = lyric.ifBlank { title }
        val secondary = translation.takeIf { showTranslation && it.isNotBlank() }
        val displayTitle = if (secondary == null) title else primary
        val displayText = secondary ?: primary
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(displayTitle)
            .setContentText(displayText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
        if (cover != null) builder.setLargeIcon(cover)
        if (Build.VERSION.SDK_INT >= 36) {
            builder.setShortCriticalText(shortLyric(primary))
            if (NotificationManagerCompat.from(context).canPostPromotedNotifications()) {
                builder.setRequestPromotedOngoing(true)
            }
        }
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    }

    private fun shortLyric(text: String): String {
        val chars = text.trim().filterNot { it.isWhitespace() }
        if (chars.isEmpty()) return ""
        val limit = 7
        if (chars.length <= limit) return chars
        return chars.take(limit - 1) + "…"
    }
}
