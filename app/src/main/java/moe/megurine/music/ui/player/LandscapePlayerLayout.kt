package moe.megurine.music.ui.player
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import moe.megurine.music.ui.utils.cutoutCaptionPaddingValues

@Composable
internal fun LandscapePlayerLayout(
    model: PlayerLayoutModel,
    actions: PlayerUiActions,
    env: PlayerLayoutEnv,
    modifier: Modifier = Modifier,
) {
    val state = model.state
    val track = model.track
    val settings = model.settings
    val radioMode = model.radioMode
    val trackChangeDirection = model.trackChangeDirection
    val titleOpenActions = rememberPlayerTitleOpenActions(state, !radioMode)
    val layoutDirection = LocalLayoutDirection.current
    val safePadding = cutoutCaptionPaddingValues()
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeEnd = safePadding.calculateEndPadding(layoutDirection)
    val verticalInset = maxOf(
        LandscapeSideInset,
        safePadding.calculateTopPadding(),
        safePadding.calculateBottomPadding(),
    )

    LaunchedEffect(Unit) { state.sheet.pageProgress = 0f }
    var chromeRevealed by remember { mutableStateOf(false) }

    val toggleChrome: () -> Unit = { if (!radioMode) chromeRevealed = !chromeRevealed }
    val chromeTarget = radioMode || (chromeRevealed && model.chromeVisible)
    val immersiveCover = settings.immersiveCover

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        if (immersiveCover) {
            val coverSide = maxHeight
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(coverSide)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = immersiveRightFeatherBrush(),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                PlayerCoverLayer(
                    state = state,
                    track = track,
                    spec = CoverLayerSpec(
                        circular = false,
                        pageCorner = 0.dp,
                        coverFraction = 1f,
                        coverScale = 1f,
                        contentInset = 0.dp,
                        alignment = Alignment.Center,
                        flipEnabled = false,
                        flipDirection = model.coverFlipDirection,
                    ),
                    modifier = Modifier.fillMaxSize(),
                    onTap = toggleChrome,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = LandscapeSideInset + safeStart,
                    end = LandscapeSideInset + safeEnd,
                    top = verticalInset,
                    bottom = verticalInset,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (immersiveCover) {
                Spacer(Modifier.weight(LandscapeArtworkWeight))
            } else {
                Box(
                    modifier = Modifier
                        .weight(LandscapeArtworkWeight)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayerCoverLayer(
                        state = state,
                        track = track,
                        spec = CoverLayerSpec(
                            circular = model.circular,
                            pageCorner = model.pageCorner,
                            coverFraction = LandscapeCoverFraction,
                            coverScale = model.coverScale,
                            contentInset = 0.dp,
                            alignment = Alignment.Center,
                            flipEnabled = model.coverFlipEnabled,
                            flipDirection = model.coverFlipDirection,
                            shadow = true,
                        ),
                        onTap = toggleChrome,
                    )
                }
            }

            Spacer(Modifier.width(LandscapePaneSpacing))

            Box(
                modifier = Modifier
                    .weight(1f - LandscapeArtworkWeight)
                    .fillMaxHeight(),
            ) {
                Crossfade(
                    targetState = chromeTarget,
                    animationSpec = tween(ChromeFadeMs, easing = FastOutSlowInEasing),
                    label = "landscapePlayerChrome",
                ) { revealed ->
                    if (revealed) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    enabled = !radioMode,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { chromeRevealed = false },
                                ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                PlayerTitle(
                                    track = track,
                                    revealHeader = model.reveal.header,
                                    modifier = Modifier.offset(y = LandscapeTitleShift),
                                    centered = settings.titleCentered,
                                    sheet = state.sheet,
                                    direction = trackChangeDirection,
                                    onOpenAlbum = titleOpenActions.onOpenAlbum,
                                    onOpenArtist = titleOpenActions.onOpenArtist,
                                    onLongPress = rememberTrackCopyAction(track, radioMode),
                                )
                                PlayerTransport(
                                    state = state,
                                    track = track,
                                    actions = actions,
                                    modifier = Modifier.fillMaxWidth(),
                                    chromeVisible = true,
                                    radioMode = radioMode,
                                    fetchingOnline = model.fetchingOnline,
                                    lyricsActionsPersistent = true,
                                    sheet = state.sheet,
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures(onTap = { toggleChrome() })
                                },
                        ) {
                            PlayerLyricLayer(
                                state = state,
                                spec = LyricLayerSpec(
                                    lines = model.lyrics,
                                    currentIndex = model.lyricIndex,
                                    loading = model.lyricsLoading,
                                    showTranslation = settings.showLyricsTranslation,
                                    centered = settings.lyricCentered,
                                    lyricInset = LandscapeLyricInset,
                                ),
                                onDismiss = toggleChrome,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}
