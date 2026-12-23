package moe.megurine.music.music.lyrics.desktop

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import moe.megurine.music.R
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.music.playback.PlaybackController
import moe.megurine.music.music.store.MusicLibrary

/**
 * Ported desktop lyrics service, bound directly to Megurine TE's playback state and lyrics.
 * Replaces the old in-process DesktopLyricOverlay with the lyrics-android overlay engine.
 */
class DesktopLyricService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var window: DesktopOverlayWindow? = null
    private var lastSongId = ""
    private var lastDocumentKey = ""
    private var lastSettings: MusicSettings? = null
    private var lastLocked = MusicLibrary.settings.value.desktopLyricLocked

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_UNLOCK) {
            MusicLibrary.setDesktopLyricLocked(false)
        }
        return START_NOT_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        window = DesktopOverlayWindow(
            context = this,
            onLock = { MusicLibrary.setDesktopLyricLocked(true) },
            onClose = { MusicLibrary.setDesktopLyricEnabled(false) },
            onUnlockByLongPress = { MusicLibrary.setDesktopLyricLocked(false) },
        )
        scope.launch {
            combine(
                MusicLibrary.settings,
                PlaybackController.state,
                PlaybackController.liveLyricLinesState,
            ) { settings, state, lines -> Triple(settings, state, lines) }
                .collect { (settings, state, lines) ->
                    if (!settings.desktopLyricEnabled || !canDrawOverlays(this@DesktopLyricService)) {
                        window?.close()
                        cancelLockNotification()
                        stopSelf()
                        return@collect
                    }
                    sync(settings, state.song?.id.orEmpty(), state.positionMs, state.durationMs,
                        state.isPlaying, state.song?.name.orEmpty(), lines)
                }
        }
    }

    private fun sync(
        settings: MusicSettings,
        songId: String,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        songName: String,
        lines: List<LyricLine>,
    ) {
        val overlay = window ?: return
        if (settings.desktopLyricLocked != lastLocked) {
            lastLocked = settings.desktopLyricLocked
            if (lastLocked && settings.desktopLyricClickThrough) {
                showLockNotification()
            } else {
                cancelLockNotification()
                if (!lastLocked) vibrateUnlock()
            }
        }
        if (!overlay.isOpen) {
            overlay.setDocument(
                document = lines.toDesktopDocument(),
                message = if (songId.isBlank()) "暂无播放歌曲" else songName.ifBlank { "暂无歌词" },
                fallbackDurationMs = durationMs,
            )
            overlay.setPlayback(
                key = songId,
                positionMs = positionMs,
                duration = durationMs,
                isPlaying = isPlaying,
                speed = 1f,
            )
            overlay.show(settings)
            lastSongId = songId
            lastDocumentKey = documentKey(songId, lines)
            lastSettings = settings
            return
        }
        if (settings != lastSettings) {
            // 仅在设置真正变化时刷新外观，避免每帧播放进度重置工具栏自动隐藏计时。
            overlay.applySettings(settings)
            lastSettings = settings
        }

        val docKey = documentKey(songId, lines)
        if (songId != lastSongId || docKey != lastDocumentKey) {
            lastSongId = songId
            lastDocumentKey = docKey
            overlay.setDocument(
                document = lines.toDesktopDocument(),
                message = if (songId.isBlank()) "暂无播放歌曲" else songName.ifBlank { "暂无歌词" },
                fallbackDurationMs = durationMs,
            )
        }
        overlay.setPlayback(
            key = songId,
            positionMs = positionMs,
            duration = durationMs,
            isPlaying = isPlaying,
            speed = 1f,
        )
    }

    private fun documentKey(songId: String, lines: List<LyricLine>): String =
        "$songId:${lines.size}:${lines.firstOrNull()?.timeMs}:${lines.lastOrNull()?.timeMs}"

    private fun vibrateUnlock() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE),
                )
            } else {
                @Suppress("DEPRECATION")
                (getSystemService(VIBRATOR_SERVICE) as? Vibrator)?.vibrate(40)
            }
        } catch (_: Exception) {}
    }

    private fun showLockNotification() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            manager.getNotificationChannel(LOCK_CHANNEL_ID) == null
        ) {
            manager.createNotificationChannel(
                NotificationChannel(LOCK_CHANNEL_ID, "桌面歌词锁定", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                    description = "锁定后点击穿透，可在此快速解锁"
                },
            )
        }
        val intent = Intent(this, DesktopLyricService::class.java).setAction(ACTION_UNLOCK)
        val pendingIntent = PendingIntent.getService(
            this, 4202, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, LOCK_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("桌面歌词已锁定")
            .setContentText("点击穿透中，点此解锁并恢复拖动")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try { manager.notify(LOCK_NOTIFICATION_ID, notification) } catch (_: Exception) {}
    }

    private fun cancelLockNotification() {
        try {
            getSystemService(NotificationManager::class.java)?.cancel(LOCK_NOTIFICATION_ID)
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        scope.cancel()
        window?.close()
        window = null
        cancelLockNotification()
        instance = null
        super.onDestroy()
    }

    companion object {
        private const val ACTION_UNLOCK = "moe.megurine.music.te.desktop_lyric.UNLOCK"
        private const val LOCK_CHANNEL_ID = "desktop_lyric_lock"
        private const val LOCK_NOTIFICATION_ID = 4202

        @Volatile private var instance: DesktopLyricService? = null

        fun canDrawOverlays(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

        fun requestPermission(context: Context, onResult: (Boolean) -> Unit = {}) {
            if (canDrawOverlays(context)) {
                onResult(true)
                return
            }
            Toast.makeText(context, "请授予「显示在其他应用上层」权限以启用桌面歌词", Toast.LENGTH_LONG).show()
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } catch (_: Exception) {}
            onResult(false)
        }

        fun resetPosition() {
            instance?.window?.resetPosition()
        }

        fun sync(context: Context, enabled: Boolean = MusicLibrary.settings.value.desktopLyricEnabled) {
            if (enabled && canDrawOverlays(context)) {
                if (instance == null) {
                    try { context.startService(Intent(context, DesktopLyricService::class.java)) } catch (_: Exception) {}
                }
            } else {
                instance?.stopSelf()
                if (instance == null) {
                    try { context.stopService(Intent(context, DesktopLyricService::class.java)) } catch (_: Exception) {}
                }
            }
        }
    }
}

private fun List<LyricLine>.toDesktopDocument(): DesktopLyricDocument = DesktopLyricDocument(
    lines = map { line ->
        DesktopLyricLine(
            startMs = line.timeMs,
            text = line.text,
            translation = line.translation,
            words = line.words.map { DesktopLyricWord(it.startTimeMs, (it.endTimeMs - it.startTimeMs).coerceAtLeast(1L), it.text) },
        )
    },
    timed = any { it.timeMs > 0L },
)
