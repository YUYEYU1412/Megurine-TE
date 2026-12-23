package moe.megurine.music.music.superisland
import moe.megurine.music.music.*
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import moe.megurine.music.R

internal class SuperIslandLyricService : Service() {
    companion object {
        const val ACTION_PUBLISH = "moe.megurine.music.action.PUBLISH_SUPER_ISLAND_LYRIC"
        const val ACTION_STOP = "moe.megurine.music.action.STOP_SUPER_ISLAND_LYRIC"

        @Volatile
        private var pendingNotification: Notification? = null

        @Volatile
        private var serviceRunning = false

        fun publish(context: Context, notification: Notification) {
            pendingNotification = notification
            val intent = Intent(context, SuperIslandLyricService::class.java)
                .setAction(ACTION_PUBLISH)
            val result = runCatching {
                if (serviceRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }.recoverCatching {
                serviceRunning = false
                ContextCompat.startForegroundService(context, intent)
            }
            if (result.isSuccess) {
                serviceRunning = true
            } else {
                (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                    .notify(SuperIslandLyricBridge.NOTIFICATION_ID, notification)
            }
        }

        fun stop(context: Context) {
            serviceRunning = false
            val intent = Intent(context, SuperIslandLyricService::class.java)
                .setAction(ACTION_STOP)
            runCatching { context.startService(intent) }.let {}
        }
    }

    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    private var foregroundStarted = false

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        serviceRunning = true
        ensureForeground()
        when (intent?.action) {
            ACTION_PUBLISH -> pendingNotification?.let(::publish)
            ACTION_STOP -> stopLyricForeground()
        }
        return START_NOT_STICKY
    }

    private fun ensureForeground() {
        if (foregroundStarted) return
        val candidate = pendingNotification
        val started = if (candidate != null) {
            runCatching { startForegroundWithType(candidate) }.isSuccess ||
                runCatching { startForegroundWithType(buildWarmNotification()) }.isSuccess
        } else {
            runCatching { startForegroundWithType(buildWarmNotification()) }.isSuccess
        }
        foregroundStarted = started
    }

    private fun publish(notification: Notification) {
        ensureForeground()
        runCatching {
            notificationManager.notify(SuperIslandLyricBridge.NOTIFICATION_ID, notification)
        }.let {}
    }

    private fun ensureChannel() {
        if (notificationManager.getNotificationChannel(SuperIslandLyricBridge.CHANNEL_ID) != null) return
        notificationManager.createNotificationChannel(
            NotificationChannel(
                SuperIslandLyricBridge.CHANNEL_ID,
                "小米超级岛歌词",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "HyperOS Super Island lyric updates"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    private fun startForegroundWithType(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                SuperIslandLyricBridge.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(SuperIslandLyricBridge.NOTIFICATION_ID, notification)
        }
    }

    private fun buildWarmNotification(): Notification =
        Notification.Builder(this, SuperIslandLyricBridge.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("")
            .setContentText("")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .apply {
                setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            }
            .build()

    private fun stopLyricForeground() {
        val wasForeground = foregroundStarted
        foregroundStarted = false
        serviceRunning = false
        pendingNotification = null
        if (wasForeground) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }.let {}
        }
        stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
