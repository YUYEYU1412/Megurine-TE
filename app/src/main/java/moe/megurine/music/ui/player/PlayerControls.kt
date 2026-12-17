package moe.megurine.music.ui.player
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.LruCache
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility as ComposeAnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.R
import moe.megurine.music.music.CloudTags
import moe.megurine.music.music.ListenMoeController
import moe.megurine.music.music.LocalLyrics
import moe.megurine.music.music.LyricLine
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.PlayMode
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.buildLyrics
import moe.megurine.music.music.currentLineIndex
import moe.megurine.music.ui.components.CoverPickerSheet
import moe.megurine.music.ui.components.FavoriteHeartRed
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.components.LyricPickerSheet
import moe.megurine.music.ui.components.SheetCardAlpha
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.screens.LyricsFontRows
import moe.megurine.music.ui.screens.LyricsPositionRows
import moe.megurine.music.ui.screens.TitlePositionRow
import moe.megurine.music.ui.utils.WindowFocusState
import moe.megurine.music.ui.utils.applyThemeAwareSystemBars
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.isCompactWindow
import moe.megurine.music.ui.utils.rememberImmersiveCoverAllowed
import moe.megurine.music.ui.utils.rememberWindowSizeDp
import moe.megurine.music.ui.utils.saveCoverOnLongPress
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.MoreCircle
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec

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

internal object SilentHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

@Composable
internal fun PlayerTransport(
    state: HyperPlayerState,
    track: PlayerTrack,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    reveal: Float = 1f,
    chromeVisible: Boolean = true,
    topSpacer: Dp = 0.dp,
    centerVertically: Boolean = false,
    radioMode: Boolean = false,
    onFetchOnline: () -> Unit = {},
    fetchingOnline: Boolean = false,
    onToggleImmersive: () -> Unit = {},
    lyricSlide: Float = 1f,
    lyricsActionsPersistent: Boolean = false,
    lyricsActionsInFlow: Boolean = true,
    onOpenLyricsSettings: () -> Unit = {},
    title: (@Composable () -> Unit)? = null,
    sheet: PlayerSheetState? = null,
) {
    val radio by ListenMoeController.state.collectAsState()
    val favorites by MusicLibrary.favorites.collectAsState()
    val lyricsSettings by MusicLibrary.settings.collectAsState()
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
                onOpenLyricsSettings = onOpenLyricsSettings,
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
                HyperProgressBar(
                    positionMs = progressPosition,
                    durationMs = progressDurationMs,
                    playbackIteration = playingSongId,
                    enabled = chromeVisible && !radioMode,
                    onSeek = progressSeek,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerSpacing.ProgressSideInset),
                )
                Spacer(Modifier.height(PlayerSpacing.ProgressToTime))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()

                        .offset(y = (-6).dp)
                        .padding(horizontal = PlayerSpacing.ProgressSideInset),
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

                Spacer(Modifier.height(PlayerSpacing.TimeToControls))
            }
        }

        val ctrlIcon = 26.dp
        val ctrlBox = 56.dp * scale
        val ctrlGap = PlayerSpacing.MainControlGap * scale
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-8).dp),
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
                onLongClick = onToggleImmersive,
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
                            onOpenQueue = onOpenQueue,
                            onFetchOnline = onFetchOnline,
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
                                    MusicLibrary.toggleFavorite(song)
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
                                        onOpenPlaybackSettings()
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
                                    onOpenQueue()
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
                                    onMore()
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

internal fun copyTrackInfo(context: Context, track: PlayerTrack) {
    val text = track.title + " - " + track.artist
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("歌曲信息", text))
    Toast.makeText(context, "已将信息复制到剪贴板", Toast.LENGTH_SHORT).show()
}

@Composable
internal fun rememberTrackCopyAction(track: PlayerTrack, enabled: Boolean): (() -> Unit)? {
    val context = LocalContext.current
    val action = remember(context, track.title, track.artist) {
        { copyTrackInfo(context, track) }
    }
    return if (enabled) action else null
}

