package moe.megurine.music.ui.player
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import moe.megurine.music.music.MusicSettings

private const val CoverSpinSeconds = 20f

internal object CoverSpinClock {
    var angle: Float by mutableFloatStateOf(0f)

    private var settledKey: String? = null

    fun resetForTrack(key: String?) {
        if (key == null || key == settledKey) return
        settledKey = key
        angle = 0f
    }
}

internal fun coverSpinEnabled(settings: MusicSettings): Boolean =
    settings.coverRotate && settings.coverCircular && !settings.immersiveCover

@Composable
internal fun CoverSpinDriver(
    enabled: Boolean,
    playing: Boolean,
    frozen: () -> Boolean,
) {
    LaunchedEffect(enabled, playing) {
        if (!enabled || !playing) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val delta = (now - last) / 1_000_000_000f
            last = now
            if (frozen()) continue
            CoverSpinClock.angle = (CoverSpinClock.angle + delta * (360f / CoverSpinSeconds)) % 360f
        }
    }
}
