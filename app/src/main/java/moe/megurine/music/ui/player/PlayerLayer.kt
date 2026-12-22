package moe.megurine.music.ui.player
import moe.megurine.music.ui.actions.LocalAppActions
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import moe.megurine.music.ui.components.floatingBarGlass
import moe.megurine.music.ui.components.floatingBarShadow
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.utils.rememberImmersiveCoverAllowed
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.squircle.isSquircleEnabled

private const val ScreenCornerCutoff = 0.999f

@Composable
fun PlayerLayer(
    state: PlayerState,
    modifier: Modifier = Modifier,

    contentBackdrop: LayerBackdrop? = null,
    glassBackdrop: Backdrop? = null,
    onOpenQueue: () -> Unit = {},
    onMore: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},

    queueExpand: () -> Float = { 1f },
) {
    val appActions = LocalAppActions.current
    BackHandler(enabled = state.isExpanded || state.coverActionsVisible) {
        if (state.coverActionsVisible) {
            state.coverActionsVisible = false
        } else {
            state.collapse()
        }
    }
    LaunchedEffect(state.isExpanded) {
        state.coverActionsVisible = false
    }

    val sheet = state.sheet
    val settings by appActions.library.settings.collectAsStateWithLifecycle()

    val immersiveCoverAllowed = rememberImmersiveCoverAllowed()
    val mounted by remember { derivedStateOf { sheet.isMounted } }

    val spin = coverSpinEnabled(settings)

    val playing by remember { derivedStateOf { state.isPlaying } }
    val track by remember { derivedStateOf { state.track } }
    CoverSpinDriver(
        enabled = spin,
        playing = playing,

        frozen = {
            val p = sheet.progress
            p > 0.002f && p < 0.998f
        },
    )

    if (!mounted) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (state.coverActionsVisible) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { state.coverActionsVisible = false }
                    }
                } else {
                    Modifier
                }
            ),
    ) {
        val density = LocalDensity.current
        val windowWidth = constraints.maxWidth
        val windowHeight = constraints.maxHeight
        val windowWidthPx = windowWidth.toFloat()
        val windowHeightPx = windowHeight.toFloat()

        SideEffect {
            sheet.windowWidth = windowWidthPx
            sheet.windowHeight = windowHeightPx
        }

        val transform = remember { SheetTransform() }
        val advancedMaterial = LocalAdvancedMaterialEnabled.current

        val bar = sheet.barBounds
        val barHeight = if (bar.height > 0f) with(density) { bar.height.toDp() } else MiniPlayerHeight
        val barWidth = if (bar.width > 0f) {
            with(density) { bar.width.toDp() }
        } else {
            with(density) { windowWidthPx.toDp() * MiniPlayerWidthFraction }
        }
        val barCornerPx = if (bar.height > 0f) minOf(bar.height, bar.width) / 2f else 0f

        val barArtworkCornerPx = if (settings.coverCircular && !settings.immersiveCover) {
            barCornerPx
        } else {
            with(density) { CoverRoundedCorner.toPx() }
        }

        val glassVisible by remember { derivedStateOf { sheet.progress < PlayerSheetSpec.HandoffEnd } }
        val artworkAreaReady by remember(settings.immersiveCover) {
            derivedStateOf {
                val lyricsPageCollapsing = sheet.isCollapsing &&
                    (sheet.pageArtworkAnchored ||
                        (!settings.immersiveCover && sheet.pageOnLyricsPage))

                !lyricsPageCollapsing &&
                    sheet.isTransitionActive &&
                    sheet.progress > 0.0005f &&
                    sheet.barArtworkBounds.width > 0f &&
                    sheet.pageArtworkBounds.width > 0f
            }
        }
        val artwork = if (artworkAreaReady) PlayerArtwork.peek(track.coverUrl)?.first else null

        val screenCornerPx = rememberDeviceCornerPx()
        val deviceCornerPx = if (rememberUsesScreenCorners()) screenCornerPx else 0f

        fun cornerPx(): Float {
            val p = sheet.progress.coerceIn(0f, 1f)
            if (p >= ScreenCornerCutoff) return 0f
            return lerpF(barCornerPx, deviceCornerPx, p)
        }

        CompositionLocalProvider(
            LocalSheetTransform provides transform,
            LocalSharedArtwork provides (artwork != null),
        ) {
            Box(Modifier.fillMaxSize()) {
                if (glassVisible) {
                    val rect = sheet.containerRect(sheet.progress.coerceIn(0f, 1f))
                    val corner = with(density) { cornerPx().toDp() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                            .size(
                                with(density) { rect.width.coerceAtLeast(1f).toDp() },
                                with(density) { rect.height.coerceAtLeast(1f).toDp() },
                            )
                            .floatingBarShadow((1f - sheet.progress / 0.01f).coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(corner))
                            .floatingBarGlass(
                                backdrop = glassBackdrop,
                                shape = GlassShape(
                                    CornerSize(corner),
                                    CornerSize(corner),
                                    CornerSize(corner),
                                    CornerSize(corner),

                                    smoothing = 0f,
                                ),
                                enabled = advancedMaterial,
                            ),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            val rect = sheet.containerRect(sheet.progress.coerceIn(0f, 1f))
                            val radius = cornerPx()
                            clipPath(
                                Path().apply {
                                    addRoundRect(
                                        RoundRect(
                                            left = rect.left,
                                            top = rect.top,
                                            right = rect.right,
                                            bottom = rect.bottom,
                                            topLeftCornerRadius = CornerRadius(min(radius, rect.width / 2f)),
                                            topRightCornerRadius = CornerRadius(min(radius, rect.width / 2f)),
                                            bottomRightCornerRadius = CornerRadius(min(radius, rect.width / 2f)),
                                            bottomLeftCornerRadius = CornerRadius(min(radius, rect.width / 2f)),
                                        )
                                    )
                                },
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                        .graphicsLayer {
                            val p = sheet.progress.coerceIn(0f, 1f)
                            alpha = easeInCubic(
                                (p - PlayerSheetSpec.ContentAppearStart) /
                                    (PlayerSheetSpec.ContentAppearEnd - PlayerSheetSpec.ContentAppearStart),
                            )
                        }
                        .then(
                            if (contentBackdrop != null) {
                                Modifier.layerBackdrop(contentBackdrop)
                            } else {
                                Modifier
                            }
                        )
                        .then(
                            if (state.coverActionsVisible) {
                                Modifier
                            } else {
                                Modifier.playerSheetDrag(sheet)
                            }
                        ),
                ) {
                    PlayerPageContent(
                        state = state,
                        onOpenQueue = onOpenQueue,
                        onMore = onMore,
                        onOpenSleepTimer = onOpenSleepTimer,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (sheet.progress < PlayerSheetSpec.MiniContentEnd) {
                    MiniPlayerBarContent(
                        state = state,
                        barHeight = barHeight,
                        modifier = Modifier
                            .offset { IntOffset(bar.left.roundToInt(), bar.top.roundToInt()) }
                            .width(barWidth)
                            .height(barHeight)
                            .graphicsLayer {
                                val p = sheet.progress.coerceIn(0f, 1f)
                                alpha = 1f - easeOutCubic(p / PlayerSheetSpec.MiniContentEnd)

                                translationY = sheet.containerRect(p).top - bar.top
                            },
                        coverAlpha = { if (artwork != null) 0f else 1f },
                        interactive = false,
                        onOpenQueue = onOpenQueue,
                        queueExpand = queueExpand,
                    )
                }

                if (artwork != null) {
                    val landscapeImmersive = settings.immersiveCover && windowWidthPx > windowHeightPx
                    FlyingArtwork(
                        sheet = sheet,
                        bitmap = artwork,
                        barCorner = barArtworkCornerPx,
                        circular = settings.coverCircular && !settings.immersiveCover,

                        feather = settings.immersiveCover && (immersiveCoverAllowed || landscapeImmersive),
                        landscapeFeather = landscapeImmersive,

                        spin = spin,
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberDeviceCornerPx(): Float {
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    return remember(view, configuration.screenWidthDp, configuration.screenHeightDp) {
        (view.rootWindowInsets
            ?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)
            ?.radius ?: 0).toFloat()
    }
}

@Composable
internal fun rememberUsesScreenCorners(): Boolean {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration.screenWidthDp, configuration.screenHeightDp) {
        val activity = context.findActivity() ?: return@remember false
        if (activity.isInMultiWindowMode || activity.isInPictureInPictureMode) return@remember false
        val windowManager = activity.windowManager
        val current = windowManager.currentWindowMetrics.bounds
        val maximum = windowManager.maximumWindowMetrics.bounds
        current.width() >= maximum.width() && current.height() >= maximum.height()
    }
}

private fun Context.findActivity(): Activity? {
    var target: Context? = this
    while (target != null) {
        if (target is Activity) return target
        target = (target as? ContextWrapper)?.baseContext
    }
    return null
}

@Composable
private fun FlyingArtwork(
    sheet: PlayerSheetState,
    bitmap: ImageBitmap,
    barCorner: Float,
    circular: Boolean,
    feather: Boolean,
    landscapeFeather: Boolean,
    spin: Boolean,
) {
    val squircleEnabled = isSquircleEnabled()
    val bar = sheet.barArtworkBounds
    if (bar.width <= 0f || bar.height <= 0f) return

    val anchored = sheet.pageArtworkAnchored && !sheet.isTransitionActive

    fun frame(): FlightFrame? {
        val progress = sheet.progress.coerceIn(0f, 1f)
        val target = sheet.pageArtworkBounds

        val centerX = if (anchored) {
            target.center.x
        } else {
            lerpF(bar.center.x, target.center.x, easeOutCubic(progress))
        }
        val vertical = lerpF(easeInCubic(progress), progress, 0.4f)
        val centerY = if (anchored) {
            target.center.y + sheet.contentDriftY(progress)
        } else {
            lerpF(bar.center.y, target.center.y, vertical)
        }
        val scale = if (target.width > 0f) {
            if (anchored) target.width / bar.width else lerpF(1f, target.width / bar.width, progress)
        } else {
            1f
        }
        val targetCorner = sheet.pageArtworkCorner.takeIf { it > 0f } ?: barCorner
        val corner = if (anchored) targetCorner else lerpF(barCorner, targetCorner, progress)
        val width = bar.width * scale
        val height = bar.height * scale
        if (width <= 0f || height <= 0f) return null
        return FlightFrame(
            left = centerX - width / 2f,
            top = centerY - height / 2f,
            width = width,
            height = height,
            corner = corner,
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                if (feather) compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawBehind {
                val f = frame() ?: return@drawBehind
                if (!feather) {
                    val shadowAlpha = sheet.progress.coerceIn(0f, 1f)
                    if (shadowAlpha > 0.001f) {
                        val shadowPath = coverShadowPath(
                            width = f.width,
                            height = f.height,
                            cornerRadiusPx = f.corner,
                            circular = circular,
                            squircleEnabled = squircleEnabled,
                        )
                        drawCoverShadow(
                            path = shadowPath,
                            left = f.left,
                            top = f.top,
                            width = f.width,
                            height = f.height,
                            blurRadiusPx = CoverShadowBlurRadius.toPx() *
                                sheet.pageArtworkScale.coerceIn(0.05f, 1f),
                            alpha = shadowAlpha,
                        )
                    }
                }
                val radius = f.corner.coerceIn(0f, min(f.width, f.height) / 2f)
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = f.left,
                            top = f.top,
                            right = f.left + f.width,
                            bottom = f.top + f.height,
                            topLeftCornerRadius = CornerRadius(radius),
                            topRightCornerRadius = CornerRadius(radius),
                            bottomRightCornerRadius = CornerRadius(radius),
                            bottomLeftCornerRadius = CornerRadius(radius),
                        )
                    )
                }

                val crop = max(f.width / bitmap.width, f.height / bitmap.height)
                val drawWidth = bitmap.width * crop
                val drawHeight = bitmap.height * crop

                val angle = if (spin) CoverSpinClock.angle else 0f
                clipPath(path) {
                    rotate(degrees = angle, pivot = Offset(f.left + f.width / 2f, f.top + f.height / 2f)) {
                        drawImage(
                            image = bitmap,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(bitmap.width, bitmap.height),
                            dstOffset = IntOffset(
                                (f.left + f.width / 2f - drawWidth / 2f).roundToInt(),
                                (f.top + f.height / 2f - drawHeight / 2f).roundToInt(),
                            ),
                            dstSize = IntSize(drawWidth.roundToInt(), drawHeight.roundToInt()),
                            filterQuality = FilterQuality.High,
                        )
                    }
                }

                if (feather) {
                    val p = sheet.progress.coerceIn(0f, 1f)
                    val reveal = smoothstep(((p - 0.08f) / 0.24f).coerceIn(0f, 1f))
                    val amount = ImmersiveCoverFeather * reveal
                    if (amount > 0.001f) {
                        if (landscapeFeather) {
                            drawRect(
                                brush = immersiveRightFeatherBrush(
                                    edge = ImmersiveLandscapeFeather * reveal,
                                    startX = f.left,
                                    endX = f.left + f.width,
                                ),
                                topLeft = Offset(f.left, f.top),
                                size = Size(f.width, f.height),
                                blendMode = BlendMode.DstIn,
                            )
                        } else {
                            drawRect(
                                brush = immersiveFeatherBrush(
                                    amount,
                                    startY = f.top,
                                    endY = f.top + f.height,
                                ),
                                topLeft = Offset(f.left, f.top),
                                size = Size(f.width, f.height),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    }
                }
            },
    )
}

private data class FlightFrame(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val corner: Float,
)
