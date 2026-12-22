package moe.megurine.music.ui.search
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.zIndex
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import moe.megurine.music.ui.basic.NativeTextField
import moe.megurine.music.ui.basic.SearchImeBridge
import moe.megurine.music.ui.basic.rememberNativeTextFieldHandle
import moe.megurine.music.ui.components.BottomScrim
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import moe.megurine.music.ui.utils.searchTopInsets
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SearchClearButton
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.utils.displayCutoutPadding

private const val SEARCH_TOP_BAR_BLUR_RADIUS = 50f

private val SearchOverlayProgressiveGradient = ProgressiveBlur.Top.copy(curve = 0.5f)

internal val SearchBarBlockHeight: Dp =
    GlassSearchOverlayDefaults.BarHeight + GlassSearchOverlayDefaults.VerticalPadding * 2

internal val SearchTabRowGap = 12.dp

@Composable
internal fun rememberGlassSearchProgress(expanded: Boolean): State<Float> {
    val transition = updateTransition(expanded, label = "glassSearchProgress")
    return transition.animateFloat(
        transitionSpec = { tween(400, easing = SearchModeEasing) },
        label = "glassSearchProgress",
    ) { if (it) 1f else 0f }
}

private val SearchModeEasing: Easing = run {
    val omega = 2.0 * PI / 0.75f
    val stiffness = (omega * omega).toFloat()
    val damping = (0.98f * 2.0 * omega).toFloat()
    val decay = -damping / 2f
    val frequency = sqrt(-(damping.toDouble() * damping - stiffness.toDouble() * 4)).toFloat() / 2f
    val sineCoefficient = decay / frequency
    Easing { fraction ->
        (
            1.0 + exp((decay * fraction).toDouble()) *
                (-cos((frequency * fraction).toDouble()) + sineCoefficient * sin((frequency * fraction).toDouble()))
            ).toFloat()
    }
}

@Composable
private fun Modifier.searchTopSpacing(searchTopPadding: () -> Dp): Modifier {
    val density = LocalDensity.current
    return layout { measurable, constraints ->
        val top = with(density) { searchTopPadding().roundToPx() }.coerceIn(0, constraints.maxHeight)
        val placeable = measurable.measure(constraints.offset(vertical = -top))
        layout(placeable.width, placeable.height + top) {
            placeable.placeRelative(0, top)
        }
    }
}