@Composable
internal fun PlayerTitle(
    track: PlayerTrack,
    revealHeader: Float,
    modifier: Modifier = Modifier,
    centered: Boolean = true,
    sheet: PlayerSheetState? = null,

    direction: Int = 1,
    onLongPress: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val titleFontSize = with(density) { (23.sp.toPx() - 2f).toSp() }
    val artistFontSize = with(density) {
        val base = MiuixTheme.textStyles.footnote1.fontSize
        if (base == TextUnit.Unspecified) 13.sp else (base.toPx() + 2f).toSp()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onLongPress == null) {
                    Modifier
                } else {
                    Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onLongClick = onLongPress,
                        onClick = {},
                    )
                },
            )
            .graphicsLayer {
                val e = revealHeader.coerceIn(0f, 1f)

                val p = sheet?.progress?.coerceIn(0f, 1f) ?: 1f
                val contentAlpha = if (sheet != null) easeOutCubic((p - 0.1f) / 0.5f) else 1f
                alpha = e * contentAlpha
                val drift = if (sheet != null) sheet.contentDriftY(p) else 0f
                translationY = (1f - e) * -14.dp.toPx() + drift
            },
    ) {
        val sideInset = PlayerSpacing.ProgressSideInset
        val header = PlayerTitleContent(
            key = trackTitleKey(track),
            title = track.title,
            artist = track.artist,
            direction = direction,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = sideInset),
        ) {
            Box(
                modifier = Modifier
                    .expandLeftForMarquee(PlayerTitleEdgeFadeWidth)
                    .fillMaxWidth()
                    .playerHeaderEdgeMask(),
            ) {
                AnimatedContent(
                    targetState = header,
                    contentKey = { it.key },
                    transitionSpec = {
                        slideInHorizontally(tween(PlayerTitleSlideMs)) {
                            it * targetState.direction
                        }.togetherWith(
                            slideOutHorizontally(tween(PlayerTitleSlideMs)) {
                                -it * targetState.direction
                            },
                        ).using(null)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "playerTitleTrack",
                ) { target ->
                    var titleLineWidth by remember { mutableFloatStateOf(0f) }
                    var artistLineWidth by remember { mutableFloatStateOf(0f) }
                    val titleAlign by animateFloatAsState(
                        targetValue = if (centered) 1f else 0f,
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                        label = "playerTitleLineAlign",
                    )
                    val artistAlign by animateFloatAsState(
                        targetValue = if (centered) 1f else 0f,
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                        label = "playerArtistLineAlign",
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = target.title,
                            color = PageTextPrimary,
                            fontSize = titleFontSize,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { titleLineWidth = it.getLineRight(0) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = PlayerTitleEdgeFadeWidth)
                                .graphicsLayer {
                                    translationX = ((size.width - titleLineWidth) / 2f) * titleAlign
                                },
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = target.artist,
                            color = PageTextSecondary,
                            style = MiuixTheme.textStyles.footnote1,
                            fontSize = artistFontSize,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { artistLineWidth = it.getLineRight(0) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = PlayerTitleEdgeFadeWidth)
                                .graphicsLayer {
                                    translationX = ((size.width - artistLineWidth) / 2f) * artistAlign
                                },
                        )
                    }
                }
            }
        }
    }
}

internal const val PlayerTitleSlideMs = 400
internal val PlayerTitleEdgeFadeWidth = 12.dp

internal fun trackTitleKey(track: PlayerTrack): String = track.title + "\u0000" + track.artist

internal fun Modifier.playerHeaderEdgeMask(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val fadeWidth = PlayerTitleEdgeFadeWidth.toPx()
        val edgeFraction = (
            fadeWidth / size.width.coerceAtLeast(1f)
        ).coerceIn(0f, 0.18f)
        val edgeMask = Brush.horizontalGradient(
            0f to Color.Transparent,
            edgeFraction to Color.Black,
            1f - edgeFraction to Color.Black,
            1f to Color.Transparent,
        )
        onDrawWithContent {
            drawContent()
            drawRect(edgeMask, blendMode = BlendMode.DstIn)
        }
    }

internal fun Modifier.expandLeftForMarquee(extra: Dp): Modifier = layout { measurable, constraints ->
    val extraPx = extra.roundToPx()
    val expandedConstraints = constraints.copy(
        minWidth = constraints.minWidth + extraPx,
        maxWidth = constraints.maxWidth + extraPx,
    )
    val placeable = measurable.measure(expandedConstraints)
    layout(constraints.maxWidth, placeable.height) {
        placeable.placeRelative(-extraPx, 0)
    }
}

@Composable
internal fun rememberTrackSwitchFreeze(track: PlayerTrack): Boolean {
    val key = remember(track) { trackTitleKey(track) }
    var switching by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (!armed) {
            armed = true
            return@LaunchedEffect
        }
        switching = true
        delay(PlayerTitleSlideMs.toLong())
        switching = false
    }
    return switching
}

