package moe.megurine.music.ui.player
import android.graphics.BlurMaskFilter
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativePaint
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.ui.utils.CoverSaver
import moe.megurine.music.ui.utils.rememberSetting
import moe.megurine.music.ui.utils.saveCoverOnLongPress
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AfterSalesPolicy
import top.yukonga.miuix.kmp.icon.symbol.DeletedApps
import top.yukonga.miuix.kmp.icon.symbol.FileDownloads
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.squircle.addSquircleRect
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import moe.megurine.music.ui.theme.AppColors

private const val CoverFadeSpecMs = 320
private const val LyricContentDurationMs = 400
private const val LyricContentOverlapMs = 100
private const val LyricContentPhaseMs = (LyricContentDurationMs + LyricContentOverlapMs) / 2
private const val LyricContentEnterDelayMs = LyricContentDurationMs - LyricContentPhaseMs
private const val LyricContentMinScale = 0.92f
private const val CoverPage = 0
private const val LyricPage = 1
private const val PagerSnapThreshold = 0.15f
private const val CoverActionFadeMs = 220
private const val CoverActionScrimAlpha = 0.4f
private const val CoverActionEnterScale = 0.92f
internal val CoverActionButtonSize = 62.dp
internal val CoverActionButtonGap = 30.dp
private val CoverActionIconSize = 28.dp
private const val CoverShadowAlpha = 0.38f
private const val CoverShadowSizeFraction = 0.98f
private const val CoverShadowOffsetFraction = 0.01f
internal val CoverShadowBlurRadius = 20.dp
private val CoverShadowLayerOutsets = LayerOutsets(all = 44.dp)

internal class ArtworkOverride(val bounds: Rect, val corner: Float)

@Composable
internal fun PlayerStage(
    state: PlayerState,
    track: PlayerTrack,
    spec: PlayerStageSpec,
    viewport: LyricViewportSpec,
    lyrics: List<LyricLine>,
    currentIndex: Int,
    lyricsLoading: Boolean,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    onPageProgress: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stageModifier = if (viewport.frameHeight > 0.dp) {
        modifier.layout { measurable, constraints ->
            val framePx = viewport.frameHeight.roundToPx()
            val topPx = viewport.topInset.roundToPx()
            val placeable = measurable.measure(
                Constraints.fixed(constraints.maxWidth, framePx),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(0, -topPx)
            }
        }
    } else {
        modifier
    }

    Box(
        modifier = stageModifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = state.sheet.contentDriftY(
                    state.sheet.progress.coerceIn(0f, 1f),
                )
            },
    ) {
        SwipeSwitchStage(
            state = state,
            track = track,
            spec = spec,
            viewport = viewport,
            lyrics = lyrics,
            currentIndex = currentIndex,
            lyricsLoading = lyricsLoading,
            showLyrics = showLyrics,
            onShowLyricsChange = onShowLyricsChange,
            onPageProgress = onPageProgress,
        )
    }
}

