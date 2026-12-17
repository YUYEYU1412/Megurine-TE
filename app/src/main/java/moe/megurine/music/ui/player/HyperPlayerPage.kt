package moe.megurine.music.ui.player
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import moe.megurine.music.R
import moe.megurine.music.music.CloudTags
import moe.megurine.music.music.ListenMoeController
import moe.megurine.music.music.LocalLyrics
import moe.megurine.music.music.LyricLine
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.ui.components.FavoriteHeartRed
import moe.megurine.music.ui.utils.WindowFocusState
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.PlayMode
import moe.megurine.music.music.buildLyrics
import moe.megurine.music.music.currentLineIndex
import moe.megurine.music.music.StreamApi
import moe.megurine.music.ui.components.CoverPickerSheet
import moe.megurine.music.ui.components.HyperSheet
import moe.megurine.music.ui.components.LyricPickerSheet
import moe.megurine.music.ui.components.SheetCardAlpha
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.screens.LyricsFontRows
import moe.megurine.music.ui.screens.LyricsPositionRows
import moe.megurine.music.ui.screens.TitlePositionRow
import moe.megurine.music.ui.utils.applyThemeAwareSystemBars
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.isCompactWindow
import moe.megurine.music.ui.utils.rememberImmersiveCoverAllowed
import moe.megurine.music.ui.utils.rememberWindowSizeDp
import moe.megurine.music.ui.utils.saveCoverOnLongPress
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.preference.ArrowPreference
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

private val PageTextPrimary: Color get() = PlayerPagePalette.primary
private val PageTextSecondary: Color get() = PlayerPagePalette.secondary
private val ControlTint: Color get() = PlayerPagePalette.primary
private val ControlTintDim: Color get() = PlayerPagePalette.controlDim

private val PlayerSideMargin = 35.dp

private val PageSideInset = 18.dp

private object PlayerSpacing {
    val ProgressSideInset = PlayerSideMargin - PageSideInset
    val ProgressToTime = 4.dp
    val TimeToControls = 20.dp
    val ControlsToFunctions = 16.dp
    val MainControlGap = 20.dp

    val FunctionRowInset = PlayerSideMargin - PageSideInset
}

private val LyricsActionsHeight = 30.dp

private val ParsedLyricCache = object : android.util.LruCache<String, List<LyricLine>>(8) {
    override fun sizeOf(key: String, value: List<LyricLine>): Int = 1
}

private val LandscapeSideInset = 24.dp
private val LandscapePaneSpacing = 16.dp
private val LandscapeLyricInset = 24.dp
private const val LandscapeArtworkWeight = 0.45f
private const val LandscapeCoverFraction = 0.92f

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
        // Reading and parsing LRC/TTML lyrics can take tens of milliseconds for
        // word-by-word songs; never do it on the main thread while the title and
        // lyric transitions are animating.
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

