package moe.megurine.music.ui.components

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import moe.megurine.music.ui.actions.LocalAppActions
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccessControl
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.icon.symbol.Xiaomi
import top.yukonga.miuix.kmp.symbol.toImageVector

private const val FLOWMIX_PACKAGE = "cn.ykload.flowmix"

/** 外部均衡器跳转入口（保留 v2.6.0 之前的功能）。 */
@Composable
internal fun EqualizerPickerSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    backdrop: Backdrop? = null,
) {
    val appActions = LocalAppActions.current
    val context = LocalContext.current

    val miSoundIntent = remember {
        Intent()
            .setClassName("com.miui.misound", "com.miui.misound.HeadsetSettingsActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val hasMiSound = remember(context) {
        miSoundIntent.resolveActivityInfo(context.packageManager, 0)
            ?.let { it.enabled && it.exported } == true
    }
    val isXiaomi = remember {
        runCatching {
            val systemProperties = Class.forName("android.os.SystemProperties")
            val get = systemProperties.getMethod("get", String::class.java)
            (get.invoke(null, "ro.mi.os.version.name") as? String).orEmpty().isNotBlank()
        }.getOrDefault(false)
    }
    val showMiSound = hasMiSound && isXiaomi

    val effectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { }

    PickerSheet(
        visible = visible,
        title = "选择均衡器",
        onDismiss = onDismiss,
        backdrop = backdrop,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        AppEntry(MiuixIcons.Symbol.AccessControl.toImageVector(), "系统均衡器") {
            onDismiss()
            openSystemEqualizer(
                context = context,
                launcher = effectLauncher,
                audioSessionId = appActions.playback.audioSessionId(),
            )
        }
        if (showMiSound) {
            AppEntry(
                icon = MiuixIcons.Symbol.Xiaomi.toImageVector(),
                text = "小米音质音效设置",
            ) {
                onDismiss()
                openActivity(context, miSoundIntent, "当前设备不支持小米音质音效")
            }
        }
        AppEntry(
            icon = MiuixIcons.Symbol.SoundWave.toImageVector(),
            text = "Flowmix",
        ) {
            onDismiss()
            openFlowmix(context)
        }
    }
}

private fun openActivity(context: Context, intent: Intent, unavailable: String) {
    runCatching { context.startActivity(intent) }.onFailure { error ->
        if (error is ActivityNotFoundException || error is SecurityException) {
            Toast.makeText(context, unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}

private fun openFlowmix(context: Context) {
    val pm = context.packageManager
    val installed = runCatching {
        pm.getPackageInfo(FLOWMIX_PACKAGE, PackageManager.PackageInfoFlags.of(0))
    }.isSuccess
    if (!installed) {
        Toast.makeText(context, "还没有安装 Flowmix", Toast.LENGTH_SHORT).show()
        return
    }
    val intent = pm.getLaunchIntentForPackage(FLOWMIX_PACKAGE)
        ?: Intent().setComponent(
            ComponentName(FLOWMIX_PACKAGE, "$FLOWMIX_PACKAGE.MainActivity"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, "无法启动 Flowmix", Toast.LENGTH_SHORT).show()
    }
}

private fun openSystemEqualizer(
    context: Context,
    launcher: ActivityResultLauncher<Intent>,
    audioSessionId: Int,
) {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
        .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        .apply { if (audioSessionId > 0) putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId) }
    try {
        launcher.launch(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "当前系统没有可用的均衡器", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(context, "当前系统没有可用的均衡器", Toast.LENGTH_SHORT).show()
    }
}