@Composable
internal fun GlassSearchOverlay(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    label: String = "搜索歌曲、歌手和专辑...",
    query: String,
    onQueryChange: (String) -> Unit,
    backEnabled: Boolean = true,
    progressState: State<Float>? = null,
    onContentBackdropChanged: ((LayerBackdrop?) -> Unit)? = null,
    scrollStrength: () -> Float = { 0f },
    searchTopPadding: () -> Dp = { 0.dp },
    contentStartInset: Dp = 0.dp,
    content: @Composable ColumnScope.(String) -> Unit = {},
) {
    val transition = updateTransition(expanded, label = "glassSearch")
    val progress = progressState ?: transition.animateFloat(
        transitionSpec = { tween(400, easing = SearchModeEasing) },
        label = "glassSearchGeometry",
    ) { if (it) 1f else 0f }
    val cancelAlpha = transition.animateFloat(
        transitionSpec = { tween(150, delayMillis = if (targetState) 100 else 0, easing = LinearEasing) },
        label = "glassSearchCancelMaterial",
    ) { if (it) 1f else 0f }
    val fieldHandle = rememberNativeTextFieldHandle()
    DisposableEffect(fieldHandle) {
        SearchImeBridge.hide = { fieldHandle.hideIme() }
        onDispose { if (SearchImeBridge.hide != null) SearchImeBridge.hide = null }
    }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val topInsets = searchTopInsets()

    val cutoutInsets = displayCutoutPadding()
    val cutoutStart = cutoutInsets.calculateStartPadding(LayoutDirection.Ltr)
    val cutoutEnd = cutoutInsets.calculateEndPadding(LayoutDirection.Ltr)

    val stillFading by remember(progress) { derivedStateOf { progress.value > 1f / 255f } }
    val active = expanded || stillFading
    LaunchedEffect(expanded) {
        if (expanded) {
            onQueryChange("")

            repeat(8) { attempt ->
                fieldHandle.requestFocusAndShowIme()
                delay(50)
                if (attempt >= 2 && fieldHandle.isFocused) return@LaunchedEffect
            }
        } else {
            focusManager.clearFocus()
            fieldHandle.clearFocus()
            keyboard?.hide()
        }
    }
    if (!active) return
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = expanded && backEnabled,
        onBackCompleted = onDismissRequest,
    )
    val colors = MiuixTheme.colorScheme

    val glassActive = LocalAdvancedMaterialEnabled.current && isRuntimeShaderSupported()
    val contentBackdrop = if (glassActive) rememberLayerBackdrop() else null
    val currentBackdropChanged by rememberUpdatedState(onContentBackdropChanged)
    DisposableEffect(contentBackdrop) {
        currentBackdropChanged?.invoke(contentBackdrop)
        onDispose { currentBackdropChanged?.invoke(null) }
    }
    val currentScrollStrength by rememberUpdatedState(scrollStrength)

    val pillStrength by animateFloatAsState(
        targetValue = if (expanded && currentScrollStrength() > 0.001f) 1f else 0f,
        animationSpec = tween(450, easing = LinearEasing),
        label = "glassSearchPillMaterial",
    )
    val bandStrength = if (expanded) currentScrollStrength().coerceIn(0f, 1f) else 0f
    val pillShape = remember { GlassShape(22.dp) }
    val pillMaterial = glassSurfaceMaterial()
    val pillStroke = GlassSearchOverlayDefaults.stroke()
    Box(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent {
                if (it.key == Key.Escape && it.type == KeyEventType.KeyUp) {
                    onDismissRequest()
                    true
                } else {
                    false
                }
            },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind { drawRect(colors.surface.copy(alpha = progress.value.coerceIn(0f, 1f))) }
                .clickable(interactionSource = null, indication = null) { keyboard?.hide() },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (contentBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier)
                    .background(colors.surface),
            ) {
                val columnScope = this
                Box(modifier = Modifier.fillMaxSize()) {
                    columnScope.content(query)
                }
            }

            if (glassActive && contentBackdrop != null && bandStrength > 0.001f) {
                val blendColors = remember(colors.surface) {
                    listOf(BlendColorEntry(colors.surface.copy(alpha = 0.3f)))
                }
                val blurColors = BlurDefaults.blurColors(blendColors = blendColors)
                val localDensity = LocalDensity.current
                val bandHeight = with(localDensity) { topInsets.getTop(this).toDp() } +
                    searchTopPadding() +
                    SearchBarBlockHeight +
                    SearchTabRowGap
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bandHeight)
                        .zIndex(1f)
                        .graphicsLayer { alpha = bandStrength.coerceIn(0f, 1f) }
                        .progressiveTextureBlur(
                            backdrop = contentBackdrop,
                            shape = RectangleShape,
                            gradient = SearchOverlayProgressiveGradient,
                            blurRadius = GlassTopAppBarDefaults.ProgressiveBlurRadius.value,
                            colors = blurColors,
                            enabled = true,
                        ),
                )
            }
            Column(
                modifier = Modifier
                    .searchTopSpacing(searchTopPadding)
                    .fillMaxSize()
                    .padding(start = cutoutStart + contentStartInset, end = cutoutEnd)
                    .zIndex(2f)
                    .windowInsetsPadding(topInsets),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = GlassTopAppBarDefaults.HorizontalPadding, vertical = 4.dp)
                        .graphicsLayer { translationY = -topInsets.getTop(this) * (1f - progress.value) }
                        .zIndex(2f),
                ) {
                    SearchPillBackground(
                        backdrop = contentBackdrop,
                        shape = pillShape,
                        material = pillMaterial,
                        stroke = pillStroke,
                        fill = colors.surfaceContainerHigh,
                        strength = { if (glassActive) pillStrength else 0f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 52.dp * progress.value)
                            .height(44.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 11.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = colors.disabledOnSurface,
                            )
                            NativeTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                hint = label,
                                textStyle = MiuixTheme.textStyles.body1.copy(color = colors.onSurface),
                                singleLine = true,
                                enabled = expanded,
                                autoFocus = expanded,
                                handle = fieldHandle,
                                onDone = { keyboard?.hide() },
                                bare = true,
                                modifier = Modifier.weight(1f),
                            )
                            if (query.isNotEmpty()) {
                                SearchClearButton(
                                    onClick = {
                                        onQueryChange("")
                                        fieldHandle.requestFocus()
                                    },
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .graphicsLayer {
                                val fraction = progress.value
                                translationX = 66.dp.toPx() * (1f - fraction)
                                scaleX = fraction
                                scaleY = fraction
                                alpha = cancelAlpha.value
                                val blur = 50f * (1f - cancelAlpha.value)
                                renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                            },
                    ) {
                        SearchPillBackground(
                            backdrop = contentBackdrop,
                            shape = pillShape,
                            material = pillMaterial,
                            stroke = pillStroke,
                            fill = colors.surfaceContainerHigh,
                            strength = { if (glassActive) pillStrength else 0f },
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                IconButton(
                                    onClick = onDismissRequest,
                                    enabled = expanded,
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(MiuixIcons.Symbol.Close1.toImageVector(), contentDescription = "Cancel", modifier = Modifier.size(28.dp), tint = colors.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }
        BottomScrim(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = progress.value },
        )
    }
}

@Composable
private fun SearchPillBackground(
    backdrop: LayerBackdrop?,
    shape: GlassShape,
    material: GlassMaterial,
    stroke: EdgeStroke?,
    fill: Color,
    strength: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val currentStrength by rememberUpdatedState(strength)
    val showGlass by remember { derivedStateOf { currentStrength() > 0.001f } }
    Box(
        modifier = modifier
            .glassShadow(shape, GlassShadows.Float, if (showGlass) currentStrength() else 0f)
            .background(fill, shape),
    ) {
        if (showGlass && backdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = currentStrength() }
                    .glass(
                        backdrop = backdrop,
                        shape = shape,
                        material = material,
                        stroke = stroke,
                        shading = false,
                    ),
            )
        }
        content()
    }
}