internal data class PlayerTitleContent(
    val key: String,
    val title: String,
    val artist: String,
    val direction: Int,
)

internal val PlayModeVectorIconSize = 25.dp

@Composable
internal fun PlayModeButton(
    mode: PlayMode,
    onClick: () -> Unit,
    boxSize: Dp = 44.dp,
    iconScale: Float = 1f,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .size(boxSize)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = { playerControlIconTransition() },
            label = "playModeIcon",
        ) { target ->
            val description = when (target) {
                PlayMode.ORDER -> "列表循环"
                PlayMode.SHUFFLE -> "随机播放"
                PlayMode.REPEAT_ONE -> "单曲循环"
            }
            if (target == PlayMode.ORDER) {
                Image(
                    imageVector = RepeatAllIcon,
                    contentDescription = description,
                    modifier = Modifier.size(PlayModeVectorIconSize * iconScale),
                    colorFilter = ColorFilter.tint(ControlTintDim),
                )
            } else {
                Image(
                    imageVector = if (target == PlayMode.SHUFFLE) ShuffleIcon else RepeatOneIcon,
                    contentDescription = description,
                    modifier = Modifier.size(PlayModeVectorIconSize * iconScale),
                    colorFilter = ColorFilter.tint(ControlTintDim),
                )
            }
        }
    }
}

internal val LyricsInlineIconGap = 10.dp

@Composable
internal fun LyricsActionsRow(
    alpha: Float,
    slideFraction: Float,
    haptic: HapticFeedback,
    onOpenLyricsSettings: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val lyricsSettings by MusicLibrary.settings.collectAsState()
    Row(
        modifier = modifier
            .then(if (compact) Modifier else Modifier.fillMaxWidth())
            .graphicsLayer {
                this.alpha = alpha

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
            iconSize = 26.dp,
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
                        modifier = Modifier.size(26.dp),
                        colorFilter = ColorFilter.tint(
                            if (translationOn) ControlTint else ControlTint.copy(alpha = 0.45f),
                        ),
                    )
                }
            },
            iconSize = 26.dp,
            boxSize = LyricsActionsHeight,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                MusicLibrary.setShowLyricsTranslation(!lyricsSettings.showLyricsTranslation)
            },
        )
    }
}

@Composable
internal fun PageIconButton(
    description: String,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    imageVector: ImageVector? = null,
    content: (@Composable () -> Unit)? = null,
    boxSize: Dp = 44.dp,
    tint: Color = ControlTint,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(boxSize)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (content != null) {
            content()
        } else {
            Image(
                imageVector = requireNotNull(imageVector),
                contentDescription = description,
                modifier = Modifier.size(iconSize),
                colorFilter = ColorFilter.tint(tint),
            )
        }
    }
}

internal val PlayerProgressIdleHeight = 4.5.dp
internal val PlayerProgressPressedHeight = 9.5.dp
internal val PlayerProgressTouchHeight = 28.dp

internal fun progressGestureIsDrag(
    horizontalDistancePx: Float,
    touchSlopPx: Float,
): Boolean = abs(horizontalDistancePx) >= touchSlopPx

internal fun playerProgressSeekPosition(
    anchorPositionMs: Long,
    horizontalDistancePx: Float,
    widthPx: Int,
    durationMs: Long,
    rtl: Boolean,
): Long {
    if (widthPx <= 0) return anchorPositionMs
    val fraction = horizontalDistancePx.toDouble() / widthPx
    val offset = fraction * durationMs * if (rtl) -1 else 1
    return (anchorPositionMs + offset).roundToLong().coerceIn(0L, durationMs)
}