@Composable
private fun SwipeSwitchStage(
    state: PlayerState,
    track: PlayerTrack,
    spec: PlayerStageSpec,
    viewport: LyricViewportSpec,
    lyrics: List<LyricLine>,
    currentIndex: Int,
    lyricsLoading: Boolean,
    showLyrics: Boolean,
    onShowLyricsChange: (Boolean) -> Unit,
    onPageProgress: (Float) -> Unit,
) {
    val coverContentShift = (viewport.topInset - viewport.bottomInset) / 2
    val pagerState = rememberPagerState(
        initialPage = if (showLyrics) LyricPage else CoverPage,
        pageCount = { if (spec.allowLyricSwitch) 2 else 1 },
    )
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
        snapPositionalThreshold = PagerSnapThreshold,
    )

    LaunchedEffect(pagerState.settledPage) {
        val lyricsPage = pagerState.settledPage == LyricPage
        if (lyricsPage != showLyrics) onShowLyricsChange(lyricsPage)
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
            .collect { onPageProgress(it) }
    }

    LaunchedEffect(spec.allowLyricSwitch) {
        if (!spec.allowLyricSwitch && pagerState.currentPage != CoverPage) {
            pagerState.scrollToPage(CoverPage)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize().clipToBounds(),
        flingBehavior = flingBehavior,
        beyondViewportPageCount = 1,
        userScrollEnabled = track.hasSong && spec.allowLyricSwitch && !state.coverActionsVisible,
        key = { it },
    ) { page ->
        if (page == CoverPage) {
            PlayerCoverLayer(
                state = state,
                track = track,
                spec = CoverLayerSpec(
                    circular = spec.circular,
                    pageCorner = spec.pageCorner,
                    coverFraction = spec.coverFraction,
                    coverScale = spec.coverScale,
                    contentInset = spec.contentInset,
                    alignment = spec.alignment,
                    offsetY = spec.coverOffsetY,
                    fixedSize = spec.fixedCoverSize,
                    contentShift = coverContentShift,
                    flipEnabled = spec.coverFlipEnabled,
                    flipDirection = spec.coverFlipDirection,
                    shadow = true,
                ),
                onTap = null,
            )
        } else {
            PlayerLyricLayer(
                state = state,
                spec = LyricLayerSpec(
                    lines = lyrics,
                    currentIndex = currentIndex,
                    loading = lyricsLoading,
                    showTranslation = spec.showTranslation,
                    centered = spec.lyricCentered,
                    lyricInset = spec.lyricInset,
                    bottomReserve = spec.lyricBottomReserve,
                    viewport = viewport,
                ),
                onDismiss = null,
            )
        }
    }
}

@Composable
internal fun PlayerCoverLayer(
    state: PlayerState,
    track: PlayerTrack,
    spec: CoverLayerSpec,
    modifier: Modifier = Modifier,
    onTap: (() -> Unit)? = null,
    boundsOverride: (() -> ArtworkOverride?)? = null,
    pageDriftWeight: () -> Float = { 0f },
    pageFadeWeight: () -> Float = { 0f },
) {
    val circular = spec.circular
    val pageCorner = spec.pageCorner
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .offset(y = spec.contentShift),
        contentAlignment = spec.alignment,
    ) {
        val contentWidth = (maxWidth - spec.contentInset * 2).coerceAtLeast(0.dp)

        val desiredOffset = spec.offsetY.coerceAtLeast(0.dp)
        val maxSizeForOffset = (maxHeight - desiredOffset * 2).coerceAtLeast(0.dp)
        val coverSize = spec.fixedSize ?: (minOf(contentWidth, maxHeight) * spec.coverFraction)
            .coerceAtMost(maxSizeForOffset)
            .coerceAtLeast(0.dp)
        val appliedOffset = desiredOffset.coerceAtMost(((maxHeight - coverSize) / 2).coerceAtLeast(0.dp))
        val sheet = state.sheet
        val transform = LocalSheetTransform.current
        val sharedArtwork = LocalSharedArtwork.current

        val flyable = track.hasSong && track.coverUrl != null &&
            PlayerArtwork.peek(track.coverUrl) != null
        val density = LocalDensity.current
        val layoutRect = remember { mutableStateOf(Rect.Zero) }

        fun report(scale: Float) {
            val applied = scale.coerceIn(0.05f, 1f)
            if (abs(sheet.pageArtworkScale - applied) > 0.001f) {
                sheet.pageArtworkScale = applied
            }
            val override = boundsOverride?.invoke()
            if (override != null) {
                if (sheet.pageArtworkBounds != override.bounds) {
                    sheet.pageArtworkBounds = override.bounds
                }
                if (abs(sheet.pageArtworkCorner - override.corner) > 0.15f) {
                    sheet.pageArtworkCorner = override.corner
                }
                return
            }
            val rect = layoutRect.value
            if (rect.width <= 0f || rect.height <= 0f) return
            val halfWidth = rect.width * applied / 2f
            val halfHeight = rect.height * applied / 2f
            val visible = Rect(
                rect.center.x - halfWidth,
                rect.center.y - halfHeight,
                rect.center.x + halfWidth,
                rect.center.y + halfHeight,
            )
            val previous = sheet.pageArtworkBounds
            if (abs(previous.left - visible.left) > 0.15f ||
                abs(previous.top - visible.top) > 0.15f ||
                abs(previous.width - visible.width) > 0.15f ||
                abs(previous.height - visible.height) > 0.15f
            ) {
                sheet.pageArtworkBounds = visible
            }
            val base = if (circular) rect.width / 2f else with(density) { pageCorner.toPx() }
            if (abs(sheet.pageArtworkCorner - base * applied) > 0.15f) {
                sheet.pageArtworkCorner = base * applied
            }
        }

        SideEffect { report(spec.coverScale) }
        Box(
            modifier = Modifier
                .offset(y = appliedOffset)
                .size(coverSize)
                .graphicsLayer {
                    outsets = if (spec.shadow) CoverShadowLayerOutsets else LayerOutsets.Zero
                    alpha = if (sharedArtwork) 0f else 1f
                    val p = sheet.progress.coerceIn(0f, 1f)
                    val fadeWeight = pageFadeWeight().coerceIn(0f, 1f)
                    if (fadeWeight > 0f) {
                        alpha *= lerpF(1f, easeOutCubic((p - 0.1f) / 0.5f), fadeWeight)
                    }
                    if (flyable) {
                        val yieldWeight = pageDriftWeight().coerceIn(0f, 1f)
                        translationY = -sheet.contentDriftY(p) * (1f - yieldWeight)
                    } else {
                        alpha *= easeOutCubic((p - 0.1f) / 0.5f)
                    }
                }
                .onGloballyPositioned { coords ->
                    val origin = coords.positionInRoot()
                    val scale = transform.scale.takeIf { it > 0.0001f } ?: 1f
                    layoutRect.value = Rect(
                        (origin.x - transform.origin.x) / scale,
                        (origin.y - transform.origin.y) / scale,
                        (origin.x - transform.origin.x) / scale + coords.size.width / scale,
                        (origin.y - transform.origin.y) / scale + coords.size.height / scale,
                    )
                    report(spec.coverScale)
                }
                .graphicsLayer {
                    outsets = if (spec.shadow) CoverShadowLayerOutsets else LayerOutsets.Zero
                    scaleX = spec.coverScale
                    scaleY = spec.coverScale
                }
                .then(if (spec.shadow) Modifier.coverShadow(circular, pageCorner) else Modifier)
                .then(
                    if (track.hasSong) {
                        Modifier
                    } else {
                        Modifier.background(
                            MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f)
                        )
                    }
                )
                .coverFrame(circular, pageCorner),
            contentAlignment = Alignment.Center,
        ) {
            CoverArt(
                state = state,
                track = track,
                pageCorner = pageCorner,
                circular = circular,
                flipEnabled = spec.flipEnabled,
                flipDirection = spec.flipDirection,
                onTap = onTap,
                showActionButtons = spec.showActionButtons,
            )
        }
    }
}

