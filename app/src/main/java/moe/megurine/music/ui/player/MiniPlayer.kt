package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import moe.megurine.music.music.lyrics.BarLyricLine
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.ui.components.GlassCapsule
import moe.megurine.music.ui.components.floatingBarGlass
import moe.megurine.music.ui.components.floatingBarShadow
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.utils.BottomFloatingHeight
import moe.megurine.music.ui.utils.BottomFloatingWidthFraction
import moe.megurine.music.ui.utils.rememberBottomDockInset
import moe.megurine.music.ui.utils.rememberSetting
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

val MiniPlayerHeight = BottomFloatingHeight
const val MiniPlayerWidthFraction = BottomFloatingWidthFraction
val MiniPlayerToNavBarSpacing = 8.dp
@Composable
fun bottomBarAreaHeight(): Dp = MiniPlayerHeight + rememberBottomDockInset()

private const val SwipeCommitFraction = 0.20f
private const val MiniPlayerPlaceholderIconFraction = 0.56f

private data class BarPrimaryTarget(
    val text: String,
    val barLine: BarLyricLine?,
    val lyric: Boolean,
)

private data class BarSubtitleTarget(
    val text: String,
    val barLine: BarLyricLine?,
    val lyric: Boolean,
)

private val MiniPlayerStartInset = 14.dp
private val SwipeRebound = spring<Float>(
    dampingRatio = 0.72f,
    stiffness = 520f,
    visibilityThreshold = 0.5f,
)

@Composable
fun MiniPlayer(
    state: PlayerState,
    backdrop: Backdrop,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenQueue: () -> Unit = {},
    widthFraction: Float = MiniPlayerWidthFraction,

    width: Dp? = null,
    barHeight: Dp = MiniPlayerHeight,
    queueExpand: () -> Float = { 1f },
    touchEnabled: Boolean = true,
) {
    val sheet = state.sheet
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val density = LocalDensity.current.density
    val dragState = rememberDraggableState { delta -> sheet.dragBy(delta) }

    Box(
        modifier = modifier
            .then(
                if (width != null) {
                    Modifier.width(width)
                } else {
                    Modifier.fillMaxWidth(widthFraction)
                },
            )
            .graphicsLayer { alpha = if (sheet.isMounted) 0f else 1f }
            .then(
                if (!touchEnabled) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    }
                } else {
                    Modifier
                },
            )
            .floatingBarShadow(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .floatingBarGlass(
                    backdrop = backdrop,
                    shape = GlassCapsule(),
                    enabled = advancedMaterial,
                )
                .clip(GlassCapsule())
                .clickable(
                    enabled = touchEnabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onExpand,
                )
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    // 未播放歌曲时禁止上划展开：与 onExpand 的 hasSong 检查保持一致，
                    // 避免点击打不开（提示空列表）但上划却打开空播放页的不一致。
                    enabled = touchEnabled && state.track.hasSong && !state.isExpanded,
                    onDragStarted = { sheet.dragStart() },
                    onDragStopped = { velocity -> sheet.dragEnd(velocity, density) },
                )
                .onGloballyPositioned { coords ->

                    if (!sheet.isDragging && (!sheet.isTransitionActive || !sheet.targetOpen)) {
                        sheet.barBounds = coords.boundsInRoot()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            MiniPlayerBarContent(
                state = state,
                barHeight = barHeight,
                interactive = true,
                touchEnabled = touchEnabled,
                onOpenQueue = onOpenQueue,
                queueExpand = queueExpand,
            )
        }
    }
}

