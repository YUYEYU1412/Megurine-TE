package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility as ComposeAnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import moe.megurine.music.R
import moe.megurine.music.music.api.ListenMoeController
import moe.megurine.music.ui.components.FavoriteHeartRed
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.MoreCircle
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal object SilentHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

@Composable
internal fun PlayerPositionText(
    position: () -> Long,
) {
    Text(
        text = formatDuration(position()),
        color = PageTextSecondary,
        style = MiuixTheme.textStyles.footnote1,
    )
}

@Composable
internal fun PlayerTransport(
    state: PlayerState,
    track: PlayerTrack,
    actions: PlayerUiActions,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    reveal: Float = 1f,
    chromeVisible: Boolean = true,
    topSpacer: Dp = 0.dp,
    centerVertically: Boolean = false,
    radioMode: Boolean = false,
    fetchingOnline: Boolean = false,
    lyricSlide: Float = 1f,
    lyricsActionsVerticalOffset: Dp = LyricsActionsVisualOffset,
    lyricsActionsPersistent: Boolean = false,
    lyricsActionsInFlow: Boolean = true,
    title: (@Composable () -> Unit)? = null,
    sheet: PlayerSheetState? = null,
) {
    val appActions = LocalAppActions.current
    val haptic = SilentHapticFeedback
    val radio by ListenMoeController.state.collectAsStateWithLifecycle()
    val favorites by appActions.library.favorites.collectAsStateWithLifecycle()
    val durationMs by remember { derivedStateOf { state.playback.durationMs } }
    val playingSongId by remember { derivedStateOf { state.playback.song?.id ?: "" } }
    val playing by remember { derivedStateOf { state.isPlaying } }
    val playMode by remember { derivedStateOf { state.playMode } }
    val playingSong by remember { derivedStateOf { state.playback.song } }
    val radioSong = radio.song
    var radioPosition by remember { mutableLongStateOf(0L) }
    LaunchedEffect(radioMode, radioSong?.id) {
        if (!radioMode) {
            radioPosition = 0L
            return@LaunchedEffect
        }
        while (true) {
            radioPosition = ListenMoeController.positionMs()
            delay(500)
        }
    }
    val lyricsActionsAlpha by animateFloatAsState(
        targetValue = if (chromeVisible) 1f else 0f,
        animationSpec = tween(ChromeFadeMs, easing = FastOutSlowInEasing),
        label = "lyricsActionsAlpha",
    )

    Column(
        modifier = modifier.graphicsLayer {
            val e = reveal.coerceIn(0f, 1f)
            alpha = e
            val rise = if (sheet != null) {
                sheet.contentDriftY(sheet.progress.coerceIn(0f, 1f))
            } else {
                0f
            }
            translationY = (1f - e) * 28.dp.toPx() + rise
        },
        verticalArrangement = if (centerVertically) Arrangement.Center else Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        title?.invoke()
        if (topSpacer > 0.dp) Spacer(Modifier.height(topSpacer))

        val showLyricsActions = !radioMode
        val lyricsActions: @Composable () -> Unit = {
            val p = if (lyricsActionsPersistent) {
                lyricsActionsAlpha
            } else {
                lyricSlide.coerceIn(0f, 1f)
            }
            LyricsActionsRow(
                alpha = p,
                slideFraction = if (lyricsActionsPersistent) 0f else 1f - p,
                haptic = haptic,
                onOpenLyricsSettings = actions.onOpenLyricsSettings,
                verticalOffset = lyricsActionsVerticalOffset,
            )
        }
        if (lyricsActionsPersistent && showLyricsActions) {
            lyricsActions()
            Spacer(Modifier.height(PlayerSpacing.ProgressToTime))
        }
        Column(modifier = Modifier.playerChromeVisibility(chromeVisible)) {
            val progressDurationMs = if (radioMode) {
                radioSong?.durationMs ?: 0L
            } else {
                durationMs.takeIf { it > 0L } ?: track.durationMs
            }
            Column {
                if (!lyricsActionsPersistent) {
                    if (lyricsActionsInFlow && showLyricsActions) lyricsActions()
                    if (showLyricsActions) Spacer(Modifier.height(PlayerSpacing.ProgressToTime))
                }

                val progressPosition = remember(radioMode) {
                    { if (radioMode) radioPosition else state.positionMs }
                }
                val progressSeek = remember(radioMode) {
                    { target: Long -> if (!radioMode) state.seekTo(target) }
                }
                PlayerProgressBar(
                    positionMs = progressPosition,
                    durationMs = progressDurationMs,
                    playbackIteration = playingSongId,
                    enabled = chromeVisible && !radioMode,
                    onSeek = progressSeek,
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = ProgressShift)
                        .padding(horizontal = PlayerSpacing.ProgressSideInset),
                )
                Spacer(Modifier.height(PlayerSpacing.ProgressToTime))
                val outputDevice = rememberPlaybackOutputDevice()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = ProgressShift - 6.dp)
                        .padding(horizontal = PlayerSpacing.ProgressSideInset),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        PlayerPositionText(
                            position = { if (radioMode) radioPosition else state.positionMs },
                        )
                        Text(
                            text = formatDuration(progressDurationMs),
                            color = PageTextSecondary,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                    PlaybackOutputDeviceLabel(
                        device = outputDevice,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                Spacer(Modifier.height(PlayerSpacing.TimeToControls))
            }
        }

        val ctrlIcon = 26.dp
        val ctrlBox = 56.dp * scale
        val ctrlGap = PlayerSpacing.MainControlGap * scale
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = playerControlsVerticalOffset(scale)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            ComposeAnimatedVisibility(
                visible = !radioMode,
                enter = fadeIn(tween(300)) + expandHorizontally(tween(300, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(150)) + shrinkHorizontally(tween(200, easing = FastOutSlowInEasing)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TrackSkipButton(
                        isNext = false,
                        tint = ControlTint,
                        iconSize = ctrlIcon,
                        boxSize = ctrlBox,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            state.previous()
                        },
                    )
                    Spacer(Modifier.size(ctrlGap))
                }
            }
            PlayPauseButton(
                playing = playing,
                tint = ControlTint,
                boxSize = 64.dp * scale,
                iconSize = 42.dp,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    state.togglePlayPause()
                },
                onLongClick = actions.onToggleImmersive,
            )
            ComposeAnimatedVisibility(
                visible = !radioMode,
                enter = fadeIn(tween(300)) + expandHorizontally(tween(300, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(150)) + shrinkHorizontally(tween(200, easing = FastOutSlowInEasing)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.size(ctrlGap))
                    TrackSkipButton(
                        isNext = true,
                        tint = ControlTint,
                        iconSize = ctrlIcon,
                        boxSize = ctrlBox,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            state.next()
                        },
                    )
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth().playerChromeVisibility(chromeVisible)) {
            Spacer(Modifier.height(PlayerSpacing.ControlsToFunctions))
            AnimatedContent(
                targetState = radioMode,
                transitionSpec = {
                    fadeIn(tween(320, delayMillis = 60)) togetherWith fadeOut(tween(180))
                },
                label = "transportFunctions",
            ) { radio ->
                if (radio) {
                    RadioActionsRow(
                        haptic = haptic,
                        scale = scale,
                        fetching = fetchingOnline,
                        onOpenQueue = actions.onOpenQueue,
                        onFetchOnline = actions.onFetchOnline,
                    )
                } else {
                    val fnIcon = 23.dp
                    val fnBox = 44.dp * scale
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PlayerSpacing.FunctionRowInset),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayModeButton(
                            mode = playMode,
                            boxSize = fnBox,
                            iconScale = 1f,
                            enabled = chromeVisible,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                state.cyclePlayMode()
                            },
                        )
                        val isFavorite = playingSong?.let { song ->
                            favorites.any { it.id == song.id }
                        } == true
                        PageIconButton(
                            description = if (isFavorite) "取消收藏" else "加入收藏",
                            iconSize = fnIcon,
                            content = {
                                AnimatedContent(
                                    targetState = isFavorite,
                                    transitionSpec = { playerControlIconTransition() },
                                    label = "playerFavoriteHeart",
                                ) { liked ->
                                    Image(
                                        imageVector = if (liked) {
                                            MiuixIcons.Symbol.FavoritesFill.toImageVector(SymbolWeights.Demibold)
                                        } else {
                                            MiuixIcons.Symbol.Favorites.toImageVector(SymbolWeights.Demibold)
                                        },
                                        contentDescription = if (liked) "取消收藏" else "加入收藏",
                                        modifier = Modifier.size(fnIcon),
                                        colorFilter = ColorFilter.tint(
                                            if (liked) FavoriteHeartRed else ControlTintDim,
                                        ),
                                    )
                                }
                            },
                            boxSize = fnBox,
                            enabled = chromeVisible && playingSong != null,
                            onClick = {
                                val song = playingSong ?: return@PageIconButton
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                appActions.library.toggleFavorite(song)
                            },
                        )
                        if (playingSong != null) {
                            PageIconButton(
                                imageVector = MiuixIcons.Symbol.Audio.toImageVector(SymbolWeights.Demibold),
                                description = "播放设置",
                                iconSize = 24.dp,
                                tint = ControlTintDim,
                                boxSize = fnBox,
                                enabled = chromeVisible,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    actions.onOpenPlaybackSettings()
                                },
                            )
                        } else {
                            Spacer(Modifier.size(fnBox))
                        }
                        PageIconButton(
                            imageVector = MiuixIcons.Symbol.Playlist.toImageVector(SymbolWeights.Demibold),
                            description = "播放列表",
                            iconSize = 24.dp,
                            tint = ControlTintDim,
                            boxSize = fnBox,
                            enabled = chromeVisible,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                actions.onOpenQueue()
                            },
                        )
                        PageIconButton(
                            imageVector = MiuixIcons.Symbol.MoreCircle.toImageVector(SymbolWeights.Demibold),
                            description = "更多",
                            iconSize = 24.dp,
                            tint = ControlTintDim,
                            boxSize = fnBox,
                            enabled = chromeVisible,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                actions.onMore()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RadioActionsRow(
    haptic: HapticFeedback,
    scale: Float,
    fetching: Boolean,
    onOpenQueue: () -> Unit,
    onFetchOnline: () -> Unit,
) {
    val box = 44.dp * scale
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageIconButton(
            imageVector = MiuixIcons.Symbol.Playlist.toImageVector(SymbolWeights.Demibold),
            description = "播放队列",
            iconSize = 22.dp,
            tint = ControlTintDim,
            boxSize = box,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onOpenQueue()
            },
        )
        Spacer(Modifier.width(14.dp))
        PageIconButton(
            imageVector = MiuixIcons.Symbol.Forward.toImageVector(SymbolWeights.Demibold),
            description = "从音源中搜索对应歌曲",
            iconSize = 22.dp,
            tint = if (fetching) ControlTintDim.copy(alpha = 0.35f) else ControlTintDim,
            boxSize = box,
            onClick = {
                if (fetching) return@PageIconButton
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onFetchOnline()
            },
        )
        Spacer(Modifier.width(22.dp * scale + 1.875.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_listen_moe),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "来自LISTEN.moe",
                color = PageTextSecondary,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
internal fun LyricsActionsRow(
    alpha: Float,
    slideFraction: Float,
    haptic: HapticFeedback,
    onOpenLyricsSettings: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    verticalOffset: Dp = 0.dp,
) {
    val appActions2 = LocalAppActions.current
    val lyricsSettings by appActions2.library.settings.collectAsStateWithLifecycle()
    Row(
        modifier = modifier
            .then(if (compact) Modifier else Modifier.fillMaxWidth())
            .graphicsLayer {
                this.alpha = alpha
                translationY = verticalOffset.toPx()
                if (!compact) translationX = slideFraction * size.width
            }
            .then(
                if (compact) Modifier else Modifier.padding(horizontal = PlayerSpacing.ProgressSideInset),
            ),
        horizontalArrangement = if (compact) Arrangement.End else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageIconButton(
            imageVector = MiuixIcons.Symbol.EditSubtitle.toImageVector(SymbolWeights.Demibold),
            description = "歌词设置",
            iconSize = LyricsActionsIconSize,
            tint = ControlTintDim,
            boxSize = LyricsActionsHeight,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onOpenLyricsSettings()
            },
        )
        Spacer(Modifier.width(LyricsInlineIconGap))
        PageIconButton(
            description = "歌词翻译",
            content = {
                AnimatedContent(
                    targetState = lyricsSettings.showLyricsTranslation,
                    transitionSpec = { playerControlIconTransition() },
                    label = "lyricsTranslationFeedback",
                ) { translationOn ->
                    Image(
                        imageVector = MiuixIcons.Symbol.Translate.toImageVector(SymbolWeights.Demibold),
                        contentDescription = "歌词翻译",
                        modifier = Modifier.size(LyricsActionsIconSize),
                        colorFilter = ColorFilter.tint(
                            if (translationOn) ControlTint else ControlTint.copy(alpha = 0.45f),
                        ),
                    )
                }
            },
            iconSize = LyricsActionsIconSize,
            boxSize = LyricsActionsHeight,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                appActions2.library.setShowLyricsTranslation(!lyricsSettings.showLyricsTranslation)
            },
        )
    }
}
