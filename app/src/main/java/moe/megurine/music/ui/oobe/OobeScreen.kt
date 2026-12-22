package moe.megurine.music.ui.oobe
import android.animation.ValueAnimator
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toIntSize
import androidx.core.content.pm.PackageInfoCompat
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlin.math.PI
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import moe.megurine.music.ui.effects.glass.AuroraBackground
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.utils.isAppDarkTheme
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Recording
import top.yukonga.miuix.kmp.material.RuntimeShader
import top.yukonga.miuix.kmp.material.asBrush
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.navBackStackOf
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.theme.AppColors

private const val OobeRevision = 1

private fun requiredOobeKey(context: Context): String {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return "${PackageInfoCompat.getLongVersionCode(info)}@$OobeRevision"
}

private class OobeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun shouldShow(): Boolean = prefs.getString(KEY_COMPLETED, null) != requiredOobeKey(prefsContext)

    fun markCompleted() {
        prefs.edit().putString(KEY_COMPLETED, requiredOobeKey(prefsContext)).apply()
    }

    private val prefsContext: Context = context.applicationContext

    private companion object {
        const val PREFS = "oobe"
        const val KEY_COMPLETED = "completed_version"
    }
}

private val OobeMarkSize = 120.dp
private val OobeButtonSize = 70.dp

private sealed interface LaunchRoute : NavKey {
    data object Welcome : LaunchRoute
    data object Home : LaunchRoute
}

@Composable
fun OobeHost(
    modifier: Modifier = Modifier,
    onEntered: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { OobeStore(context) }
    var visible by remember { mutableStateOf(store.shouldShow()) }
    val enteredCallback = rememberUpdatedState(onEntered)
    var enteredReported by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (!visible && !enteredReported) {
            enteredReported = true
            enteredCallback.value()
        }
    }
    val startupFrame = if (visible) rememberGraphicsLayer() else null
    var captureArmed by remember(startupFrame) { mutableStateOf(false) }
    var frameRecorded by remember(startupFrame) { mutableStateOf(false) }
    var preparedFrame by remember(startupFrame) { mutableStateOf<Result<ImageBitmap>?>(null) }
    // 开屏动画播放期间延迟主界面组合：欢迎动画是全屏 RuntimeShader，
    // 同时组合+记录整个主界面会双重占用主线程/GPU 导致掉帧。
    // 用户点「下一步」时才组合主界面并截图，让动画独占资源。
    var contentActive by remember(visible) { mutableStateOf(!visible) }
    LaunchedEffect(startupFrame) {
        if (startupFrame == null) return@LaunchedEffect
        snapshotFlow { frameRecorded }.first { it }
        preparedFrame = runCatching { startupFrame.toImageBitmap() }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val size = IntSize(constraints.maxWidth, constraints.maxHeight)
        val homeModifier = if (startupFrame != null) {
            Modifier
                .clearAndSetSemantics { hideFromAccessibility() }
                .drawWithContent {
                    if (captureArmed && preparedFrame == null) {
                        startupFrame.record { this@drawWithContent.drawContent() }
                        if (this.size.toIntSize() == size && size.width > 0 && size.height > 0) {
                            frameRecorded = true
                        }
                    }
                }
        } else {
            Modifier
        }
        Box(Modifier.fillMaxSize().then(homeModifier)) {
            if (contentActive) content()
        }
    }

    if (visible) {
        BackHandler(enabled = true) { }
        WelcomeNavigation(
            startupFrame = startupFrame,
            preparedFrame = preparedFrame,
            onCapture = {
                contentActive = true
                captureArmed = true
            },
        ) {
            store.markCompleted()
            visible = false
        }
    }
}