@Composable
internal fun PlayerLyricLayer(
    state: PlayerState,
    spec: LyricLayerSpec,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    val hasLyrics = spec.lines.isNotEmpty()
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = state.sheet.progress.coerceIn(0f, 1f)
                alpha = easeOutCubic((p - 0.1f) / 0.5f)
            },
    ) {
        if (hasLyrics) {
            AnimatedContent(
                targetState = spec.lines,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val enter = tween<Float>(
                        LyricContentPhaseMs,
                        LyricContentEnterDelayMs,
                        easing = LinearOutSlowInEasing,
                    )
                    val exit = tween<Float>(LyricContentPhaseMs, easing = LinearEasing)
                    (fadeIn(enter) + scaleIn(enter, LyricContentMinScale)).togetherWith(
                        fadeOut(exit) + scaleOut(exit, LyricContentMinScale)
                    ).using(null)
                },
                contentAlignment = Alignment.Center,
                label = "playerLyricContent",
            ) { targetLines ->
                LyricsView(
                    lines = targetLines,
                    currentIndex = spec.currentIndex,
                    showTranslation = spec.showTranslation,
                    centered = spec.centered,
                    onSeek = { state.seekTo(it) },
                    modifier = Modifier.fillMaxSize(),
                    horizontalInset = spec.lyricInset,
                    bottomReserve = spec.bottomReserve,
                    viewportTopInset = spec.viewport.topInset,
                    viewportBottomInset = spec.viewport.lyricBottomInset ?: spec.viewport.bottomInset,
                    viewportCenterOffset = spec.viewport.centerOffset,
                    viewportImmersiveAlpha = spec.viewport.immersiveAlpha,
                    onDismiss = onDismiss,
                    gesturesEnabled = !state.coverActionsVisible,
                )
            }
        } else {
            NoLyricsHint(
                onBack = onDismiss,
                loading = spec.loading,
                topInset = spec.viewport.topInset,
                bottomInset = spec.viewport.lyricBottomInset ?: spec.viewport.bottomInset,
            )
        }
    }
}