@Composable
internal fun HyperProgressBar(
    positionMs: () -> Long,
    durationMs: Long,
    playbackIteration: Any?,
    enabled: Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val interactionEnabled = enabled && durationMs > 0L
    var seekPositionMs by remember { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentPositionMs by rememberUpdatedState(positionMs)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current

    val progressSettings by MusicLibrary.settings.collectAsState()
    val lightFlow = progressSettings.playerBackground == "flow" && when (progressSettings.flowStyle) {
        "dark" -> false
        "light" -> true
        else -> !isAppDarkTheme()
    }
    val trackColor = PageTextPrimary.copy(alpha = 0.19f)
    val fallbackColor = PageTextPrimary.copy(alpha = 0.82f)

    val displayedPosition = remember(currentPositionMs, safeDuration) {
        { if (isSeeking) seekPositionMs else currentPositionMs().coerceIn(0L, safeDuration) }
    }
    val progress = remember(displayedPosition, safeDuration) {
        { (displayedPosition() / safeDuration.toFloat()).coerceIn(0f, 1f) }
    }
    val indicatorHeight = animateDpAsState(
        targetValue = if (isSeeking) PlayerProgressPressedHeight else PlayerProgressIdleHeight,
        animationSpec = spring(
            dampingRatio = 0.55f,
            stiffness = 620f,
        ),
        label = "playerProgressPressedHeight",
    )

    Box(
        modifier = modifier
            .height(PlayerProgressTouchHeight)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress(), 0f..1f)
                if (interactionEnabled) {
                    setProgress { targetProgress ->
                        seekPositionMs = (
                            targetProgress.coerceIn(0f, 1f).toDouble() * safeDuration
                            ).roundToLong()
                        currentOnSeek(seekPositionMs)
                        true
                    }
                }
            }
            .pointerInput(interactionEnabled, safeDuration, rtl, playbackIteration) {
                if (!interactionEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val anchorPositionMs = currentPositionMs().coerceIn(0L, safeDuration)
                    seekPositionMs = anchorPositionMs
                    isSeeking = true
                    down.consume()
                    var isDragging = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) {
                                break
                            }
                            val horizontalDistance = change.position.x - down.position.x
                            if (!isDragging) {
                                val verticalDistance = abs(change.position.y - down.position.y)
                                if (verticalDistance > abs(horizontalDistance) &&
                                    verticalDistance >= viewConfiguration.touchSlop
                                ) {
                                    break
                                }
                                isDragging = progressGestureIsDrag(
                                    horizontalDistance,
                                    viewConfiguration.touchSlop,
                                )
                            }
                            val dragTarget = if (isDragging) {
                                playerProgressSeekPosition(
                                    anchorPositionMs,
                                    horizontalDistance,
                                    size.width,
                                    safeDuration,
                                    rtl,
                                )
                            } else {
                                null
                            }
                            if (!change.pressed) {
                                val elapsed = change.uptimeMillis - down.uptimeMillis
                                val target = dragTarget ?: if (elapsed < viewConfiguration.longPressTimeoutMillis) {
                                    playerProgressSeekPosition(
                                        if (rtl) safeDuration else 0L,
                                        down.position.x,
                                        size.width,
                                        safeDuration,
                                        rtl,
                                    )
                                } else {
                                    null
                                }
                                change.consume()
                                if (target != null) currentOnSeek(target)
                                break
                            }
                            if (dragTarget != null) seekPositionMs = dragTarget
                            change.consume()
                        }
                    } finally {
                        isSeeking = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        GlowProgress(
            progress = progress,
            trackHeightPx = { with(density) { indicatorHeight.value.toPx() } },
            modifier = Modifier.fillMaxSize(),
            content = PageTextPrimary,
            track = trackColor,
            fallback = fallbackColor,
            glow = !lightFlow,
        )
    }
}

internal fun <S> AnimatedContentTransitionScope<S>.playerControlIconTransition() =
    (
        fadeIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing)) +
            scaleIn(
                tween(180, delayMillis = 130, easing = LinearOutSlowInEasing),
                initialScale = 0.6f,
            )
        ).togetherWith(
        fadeOut(tween(120, delayMillis = 20, easing = LinearEasing)) +
            scaleOut(tween(140, easing = LinearOutSlowInEasing), targetScale = 0.5f),
    )

