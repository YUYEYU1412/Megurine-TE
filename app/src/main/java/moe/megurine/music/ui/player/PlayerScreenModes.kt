package moe.megurine.music.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import moe.megurine.music.music.MusicSettings

internal enum class PlayerScreenKind {
    Normal,
    Landscape,
    Tablet,
    Window,
}

internal enum class PlayerCoverMode {
    Rounded,
    Circular,
    Immersive,
}

@Immutable
internal data class PlayerScreenMode(
    val kind: PlayerScreenKind,
    val coverMode: PlayerCoverMode,
    val circular: Boolean,
    val pageCorner: Dp,
    val coverFlipEnabled: Boolean,
    val compact: Boolean,
) {
    val immersive: Boolean get() = coverMode == PlayerCoverMode.Immersive
    val isWindow: Boolean get() = kind == PlayerScreenKind.Window
    val landscape: Boolean get() = kind == PlayerScreenKind.Landscape
    val tablet: Boolean get() = kind == PlayerScreenKind.Tablet
    val immersiveModeAllowed: Boolean get() = kind == PlayerScreenKind.Normal || kind == PlayerScreenKind.Window
}

@Composable
internal fun rememberPlayerScreenMode(
    settings: MusicSettings,
    isLandscape: Boolean,
    isTablet: Boolean,
    compact: Boolean,
    immersiveCoverAllowed: Boolean,
): PlayerScreenMode {
    val kind = when {
        isTablet -> PlayerScreenKind.Tablet
        isLandscape -> PlayerScreenKind.Landscape
        compact -> PlayerScreenKind.Window
        else -> PlayerScreenKind.Normal
    }
    val immersiveModeAllowed = !isLandscape && !isTablet
    val immersiveEnabled = immersiveCoverAllowed && settings.immersiveCover
    val circular = settings.coverCircular && !settings.immersiveCover
    val coverMode = when {
        immersiveEnabled && immersiveModeAllowed -> PlayerCoverMode.Immersive
        circular -> PlayerCoverMode.Circular
        else -> PlayerCoverMode.Rounded
    }
    return PlayerScreenMode(
        kind = kind,
        coverMode = coverMode,
        circular = circular,
        pageCorner = if (circular) CoverCircleCorner else PlayPageCoverCorner,
        coverFlipEnabled = !immersiveEnabled,
        compact = compact,
    )
}