@Composable
private fun CoverArt(
    state: PlayerState,
    track: PlayerTrack,
    pageCorner: Dp,
    circular: Boolean,
    flipEnabled: Boolean,
    flipDirection: Int,
    onTap: (() -> Unit)?,
    showActionButtons: Boolean,
) {
    val spin = circular && rememberSetting { it.coverRotate } && !rememberSetting { it.immersiveCover }
    val coverActionsEnabled = state.canPickCover
    LaunchedEffect(coverActionsEnabled) {
        if (!coverActionsEnabled) state.coverActionsVisible = false
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .saveCoverOnLongPress(
                url = track.coverUrl,
                name = track.title,
                onTap = {
                    if (coverActionsEnabled && state.coverActionsVisible) {
                        state.coverActionsVisible = false
                    } else {
                        onTap?.invoke()
                    }
                },
                onLongPress = if (coverActionsEnabled) {
                    { state.coverActionsVisible = true }
                } else {
                    null
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (track.hasSong) {
            FlippingCover(
                url = track.coverUrl,
                enabled = flipEnabled,
                spin = spin,
                direction = flipDirection,
                circular = circular,
                corner = pageCorner,
                contentDescription = track.title,
                maxSize = CoverSize.LARGE.decode,
                modifier = Modifier.fillMaxSize(),
                spinKey = track.coverKey,
            )
        }
        if (coverActionsEnabled) {
            CoverActionOverlay(
                state = state,
                track = track,
                visible = state.coverActionsVisible,
                showScrim = true,
                showButtons = showActionButtons,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
internal fun CoverActionOverlay(
    state: PlayerState,
    track: PlayerTrack,
    visible: Boolean,
    showScrim: Boolean,
    showButtons: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = updateTransition(targetState = visible, label = "coverActions")
    val progress = transition.animateFloat(
        transitionSpec = { tween(CoverActionFadeMs, easing = FastOutSlowInEasing) },
        label = "coverActionsProgress",
    ) { if (it) 1f else 0f }
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scheme = MiuixTheme.colorScheme
    val hasCoverOverride = state.hasCoverOverride
    val restorePending = remember { mutableStateOf(false) }
    LaunchedEffect(restorePending.value, visible) {
        if (!restorePending.value) return@LaunchedEffect
        if (visible) {
            restorePending.value = false
            return@LaunchedEffect
        }
        snapshotFlow { progress.value }.first { it <= 0f }
        restorePending.value = false
        state.resetCoverOverride()
    }
    val keepRestoreButton = hasCoverOverride || restorePending.value
    if (!transition.currentState && !transition.targetState && !restorePending.value) return
    Box(modifier = modifier) {
        if (showScrim) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = progress.value }
                    .background(AppColors.Black.copy(alpha = CoverActionScrimAlpha))
                    .clickable(
                        enabled = visible,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { state.coverActionsVisible = false },
                    ),
            )
        }
        if (showButtons) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        val p = progress.value
                        alpha = p
                        val s = CoverActionEnterScale + (1f - CoverActionEnterScale) * p
                        scaleX = s
                        scaleY = s
                    },
                horizontalArrangement = Arrangement.spacedBy(CoverActionButtonGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverActionButton(
                    onClick = {
                        if (visible) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            state.coverActionsVisible = false
                            scope.launch {
                                val ok = CoverSaver.save(context, track.coverUrl, track.title)
                                Toast.makeText(
                                    context,
                                    if (ok) "已保存封面到 Pictures/Megurine" else "封面保存失败",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                    icon = MiuixIcons.Symbol.FileDownloads.toImageVector(SymbolWeights.Demibold),
                    description = "下载封面",
                    tint = scheme.onSurface,
                )
                CoverActionButton(
                    onClick = {
                        if (visible) {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            state.coverActionsVisible = false
                            state.onPickCover?.invoke()
                        }
                    },
                    icon = MiuixIcons.Symbol.Photos.toImageVector(SymbolWeights.Demibold),
                    description = "更换封面",
                    tint = scheme.onSurface,
                )
                if (keepRestoreButton) {
                    CoverActionButton(
                        onClick = {
                            if (visible) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                restorePending.value = true
                                state.coverActionsVisible = false
                            }
                        },
                        icon = MiuixIcons.Symbol.DeletedApps.toImageVector(SymbolWeights.Demibold),
                        description = "还原封面",
                        tint = scheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverActionButton(
    onClick: () -> Unit,
    icon: ImageVector,
    description: String,
    tint: Color,
) {
    val fill = MiuixTheme.colorScheme.surfaceContainerHigh
    Box(
        modifier = Modifier
            .size(CoverActionButtonSize)
            .clip(CircleShape)
            .background(fill, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(CoverActionIconSize),
            tint = tint,
        )
    }
}

@Composable
private fun NoLyricsHint(
    onBack: (() -> Unit)? = null,
    loading: Boolean = false,
    topInset: Dp = 0.dp,
    bottomInset: Dp = 0.dp,
) {
    val palette = LocalPlayerPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (onBack != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onBack,
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topInset, bottom = bottomInset),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                imageVector = MiuixIcons.Symbol.AfterSalesPolicy.toImageVector(SymbolWeights.Demibold),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                colorFilter = ColorFilter.tint(palette.primary.copy(alpha = 0.42f)),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = if (loading) "加载歌词中..." else "没有歌词",
                color = palette.secondary,
                fontSize = 17.sp,
            )
        }
    }
}

internal fun coverShadowPath(
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    circular: Boolean,
    squircleEnabled: Boolean,
): Path = Path().apply {
    val shadowWidth = width * CoverShadowSizeFraction
    val shadowHeight = height * CoverShadowSizeFraction
    if (circular) {
        addOval(Rect(0f, 0f, shadowWidth, shadowHeight))
    } else {
        addSquircleRect(
            width = shadowWidth,
            height = shadowHeight,
            cornerRadius = cornerRadiusPx,
            squircleEnabled = squircleEnabled,
        )
    }
}

internal fun DrawScope.drawCoverShadow(
    path: Path,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    blurRadiusPx: Float,
    alpha: Float = 1f,
) {
    if (alpha <= 0.001f) return
    val shadowPaint = Paint().apply {
        color = AppColors.Black.copy(alpha = CoverShadowAlpha * alpha.coerceIn(0f, 1f))
        nativePaint.maskFilter = BlurMaskFilter(
            blurRadiusPx,
            BlurMaskFilter.Blur.NORMAL,
        )
    }
    drawIntoCanvas { canvas ->
        canvas.save()
        canvas.translate(
            left + width * CoverShadowOffsetFraction,
            top + height * CoverShadowOffsetFraction,
        )
        canvas.drawPath(path, shadowPaint)
        canvas.restore()
    }
}

@Composable
private fun Modifier.coverShadow(circular: Boolean, cornerRadius: Dp): Modifier {
    val squircleEnabled = isSquircleEnabled()
    return drawWithCache {
        val width = size.width
        val height = size.height
        val shadowPath = coverShadowPath(
            width = width,
            height = height,
            cornerRadiusPx = cornerRadius.toPx(),
            circular = circular,
            squircleEnabled = squircleEnabled,
        )
        val blurRadiusPx = CoverShadowBlurRadius.toPx()
        onDrawBehind {
            drawCoverShadow(
                path = shadowPath,
                left = 0f,
                top = 0f,
                width = width,
                height = height,
                blurRadiusPx = blurRadiusPx,
            )
        }
    }
}

@Composable
internal fun Modifier.coverFrame(circular: Boolean, corner: Dp = CoverRoundedCorner): Modifier {
    return if (circular) {
        clip(CircleShape)
    } else {
        squircleClip(corner)
    }
}
