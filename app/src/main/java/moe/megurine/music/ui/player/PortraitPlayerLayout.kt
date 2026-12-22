package moe.megurine.music.ui.player
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

@Composable
internal fun PortraitPlayerLayout(
    model: PlayerLayoutModel,
    actions: PlayerUiActions,
    env: PlayerLayoutEnv,
    modifier: Modifier = Modifier,
) {
    val state = model.state
    val track = model.track
    val settings = model.settings
    val trackChangeDirection = model.trackChangeDirection
    var lyricSlide by remember { mutableFloatStateOf(if (model.showLyrics) 1f else 0f) }

    SideEffect { state.sheet.pageOnLyricsPage = model.showLyrics }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val frameHeight = maxHeight
        val density = LocalDensity.current
        val titleLift = if (env.compact) {
            (env.insets.contentTop - env.insets.statusTop - CompactHeaderTopPadding)
                .coerceAtLeast(0.dp)
        } else {
            with(density) { 6f.toDp() }
        }
        val chromeAlphaState = playerChromeAlpha(model.chromeVisible)
        val chromeAlpha by chromeAlphaState
        val immersiveAlpha = remember(chromeAlphaState) {
            derivedStateOf { 1f - chromeAlphaState.value }
        }
        var titleHeightPx by remember { mutableIntStateOf(0) }
        val titleOpenActions = rememberPlayerTitleOpenActions(state, !model.radioMode)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = env.insets.contentTop,
                    bottom = env.insets.navBottom + 12.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .offset(y = -titleLift)
                    .zIndex(100f)
                    .graphicsLayer { alpha = chromeAlpha }
                    .onSizeChanged { titleHeightPx = it.height },
            ) {
                PlayerTitle(
                    track = track,
                    revealHeader = model.reveal.header,
                    centered = settings.titleCentered,
                    modifier = Modifier.padding(horizontal = PageSideInset),
                    sheet = state.sheet,
                    direction = trackChangeDirection,
                    onOpenAlbum = titleOpenActions.onOpenAlbum,
                    onOpenArtist = titleOpenActions.onOpenArtist,
                    onLongPress = rememberTrackCopyAction(track, model.radioMode),
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val stageHeight = maxHeight
                val titleHeight = with(density) { titleHeightPx.toDp() }
                val lyricViewportTop = env.insets.contentTop + titleHeight - titleLift
                val lyricViewportBottom = (
                    frameHeight - env.insets.contentTop - titleHeight - stageHeight
                    ).coerceAtLeast(0.dp)
                val progressLead = when {
                    model.radioMode -> 0.dp
                    env.compact -> LyricsActionsHeight + PlayerSpacing.ProgressToTime
                    else -> PlayerSpacing.ProgressToTime
                }
                val progressCenterOffset =
                    progressLead + PlayerProgressTouchHeight / 2 + ProgressShift
                val coverOffset = progressCenterOffset / 2
                val progressCenter = env.insets.contentTop + titleHeight +
                    stageHeight + progressCenterOffset
                val lyricCenterOffset =
                    (lyricViewportTop + progressCenter) / 2 - frameHeight / 2
                val stageInset = if (env.compact) 4.dp else PageSideInset
                val stageFraction = if (env.compact) 1f else CoverSizeFraction
                val stageContentWidth = (maxWidth - stageInset * 2).coerceAtLeast(0.dp)
                val stageExtend = if (env.compact) 0.dp else LyricsActionsHeight + 20.dp
                var chromeSettling by remember { mutableStateOf(false) }
                var chromeBudget by remember { mutableStateOf(0.dp) }
                var budgetFrame by remember { mutableStateOf(0.dp) }
                LaunchedEffect(model.chromeVisible) {
                    chromeSettling = true
                    delay(ChromeFadeMs.toLong() + 60L)
                    chromeSettling = false
                }
                LaunchedEffect(frameHeight, stageHeight, model.chromeVisible, chromeSettling) {
                    if (chromeSettling || !model.chromeVisible) return@LaunchedEffect
                    val budget = (frameHeight - stageHeight).coerceAtLeast(0.dp)
                    if (frameHeight != budgetFrame || budget >= chromeBudget) {
                        chromeBudget = budget
                        budgetFrame = frameHeight
                    }
                }
                val lockedHeight = if (chromeBudget > 0.dp) {
                    (frameHeight - chromeBudget).coerceAtLeast(0.dp)
                } else {
                    stageHeight
                }
                val compactCoverHeight = if (env.compact && model.radioMode) {
                    (lockedHeight - LyricsActionsHeight - PlayerSpacing.ProgressToTime)
                        .coerceAtLeast(0.dp)
                } else {
                    lockedHeight
                }

                PlayerStage(
                    state = state,
                    track = track,
                    spec = PlayerStageSpec(
                        circular = model.circular,
                        pageCorner = model.pageCorner,
                        coverFraction = stageFraction,
                        coverScale = model.coverScale,
                        showTranslation = settings.showLyricsTranslation,
                        lyricCentered = settings.lyricCentered,
                        allowLyricSwitch = !model.radioMode,
                        lyricInset = PageSideInset + PlayerSpacing.ProgressSideInset,
                        alignment = Alignment.Center,
                        contentInset = stageInset,
                        coverOffsetY = coverOffset,
                        fixedCoverSize = if (env.compact) {
                            minOf(compactArtworkSize(maxWidth), compactCoverHeight).coerceAtLeast(0.dp)
                        } else {
                            minOf(
                                stageContentWidth,
                                (lockedHeight - stageExtend).coerceAtLeast(0.dp),
                            ) * stageFraction
                        },
                        lyricBottomReserve = stageExtend,
                        coverFlipEnabled = model.coverFlipEnabled,
                        coverFlipDirection = model.coverFlipDirection,
                    ),
                    viewport = LyricViewportSpec(
                        frameHeight = frameHeight,
                        topInset = lyricViewportTop,
                        bottomInset = lyricViewportBottom,
                        lyricBottomInset = if (!model.radioMode) {
                            (lyricViewportBottom - progressLead - ProgressShift)
                                .coerceAtLeast(0.dp)
                        } else {
                            null
                        },
                        centerOffset = lyricCenterOffset,
                        immersiveAlpha = immersiveAlpha,
                    ),
                    lyrics = model.lyrics,
                    currentIndex = model.lyricIndex,
                    lyricsLoading = model.lyricsLoading,
                    showLyrics = model.showLyrics,
                    onShowLyricsChange = model.onShowLyricsChange,
                    onPageProgress = {
                        lyricSlide = it
                        state.sheet.pageProgress = it
                    },
                    modifier = Modifier.fillMaxSize().offset(y = -titleLift),
                )

                if (!env.compact && !model.radioMode) {
                    PlayerChromeVisibility(
                        visible = model.chromeVisible,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                val e = model.reveal.controls.coerceIn(0f, 1f)
                                alpha = e
                                val p = state.sheet.progress.coerceIn(0f, 1f)
                                translationY = (1f - e) * 28.dp.toPx() +
                                    state.sheet.contentDriftY(p) +
                                    LyricsActionsVisualOffset.toPx()
                            },
                        enter = fadeIn(tween(ChromeFadeMs, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(ChromeFadeMs - 60, easing = LinearOutSlowInEasing)),
                    ) {
                        Column {
                            Spacer(Modifier.height(20.dp))
                            LyricsActionsRow(
                                alpha = if (model.radioMode) 0f else lyricSlide.coerceIn(0f, 1f),
                                slideFraction = if (model.radioMode) 1f else 1f - lyricSlide.coerceIn(0f, 1f),
                                haptic = SilentHapticFeedback,
                                onOpenLyricsSettings = actions.onOpenLyricsSettings,
                                modifier = Modifier.padding(horizontal = PageSideInset),
                            )
                        }
                    }
                }
            }

            PlayerTransport(
                state = state,
                track = track,
                actions = actions,
                scale = env.scale,
                reveal = model.reveal.controls,
                chromeVisible = model.chromeVisible,
                topSpacer = 0.dp,
                modifier = Modifier.padding(horizontal = PageSideInset),
                radioMode = model.radioMode,
                fetchingOnline = model.fetchingOnline,
                lyricSlide = lyricSlide,
                lyricsActionsInFlow = env.compact,
                lyricsActionsVerticalOffset = LyricsActionsVisualOffset,
                sheet = state.sheet,
            )
        }
    }
}
