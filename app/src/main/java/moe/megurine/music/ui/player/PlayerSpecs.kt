package moe.megurine.music.ui.player
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.ui.utils.safeWindowPaddingValues

internal val PlayerSideMargin = 35.dp
internal val PageSideInset = 18.dp
internal val ProgressShift = 8.dp
internal val LyricsActionsHeight = 30.dp
internal val LyricsActionsIconSize = 26.dp
internal val LandscapeSideInset = 24.dp
internal val LandscapeTitleShift = 10.dp
internal val LandscapePaneSpacing = 16.dp
internal val LandscapeLyricInset = 24.dp
internal const val LandscapeArtworkWeight = 0.45f
internal const val LandscapeCoverFraction = 0.92f
internal const val ChromeFadeMs = 220
internal val CoverRoundedCorner = 6.dp
internal val PlayPageCoverCorner = 14.dp
internal const val CoverSizeFraction = 0.92f
internal val CoverCircleCorner = 999.dp
internal val CompactHeaderTopPadding = 16.dp
internal val CompactArtworkSideInset = 28.dp
internal val CompactArtworkMaxContentWidth = 560.dp
internal val CompactArtworkReduction = 6.dp
internal val CompactArtworkPausedInset = 36.dp

internal fun compactArtworkSize(width: Dp): Dp {
    val contentWidth = (width - CompactArtworkSideInset * 2)
        .coerceIn(0.dp, CompactArtworkMaxContentWidth)
    return (contentWidth - CompactArtworkReduction).coerceAtLeast(0.dp)
}

internal fun compactArtworkPausedScale(size: Dp): Float {
    if (size <= 0.dp) return 1f
    return ((size - CompactArtworkPausedInset) / size).coerceIn(0.5f, 1f)
}

internal object PlayerSpacing {
    val ProgressSideInset = PlayerSideMargin - PageSideInset
    val ProgressToTime = 4.dp
    val TimeToControls = 20.dp
    val ControlsToFunctions = 16.dp
    val MainControlGap = 20.dp
    val FunctionRowInset = PlayerSideMargin - PageSideInset
}

private val DurationGlyphTopInset = 3.dp
private val DurationGlyphBottomInset = 3.dp
private val TransportFunctionBoxSize = 44.dp
private val TransportFunctionIconSize = 24.dp
private val LyricsActionIconInset = (LyricsActionsHeight - LyricsActionsIconSize) / 2
private val ProgressTrackCenterFromActionsTop =
    LyricsActionsHeight + PlayerSpacing.ProgressToTime + ProgressShift + PlayerProgressTouchHeight / 2
private val DurationGlyphTopFromActionsTop =
    LyricsActionsHeight + PlayerSpacing.ProgressToTime + PlayerProgressTouchHeight +
        PlayerSpacing.ProgressToTime + (ProgressShift - 6.dp) + DurationGlyphTopInset
private val LyricsActionIconBottomFromActionsTop = LyricsActionsHeight - LyricsActionIconInset
internal val LyricsActionsVisualOffset: Dp =
    (ProgressTrackCenterFromActionsTop * 2f - DurationGlyphTopFromActionsTop) -
        LyricsActionIconBottomFromActionsTop
internal fun playerControlsVerticalOffset(scale: Float): Dp {
    val functionIconTopInset = (TransportFunctionBoxSize * scale - TransportFunctionIconSize) / 2
    return (
        (ProgressShift - 6.dp) - DurationGlyphBottomInset - PlayerSpacing.TimeToControls +
            PlayerSpacing.ControlsToFunctions + functionIconTopInset
    ) / 2f
}

@Immutable
internal data class PlayerInsets(
    val statusTop: Dp,
    val navBottom: Dp,
) {
    val contentTop: Dp get() = statusTop + 26.dp
}

@Composable
internal fun rememberPlayerInsets(): PlayerInsets {
    val padding = safeWindowPaddingValues()
    return PlayerInsets(
        statusTop = padding.calculateTopPadding().coerceAtLeast(26.dp),
        navBottom = padding.calculateBottomPadding().coerceAtLeast(16.dp),
    )
}

data class PlayerReveal(
    val header: Float = 1f,
    val cover: Float = 1f,
    val controls: Float = 1f,
)

@Immutable
internal data class LyricViewportSpec(
    val frameHeight: Dp = 0.dp,
    val topInset: Dp = 0.dp,
    val bottomInset: Dp = 0.dp,
    val lyricBottomInset: Dp? = null,
    val centerOffset: Dp = 0.dp,
    val immersiveAlpha: State<Float>? = null,
)

@Immutable
internal data class PlayerStageSpec(
    val circular: Boolean,
    val pageCorner: Dp,
    val coverFraction: Float,
    val coverScale: Float,
    val showTranslation: Boolean,
    val lyricCentered: Boolean,
    val allowLyricSwitch: Boolean = true,
    val lyricInset: Dp?,
    val alignment: Alignment = Alignment.Center,
    val contentInset: Dp = 0.dp,
    val coverOffsetY: Dp = 0.dp,
    val fixedCoverSize: Dp? = null,
    val lyricBottomReserve: Dp = 0.dp,
    val coverFlipEnabled: Boolean = false,
    val coverFlipDirection: Int = 1,
)

@Immutable
internal data class CoverLayerSpec(
    val circular: Boolean,
    val pageCorner: Dp,
    val coverFraction: Float = 1f,
    val coverScale: Float = 1f,
    val contentInset: Dp = 0.dp,
    val alignment: Alignment = Alignment.Center,
    val offsetY: Dp = 0.dp,
    val fixedSize: Dp? = null,
    val contentShift: Dp = 0.dp,
    val flipEnabled: Boolean = false,
    val flipDirection: Int = 1,
    val showActionButtons: Boolean = true,
    val shadow: Boolean = false,
)

@Immutable
internal data class LyricLayerSpec(
    val lines: List<LyricLine>,
    val currentIndex: Int,
    val loading: Boolean = false,
    val showTranslation: Boolean,
    val centered: Boolean,
    val lyricInset: Dp?,
    val bottomReserve: Dp = 0.dp,
    val viewport: LyricViewportSpec = LyricViewportSpec(),
)
