package moe.megurine.music.ui.player
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import moe.megurine.music.ui.utils.safeWindowPaddingValues

@Composable
internal fun TabletPlayerLayout(
    model: PlayerLayoutModel,
    actions: PlayerUiActions,
    env: PlayerLayoutEnv,
    modifier: Modifier = Modifier,
) {
    val state = model.state
    val track = model.track
    val settings = model.settings
    val trackChangeDirection = model.trackChangeDirection
    val titleOpenActions = rememberPlayerTitleOpenActions(state, !model.radioMode)
    val layoutDirection = LocalLayoutDirection.current
    val safePadding = safeWindowPaddingValues()
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeEnd = safePadding.calculateEndPadding(layoutDirection)
    val statusTop = safePadding.calculateTopPadding().coerceAtLeast(26.dp)
    val navBottom = safePadding.calculateBottomPadding().coerceAtLeast(16.dp)
    val density = LocalDensity.current
    var titleHeightPx by remember { mutableIntStateOf(0) }
    var stageHeightPx by remember { mutableIntStateOf(0) }
    val stageGap = 10.dp
    val progressLead = LyricsActionsHeight + PlayerSpacing.ProgressToTime
    val coverOffset = (
        stageGap + progressLead + PlayerProgressTouchHeight / 2 + ProgressShift
        ) / 2

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = PlayerSideMargin + safeStart,
                end = PlayerSideMargin + safeEnd,
                top = statusTop,
                bottom = navBottom,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            val infoWidth = maxWidth * 0.8f
            val coverSide = minOf(
                (infoWidth - PlayerSpacing.ProgressSideInset * 2).coerceAtLeast(0.dp),
                (maxHeight - 240.dp).coerceAtLeast(120.dp),
            )

            Column(
                modifier = Modifier
                    .width(infoWidth)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val titleAlpha by playerChromeAlpha(model.chromeVisible)
                Box(
                    modifier = Modifier
                        .zIndex(100f)
                        .graphicsLayer { alpha = titleAlpha }
                        .onSizeChanged { titleHeightPx = it.height },
                ) {
                    PlayerTitle(
                        track = track,
                        revealHeader = model.reveal.header,
                        centered = settings.titleCentered,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        sheet = state.sheet,
                        direction = trackChangeDirection,
                        onOpenAlbum = titleOpenActions.onOpenAlbum,
                        onOpenArtist = titleOpenActions.onOpenArtist,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onSizeChanged { stageHeightPx = it.height },
                    contentAlignment = Alignment.Center,
                ) {
                    PlayerCoverLayer(
                        state = state,
                        track = track,
                        spec = CoverLayerSpec(
                            circular = model.circular,
                            pageCorner = model.pageCorner,
                            coverFraction = 1f,
                            coverScale = model.coverScale,
                            contentInset = 0.dp,
                            alignment = Alignment.Center,
                            offsetY = coverOffset,
                            flipEnabled = model.coverFlipEnabled,
                            flipDirection = model.coverFlipDirection,
                            shadow = true,
                        ),
                        onTap = null,
                        modifier = Modifier.size(coverSide),
                    )
                }

                Spacer(Modifier.height(stageGap))

                PlayerTransport(
                    state = state,
                    track = track,
                    actions = actions,
                    modifier = Modifier.fillMaxWidth(),
                    scale = 0.95f,
                    chromeVisible = model.chromeVisible,
                    radioMode = model.radioMode,
                    fetchingOnline = model.fetchingOnline,
                    lyricSlide = 1f,
                    lyricsActionsPersistent = true,
                    sheet = state.sheet,
                )
            }
        }

        Spacer(Modifier.width(32.dp))

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            val paneHeight = maxHeight
            val titleHeight = with(density) { titleHeightPx.toDp() }
            val stageHeight = with(density) { stageHeightPx.toDp() }
            val progressTop = titleHeight + stageHeight + stageGap +
                progressLead + ProgressShift
            val progressCenter = progressTop + PlayerProgressTouchHeight / 2
            val lyricTopInset = titleHeight
            val lyricBottomInset = (paneHeight - progressTop).coerceAtLeast(0.dp)
            val lyricCenterOffset = (lyricTopInset + progressCenter) / 2 - paneHeight / 2
            PlayerLyricLayer(
                state = state,
                spec = LyricLayerSpec(
                    lines = model.lyrics,
                    currentIndex = model.lyricIndex,
                    loading = model.lyricsLoading,
                    showTranslation = settings.showLyricsTranslation,
                    centered = settings.lyricCentered,
                    lyricInset = 0.dp,
                    viewport = LyricViewportSpec(
                        frameHeight = paneHeight,
                        topInset = lyricTopInset,
                        bottomInset = lyricBottomInset,
                        centerOffset = lyricCenterOffset,
                    ),
                ),
                onDismiss = null,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