@Composable
private fun WelcomeNavigation(
    startupFrame: GraphicsLayer?,
    preparedFrame: Result<ImageBitmap>?,
    onCapture: () -> Unit,
    onComplete: () -> Unit,
) {
    val backStack = remember { navBackStackOf(LaunchRoute.Welcome) }
    var pendingEnter by remember { mutableStateOf(false) }
    val launchBackOwner = remember {
        object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher =
                NavigationEventDispatcher().also { it.isEnabled = false }
        }
    }
    DisposableEffect(launchBackOwner) {
        onDispose { launchBackOwner.navigationEventDispatcher.dispose() }
    }

    LaunchedEffect(preparedFrame, pendingEnter) {
        if (!pendingEnter || preparedFrame == null) return@LaunchedEffect
        if (backStack.lastOrNull() != LaunchRoute.Welcome) return@LaunchedEffect
        pendingEnter = false
        if (ValueAnimator.areAnimatorsEnabled()) {
            backStack.add(LaunchRoute.Home)
        } else {
            onComplete()
        }
    }

    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides launchBackOwner) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
            onBack = {},
            effects = NavDisplayEffects(
                cornerClipRadius = rememberNavSystemCornerRadius(),
                backdropColor = MiuixTheme.colorScheme.surface,
            ),
        ) {
            entry<LaunchRoute.Welcome> {
                val leaving = backStack.lastOrNull() != LaunchRoute.Welcome
                OobeWelcomeScreen(
                    dark = isAppDarkTheme(),
                    homeRoute = LaunchRoute.Home,
                    leaving = leaving,
                    canEnter = true,
                    onEnter = {
                        if (backStack.lastOrNull() == LaunchRoute.Welcome) {
                            onCapture()
                            pendingEnter = true
                        }
                    },
                )
            }
            entry<LaunchRoute.Home>(
                transition = NavTransitions.Expansion,
                swipeDismiss = NavSwipeDirection.None,
            ) {
                val transition = LocalNavTransitionScope.current
                LaunchedEffect(transition) {
                    snapshotFlow { !transition.isRunning && transition.relativeDepth == 0f }.first { it }
                    onComplete()
                }
                Spacer(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val image = preparedFrame?.getOrNull()
                            if (image != null) {
                                drawImage(image, dstSize = size.toIntSize())
                            } else if (
                                startupFrame != null && startupFrame.size.width > 0 &&
                                startupFrame.size.height > 0
                            ) {
                                drawLayer(startupFrame)
                            }
                        },
                )
            }
        }
    }
}

@Composable
private fun OobeWelcomeScreen(
    dark: Boolean,
    homeRoute: NavKey,
    leaving: Boolean,
    canEnter: Boolean,
    onEnter: () -> Unit,
) {
    val animate = remember { ValueAnimator.areAnimatorsEnabled() }
    val mark = remember { Animatable(if (animate) 0f else 1f) }
    val title = remember { Animatable(if (animate) 0f else 1f) }
    val action = remember { Animatable(if (animate) 0f else 1f) }
    val light = remember { Animatable(if (animate) 0f else 1f) }
    var pageOrigin by remember { mutableStateOf(Offset.Zero) }
    var markCenter by remember { mutableStateOf(Offset.Unspecified) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        launch { light.animateTo(1f, tween(900)) }
        launch {
            delay(350)
            mark.animateTo(1f, oobeSpring(1.5f))
        }
        launch {
            delay(1150)
            title.animateTo(1f, oobeSpring(1.5f))
        }
        launch {
            delay(2150)
            action.animateTo(1f, oobeSpring(1.2f))
        }
    }

    val scheme = MiuixTheme.colorScheme
    val advanced = LocalAdvancedMaterialEnabled.current

    val capture = if (advanced && remember { isRuntimeShaderSupported() }) rememberLayerBackdrop() else null
    val titleBlend = rememberOobeBlend(dark)

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { pageOrigin = it.positionInRoot() }
            .background(scheme.background),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(capture?.let { Modifier.layerBackdrop(it) } ?: Modifier)
                .graphicsLayer { alpha = light.value },
        ) {
            AuroraBackground(modifier = Modifier.fillMaxSize())
        }
        OobeGlow(
            dark = dark,
            animate = animate,
            centerY = { if (markCenter.isSpecified) markCenter.y - pageOrigin.y else null },
            alpha = { light.value },
        )

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(30f))
            Box(
                modifier = Modifier
                    .size(OobeMarkSize)
                    .onGloballyPositioned {
                        markCenter = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f)
                    }
                    .blur(12.dp * (1f - mark.value), BlurredEdgeTreatment.Unbounded),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    imageVector = MiuixIcons.Symbol.Recording.toImageVector(),
                    contentDescription = null,
                    colorFilter = if (capture == null) ColorFilter.tint(scheme.onBackground) else null,
                    modifier = Modifier.requiredSize(OobeMarkSize).then(
                        capture?.let {
                            Modifier.textureBlur(
                                backdrop = it,
                                shape = RoundedCornerShape(24.dp),
                                blurRadius = 200f,
                                noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                colors = BlurDefaults.blurColors(blendColors = titleBlend),
                                contentBlendMode = BlendMode.DstIn,
                            )
                        } ?: Modifier,
                    ),
                )
            }
            Box(Modifier.weight(40f).fillMaxWidth()) {
                Text(
                    text = "Megurine TE",
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 20.dp)
                        .oobeEntrance({ title.value }, 8.dp, 16.dp, fadeRate = 1.15f)
                        .then(
                            capture?.let {
                                Modifier.textureBlur(
                                    backdrop = it,
                                    shape = RoundedCornerShape(16.dp),
                                    blurRadius = 150f,
                                    noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                    colors = BlurDefaults.blurColors(blendColors = titleBlend),
                                    contentBlendMode = BlendMode.DstIn,
                                )
                            } ?: Modifier,
                        ),
                    color = scheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    textAlign = TextAlign.Center,
                )
                val disc = if (dark) AppColors.OobeDiscDark else AppColors.OobeDiscLight
                Card(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .oobeEntrance({ action.value }, 18.dp, 4.dp)
                        .padding(4.5.dp)
                        .size(OobeButtonSize)
                        .navTransitionSource(
                            route = homeRoute,
                            cornerRadius = 0.dp,
                            containerColor = AppColors.Transparent,
                            shape = CircleShape,
                            sourceKey = "welcome-continue",
                        )

                        .clip(CircleShape)
                        .semantics {
                            contentDescription = "继续"
                            role = Role.Button
                        },
                    cornerRadius = 0.dp,
                    colors = CardDefaults.defaultColors(
                        color = if (!dark && capture != null) AppColors.Transparent else disc,
                    ),
                    onClick = onEnter.takeIf { action.value >= 0.95f && canEnter && !leaving },
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!dark && capture != null) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .textureBlur(
                                        backdrop = capture,
                                        shape = CircleShape,
                                        blurRadius = 50f,
                                        noiseCoefficient = BlurDefaults.NoiseCoefficient,
                                        colors = BlurDefaults.blurColors(
                                            blendColors = listOf(
                                                BlendColorEntry(AppColors.OobeLogoBlendBase, BlurBlendMode.LinearLight),
                                                BlendColorEntry(AppColors.BlendLabGreenSoft, BlurBlendMode.Lab),
                                            ),
                                        ),
                                        contentBlendMode = BlendMode.DstIn,
                                    )
                                    .background(AppColors.White),
                            )
                        }
                        Icon(
                            painter = rememberVectorPainter(MiuixIcons.Symbol.ChevronForward.toImageVector()),
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = AppColors.White,
                        )
                    }
                }
            }
            Spacer(Modifier.weight(20f))
        }
    }
}

