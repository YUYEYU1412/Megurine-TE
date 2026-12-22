package moe.megurine.music.ui.player
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.SystemClock
import android.view.OrientationEventListener
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.megurine.music.ui.actions.LocalAppActions

private const val PortraitTiltHoldMs = 600L

private fun Context.findHostActivity(): Activity? {
    var target: Context? = this
    while (target != null) {
        if (target is Activity) return target
        target = (target as? ContextWrapper)?.baseContext
    }
    return null
}

private fun Context.isPowerConnected(): Boolean {
    val battery = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    return battery?.isCharging == true
}

@Composable
internal fun ModernStandbyEffect(playerState: PlayerState) {
    val appActions = LocalAppActions.current
    val context = LocalContext.current
    val activity = remember(context) { context.findHostActivity() } ?: return
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val enabled = settings.modernStandby
    val expanded = playerState.isExpanded
    var charging by remember(activity) { mutableStateOf(activity.isPowerConnected()) }
    var standbyActive by remember { mutableStateOf(false) }
    var restoreOrientation by remember { mutableIntStateOf(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) }

    DisposableEffect(activity) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_POWER_CONNECTED -> charging = true
                    Intent.ACTION_POWER_DISCONNECTED -> charging = false
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(activity, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { activity.unregisterReceiver(receiver) }
    }

    val keepScreenOn = enabled && charging
    DisposableEffect(activity, keepScreenOn) {
        if (keepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (keepScreenOn) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    LaunchedEffect(enabled, charging) {
        if (enabled && charging) {
            if (!standbyActive) {
                standbyActive = true
                restoreOrientation = activity.requestedOrientation
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                playerState.expand()
            }
        } else if (standbyActive) {
            standbyActive = false
            activity.requestedOrientation = restoreOrientation
        }
    }

    LaunchedEffect(expanded) {
        if (!expanded && standbyActive) {
            standbyActive = false
            activity.requestedOrientation = restoreOrientation
        }
    }

    DisposableEffect(activity, standbyActive) {
        if (!standbyActive) {
            onDispose {}
        } else {
            val listener = object : OrientationEventListener(activity, SensorManager.SENSOR_DELAY_UI) {
                private var portraitSince = 0L
                private var released = false

                override fun onOrientationChanged(angle: Int) {
                    if (released) return
                    if (angle == ORIENTATION_UNKNOWN) {
                        portraitSince = 0L
                        return
                    }
                    val portrait = angle <= 45 || angle >= 315 || angle in 135..225
                    if (!portrait) {
                        portraitSince = 0L
                        return
                    }
                    val now = SystemClock.uptimeMillis()
                    if (portraitSince == 0L) portraitSince = now
                    if (now - portraitSince >= PortraitTiltHoldMs) {
                        released = true
                        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR
                    }
                }
            }
            if (listener.canDetectOrientation()) listener.enable()
            onDispose { listener.disable() }
        }
    }
}