internal const val SHUFFLE_PATH =
    "M17.5,2.749V4.225C14.37,4.942 11.8,7.308 10.89,10.494L10.187,12.956C9.334,15.942 " +
        "6.605,18 3.5,18C2.948,18 2.5,18.448 2.5,19C2.5,19.552 2.948,20 3.5,20C7.498,20 " +
        "11.012,17.35 12.11,13.506L12.813,11.044C13.476,8.723 15.274,6.962 17.5,6.293V7.251C17.5,7.665 " +
        "17.854,8 18.291,8C18.453,8 18.611,7.953 18.744,7.866L22.161,5.614C22.52,5.378 22.608,4.911 " +
        "22.358,4.572C22.304,4.499 22.238,4.436 22.161,4.386L18.744,2.134C18.385,1.898 17.892,1.982 " +
        "17.642,2.321C17.549,2.446 17.5,2.596 17.5,2.749ZM3.5,4C6.153,4 8.593,5.167 10.255,7.076C9.862,7.694 " +
        "9.528,8.357 9.262,9.059C7.994,7.184 5.855,6 3.5,6C2.948,6 2.5,5.552 2.5,5C2.5,4.448 2.948,4 " +
        "3.5,4ZM17.5,19.774C15.64,19.349 13.978,18.341 12.745,16.924C13.138,16.306 13.472,15.642 " +
        "13.738,14.941C14.634,16.266 15.965,17.246 17.5,17.707V16.749C17.5,16.596 17.549,16.447 " +
        "17.642,16.321C17.892,15.982 18.385,15.898 18.744,16.134L22.161,18.386C22.238,18.436 22.304,18.499 " +
        "22.358,18.572C22.608,18.912 22.52,19.378 22.161,19.614L18.744,21.866C18.611,21.953 18.453,22 " +
        "18.291,22C17.854,22 17.5,21.665 17.5,21.251V19.774Z"

internal const val REPEAT_ONE_STROKE_TOP = "M2.5,9C2.5,6.791 4.291,5 6.5,5H18.5"
internal const val REPEAT_ONE_ARROW_TOP =
    "M16.5,2.749V7.251C16.5,7.665 16.854,8 17.291,8C17.453,8 17.611,7.953 17.744,7.866L21.161,5.614C21.52,5.378 " +
        "21.608,4.911 21.358,4.572C21.304,4.499 21.238,4.436 21.161,4.386L17.744,2.134C17.385,1.898 16.892,1.982 " +
        "16.642,2.321C16.549,2.446 16.5,2.596 16.5,2.749Z"
internal const val REPEAT_ONE_ARROW_BOTTOM =
    "M7.5,16.749V21.251C7.5,21.665 7.146,22 6.709,22C6.547,22 6.389,21.953 6.256,21.866L2.839,19.614C2.48,19.378 " +
        "2.392,18.912 2.642,18.572C2.696,18.499 2.762,18.436 2.839,18.386L6.256,16.134C6.615,15.898 7.108,15.982 " +
        "7.358,16.321C7.45,16.447 7.5,16.596 7.5,16.749Z"
internal const val REPEAT_ONE_STROKE_BOTTOM = "M21.5,15C21.5,17.209 19.709,19 17.5,19H5.5"
internal const val REPEAT_ONE_DIGIT =
    "M11.875,14.533C11.875,14.978 12.236,15.338 12.681,15.338C13.126,15.338 13.486,14.978 13.486,14.533V10C13.486,9.448 " +
        "13.038,9 12.486,9H12.236C12.081,9 11.928,9.036 11.789,9.106L11,9.5L10.616,9.692C10.254,9.873 10.106,10.382 " +
        "10.237,10.765C10.397,11.23 10.875,11.356 11.333,11.18L11.788,11.005C11.796,11.002 11.803,11.001 11.811,11.001C11.847,11.001 " +
        "11.875,11.03 11.875,11.065V14.533Z"

val ShuffleIcon: ImageVector by lazy {
    ImageVector.Builder("Shuffle", 24.dp, 24.dp, 24f, 24f)
        .addPath(
            pathData = addPathNodes(SHUFFLE_PATH),
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        )
        .build()
}

val RepeatOneIcon: ImageVector by lazy {
    ImageVector.Builder("RepeatOne", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = addPathNodes(REPEAT_ONE_STROKE_TOP),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        )
        addPath(
            pathData = addPathNodes(REPEAT_ONE_ARROW_TOP),
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        )
        addPath(
            pathData = addPathNodes(REPEAT_ONE_ARROW_BOTTOM),
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        )
        addPath(
            pathData = addPathNodes(REPEAT_ONE_STROKE_BOTTOM),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        )
        addPath(
            pathData = addPathNodes(REPEAT_ONE_DIGIT),
            fill = SolidColor(Color.Black),
        )
    }.build()
}

val RepeatAllIcon: ImageVector by lazy {
    ImageVector.Builder("RepeatAll", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = addPathNodes(REPEAT_ONE_STROKE_TOP),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        )
        addPath(
            pathData = addPathNodes(REPEAT_ONE_ARROW_TOP),
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        )
        addPath(
            pathData = addPathNodes(REPEAT_ONE_ARROW_BOTTOM),
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.EvenOdd,
        )
        addPath(
            pathData = addPathNodes(REPEAT_ONE_STROKE_BOTTOM),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        )
    }.build()
}