@Composable
private fun rememberOobeBlend(dark: Boolean): List<BlendColorEntry> = remember(dark) {
    if (dark) {
        listOf(
            BlendColorEntry(AppColors.BlendDodgeGray, BlurBlendMode.ColorDodge),
            BlendColorEntry(AppColors.BlendLinearLightGray, BlurBlendMode.LinearLight),
            BlendColorEntry(AppColors.BlendLabGreen, BlurBlendMode.Lab),
        )
    } else {
        listOf(
            BlendColorEntry(AppColors.BlendBurnGray, BlurBlendMode.ColorBurn),
            BlendColorEntry(AppColors.BlendMidGray, BlurBlendMode.LinearLight),
            BlendColorEntry(AppColors.BlendLabGreenSoft, BlurBlendMode.Lab),
        )
    }
}

private fun oobeSpring(response: Float) = spring<Float>(
    dampingRatio = 1f,
    stiffness = (2f * PI.toFloat() / response).let { it * it },
)

private fun Modifier.oobeEntrance(
    progress: () -> Float,
    rise: Dp,
    blur: Dp,
    fadeRate: Float = 1f,
) = graphicsLayer {
    val fraction = progress()
    alpha = (fraction * fadeRate).coerceIn(0f, 1f)
    translationY = rise.toPx() * (1f - fraction)

    if (fraction < 1f) {
        val margin = blur * 3f
        outsets = LayerOutsets(left = margin, top = margin, right = margin, bottom = margin)
        val radius = blur.toPx() * (1f - fraction)
        renderEffect = BlurEffect(radius, radius, TileMode.Decal)
    } else {
        outsets = LayerOutsets.Zero
        renderEffect = null
    }
}

@Composable
private fun BoxScope.OobeGlow(
    dark: Boolean,
    animate: Boolean,
    centerY: () -> Float?,
    alpha: () -> Float,
) {
    if (!isRuntimeShaderSupported()) return
    val shader = remember { runCatching { RuntimeShader(OobeLightShader) }.getOrNull() } ?: return
    val brush = remember(shader) { shader.asBrush() }
    var seconds by remember { mutableFloatStateOf(if (animate) 0f else 1.2f) }
    LaunchedEffect(dark, animate) {
        if (!animate) return@LaunchedEffect
        val start = withFrameNanos { it }
        val offset = seconds
        while (isActive && (!dark || seconds < 1f / 0.9f)) {
            withFrameNanos { seconds = offset + (it - start) / 1e9f }
        }
    }
    BoxWithConstraints(Modifier.matchParentSize()) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        if (width <= 0f || height <= 0f) return@BoxWithConstraints

        Spacer(
            Modifier.align(Alignment.Center).fillMaxSize(0.2f).graphicsLayer {
                scaleX = width / size.width.coerceAtLeast(1f)
                scaleY = height / size.height.coerceAtLeast(1f)
                this.alpha = alpha() * if (dark) 0.6f else 0.9f
                compositingStrategy = CompositingStrategy.Offscreen
            }.drawWithCache {
                shader.setFloatUniform("viewport", size.width, size.height)
                shader.setFloatUniform("darkMode", if (dark) 1f else 0f)
                onDrawBehind {
                    if (size.isEmpty() || (dark && seconds >= 1f / 0.9f)) return@onDrawBehind
                    shader.setFloatUniform("elapsed", seconds)
                    shader.setFloatUniform("originY", centerY()?.div(height) ?: 0.5f)
                    drawRect(brush)
                    if (!dark) drawRect(AppColors.White, alpha = 0.15f)
                }
            },
        )
    }
}

