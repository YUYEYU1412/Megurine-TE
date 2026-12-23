package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.LocalAppActions
import android.app.Activity
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility as ComposeAnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.megurine.music.music.api.ListenMoeController
import moe.megurine.music.music.lyrics.desktop.DesktopLyricService
import moe.megurine.music.ui.components.CoverPickerSheet
import moe.megurine.music.ui.components.AppSheet
import moe.megurine.music.ui.components.LyricPickerSheet
import moe.megurine.music.ui.components.SheetCardAlpha
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.screens.LyricsFontRows
import moe.megurine.music.ui.screens.LyricsPositionRows
import moe.megurine.music.ui.screens.LyricsTranslationRows
import moe.megurine.music.ui.screens.LyricRomanRows
import moe.megurine.music.ui.screens.TitlePositionRow
import moe.megurine.music.ui.utils.applyThemeAwareSystemBars
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.utils.isCompactWindow
import moe.megurine.music.ui.utils.rememberImmersiveCoverAllowed
import moe.megurine.music.ui.utils.rememberWindowSizeDp
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PlayerPageContent(
    state: PlayerState,
    modifier: Modifier = Modifier,
    reveal: PlayerReveal = PlayerReveal(),
    onOpenQueue: () -> Unit = {},
    onMore: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
) {
    val appActions = LocalAppActions.current
    val systemHaptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val radio by ListenMoeController.state.collectAsStateWithLifecycle()
    val track by remember { derivedStateOf { state.track } }
    val playbackSong by remember { derivedStateOf { state.playback.song } }
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val insets = rememberPlayerInsets()

    val flowMode = settings.playerBackground == "flow"
    val flowDark = when (settings.flowStyle) {
        "dark" -> true
        "light" -> false
        else -> isAppDarkTheme()
    }
    val palette = playerPaletteFor(flowMode && !flowDark)
    val appDark = isAppDarkTheme()
    val statusBarDark = if (state.isExpanded) {
        if (flowMode) flowDark else true
    } else {
        appDark
    }
    LaunchedEffect(statusBarDark) {
        (context as? Activity)?.applyThemeAwareSystemBars(statusBarDark)
    }

    var showLyrics by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var showLyricPicker by remember { mutableStateOf(false) }
    var showPlaybackSheet by remember { mutableStateOf(false) }
    var showCoverPicker by remember { mutableStateOf(false) }

    var overlayPermissionGranted by remember { mutableStateOf(DesktopLyricService.canDrawOverlays(context)) }
    var pendingDesktopLyricEnable by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(context) {
        val lifecycleOwner = context as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayPermissionGranted = DesktopLyricService.canDrawOverlays(context)
                DesktopLyricService.onOverlayPermissionMayHaveChanged()
                if (pendingDesktopLyricEnable) {
                    pendingDesktopLyricEnable = false
                    if (overlayPermissionGranted) appActions.library.setDesktopLyricEnabled(true)
                }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    state.onPickCover = { if (state.canPickCover) showCoverPicker = true }

    val radioActive by remember(radio.active) {
        derivedStateOf { radio.active || state.playback.radio }
    }
    LaunchedEffect(radioActive) {
        if (radioActive) showLyrics = false
    }

    val lyricsUi = rememberPlayerLyrics(
        state = state,
        radioActive = radioActive,
        dropEmptyLyricLines = settings.dropEmptyLyricLines,
        lyricRomanMode = settings.lyricRomanMode,
    )

    val chromeVisible = !state.immersiveMode

    val playerFullyExpanded by remember(state.sheet) {
        derivedStateOf { state.sheet.progress >= 0.96f }
    }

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
                    appActions.playback.playSongs(listOf(match), 0, startAt)
                } else {
                    Toast.makeText(context, "未找到同名歌曲", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    CompositionLocalProvider(LocalPlayerPalette provides palette) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val windowSize = rememberWindowSizeDp()
            val isLandscape = maxWidth > maxHeight
            val isTablet = minOf(maxWidth, maxHeight) >= 600.dp
            val immersiveCoverAllowed = rememberImmersiveCoverAllowed()
            val screenMode = rememberPlayerScreenMode(
                settings = settings,
                isLandscape = isLandscape,
                isTablet = isTablet,
                compact = !isLandscape && !isTablet &&
                    (maxHeight < 720.dp || isCompactWindow(windowSize)),
                immersiveCoverAllowed = immersiveCoverAllowed,
            )
            val immersiveModeAllowed = screenMode.immersiveModeAllowed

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
            val compact = screenMode.compact
            val scale = if (compact) {
                minOf(maxWidth / 400.dp, maxHeight / 620.dp).coerceIn(0.68f, 1f)
            } else {
                1f
            }

            val compactArtwork = compactArtworkSize(maxWidth)
            val coverScale by animateFloatAsState(
                targetValue = if (state.isPlaying) {
                    1f
                } else if (compact) {
                    compactArtworkPausedScale(compactArtwork)
                } else {
                    0.85f
                },
                animationSpec = spring(
                    dampingRatio = 0.6f,
                    stiffness = 200f,
                    visibilityThreshold = 0.001f,
                ),
                label = "coverScale",
            )

            val coverFlipEnabled = screenMode.coverFlipEnabled
            val coverFlipDirection = state.playback.trackChangeDirection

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

            val actions = PlayerUiActions(
                onOpenPlaybackSettings = { showPlaybackSheet = true },
                onOpenQueue = onOpenQueue,
                onMore = onMore,
                onOpenSleepTimer = onOpenSleepTimer,
                onOpenLyricsSettings = { showLyricsSheet = true },
                onToggleImmersive = toggleImmersiveHere,
                onFetchOnline = onFetchOnline,
            )
            PlayerPagesLayout(
                mode = screenMode,
                state = state,
                track = track,
                reveal = reveal,
                settings = settings,
                coverScale = coverScale,
                lyrics = lyricsUi.lines,
                lyricIndex = lyricsUi.currentIndex,
                lyricsLoading = lyricsUi.loading,
                showLyrics = showLyrics && !radioActive,
                onShowLyricsChange = { showLyrics = it },
                radioMode = radioActive,
                fetchingOnline = fetchingOnline,
                chromeVisible = chromeVisible,
                coverFlipDirection = coverFlipDirection,
                insets = insets,
                scale = scale,
                palette = artwork.second,
                coverBitmap = artwork.first,
                actions = actions,
            )

            AppSheet(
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
                        LyricsTranslationRows()
                        LyricRomanRows(backdrop = null)
                    }
                    Spacer(Modifier.height(8.dp))
                    LyricsSheetCard {
                        SwitchPreference(
                            title = "桌面歌词",
                            checked = settings.desktopLyricEnabled && overlayPermissionGranted,
                            onCheckedChange = { enabled ->
                                systemHaptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                if (enabled && !overlayPermissionGranted) {
                                    pendingDesktopLyricEnable = true
                                    DesktopLyricService.requestPermission(context)
                                } else {
                                    appActions.library.setDesktopLyricEnabled(enabled)
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LyricsSheetCard {
                        ArrowPreference(
                            title = "自定义歌词",
                            summary = "为当前歌曲单独指定歌词",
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
                        appActions.stream.setLyricOverride(target, result)
                        appActions.playback.refreshLiveLyric()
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
