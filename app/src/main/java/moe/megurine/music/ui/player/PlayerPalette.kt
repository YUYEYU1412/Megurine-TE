package moe.megurine.music.ui.player
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
internal data class PlayerPalette(
    val primary: Color,
    val secondary: Color,
    val controlDim: Color,
) {
    companion object {
        val Dark = PlayerPalette(
            primary = Color.White,
            secondary = Color.White.copy(alpha = 0.66f),
            controlDim = Color.White.copy(alpha = 0.78f),
        )
        val Light = PlayerPalette(
            primary = Color(0xFF15151A),
            secondary = Color(0xFF15151A).copy(alpha = 0.66f),
            controlDim = Color(0xFF15151A).copy(alpha = 0.78f),
        )
    }
}

internal fun playerPaletteFor(light: Boolean): PlayerPalette =
    if (light) PlayerPalette.Light else PlayerPalette.Dark

internal val LocalPlayerPalette = staticCompositionLocalOf { PlayerPalette.Dark }

internal val PageTextPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalPlayerPalette.current.primary

internal val PageTextSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalPlayerPalette.current.secondary

internal val ControlTint: Color
    @Composable @ReadOnlyComposable get() = LocalPlayerPalette.current.primary

internal val ControlTintDim: Color
    @Composable @ReadOnlyComposable get() = LocalPlayerPalette.current.controlDim