@Composable
private fun TabletPlayerUi(
    state: HyperPlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    circular: Boolean,
    pageCorner: Dp,
    coverScale: Float,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    radioMode: Boolean,
    onFetchOnline: () -> Unit,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    onToggleImmersive: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    coverFlipEnabled: Boolean = false,
    coverFlipDirection: Int = 1,
) {
    val trackChangeDirection by remember {
        derivedStateOf { state.playback.trackChangeDirection }
    }
    val layoutDirection = LocalLayoutDirection.current
    val safePadding = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.displayCutout).asPaddingValues()
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeEnd = safePadding.calculateEndPadding(layoutDirection)
    val statusTop = safePadding.calculateTopPadding().coerceAtLeast(26.dp)
    val navBottom = safePadding.calculateBottomPadding().coerceAtLeast(16.dp)

    Row(
        modifier = Modifier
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
                val titleAlpha by playerChromeAlpha(chromeVisible)
                Box(modifier = Modifier.graphicsLayer { alpha = titleAlpha }) {
                    PlayerTitle(
                        track = track,
                        revealHeader = reveal.header,
                        centered = settings.titleCentered,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        sheet = state.sheet,
                        direction = trackChangeDirection,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayerCoverLayer(
                        state = state,
                        track = track,
                        circular = circular,
                        pageCorner = pageCorner,
                        coverFraction = 1f,
                        coverScale = coverScale,
                        contentInset = 0.dp,
                        alignment = Alignment.Center,
                        offsetY = 0.dp,
                        onTap = null,
                        modifier = Modifier.size(coverSide),
                        flipEnabled = coverFlipEnabled,
                        flipDirection = coverFlipDirection,
                    )
                }

                Spacer(Modifier.height(10.dp))

                PlayerTransport(
                    state = state,
                    track = track,
                    onOpenPlaybackSettings = onOpenPlaybackSettings,
                    onOpenQueue = onOpenQueue,
                    onMore = onMore,
                    onOpenSleepTimer = onOpenSleepTimer,
                    haptic = haptic,
                    modifier = Modifier.fillMaxWidth(),
                    scale = 0.95f,
                    chromeVisible = chromeVisible,
                    radioMode = radioMode,
                    onFetchOnline = onFetchOnline,
                    fetchingOnline = fetchingOnline,
                    onToggleImmersive = onToggleImmersive,
                    lyricSlide = 1f,
                    lyricsActionsPersistent = true,
                    onOpenLyricsSettings = onOpenLyricsSettings,
                    sheet = state.sheet,
                )
            }
        }

        Spacer(Modifier.width(32.dp))

        PlayerLyricLayer(
            state = state,
            lines = lyrics,
            currentIndex = lyricIndex,
            lyricsLoading = lyricsLoading,
            showTranslation = settings.showLyricsTranslation,
            lyricCentered = settings.lyricCentered,
            lyricInset = 0.dp,
            onDismiss = null,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

private val ImmersiveCoverTitleGap = 4.dp
private val ImmersiveCoverAnchorLift = 42.dp
private const val ImmersivePagerSnapThreshold = 0.15f

@Composable
private fun ImmersivePortraitPlayerUi(
    state: HyperPlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    circular: Boolean,
    pageCorner: Dp,
    palette: AlbumPalette?,
    coverBitmap: ImageBitmap?,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    scale: Float,
    navBarPadding: Dp,
    statusTop: Dp,
    radioMode: Boolean,
    onFetchOnline: () -> Unit,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    onToggleImmersive: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
) {
    val trackChangeDirection by remember {
        derivedStateOf { state.playback.trackChangeDirection }
    }
    val canPickCover by remember {
        derivedStateOf { state.canPickCover }
    }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val glowAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(
            durationMillis = 640,
            delayMillis = 90,
            easing = FastOutSlowInEasing,
        ),
        label = "immersiveCoverGlowAlpha",
    )

    var lyricProgress by remember {
        mutableFloatStateOf(if (showLyrics) 1f else 0f)
    }

    val scope = rememberCoroutineScope()
    val sheet = state.sheet
    val density = LocalDensity.current
    val titleAlpha by playerChromeAlpha(chromeVisible)

    var transportHeightPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val screenWidthPx = constraints.maxWidth.toFloat()
        val screenHeightPx = constraints.maxHeight.toFloat()

        val screenHeight = maxHeight
        val coverSide = maxOf(maxWidth, screenHeight * 0.5f)
        val coverSidePx = with(density) { coverSide.toPx() }

        val itemInset = PageSideInset + PlayerSpacing.ProgressSideInset
        val thumbSize = 48.dp
        val thumbTop = statusTop + 28.dp
        val thumbCorner = CoverRoundedCorner
        val titleGap = 14.dp
        val itemInsetPx = with(density) { itemInset.toPx() }
        val thumbSizePx = with(density) { thumbSize.toPx() }
        val thumbTopPx = with(density) { thumbTop.toPx() }
        val thumbCornerPx = with(density) { thumbCorner.toPx() }
        val thumbRect = Rect(
            itemInsetPx,
            thumbTopPx,
            itemInsetPx + thumbSizePx,
            thumbTopPx + thumbSizePx,
        )

        val pagerState = rememberPagerState(
            initialPage = if (showLyrics) 1 else 0,
            pageCount = { if (radioMode) 1 else 2 },
        )
        val flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            snapAnimationSpec = PagerNavigationSpringSpec,
            snapPositionalThreshold = ImmersivePagerSnapThreshold,
        )
        val onLyricsPage by remember {
            derivedStateOf { lyricProgress >= 0.5f }
        }
        LaunchedEffect(pagerState.settledPage) {
            val lyricsPage = pagerState.settledPage == 1
            if (lyricsPage != showLyrics) onShowLyricsChange(lyricsPage)
        }
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
                .collect { lyricProgress = it }
        }
        LaunchedEffect(radioMode) {
            if (radioMode && pagerState.currentPage != 0) {
                pagerState.scrollToPage(0)
            }
        }
        val coverTap: (() -> Unit)? = if (radioMode) {
            null
        } else {
            {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                scope.launch {
                    pagerState.animateScrollToPage(if (pagerState.currentPage == 0) 1 else 0)
                }
            }
        }

        val titleGapPx = with(density) { ImmersiveCoverTitleGap.toPx() }
        val anchorLiftPx = with(density) { ImmersiveCoverAnchorLift.toPx() }
        val titleTopPx = if (transportHeightPx > 0f) {
            screenHeightPx -
                with(density) { (navBarPadding + 8.dp).toPx() } -
                transportHeightPx
        } else {
            0f
        }
        val coverTopPx = if (titleTopPx > 0f) {
            (titleTopPx - titleGapPx - coverSidePx - anchorLiftPx).coerceAtLeast(0f)
        } else {
            0f
        }
        val coverLeftPx = (screenWidthPx - coverSidePx) / 2f
        val headerReserve = thumbTop + thumbSize + 8.dp
        val lyricsBottomReserve = navBarPadding + 8.dp + 44.dp * scale + 8.dp

        fun coverRect(driftY: Float): Rect {
            val top = coverTopPx + driftY
            return Rect(coverLeftPx, top, coverLeftPx + coverSidePx, top + coverSidePx)
        }

        fun artworkRectAt(progress: Float): Rect {
            val p = progress.coerceIn(0f, 1f)
            val start = coverRect(0f)
            return Rect(
                lerpF(start.left, thumbRect.left, p),
                lerpF(start.top, thumbRect.top, p),
                lerpF(start.right, thumbRect.right, p),
                lerpF(start.bottom, thumbRect.bottom, p),
            )
        }

        fun flyingArtworkRect(p: Float, pageRect: Rect): Rect? {
            val bar = sheet.barArtworkBounds
            if (bar.width <= 0f || bar.height <= 0f) return null

            val target = sheet.pageArtworkBounds.takeIf { it.width > 0f } ?: pageRect
            val bounded = p.coerceIn(0f, 1f)
            val centerX = lerpF(bar.center.x, target.center.x, easeOutCubic(bounded))
            val centerY = lerpF(
                bar.center.y,
                target.center.y,
                lerpF(easeInCubic(bounded), bounded, 0.4f),
            )
            val side = lerpF(bar.width, target.width, bounded)
            return Rect(
                centerX - side / 2f,
                centerY - side / 2f,
                centerX + side / 2f,
                centerY + side / 2f,
            )
        }

        LaunchedEffect(radioMode, coverTopPx) {
            if (radioMode) {
                sheet.pageArtworkAnchored = false
                sheet.pageProgress = 0f
                sheet.pageArtworkBounds = artworkRectAt(0f)
                sheet.pageArtworkCorner = 0f
            }
        }

        LaunchedEffect(radioMode, screenWidthPx, coverSidePx, coverTopPx) {
            if (radioMode) return@LaunchedEffect
            snapshotFlow { lyricProgress to sheet.progress }.collect { (page, _) ->
                val p = page.coerceIn(0f, 1f)
                sheet.pageProgress = p
                sheet.pageArtworkAnchored = p >= 0.5f
                sheet.pageArtworkBounds = artworkRectAt(p)
                sheet.pageArtworkCorner = thumbCornerPx * p
            }
        }

        DisposableEffect(sheet) {
            onDispose {
                sheet.pageArtworkAnchored = false
                sheet.pageArtworkBounds = Rect.Zero
                sheet.pageArtworkCorner = 0f
                sheet.pageProgress = 0f
            }
        }

        val trackSwitching = rememberTrackSwitchFreeze(track)
        val glowAnimate by remember {
            derivedStateOf {
                state.isPlaying && !sheet.isTransitionActive && !trackSwitching
            }
        }
        ImmersiveCoverGlow(
            palette = palette,
            playing = glowAnimate,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = glowAlpha },
        )

        ImmersiveCoverBleed(
            bitmap = coverBitmap,
            bounds = {
                val p = sheet.progress.coerceIn(0f, 1f)
                val rect = coverRect(sheet.contentDriftY(p))
                val flying = if (sheet.isTransitionActive && !sheet.pageArtworkAnchored) {
                    flyingArtworkRect(p, rect)
                } else {
                    null
                }
                flying ?: rect
            },
            alpha = {
                val p = sheet.progress.coerceIn(0f, 1f)
                val base = if (p < 0.02f) 0f else 1f
                base * (1f - lyricProgress.coerceIn(0f, 1f))
            },
        )

        Box(
            modifier = Modifier
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredSize(coverSide)
                .graphicsLayer {
                    val p = lyricProgress.coerceIn(0f, 1f)
                    val rect = artworkRectAt(p)
                    val s = (rect.width / coverSidePx).coerceAtLeast(0.001f)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = s
                    scaleY = s
                    translationX = rect.left
                    translationY = rect.top
                    alpha = 1f - p * (1f - titleAlpha)
                }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    val p = lyricProgress.coerceIn(0f, 1f)
                    val s = lerpF(1f, thumbSizePx / coverSidePx, p).coerceAtLeast(0.001f)
                    val radius = thumbCornerPx * p / s
                    if (radius > 0.05f) {
                        val path = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    Rect(Offset.Zero, size),
                                    CornerRadius(radius),
                                ),
                            )
                        }
                        clipPath(path) { this@drawWithContent.drawContent() }
                    } else {
                        drawContent()
                    }
                    val feather = ImmersiveCoverFeather * (1f - p)
                    if (feather > 0.001f) {
                        drawRect(
                            brush = immersiveFeatherBrush(feather),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                },
        ) {
            PlayerCoverLayer(
                state = state,
                track = track,
                circular = false,
                pageCorner = 0.dp,
                coverFraction = 1f,
                coverScale = 1f,
                contentInset = 0.dp,
                alignment = Alignment.Center,
                fixedSize = coverSide,
                modifier = Modifier.fillMaxSize(),
                onTap = null,
                boundsOverride = {
                    val p = lyricProgress.coerceIn(0f, 1f)
                    ArtworkOverride(artworkRectAt(p), thumbCornerPx * p)
                },
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
            flingBehavior = flingBehavior,
            beyondViewportPageCount = 1,
            userScrollEnabled = track.hasSong && !radioMode,
            key = { it },
        ) { page ->
            if (page == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .saveCoverOnLongPress(
                            url = track.coverUrl,
                            name = track.title,
                            onTap = coverTap,
                            onLongPress = state.onPickCover?.takeIf { canPickCover },
                        ),
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(headerReserve))
                    PlayerLyricLayer(
                        state = state,
                        lines = lyrics,
                        currentIndex = lyricIndex,
                        lyricsLoading = lyricsLoading,
                        showTranslation = settings.showLyricsTranslation,
                        lyricCentered = settings.lyricCentered,
                        lyricInset = PageSideInset + PlayerSpacing.ProgressSideInset,
                        bottomReserve = lyricsBottomReserve,
                        onDismiss = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            }
        }

        ImmersiveLyricsHeader(
            track = track,
            topInset = thumbTop,
            inset = itemInset,
            thumbSize = thumbSize,
            titleGap = titleGap,
            alpha = titleAlpha,
            progress = { lyricProgress },
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(if (onLyricsPage) -1f else 2f)
                .padding(bottom = navBarPadding + 8.dp)
                .graphicsLayer {
                    alpha = 1f - lyricProgress.coerceIn(0f, 1f)
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PlayerTransport(
                state = state,
                track = track,
                onOpenPlaybackSettings = onOpenPlaybackSettings,
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                haptic = haptic,
                scale = scale,
                reveal = reveal.controls,
                chromeVisible = chromeVisible,
                topSpacer = 0.dp,
                modifier = Modifier
                    .padding(horizontal = PageSideInset)
                    .onSizeChanged { transportHeightPx = it.height.toFloat() },
                radioMode = radioMode,
                onFetchOnline = onFetchOnline,
                fetchingOnline = fetchingOnline,
                onToggleImmersive = onToggleImmersive,
                lyricsActionsPersistent = false,
                lyricsActionsInFlow = false,
                onOpenLyricsSettings = onOpenLyricsSettings,
                sheet = state.sheet,
                title = {
                    Column(
                        modifier = Modifier
                            .graphicsLayer {
                                alpha = titleAlpha * (1f - lyricProgress.coerceIn(0f, 1f))
                            },
                    ) {
                        PlayerTitle(
                            track = track,
                            revealHeader = reveal.header,
                            centered = settings.titleCentered,
                            sheet = null,
                            direction = trackChangeDirection,
                            onLongPress = rememberTrackCopyAction(track, radioMode),
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                },
            )
        }

        if (!radioMode) {
            val fnBox = 44.dp * scale
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .zIndex(if (onLyricsPage) 2f else -1f)
                    .padding(bottom = navBarPadding + 8.dp)
                    .graphicsLayer {
                        alpha = titleAlpha * reveal.controls.coerceIn(0f, 1f) *
                            lyricProgress.coerceIn(0f, 1f)
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PlayerSideMargin),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PageIconButton(
                        imageVector = MiuixIcons.Symbol.EditSubtitle.toImageVector(SymbolWeights.Demibold),
                        description = "歌词设置",
                        iconSize = 26.dp,
                        tint = ControlTintDim,
                        boxSize = fnBox,
                        enabled = chromeVisible && onLyricsPage,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onOpenLyricsSettings()
                        },
                    )
                    PageIconButton(
                        description = "歌词翻译",
                        content = {
                            AnimatedContent(
                                targetState = settings.showLyricsTranslation,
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
                        boxSize = fnBox,
                        enabled = chromeVisible && onLyricsPage,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setShowLyricsTranslation(!settings.showLyricsTranslation)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ImmersiveLyricsHeader(
    track: PlayerTrack,
    topInset: Dp,
    inset: Dp,
    thumbSize: Dp,
    titleGap: Dp,
    alpha: Float,
    progress: () -> Float,
) {
    val density = LocalDensity.current
    val titleFontSize = with(density) { (18.sp.toPx() + 4f).toSp() }
    val titleOffsetPx = with(density) { (thumbSize + titleGap).toPx() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(2f)
            .graphicsLayer {
                this.alpha = alpha * progress().coerceIn(0f, 1f)
            }
            .padding(start = inset, end = inset, top = topInset, bottom = 8.dp)
            .heightIn(min = thumbSize),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(thumbSize))
        Spacer(Modifier.width(titleGap))
        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    translationX = -titleOffsetPx * (1f - progress().coerceIn(0f, 1f))
                },
        ) {
            Text(
                text = track.title,
                color = PageTextPrimary,
                fontSize = titleFontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.artist,
                color = PageTextSecondary,
                style = MiuixTheme.textStyles.footnote1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ImmersiveCoverGlow(
    palette: AlbumPalette?,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = palette?.accent ?: MiuixTheme.colorScheme.primary
    val base = palette?.middle ?: Color(0xFF6E6E73)

    val playingState = rememberUpdatedState(playing)
    var phase by remember { mutableFloatStateOf(0.9f) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val delta = (now - last) / 1_000_000_000f
            last = now
            if (playingState.value) {
                phase += delta * (2f * PI.toFloat() / GlowCycleSeconds)
            }
        }
    }

    Canvas(modifier = modifier.clipToBounds()) {
        drawRect(
            brush = Brush.verticalGradient(
                0f to base.copy(alpha = 0.50f),
                0.34f to base.copy(alpha = 0.34f),
                0.62f to base.copy(alpha = 0.14f),
                0.88f to Color.Transparent,
                1f to Color.Transparent,
            ),
        )
        val w = size.width
        val h = size.height
        val firstRadius = w * 0.72f
        val firstCenter = Offset(
            x = w * (0.50f + 0.34f * sin(phase)),
            y = h * (0.13f + 0.07f * cos(phase * 0.7f + 1.1f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                center = firstCenter,
                radius = firstRadius,
            ),
            radius = firstRadius,
            center = firstCenter,
        )
        val secondRadius = w * 0.60f
        val secondCenter = Offset(
            x = w * (0.55f + 0.29f * sin(phase * 1.3f + 0.6f)),
            y = h * (0.15f + 0.03f * cos(phase * 1.1f + 2.3f)),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(base.copy(alpha = 0.18f), Color.Transparent),
                center = secondCenter,
                radius = secondRadius,
            ),
            radius = secondRadius,
            center = secondCenter,
        )
    }
}

private const val GlowCycleSeconds = 22f

@Composable
private fun PortraitPlayerUi(
    state: HyperPlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    circular: Boolean,
    pageCorner: Dp,
    coverScale: Float,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    compact: Boolean,
    scale: Float,
    contentTopPadding: Dp,
    navBarPadding: Dp,
    radioMode: Boolean,
    onFetchOnline: () -> Unit,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    onToggleImmersive: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    coverFlipEnabled: Boolean = false,
    coverFlipDirection: Int = 1,
) {
    val trackChangeDirection by remember {
        derivedStateOf { state.playback.trackChangeDirection }
    }
    var lyricSlide by remember { mutableFloatStateOf(if (showLyrics) 1f else 0f) }

    SideEffect { state.sheet.pageOnLyricsPage = showLyrics }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val frameHeight = maxHeight
        val density = LocalDensity.current
        val chromeAlphaState = playerChromeAlpha(chromeVisible)
        val chromeAlpha by chromeAlphaState
        val immersiveAlpha = remember(chromeAlphaState) {
            derivedStateOf { 1f - chromeAlphaState.value }
        }
        var titleHeightPx by remember { mutableIntStateOf(0) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = contentTopPadding,
                    bottom = navBarPadding + 12.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer { alpha = chromeAlpha }
                    .onSizeChanged { titleHeightPx = it.height },
            ) {
                PlayerTitle(
                    track = track,
                    revealHeader = reveal.header,
                    centered = settings.titleCentered,
                    modifier = Modifier.padding(horizontal = PageSideInset),
                    sheet = state.sheet,
                    direction = trackChangeDirection,
                    onLongPress = rememberTrackCopyAction(track, radioMode),
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val stageHeight = maxHeight
                val titleHeight = with(density) { titleHeightPx.toDp() }
                val lyricViewportTop = contentTopPadding + titleHeight
                val lyricViewportBottom = (
                    frameHeight - contentTopPadding - titleHeight - stageHeight
                    ).coerceAtLeast(0.dp)
                val coverOffset = if (compact) 12.dp else 6.dp
                val lyricCenterOffset =
                    lyricViewportTop + stageHeight / 2 + coverOffset - frameHeight / 2
                val stageInset = if (compact) 4.dp else PageSideInset
                val stageFraction = if (compact) 0.88f else CoverSizeFraction
                val stageContentWidth = (maxWidth - stageInset * 2).coerceAtLeast(0.dp)
                val stageExtend = if (compact) 0.dp else LyricsActionsHeight + 20.dp
                var chromeSettling by remember { mutableStateOf(false) }
                var chromeBudget by remember { mutableStateOf(0.dp) }
                var budgetFrame by remember { mutableStateOf(0.dp) }
                LaunchedEffect(chromeVisible) {
                    chromeSettling = true
                    delay(ChromeFadeMs.toLong() + 60L)
                    chromeSettling = false
                }
                LaunchedEffect(frameHeight, stageHeight, chromeVisible, chromeSettling) {
                    if (chromeSettling || !chromeVisible) return@LaunchedEffect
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

                PlayerStage(
                    state = state,
                    track = track,
                    circular = circular,
                    pageCorner = pageCorner,
                    coverFraction = stageFraction,
                    coverScale = coverScale,
                    showLyrics = showLyrics,
                    onShowLyricsChange = onShowLyricsChange,
                    lines = lyrics,
                    currentIndex = lyricIndex,
                    lyricsLoading = lyricsLoading,
                    showTranslation = settings.showLyricsTranslation,
                    lyricCentered = settings.lyricCentered,
                    allowLyricSwitch = !radioMode,

                    lyricInset = PageSideInset + PlayerSpacing.ProgressSideInset,
                    alignment = Alignment.Center,
                    contentInset = stageInset,
                    modifier = Modifier.fillMaxSize(),

                    lyricViewportFrameHeight = frameHeight,
                    lyricViewportTopInset = lyricViewportTop,
                    lyricViewportBottomInset = lyricViewportBottom,
                    lyricViewportCenterOffset = lyricCenterOffset,
                    lyricViewportImmersiveAlpha = immersiveAlpha,

                    coverOffsetY = coverOffset,
                    fixedCoverSize = minOf(
                        stageContentWidth,
                        (lockedHeight - stageExtend).coerceAtLeast(0.dp),
                    ) * stageFraction,
                    lyricBottomReserve = stageExtend,
                    onPageProgress = {
                        lyricSlide = it
                        state.sheet.pageProgress = it
                    },
                    coverFlipEnabled = coverFlipEnabled,
                    coverFlipDirection = coverFlipDirection,
                )

                if (!compact && !radioMode) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = chromeVisible,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                val e = reveal.controls.coerceIn(0f, 1f)
                                alpha = e
                                val p = state.sheet.progress.coerceIn(0f, 1f)
                                translationY = (1f - e) * 28.dp.toPx() +
                                    state.sheet.contentDriftY(p)
                            },
                        enter = fadeIn(tween(ChromeFadeMs, easing = FastOutSlowInEasing)),
                        exit = fadeOut(tween(ChromeFadeMs - 60, easing = LinearOutSlowInEasing)),
                    ) {
                        Column {
                            Spacer(Modifier.height(20.dp))
                            LyricsActionsRow(
                                alpha = if (radioMode) 0f else lyricSlide.coerceIn(0f, 1f),
                                slideFraction = if (radioMode) 1f else 1f - lyricSlide.coerceIn(0f, 1f),
                                haptic = haptic,
                                onOpenLyricsSettings = onOpenLyricsSettings,
                                modifier = Modifier.padding(horizontal = PageSideInset),
                            )
                        }
                    }
                }
            }

            PlayerTransport(
                state = state,
                track = track,
                onOpenPlaybackSettings = onOpenPlaybackSettings,
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                haptic = haptic,
                scale = scale,
                reveal = reveal.controls,
                chromeVisible = chromeVisible,
                topSpacer = 0.dp,
                modifier = Modifier.padding(horizontal = PageSideInset),
                radioMode = radioMode,
                onFetchOnline = onFetchOnline,
                fetchingOnline = fetchingOnline,
                onToggleImmersive = onToggleImmersive,
                lyricSlide = lyricSlide,
                lyricsActionsInFlow = compact,
                onOpenLyricsSettings = onOpenLyricsSettings,
                sheet = state.sheet,
            )
        }
    }
}

@Composable
private fun LandscapePlayerUi(
    state: HyperPlayerState,
    track: PlayerTrack,
    reveal: PlayerReveal,
    settings: MusicSettings,
    circular: Boolean,
    pageCorner: Dp,
    coverScale: Float,
    lyrics: List<LyricLine>,
    lyricIndex: Int,
    lyricsLoading: Boolean,
    onOpenPlaybackSettings: () -> Unit,
    onOpenQueue: () -> Unit,
    onMore: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    haptic: HapticFeedback,
    radioMode: Boolean,
    onFetchOnline: () -> Unit,
    fetchingOnline: Boolean,
    chromeVisible: Boolean,
    onToggleImmersive: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    coverFlipEnabled: Boolean = false,
    coverFlipDirection: Int = 1,
) {
    val trackChangeDirection by remember {
        derivedStateOf { state.playback.trackChangeDirection }
    }
    val layoutDirection = LocalLayoutDirection.current
    val safePadding = WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.displayCutout).asPaddingValues()
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeEnd = safePadding.calculateEndPadding(layoutDirection)
    val statusTop = safePadding.calculateTopPadding().coerceAtLeast(26.dp)
    val navBottom = safePadding.calculateBottomPadding().coerceAtLeast(16.dp)

    LaunchedEffect(Unit) { state.sheet.pageProgress = 0f }
    var chromeRevealed by remember { mutableStateOf(false) }

    val toggleChrome: () -> Unit = { if (!radioMode) chromeRevealed = !chromeRevealed }
    val chromeTarget = radioMode || (chromeRevealed && chromeVisible)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = LandscapeSideInset + safeStart,
                end = LandscapeSideInset + safeEnd,
                top = statusTop,
                bottom = navBottom,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(LandscapeArtworkWeight)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            PlayerCoverLayer(
                state = state,
                track = track,
                circular = circular,
                pageCorner = pageCorner,
                coverFraction = LandscapeCoverFraction,
                coverScale = coverScale,
                contentInset = 0.dp,
                alignment = Alignment.Center,
                onTap = toggleChrome,
                flipEnabled = coverFlipEnabled,
                flipDirection = coverFlipDirection,
            )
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
                                revealHeader = reveal.header,
                                centered = settings.titleCentered,
                                sheet = state.sheet,
                                direction = trackChangeDirection,
                                onLongPress = rememberTrackCopyAction(track, radioMode),
                            )
                            PlayerTransport(
                                state = state,
                                track = track,
                                onOpenPlaybackSettings = onOpenPlaybackSettings,
                                onOpenQueue = onOpenQueue,
                                onMore = onMore,
                                onOpenSleepTimer = onOpenSleepTimer,
                                haptic = haptic,
                                modifier = Modifier.fillMaxWidth(),
                                chromeVisible = true,
                                radioMode = radioMode,
                                onFetchOnline = onFetchOnline,
                                fetchingOnline = fetchingOnline,
                                onToggleImmersive = onToggleImmersive,
                                lyricsActionsPersistent = true,
                                onOpenLyricsSettings = onOpenLyricsSettings,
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
                            lines = lyrics,
                            currentIndex = lyricIndex,
                            lyricsLoading = lyricsLoading,
                            showTranslation = settings.showLyricsTranslation,
                            lyricCentered = settings.lyricCentered,
                            lyricInset = LandscapeLyricInset,
                            onDismiss = toggleChrome,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemBarsVisibilityEffect(
    activity: Activity?,
    hidden: Boolean,
    navigationBarHidden: Boolean = false,
) {
    val window = activity?.window
    val controller = remember(window) {
        window?.let { WindowCompat.getInsetsController(it, it.decorView) }
    }
    val originalBehavior = remember(controller) { controller?.systemBarsBehavior }
    var navigationVisibilityToRestore by remember(controller) { mutableStateOf<Boolean?>(null) }
    DisposableEffect(window, controller) {
        val originallyVisible = window?.decorView?.let(ViewCompat::getRootWindowInsets)
            ?.isVisible(WindowInsetsCompat.Type.statusBars()) ?: true
        onDispose {
            controller?.let {
                it.systemBarsBehavior = originalBehavior
                    ?: WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                if (originallyVisible) {
                    it.show(WindowInsetsCompat.Type.statusBars())
                } else {
                    it.hide(WindowInsetsCompat.Type.statusBars())
                }
                navigationVisibilityToRestore?.let { visible ->
                    if (visible) it.show(WindowInsetsCompat.Type.navigationBars())
                    else it.hide(WindowInsetsCompat.Type.navigationBars())
                }
            }
        }
    }
    fun hideNavigationBar() {
        controller?.let {
            if (navigationVisibilityToRestore == null) {
                navigationVisibilityToRestore = window?.decorView
                    ?.let(ViewCompat::getRootWindowInsets)
                    ?.isVisible(WindowInsetsCompat.Type.navigationBars()) ?: true
            }
            it.hide(WindowInsetsCompat.Type.navigationBars())
        }
    }

    fun restoreNavigationBar() {
        controller?.let {
            navigationVisibilityToRestore?.let { visible ->
                if (visible) it.show(WindowInsetsCompat.Type.navigationBars())
                else it.hide(WindowInsetsCompat.Type.navigationBars())
            }
            navigationVisibilityToRestore = null
        }
    }

    fun applyHiddenState(statusBarHidden: Boolean, navBarHidden: Boolean) {
        controller?.let {
            it.systemBarsBehavior = if (statusBarHidden || navBarHidden) {
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                originalBehavior ?: WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            }
            if (statusBarHidden) {
                if (navBarHidden) hideNavigationBar()
                it.hide(WindowInsetsCompat.Type.statusBars())
            } else {
                it.show(WindowInsetsCompat.Type.statusBars())
                if (navBarHidden) hideNavigationBar() else restoreNavigationBar()
            }
        }
    }

    val windowFocused = WindowFocusState.focused
    LaunchedEffect(controller, hidden, navigationBarHidden, windowFocused) {
        if (windowFocused) applyHiddenState(hidden, navigationBarHidden)
    }

    val lifecycleOwner = activity as? androidx.lifecycle.LifecycleOwner
    DisposableEffect(lifecycleOwner, controller, hidden, navigationBarHidden) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> applyHiddenState(hidden, navigationBarHidden)
                else -> Unit
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }
}

@Composable
private fun PlayerPositionText(
    position: () -> Long,
) {
    Text(
        text = formatDuration(position()),
        color = PageTextSecondary,
        style = MiuixTheme.textStyles.footnote1,
    )
}

private object SilentHapticFeedback : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}

@Composable
private fun PlayerTransport(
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
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            AnimatedVisibility(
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
            AnimatedVisibility(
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
                                imageVector = MiuixIcons.Symbol.More.toImageVector(SymbolWeights.Demibold),
                                description = "更多",
                                iconSize = 22.dp,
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
private fun RadioActionsRow(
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

private fun copyTrackInfo(context: Context, track: PlayerTrack) {
    val text = track.title + " - " + track.artist
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("歌曲信息", text))
    Toast.makeText(context, "已将信息复制到剪贴板", Toast.LENGTH_SHORT).show()
}

@Composable
private fun rememberTrackCopyAction(track: PlayerTrack, enabled: Boolean): (() -> Unit)? {
    val context = LocalContext.current
    val action = remember(context, track.title, track.artist) {
        { copyTrackInfo(context, track) }
    }
    return if (enabled) action else null
}

@Composable
private fun PlayerTitle(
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

private const val PlayerTitleSlideMs = 400
private val PlayerTitleEdgeFadeWidth = 12.dp

private fun trackTitleKey(track: PlayerTrack): String = track.title + "\u0000" + track.artist

private fun Modifier.playerHeaderEdgeMask(): Modifier = this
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

private fun Modifier.expandLeftForMarquee(extra: Dp): Modifier = layout { measurable, constraints ->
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
private fun rememberTrackSwitchFreeze(track: PlayerTrack): Boolean {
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

private data class PlayerTitleContent(
    val key: String,
    val title: String,
    val artist: String,
    val direction: Int,
)

private val PlayModeVectorIconSize = 25.dp

@Composable
private fun PlayModeButton(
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

private val LyricsInlineIconGap = 10.dp

@Composable
private fun LyricsActionsRow(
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
private fun PageIconButton(
    description: String,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    imageVector: androidx.compose.ui.graphics.vector.ImageVector? = null,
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

private val PlayerProgressIdleHeight = 4.5.dp
private val PlayerProgressPressedHeight = 9.5.dp
private val PlayerProgressTouchHeight = 28.dp

private fun progressGestureIsDrag(
    horizontalDistancePx: Float,
    touchSlopPx: Float,
): Boolean = abs(horizontalDistancePx) >= touchSlopPx

private fun playerProgressSeekPosition(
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
private fun HyperProgressBar(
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

private fun <S> androidx.compose.animation.AnimatedContentTransitionScope<S>.playerControlIconTransition() =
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

private const val SHUFFLE_PATH =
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

private const val REPEAT_ONE_STROKE_TOP = "M2.5,9C2.5,6.791 4.291,5 6.5,5H18.5"
private const val REPEAT_ONE_ARROW_TOP =
    "M16.5,2.749V7.251C16.5,7.665 16.854,8 17.291,8C17.453,8 17.611,7.953 17.744,7.866L21.161,5.614C21.52,5.378 " +
        "21.608,4.911 21.358,4.572C21.304,4.499 21.238,4.436 21.161,4.386L17.744,2.134C17.385,1.898 16.892,1.982 " +
        "16.642,2.321C16.549,2.446 16.5,2.596 16.5,2.749Z"
private const val REPEAT_ONE_ARROW_BOTTOM =
    "M7.5,16.749V21.251C7.5,21.665 7.146,22 6.709,22C6.547,22 6.389,21.953 6.256,21.866L2.839,19.614C2.48,19.378 " +
        "2.392,18.912 2.642,18.572C2.696,18.499 2.762,18.436 2.839,18.386L6.256,16.134C6.615,15.898 7.108,15.982 " +
        "7.358,16.321C7.45,16.447 7.5,16.596 7.5,16.749Z"
private const val REPEAT_ONE_STROKE_BOTTOM = "M21.5,15C21.5,17.209 19.709,19 17.5,19H5.5"
private const val REPEAT_ONE_DIGIT =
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
