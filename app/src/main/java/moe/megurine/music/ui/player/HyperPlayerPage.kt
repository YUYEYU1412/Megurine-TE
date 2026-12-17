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

internal object PlayerPagePalette {
    var lightMode by mutableStateOf(false)
        private set

    fun setLight(value: Boolean) {
        if (lightMode != value) lightMode = value
    }

    val primary: Color get() = if (lightMode) Color(0xFF15151A) else Color.White
    val secondary: Color get() = primary.copy(alpha = 0.66f)
    val controlDim: Color get() = primary.copy(alpha = 0.78f)
}

internal val PageTextPrimary: Color get() = PlayerPagePalette.primary
internal val PageTextSecondary: Color get() = PlayerPagePalette.secondary
internal val ControlTint: Color get() = PlayerPagePalette.primary
internal val ControlTintDim: Color get() = PlayerPagePalette.controlDim

internal val PlayerSideMargin = 35.dp

internal val PageSideInset = 18.dp

internal object PlayerSpacing {
    val ProgressSideInset = PlayerSideMargin - PageSideInset
    val ProgressToTime = 4.dp
    val TimeToControls = 20.dp
    val ControlsToFunctions = 16.dp
    val MainControlGap = 20.dp

    val FunctionRowInset = PlayerSideMargin - PageSideInset
}

internal val LyricsActionsHeight = 30.dp

private val ParsedLyricCache = object : LruCache<String, List<LyricLine>>(8) {
    override fun sizeOf(key: String, value: List<LyricLine>): Int = 1
}

internal val LandscapeSideInset = 24.dp
internal val LandscapePaneSpacing = 16.dp
internal val LandscapeLyricInset = 24.dp
internal const val LandscapeArtworkWeight = 0.45f
internal const val LandscapeCoverFraction = 0.92f

internal const val ChromeFadeMs = 220

private const val FlingVelocityThreshold = 240f

data class PlayerReveal(
    val header: Float = 1f,
    val cover: Float = 1f,
    val controls: Float = 1f,
)