private const val OobeLightShader = """
    uniform float2 viewport;
    uniform float elapsed;
    uniform float originY;
    uniform float darkMode;

    float3 gradientAt(float3 vertex) {
        float3 seed = fract(vertex * float3(0.1031, 0.11369, 0.13787));
        seed += dot(seed, seed.yxz + 19.19);
        return 2.0 * fract((seed.xxy + seed.yzz) * seed.zyx) - 1.0;
    }

    float contribution(float3 corner, float3 offset) {
        float falloff = max(0.6 - dot(offset, offset), 0.0);
        falloff *= falloff;
        return falloff * falloff * dot(offset, gradientAt(corner));
    }

    float field(float3 point) {
        float3 cell = floor(point + (point.x + point.y + point.z) / 3.0);
        float3 local = point - cell + (cell.x + cell.y + cell.z) / 6.0;
        float3 order = step(local.yzx, local);
        float3 first = order * (1.0 - order.zxy);
        float3 second = 1.0 - order.zxy * (1.0 - order);
        return 31.316 * (
            contribution(cell, local) +
            contribution(cell + first, local - first + 1.0 / 6.0) +
            contribution(cell + second, local - second + 1.0 / 3.0) +
            contribution(cell + 1.0, local - 0.5)
        );
    }

    float3 mixLight(float3 a, float3 b, float amount) {
        const float3x3 toCone = float3x3(
            0.4121656120, 0.2118591070, 0.0883097947,
            0.5362752080, 0.6807189584, 0.2818474174,
            0.0514575653, 0.1074065790, 0.6302613616
        );
        const float3x3 fromCone = float3x3(
            4.0767245293, -1.2681437731, -0.0041119885,
            -3.3072168827, 2.6093323231, -0.7034763098,
            0.2307590544, -0.3411344290, 1.7068625689
        );
        float3 roots = mix(pow(toCone * a, float3(1.0 / 3.0)), pow(toCone * b, float3(1.0 / 3.0)), amount);
        roots *= 1.0 + 0.2 * amount * (1.0 - amount);
        return fromCone * (roots * roots * roots);
    }

    half4 main(float2 pixel) {
        float scale = max(viewport.x, viewport.y);
        float2 uv = pixel / scale;
        float2 origin = float2(viewport.x * 0.5, viewport.y * originY) / scale;
        float distance = length(uv - origin);
        float clock = elapsed * 0.9;
        float wave = min(clock / max(1.4 - 0.4 * clock, 1.0), 1.0);
        float bandPosition = clamp((wave - distance) / 0.4, 0.0, 1.0);
        float band = 4.0 * bandPosition * (1.0 - bandPosition);
        band = clock < 1.0 ? band * band * band : 0.0;
        float3 hue = 0.5 + 0.5 * cos(6.2831853 * (bandPosition + float3(0.25, 0.35, 0.45)));
        float maskTime = min(clock - 0.3, 1.0);
        float radius = 1.0 - (1.0 - maskTime) * (1.0 - maskTime);
        float mask = 1.0 - smoothstep(radius - 0.3, radius + 0.3, distance);

        if (darkMode > 0.5) {
            float envelope = smoothstep(0.0, 0.12, wave) * (1.0 - smoothstep(0.72, 1.0, wave));
            float opacity = 0.55 * band * mask * envelope;
            return half4(hue * opacity, opacity);
        }

        float light = clamp(0.5 + 0.5 * field(float3(uv, elapsed * 0.4) * 1.3), 0.25, 1.0);
        float tone = 0.3 + 0.56 * clamp((0.2 + 0.5 * field(float3(uv, elapsed * 0.49) * 0.82)) / 0.7, 0.0, 1.0);
        float3 warm = float3(0.961, 0.157, 0.157);
        float3 middle = float3(0.604, 0.659, 0.961);
        float3 cool = float3(0.302, 0.29, 0.843);
        float3 base = tone < 0.47
            ? mixLight(warm, middle, tone / 0.47)
            : mixLight(middle, cool, (tone - 0.47) / 0.53);
        float3 glow = hue * band;
        float3 rgb = 1.0 - (1.0 - base) * (1.0 - light) * (1.0 - glow) + 0.04 * glow;
        return half4(clamp(rgb * mask, 0.0, 1.0), 1.0);
    }
"""
