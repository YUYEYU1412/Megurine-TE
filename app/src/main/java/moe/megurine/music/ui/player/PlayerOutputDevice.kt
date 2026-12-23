package moe.megurine.music.ui.player
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Earphones
import top.yukonga.miuix.kmp.icon.symbol.MyDevice
import top.yukonga.miuix.kmp.icon.symbol.Speaker
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Immutable
internal sealed interface PlaybackOutputDevice {
    data object BuiltIn : PlaybackOutputDevice
    data class Headphones(val name: String) : PlaybackOutputDevice
    data class Speaker(val name: String) : PlaybackOutputDevice
}

private val SpeakerNameHints = listOf(
    "speaker",
    "soundbar",
    "sound bar",
    "音箱",
    "音响",
    "小爱",
    "homepod",
    "echo",
    "sonos",
    "partybox",
    "soundlink",
    "boom",
    "charge",
    "flip",
    "pulse",
)

private fun looksLikeSpeaker(name: String): Boolean {
    val lower = name.lowercase()
    return SpeakerNameHints.any { lower.contains(it) }
}

private fun Int.isExternalPlaybackType(): Boolean = when (this) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_ACCESSORY,
    AudioDeviceInfo.TYPE_HDMI,
    AudioDeviceInfo.TYPE_HDMI_ARC,
    AudioDeviceInfo.TYPE_HDMI_EARC,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
    AudioDeviceInfo.TYPE_LINE_DIGITAL,
    AudioDeviceInfo.TYPE_AUX_LINE -> true
    else -> false
}

private fun Int.playbackPriority(): Int = when (this) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER -> 0
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_ACCESSORY -> 1
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> 2
    else -> 3
}

private fun bluetoothOutput(context: Context, address: String, name: String): PlaybackOutputDevice {
    val deviceClass = runCatching {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null) null else adapter.getRemoteDevice(address).bluetoothClass?.deviceClass
    }.getOrNull()
    val headphones = deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES ||
        deviceClass == BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET ||
        deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE
    val speaker = deviceClass == BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER ||
        deviceClass == BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO ||
        deviceClass == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO ||
        deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO ||
        deviceClass == BluetoothClass.Device.AUDIO_VIDEO_VIDEO_DISPLAY_AND_LOUDSPEAKER
    return when {
        speaker -> PlaybackOutputDevice.Speaker(name.ifBlank { "音箱" })
        headphones -> PlaybackOutputDevice.Headphones(name.ifBlank { "耳机" })
        looksLikeSpeaker(name) -> PlaybackOutputDevice.Speaker(name.ifBlank { "音箱" })
        else -> PlaybackOutputDevice.Headphones(name.ifBlank { "耳机" })
    }
}

private fun resolvePlaybackOutput(context: Context): PlaybackOutputDevice {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ?: return PlaybackOutputDevice.BuiltIn
    val outputs = runCatching {
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    }.getOrDefault(emptyArray())
    val selected = outputs
        .filter { it.type.isExternalPlaybackType() }
        .minByOrNull { it.type.playbackPriority() }
        ?: return PlaybackOutputDevice.BuiltIn
    val name = selected.productName?.toString()?.trim().orEmpty()
    return when (selected.type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> PlaybackOutputDevice.Headphones(name.ifBlank { "耳机" })
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_HDMI,
        AudioDeviceInfo.TYPE_HDMI_ARC,
        AudioDeviceInfo.TYPE_HDMI_EARC,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_AUX_LINE -> PlaybackOutputDevice.Speaker(name.ifBlank { "音箱" })
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> bluetoothOutput(context, selected.address, name)
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> if (looksLikeSpeaker(name)) {
            PlaybackOutputDevice.Speaker(name.ifBlank { "音箱" })
        } else {
            PlaybackOutputDevice.Headphones(name.ifBlank { "耳机" })
        }
        else -> PlaybackOutputDevice.Headphones(name.ifBlank { "耳机" })
    }
}

internal fun PlaybackOutputDevice.labelText(): String = when (this) {
    PlaybackOutputDevice.BuiltIn -> "本机"
    is PlaybackOutputDevice.Headphones -> name.ifBlank { "耳机" }
    is PlaybackOutputDevice.Speaker -> name.ifBlank { "扬声器" }
}

@Composable
internal fun rememberPlaybackOutputDevice(): PlaybackOutputDevice {
    val context = LocalContext.current
    var device by remember(context) { mutableStateOf(resolvePlaybackOutput(context)) }
    DisposableEffect(context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager == null) {
            onDispose {}
        } else {
            val handler = Handler(Looper.getMainLooper())
            val callback = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                    device = resolvePlaybackOutput(context)
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                    device = resolvePlaybackOutput(context)
                }
            }
            audioManager.registerAudioDeviceCallback(callback, handler)
            device = resolvePlaybackOutput(context)
            onDispose { audioManager.unregisterAudioDeviceCallback(callback) }
        }
    }
    return device
}

@Composable
internal fun PlaybackOutputDeviceLabel(
    device: PlaybackOutputDevice,
    modifier: Modifier = Modifier,
) {
    val icon = when (device) {
        PlaybackOutputDevice.BuiltIn -> MiuixIcons.Symbol.MyDevice
        is PlaybackOutputDevice.Headphones -> MiuixIcons.Symbol.Earphones
        is PlaybackOutputDevice.Speaker -> MiuixIcons.Symbol.Speaker
    }
    val label = when (device) {
        PlaybackOutputDevice.BuiltIn -> "本机"
        is PlaybackOutputDevice.Headphones -> device.name
        is PlaybackOutputDevice.Speaker -> device.name
    }
    Row(
        modifier = modifier.padding(horizontal = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            imageVector = icon.toImageVector(SymbolWeights.Demibold),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            colorFilter = ColorFilter.tint(PageTextSecondary),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = PageTextSecondary,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