@Composable
fun HyperPlayerPageContent(
    state: HyperPlayerState,
    modifier: Modifier = Modifier,
    reveal: PlayerReveal = PlayerReveal(),
    onOpenQueue: () -> Unit = {},
    onMore: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
) {
    val systemHaptic = LocalHapticFeedback.current
    val haptic = SilentHapticFeedback
    val context = LocalContext.current
    val radio by ListenMoeController.state.collectAsState()
    val track by remember { derivedStateOf { state.track } }
    val playbackSong by remember { derivedStateOf { state.playback.song } }
    val settings by MusicLibrary.settings.collectAsState()

    val playerSafePadding = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout).asPaddingValues()
    val statusBarPadding = playerSafePadding.calculateTopPadding().coerceAtLeast(26.dp)
    val navBarPadding = playerSafePadding.calculateBottomPadding().coerceAtLeast(16.dp)
    val contentTopPadding = statusBarPadding + 26.dp

    val flowMode = settings.playerBackground == "flow"
    val flowDark = when (settings.flowStyle) {
        "dark" -> true
        "light" -> false
        else -> isAppDarkTheme()
    }
    SideEffect { PlayerPagePalette.setLight(flowMode && !flowDark) }
    val lightSystemBars = flowMode && !flowDark
    DisposableEffect(lightSystemBars) {
        val activity = context as? Activity
        if (lightSystemBars) activity?.applyThemeAwareSystemBars(false)
        onDispose { if (lightSystemBars) activity?.applyThemeAwareSystemBars() }
    }

    val circular = settings.coverCircular && !settings.immersiveCover
    val pageCorner = if (circular) CoverCircleCorner else PlayPageCoverCorner

    var showLyrics by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var showLyricPicker by remember { mutableStateOf(false) }
    var showPlaybackSheet by remember { mutableStateOf(false) }
    var showCoverPicker by remember { mutableStateOf(false) }

    state.onPickCover = { if (state.canPickCover) showCoverPicker = true }

    val radioActive by remember(radio.active) {
        derivedStateOf { radio.active || state.playback.radio }
    }
    val lyricSong = playbackSong

    val dropEmptyLyricLines = settings.dropEmptyLyricLines

    val lyricKey = lyricSong
        ?.let { "${it.id}@${StreamApi.lyricTag(it)}" }
        .orEmpty()
    val parsedLyricKey = if (!radioActive && lyricKey.isNotEmpty()) {
        "$lyricKey|$dropEmptyLyricLines"
    } else {
        ""
    }
    val cachedLyrics = remember(parsedLyricKey) {
        if (parsedLyricKey.isEmpty()) null else ParsedLyricCache.get(parsedLyricKey)
    }

    val loadedLyrics = remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    val loadedSongKey = remember { mutableStateOf("") }

    val retainedLyrics = remember { mutableStateOf<List<LyricLine>>(emptyList()) }

    val lyricFetching = remember { mutableStateOf(false) }
    LaunchedEffect(lyricKey, radioActive, dropEmptyLyricLines) {
        if (radioActive) {
            loadedLyrics.value = emptyList()
            loadedSongKey.value = ""
            lyricFetching.value = false
            return@LaunchedEffect
        }
        val song = lyricSong
        if (song == null) {
            loadedLyrics.value = emptyList()
            loadedSongKey.value = ""
            lyricFetching.value = false
            return@LaunchedEffect
        }
        val cacheKey = "$lyricKey|$dropEmptyLyricLines"
        ParsedLyricCache.get(cacheKey)?.let {
            loadedLyrics.value = it
            loadedSongKey.value = lyricKey
            lyricFetching.value = false
            return@LaunchedEffect
        }
        lyricFetching.value = true
        
        
        
        val parsed = withContext(Dispatchers.IO) {
            val data = StreamApi.cachedLyric(song) ?: when {
                song.isLocal -> runCatching {
                    LocalLyrics.read(context, song)
                }.getOrNull()?.also { StreamApi.cacheLyric(song, it) }
                song.isCloud -> runCatching {
                    CloudTags.lyric(context, song.remotePath)
                }.getOrNull()?.also { StreamApi.cacheLyric(song, it) }
                else -> runCatching { StreamApi.fullLyric(song) }.getOrNull()
            }
            if (data == null) {
                null
            } else {
                withContext(Dispatchers.Default) {
                    buildLyrics(
                        data.lyric,
                        data.translation,
                        data.roman,
                        dropEmptyLines = dropEmptyLyricLines,
                        wordByWord = true,
                    )
                }
            }
        }
        if (parsed != null) ParsedLyricCache.put(cacheKey, parsed)

        val liveKey = state.playback.song
            ?.let { "${it.id}@${StreamApi.lyricTag(it)}" }
            .orEmpty()
        if (liveKey == lyricKey) {
            loadedLyrics.value = parsed ?: emptyList()
            loadedSongKey.value = lyricKey
            lyricFetching.value = false
        }
    }

    val lyricReady = cachedLyrics != null ||
        (lyricKey.isNotEmpty() && loadedSongKey.value == lyricKey)
    val shownLyrics = when {
        cachedLyrics != null -> cachedLyrics
        lyricReady -> loadedLyrics.value
        retainedLyrics.value.isNotEmpty() -> retainedLyrics.value
        else -> emptyList()
    }
    SideEffect {
        if (retainedLyrics.value !== shownLyrics) retainedLyrics.value = shownLyrics
    }
    val lyricsLoading = shownLyrics.isEmpty() && (!lyricReady || lyricFetching.value)

    LaunchedEffect(radioActive) {
        if (radioActive) showLyrics = false
    }

    val shownIndex by remember(shownLyrics) {
        derivedStateOf { currentLineIndex(shownLyrics, state.positionMs) }
    }

    val chromeVisible = !state.immersiveMode

    val playerFullyExpanded by remember(state.sheet) {
        derivedStateOf { state.sheet.progress >= 0.96f }
    }

    val isPlaying by remember { derivedStateOf { state.isPlaying } }
    val trackChangeDirection by remember { derivedStateOf { state.playback.trackChangeDirection } }

    val artworkState = remember {
        mutableStateOf<Pair<ImageBitmap?, AlbumPalette?>>(
            PlayerArtwork.peek(track.coverUrl) ?: (null to null),
        )
    }
    val artworkUrl = track.coverUrl
    LaunchedEffect(artworkUrl) {
        if (artworkUrl.isNullOrBlank()) {
            artworkState.value = null to null
            return@LaunchedEffect
        }
        val cached = PlayerArtwork.peek(artworkUrl)
        if (cached != null) {
            artworkState.value = cached
            return@LaunchedEffect
        }
        val loaded = PlayerArtwork.load(artworkUrl) ?: return@LaunchedEffect
        if (track.coverUrl == artworkUrl) artworkState.value = loaded
    }
    val artwork = artworkState.value

    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val scope = rememberCoroutineScope()
    var fetchingOnline by remember { mutableStateOf(false) }
    val onFetchOnline: () -> Unit = {
        if (!fetchingOnline) {
            fetchingOnline = true
            scope.launch {
                val match = runCatching { ListenMoeController.findSourceMatch() }.getOrNull()
                fetchingOnline = false
                if (match != null) {
                    val startAt = ListenMoeController.positionMs()
                    PlaybackController.playSongs(listOf(match), 0, startAt)
                } else {
                    Toast.makeText(context, "未找到同名歌曲", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val windowSize = rememberWindowSizeDp()
        val isLandscape = maxWidth > maxHeight

        val isTablet = minOf(maxWidth, maxHeight) >= 600.dp

        val immersiveModeAllowed = !isLandscape && !isTablet

        val immersiveCoverAllowed = rememberImmersiveCoverAllowed()
        SystemBarsVisibilityEffect(
            activity = context as? Activity,
            hidden = state.immersiveMode || (isLandscape && !isTablet && playerFullyExpanded),
            navigationBarHidden = isLandscape && !isTablet && playerFullyExpanded,
        )
        LaunchedEffect(immersiveModeAllowed) {
            if (!immersiveModeAllowed && state.immersiveMode) {
                state.exitImmersiveMode()
            }
        }
        val toggleImmersiveHere: () -> Unit = {
            if (immersiveModeAllowed) {
                if (state.toggleImmersiveMode()) {
                    systemHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    Toast.makeText(context, "沉浸模式", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val compact = !isLandscape && !isTablet &&
            (maxHeight < 720.dp || isCompactWindow(windowSize))
        val scale = if (compact) {
            minOf(maxWidth / 400.dp, maxHeight / 620.dp).coerceIn(0.68f, 1f)
        } else {
            1f
        }

        val coverScale by animateFloatAsState(
            targetValue = if (isPlaying) 1f else if (compact) 0.95f else 0.85f,
            animationSpec = spring(
                dampingRatio = 0.6f,
                stiffness = 200f,
                visibilityThreshold = 0.001f,
            ),
            label = "coverScale",
        )

        val coverFlipEnabled = settings.coverFlipAnimation &&
            !(immersiveCoverAllowed && settings.immersiveCover)
        val coverFlipDirection = trackChangeDirection

        val trackSwitching = rememberTrackSwitchFreeze(track)

        val ambientAnimate by remember {
            derivedStateOf {
                state.isPlaying && !state.sheet.isTransitionActive && !trackSwitching
            }
        }

        PlayerBackground(
            flowMode = flowMode,
            flowDark = flowDark,
            coverBitmap = artwork.first,
            palette = artwork.second,
            advancedMaterial = advancedMaterial,
            playing = ambientAnimate,
        )

        if (isTablet) {
            TabletPlayerUi(
                state = state,
                track = track,
                reveal = reveal,
                settings = settings,
                circular = circular,
                pageCorner = pageCorner,
                coverScale = coverScale,
                lyrics = shownLyrics,
                lyricIndex = shownIndex,
                lyricsLoading = lyricsLoading,
                onOpenPlaybackSettings = { showPlaybackSheet = true },
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                haptic = haptic,
                radioMode = radioActive,
                onFetchOnline = onFetchOnline,
                fetchingOnline = fetchingOnline,
                chromeVisible = chromeVisible,
                onToggleImmersive = toggleImmersiveHere,
                onOpenLyricsSettings = { showLyricsSheet = true },
                coverFlipEnabled = coverFlipEnabled,
                coverFlipDirection = coverFlipDirection,
            )
        } else if (isLandscape) {
            LandscapePlayerUi(
                state = state,
                track = track,
                reveal = reveal,
                settings = settings,
                circular = circular,
                pageCorner = pageCorner,
                coverScale = coverScale,
                lyrics = shownLyrics,
                lyricIndex = shownIndex,
                lyricsLoading = lyricsLoading,
                onOpenPlaybackSettings = { showPlaybackSheet = true },
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                haptic = haptic,
                radioMode = radioActive,
                onFetchOnline = onFetchOnline,
                fetchingOnline = fetchingOnline,
                chromeVisible = chromeVisible,
                onToggleImmersive = toggleImmersiveHere,
                onOpenLyricsSettings = { showLyricsSheet = true },
                coverFlipEnabled = coverFlipEnabled,
                coverFlipDirection = coverFlipDirection,
            )
        } else if (immersiveCoverAllowed && settings.immersiveCover) {
            ImmersivePortraitPlayerUi(
                state = state,
                track = track,
                reveal = reveal,
                settings = settings,
                circular = circular,
                pageCorner = pageCorner,
                palette = artwork.second,
                coverBitmap = artwork.first,
                lyrics = shownLyrics,
                lyricIndex = shownIndex,
                lyricsLoading = lyricsLoading,
                showLyrics = showLyrics && !radioActive,
                onShowLyricsChange = { showLyrics = it },
                onOpenPlaybackSettings = { showPlaybackSheet = true },
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                haptic = haptic,
                scale = scale,
                navBarPadding = navBarPadding,
                statusTop = statusBarPadding,
                radioMode = radioActive,
                onFetchOnline = onFetchOnline,
                fetchingOnline = fetchingOnline,
                chromeVisible = chromeVisible,
                onToggleImmersive = toggleImmersiveHere,
                onOpenLyricsSettings = { showLyricsSheet = true },
            )
        } else {
            PortraitPlayerUi(
                state = state,
                track = track,
                reveal = reveal,
                settings = settings,
                circular = circular,
                pageCorner = pageCorner,
                coverScale = coverScale,
                lyrics = shownLyrics,
                lyricIndex = shownIndex,
                lyricsLoading = lyricsLoading,
                showLyrics = showLyrics && !radioActive,
                onShowLyricsChange = { showLyrics = it },
                onOpenPlaybackSettings = { showPlaybackSheet = true },
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                haptic = haptic,
                compact = compact,
                scale = scale,
                contentTopPadding = contentTopPadding,
                navBarPadding = navBarPadding,
                radioMode = radioActive,
                onFetchOnline = onFetchOnline,
                fetchingOnline = fetchingOnline,
                chromeVisible = chromeVisible,
                onToggleImmersive = toggleImmersiveHere,
                onOpenLyricsSettings = { showLyricsSheet = true },
                coverFlipEnabled = coverFlipEnabled,
                coverFlipDirection = coverFlipDirection,
            )
        }

        HyperSheet(
            visible = showLyricsSheet,
            onDismiss = { showLyricsSheet = false },

            title = "歌词设置",
            progressiveBlur = true,
            bodyScroll = true,
        ) {
            Spacer(Modifier.height(4.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                LyricsSheetCard {
                    TitlePositionRow(backdrop = null)
                    LyricsPositionRows(backdrop = null)
                }
                Spacer(Modifier.height(8.dp))
                LyricsSheetCard {
                    LyricsFontRows(dropEmptyTitle = "删除空白行")
                }
                Spacer(Modifier.height(8.dp))
                LyricsSheetCard {
                    ArrowPreference(
                        title = "从 Lyrico 插件选择歌词",
                        onClick = {
                            showLyricsSheet = false
                            scope.launch {
                                delay(120)
                                showLyricPicker = true
                            }
                        },
                    )
                }
            }
        }

        LyricPickerSheet(
            visible = showLyricPicker,
            song = playbackSong,
            backdrop = null,
            onDismiss = { showLyricPicker = false },
            onPicked = { result ->
                val target = state.playback.song
                if (target != null) {
                    StreamApi.setLyricOverride(target, result)
                    PlaybackController.refreshLiveLyric()
                }
            },
        )

        PlaybackSettingsSheet(
            visible = showPlaybackSheet,
            song = playbackSong,
            onDismiss = { showPlaybackSheet = false },
        )

        CoverPickerSheet(
            song = if (showCoverPicker) playbackSong else null,
            visible = showCoverPicker,
            onDismiss = { showCoverPicker = false },
        )
    }
}


@Composable
internal fun PlayerChromeVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn(),
    exit: ExitTransition = fadeOut(),
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    ComposeAnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
        content = content,
    )
}

@Composable
private fun LyricsSheetCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = SheetCardAlpha)),
    ) {
        content()
    }
}