@Composable
internal fun MiniPlayerBarContent(
    state: PlayerState,
    barHeight: Dp,
    modifier: Modifier = Modifier,
    coverAlpha: () -> Float = { 1f },
    interactive: Boolean = true,
    touchEnabled: Boolean = interactive,
    onOpenQueue: () -> Unit = {},
    queueExpand: () -> Float = { 1f },
) {
    val appActions = LocalAppActions.current
    val sheet = state.sheet
    val track by remember { derivedStateOf { state.track } }
    val trackChangeDirection by remember { derivedStateOf { state.playback.trackChangeDirection } }
    val playing by remember { derivedStateOf { state.isPlaying } }
    val scope = rememberCoroutineScope()
    val coverCircular = rememberSetting { it.coverCircular }
    val coverRotate = rememberSetting { it.coverRotate }
    val immersiveCover = rememberSetting { it.immersiveCover }
    val effectiveCircular = coverCircular && !immersiveCover
    val playBarLyricsEnabled = rememberSetting { it.playBarLyrics }
    val barLyricsTranslationEnabled = rememberSetting { it.playBarLyricsTranslation }
    val barLyric by appActions.playback.playBarLyric.collectAsStateWithLifecycle()
    val barLyricTranslation by appActions.playback.playBarLyricTranslation.collectAsStateWithLifecycle()
    val barLyricLine by appActions.playback.playBarLyricLine.collectAsStateWithLifecycle()

    val showBarLyric = playBarLyricsEnabled && track.hasSong && barLyric.isNotBlank()

    val primaryTarget = remember(showBarLyric, barLyric, barLyricLine, track.title) {
        if (showBarLyric) {
            BarPrimaryTarget(barLyric, barLyricLine, true)
        } else {
            BarPrimaryTarget(track.title, null, false)
        }
    }
    val subtitleTarget = remember(
        showBarLyric,
        barLyricsTranslationEnabled,
        barLyricTranslation,
        barLyricLine,
        track.artist,
    ) {
        if (showBarLyric && barLyricsTranslationEnabled && barLyricTranslation.isNotBlank()) {
            BarSubtitleTarget(barLyricTranslation, barLyricLine, true)
        } else {
            BarSubtitleTarget(track.artist, null, false)
        }
    }

    val miniSize = barHeight - 12.dp

    val coverShapeCorner by animateDpAsState(
        targetValue = if (effectiveCircular) miniSize / 2 else CoverRoundedCorner,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "miniCoverShape",
    )

    val leadingInset by animateDpAsState(
        targetValue = if (effectiveCircular) {
            ((barHeight - miniSize) / 2).coerceAtLeast(0.dp)
        } else {
            MiniPlayerStartInset
        },
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "miniCoverInset",
    )

    val offsetX = remember { Animatable(0f) }

    var corridorWpx by remember { mutableFloatStateOf(0f) }
    var textWpx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val textAlpha = remember { Animatable(1f) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    fun scrollLo(): Float = -(textWpx - corridorWpx).coerceAtLeast(0f)
    fun slideExitPx(sizeWidth: Float): Float =
        (if (corridorWpx > 0f) corridorWpx else sizeWidth) + with(density) { 40.dp.toPx() }

    Row(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (interactive && touchEnabled) {
                    Modifier.pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragTotal = 0f
                                scope.launch {
                                    offsetX.stop()
                                    textAlpha.stop()
                                }
                            },
                            onDragCancel = {
                                dragTotal = 0f
                                scope.launch {
                                    offsetX.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 520f))
                                    textAlpha.animateTo(1f, tween(160))
                                }
                            },
                            onDragEnd = {
                                val commitPx = size.width * SwipeCommitFraction
                                val canChange = state.track.hasSong && !appActions.playback.isRadio()
                                scope.launch {
                                    when {
                                        canChange && dragTotal < -commitPx -> {
                                            val exit = slideExitPx(size.width.toFloat())
                                            val a = launch {
                                                offsetX.animateTo(-exit, tween(240, easing = FastOutSlowInEasing))
                                            }
                                            val b = launch { textAlpha.animateTo(0f, tween(180)) }
                                            a.join(); b.join()
                                            state.next()
                                            offsetX.snapTo(exit)
                                            textAlpha.snapTo(1f)
                                            offsetX.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                                        }

                                        canChange && dragTotal > commitPx -> {
                                            val exit = slideExitPx(size.width.toFloat())
                                            val a = launch {
                                                offsetX.animateTo(exit, tween(240, easing = FastOutSlowInEasing))
                                            }
                                            val b = launch { textAlpha.animateTo(0f, tween(180)) }
                                            a.join(); b.join()
                                            state.previous()
                                            offsetX.snapTo(-exit)
                                            textAlpha.snapTo(1f)
                                            offsetX.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                                        }

                                        else -> {
                                            offsetX.animateTo(0f, SwipeRebound)
                                            textAlpha.animateTo(1f, tween(160))
                                        }
                                    }
                                    dragTotal = 0f
                                }
                            },
                        ) { change, dragAmount ->
                            change.consume()
                            dragTotal += dragAmount
                            scope.launch {
                                val raw = offsetX.value + dragAmount
                                val next = when {
                                    raw < scrollLo() -> scrollLo() + (raw - scrollLo()) * 0.3f
                                    raw > 0f -> raw * 0.3f
                                    else -> raw
                                }
                                offsetX.snapTo(next)
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )

            .padding(start = leadingInset, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(miniSize)
                .graphicsLayer { alpha = coverAlpha() }
                .clip(RoundedCornerShape(coverShapeCorner))
                .onGloballyPositioned { coords ->

                    if (interactive && !sheet.isDragging &&
                        (!sheet.isTransitionActive || !sheet.targetOpen)
                    ) {
                        sheet.barArtworkBounds = coords.boundsInRoot()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            FlippingCover(
                url = track.coverUrlSmall ?: track.coverUrl,
                enabled = true,

                spin = coverRotate && effectiveCircular,
                direction = trackChangeDirection,
                circular = effectiveCircular,
                corner = coverShapeCorner,
                contentDescription = track.title,
                maxSize = CoverSize.SMALL.decode,

                shape = RoundedCornerShape(coverShapeCorner),
                placeholderIconFraction = MiniPlayerPlaceholderIconFraction,
                modifier = Modifier.fillMaxSize(),
                spinKey = track.coverKey,
            )
        }

        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .clipToBounds()
                .graphicsLayer { alpha = textAlpha.value }
                .onGloballyPositioned { coords -> corridorWpx = coords.size.width.toFloat() }
                .padding(horizontal = 2.dp),
        ) {
            val corridorDp = with(density) { corridorWpx.toDp() }
            Column(
                modifier = Modifier
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .onGloballyPositioned { coords -> textWpx = coords.size.width.toFloat() }
                    .graphicsLayer { translationX = offsetX.value },
            ) {
                AnimatedContent(
                    targetState = primaryTarget,
                    transitionSpec = {
                        if (initialState.lyric && targetState.lyric) {
                            slideInHorizontally(
                                animationSpec = tween(500, easing = FastOutSlowInEasing),
                            ) { w -> w }.togetherWith(
                                slideOutHorizontally(
                                    animationSpec = tween(500, easing = FastOutSlowInEasing),
                                ) { w -> -w },
                            ).using(null)
                        } else {
                            (
                                slideInVertically(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                ) { h -> h } + fadeIn(tween(170))
                                ).togetherWith(
                                slideOutVertically(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                ) { h -> -h } + fadeOut(tween(140)),
                            )
                        }
                    },
                    label = "miniBarTitle",
                ) { target ->
                    val lyricLine = target.barLine
                    if (target.lyric && lyricLine != null) {
                        MiniBarLyric(
                            barLine = lyricLine,
                            color = MiuixTheme.colorScheme.onSurface,
                            playing = playing,
                            modifier = if (corridorWpx > 0f) Modifier.width(corridorDp) else Modifier,
                        )
                    } else {
                        Text(
                            text = target.text,
                            color = MiuixTheme.colorScheme.onSurface,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (corridorWpx > 0f) Modifier.widthIn(max = corridorDp) else Modifier,
                        )
                    }
                }
                AnimatedContent(
                    targetState = subtitleTarget,
                    transitionSpec = {
                        if (initialState.lyric && targetState.lyric) {
                            slideInHorizontally(
                                animationSpec = tween(500, easing = FastOutSlowInEasing),
                            ) { w -> w }.togetherWith(
                                slideOutHorizontally(
                                    animationSpec = tween(500, easing = FastOutSlowInEasing),
                                ) { w -> -w },
                            ).using(null)
                        } else {
                            (
                                slideInVertically(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                ) { h -> h } + fadeIn(tween(170))
                                ).togetherWith(
                                slideOutVertically(
                                    animationSpec = tween(280, easing = FastOutSlowInEasing),
                                ) { h -> -h } + fadeOut(tween(140)),
                            )
                        }
                    },
                    label = "miniBarSubtitle",
                ) { target ->
                    val subtitleLine = target.barLine
                    if (target.lyric && subtitleLine != null) {
                        MiniBarLyric(
                            barLine = subtitleLine,
                            text = target.text,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.footnote1,
                            playing = playing,
                            karaoke = false,
                            modifier = if (corridorWpx > 0f) Modifier.width(corridorDp) else Modifier,
                        )
                    } else {
                        Text(
                            text = target.text,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.footnote1,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (corridorWpx > 0f) Modifier.widthIn(max = corridorDp) else Modifier,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        PlayPauseButton(
            playing = playing,
            tint = MiuixTheme.colorScheme.onSurface,
            boxSize = 36.dp,
            iconSize = 22.dp,
            onClick = { if (touchEnabled) state.togglePlayPause() },
        )
        val queueAlpha = queueExpand().coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .width(36.dp * queueAlpha)
                .graphicsLayer { alpha = queueAlpha },
            contentAlignment = Alignment.Center,
        ) {
            MiniPlayerControl(
                imageVector = MiuixIcons.Symbol.Playlist.toImageVector(SymbolWeights.Demibold),
                description = "播放列表",

                iconSize = 26.dp,
                enabled = touchEnabled,
                onClick = { onOpenQueue() },
            )
        }
    }
}

@Composable
private fun MiniPlayerControl(
    res: Int? = null,
    imageVector: ImageVector? = null,
    description: String,
    iconSize: Dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = Pair(res, description),
            transitionSpec = {
                (fadeIn(tween(120)) + scaleIn(tween(180, delayMillis = 60), initialScale = 0.6f))
                    .togetherWith(fadeOut(tween(110)) + scaleOut(tween(140), targetScale = 0.6f))
            },
            label = "miniPlayerControl",
        ) { (targetRes, _) ->
            if (targetRes != null) {
                Image(
                    painter = painterResource(targetRes),
                    contentDescription = description,
                    modifier = Modifier.size(iconSize),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                )
            } else {
                Image(
                    imageVector = requireNotNull(imageVector),
                    contentDescription = description,
                    modifier = Modifier.size(iconSize),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                )
            }
        }
    }
}
