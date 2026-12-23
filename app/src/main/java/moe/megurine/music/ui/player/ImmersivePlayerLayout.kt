package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import moe.megurine.music.ui.utils.saveCoverOnLongPress
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec

internal val ImmersiveCoverTitleGap = 4.dp
internal val ImmersiveCoverAnchorLift = 42.dp
internal const val ImmersivePagerSnapThreshold = 0.15f

@Composable
internal fun ImmersivePlayerLayout(
    model: PlayerLayoutModel,
    actions: PlayerUiActions,
    env: PlayerLayoutEnv,
    modifier: Modifier = Modifier,
) {
    val appActions = LocalAppActions.current
    val state = model.state
    val track = model.track
    val settings = model.settings
    val radioMode = model.radioMode
    val showLyrics = model.showLyrics
    val showLyricsChange = model.onShowLyricsChange
    val trackChangeDirection = model.trackChangeDirection
    val canPickCover by remember {
        derivedStateOf { state.canPickCover }
    }
    var lyricProgress by remember {
        mutableFloatStateOf(if (showLyrics) 1f else 0f)
    }

    val scope = rememberCoroutineScope()
    val sheet = state.sheet
    val density = LocalDensity.current
    val titleAlpha by playerChromeAlpha(model.chromeVisible)
    val titleOpenActions = rememberPlayerTitleOpenActions(state, !radioMode)
    val navBarPadding = env.insets.navBottom
    val statusTop = env.insets.statusTop
    val scale = env.scale

    var transportHeightPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenWidthPx = constraints.maxWidth.toFloat()
        val screenHeightPx = constraints.maxHeight.toFloat()

        val screenHeight = maxHeight
        val coverSide = minOf(maxWidth, screenHeight)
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
            if (lyricsPage != showLyrics) showLyricsChange(lyricsPage)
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
                SilentHapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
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
                spec = CoverLayerSpec(
                    circular = false,
                    pageCorner = 0.dp,
                    coverFraction = 1f,
                    coverScale = 1f,
                    contentInset = 0.dp,
                    alignment = Alignment.Center,
                    fixedSize = coverSide,
                    showActionButtons = false,
                ),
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
            userScrollEnabled = track.hasSong && !radioMode && !state.coverActionsVisible,
            key = { it },
        ) { page ->
            if (page == 0) {
                val coverPageInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (state.coverActionsVisible) {
                                Modifier.clickable(
                                    interactionSource = coverPageInteraction,
                                    indication = null,
                                    onClick = { state.coverActionsVisible = false },
                                )
                            } else {
                                Modifier.saveCoverOnLongPress(
                                    url = track.coverUrl,
                                    name = track.title,
                                    onTap = coverTap,
                                    onLongPress = if (canPickCover) {
                                        { state.coverActionsVisible = true }
                                    } else {
                                        null
                                    },
                                )
                            }
                        ),
                ) {
                    if (canPickCover) {
                        CoverActionOverlay(
                            state = state,
                            track = track,
                            visible = state.coverActionsVisible,
                            showScrim = false,
                            showButtons = true,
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
                                },
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(headerReserve))
                    PlayerLyricLayer(
                        state = state,
                        spec = LyricLayerSpec(
                            lines = model.lyrics,
                            currentIndex = model.lyricIndex,
                            loading = model.lyricsLoading,
                            showTranslation = settings.showLyricsTranslation,
                            centered = settings.lyricCentered,
                            lyricInset = PageSideInset + PlayerSpacing.ProgressSideInset,
                            bottomReserve = lyricsBottomReserve,
                        ),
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
            onOpenAlbum = titleOpenActions.onOpenAlbum,
            onOpenArtist = titleOpenActions.onOpenArtist,
            onLongPress = rememberTrackCopyAction(track, radioMode),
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
                actions = actions,
                scale = scale,
                reveal = model.reveal.controls,
                chromeVisible = model.chromeVisible,
                topSpacer = 0.dp,
                modifier = Modifier
                    .padding(horizontal = PageSideInset)
                    .onSizeChanged { transportHeightPx = it.height.toFloat() },
                radioMode = radioMode,
                fetchingOnline = model.fetchingOnline,
                lyricsActionsPersistent = false,
                lyricsActionsInFlow = false,
                sheet = state.sheet,
                title = {
                    Column(
                        modifier = Modifier
                            .offset(y = ProgressShift)
                            .graphicsLayer {
                                alpha = titleAlpha * (1f - lyricProgress.coerceIn(0f, 1f))
                            },
                    ) {
                        PlayerTitle(
                            track = track,
                            revealHeader = model.reveal.header,
                            centered = settings.titleCentered,
                            sheet = null,
                            direction = trackChangeDirection,
                            onOpenAlbum = titleOpenActions.onOpenAlbum,
                            onOpenArtist = titleOpenActions.onOpenArtist,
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
                        alpha = titleAlpha * model.reveal.controls.coerceIn(0f, 1f) *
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
                        enabled = model.chromeVisible && onLyricsPage,
                        onClick = {
                            SilentHapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            actions.onOpenLyricsSettings()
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
                        enabled = model.chromeVisible && onLyricsPage,
                        onClick = {
                            SilentHapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setShowLyricsTranslation(!settings.showLyricsTranslation)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ImmersiveLyricsHeader(
    track: PlayerTrack,
    topInset: Dp,
    inset: Dp,
    thumbSize: Dp,
    titleGap: Dp,
    alpha: Float,
    progress: () -> Float,
    onOpenAlbum: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val titleFontSize = with(density) { (18.sp.toPx() + 4f).toSp() }
    val titleOffsetPx = with(density) { (thumbSize + titleGap).toPx() }
    val headerVisible by remember { derivedStateOf { progress() > 0.5f && alpha > 0.01f } }
    val titleGesture = rememberTitleLineGestureModifier(
        gestureKey = trackTitleKey(track) + "#immersiveTitle",
        onClick = onOpenAlbum,
        onLongPress = onLongPress,
        enabled = headerVisible,
    )
    val artistGesture = rememberTitleLineGestureModifier(
        gestureKey = trackTitleKey(track) + "#immersiveArtist",
        onClick = onOpenArtist,
        onLongPress = onLongPress,
        enabled = headerVisible,
    )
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
                modifier = Modifier
                    .fillMaxWidth()
                    .then(titleGesture),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = track.artist,
                color = PageTextSecondary,
                style = MiuixTheme.textStyles.footnote1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(artistGesture),
            )
        }
    }
}


