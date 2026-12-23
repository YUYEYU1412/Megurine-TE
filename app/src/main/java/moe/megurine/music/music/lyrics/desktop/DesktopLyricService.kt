package moe.megurine.music.music.lyrics.desktop

import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.widget.Toast
import moe.megurine.music.MegurineApp
import moe.megurine.music.music.store.MusicLibrary

/** Aura 悬浮歌词宿主服务：保持原有入口与权限 API，内部由 Aura 风格控制器驱动。 */
class DesktopLyricService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_UNLOCK) {
            sharedController?.unlockFromNotification()
        }
        return START_NOT_STICKY
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        val store = FloatingLyricsSettings.init(applicationContext)
        // 控制器与 Service 实例解耦：stopSelf()/startService() 竞态下旧 onDestroy()
        // 可能晚于新 onCreate()，若每次重建 Service 都 new 一个控制器，会叠加多个悬浮窗。
        synchronized(DesktopLyricService::class.java) {
            if (sharedController == null) {
                sharedController = FloatingLyricsOverlayController(applicationContext, store)
            }
        }
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        internal const val ACTION_UNLOCK = "moe.megurine.music.te.desktop_lyric.UNLOCK"

        @Volatile private var instance: DesktopLyricService? = null
        @Volatile private var sharedController: FloatingLyricsOverlayController? = null

        fun canDrawOverlays(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

        fun requestPermission(context: Context, onResult: (Boolean) -> Unit = {}) {
            if (canDrawOverlays(context)) {
                onResult(true)
                return
            }
            Toast.makeText(context, "请授予「显示在其他应用上层」权限以启用悬浮歌词", Toast.LENGTH_LONG).show()
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } catch (_: Exception) {}
            onResult(false)
        }

        fun resetPosition() {
            FloatingLyricsSettings.init(MegurineApp.instance).resetPosition()
        }

        internal fun onOverlayPermissionMayHaveChanged() {
            sharedController?.onOverlayPermissionMayHaveChanged()
        }

        internal fun onConfigurationChanged() {
            sharedController?.onConfigurationChanged()
        }

        fun sync(context: Context, enabled: Boolean = MusicLibrary.settings.value.desktopLyricEnabled) {
            // 窗口显隐完全由 FloatingLyricsSettings.enabled 驱动（控制器监听 store.state，
            // 关闭时自动 detach 窗口并注销监听）。Service 一旦启动常驻到进程结束，
            // 避免 stopSelf()/startService() 反复重建引发的多窗口竞态。
            if (!enabled || !canDrawOverlays(context)) return
            if (instance == null) {
                try { context.startService(Intent(context, DesktopLyricService::class.java)) } catch (_: Exception) {}
            } else {
                onOverlayPermissionMayHaveChanged()
            }
        }
    }
}