@Composable
internal fun Modifier.glassSearchBarTransition(expanded: Boolean, barAlpha: () -> Float): Modifier {
    val density = LocalDensity.current
    val layerOutset = remember(density) {
        val shadow = GlassShadows.Regular
        val shadowOutset = ((shadow.radius + maxOf(abs(shadow.offsetX), abs(shadow.offsetY))) / GlassDefaults.SourceDensity).dp
        with(density) { shadowOutset.toPx() } + SEARCH_TOP_BAR_BLUR_RADIUS * 3f
    }
    val transition = updateTransition(expanded, label = "glassSearchTopBar")
    val scale = transition.animateFloat(
        transitionSpec = { tween(400, easing = SearchModeEasing) },
        label = "glassSearchTopBarScale",
    ) { if (it) 0.9f else 1f }
    val blur = transition.animateFloat(
        transitionSpec = { tween(if (targetState) 150 else 120, easing = LinearEasing) },
        label = "glassSearchTopBarBlur",
    ) { if (it) SEARCH_TOP_BAR_BLUR_RADIUS else 0f }
    return drawWithCache {
        val layer = obtainGraphicsLayer()
        val halo = ceil(layerOutset).toInt()
        val layerSize = IntSize(size.width.toInt() + halo * 2, size.height.toInt() + halo * 2)
        onDrawWithContent {
            val opacity = barAlpha().coerceIn(0f, 1f)
            val currentScale = scale.value
            val currentBlur = blur.value
            if (opacity > 0f) {
                if (opacity == 1f && currentScale == 1f && currentBlur == 0f) {
                    drawContent()
                } else {
                    layer.record(density = this@drawWithCache, size = layerSize) {
                        translate(halo.toFloat(), halo.toFloat()) { this@record.drawContent() }
                    }
                    layer.alpha = opacity
                    layer.scaleX = currentScale
                    layer.scaleY = currentScale
                    layer.renderEffect = if (currentBlur > 0.5f) BlurEffect(currentBlur, currentBlur, TileMode.Decal) else null
                    translate(-halo.toFloat(), -halo.toFloat()) { drawLayer(layer) }
                }
            }
        }
    }
}
