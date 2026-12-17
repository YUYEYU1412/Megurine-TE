package moe.megurine.music.ui.components
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val ExpandedBarHorizontalPadding = 12.dp

private val ExpandedTitleBlurRadius = 8.dp

private val ExpandedContentGap = 6.dp

private const val TitleFadeFactor = 3f

@Composable
fun GlassExpandedTopBar(
    title: String,
    scrollBehavior: ScrollBehavior,
    expandedContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    val state = scrollBehavior.state
    val density = LocalDensity.current
    val blurRadius = with(density) { ExpandedTitleBlurRadius.toPx() }

    val clipTop = with(density) { (TopAppBarDefaults.CollapsedHeight + ExpandedContentGap).toPx() }

    val titleVisible by remember(state) {
        derivedStateOf { state.collapsedFraction * TitleFadeFactor >= 1f }
    }
    val titleAlpha = remember { Animatable(if (titleVisible) 1f else 0f) }
    val titleRise = remember { Animatable(if (titleVisible) 0f else 20f) }
    LaunchedEffect(titleVisible) {
        val spec = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)
        launch { titleAlpha.animateTo(if (titleVisible) 1f else 0f, spec) }
        launch { titleRise.animateTo(if (titleVisible) 0f else 20f, spec) }
    }

    var canCenterTitle by remember { mutableStateOf<Boolean?>(null) }
    val centeredFraction by animateFloatAsState(
        targetValue = if (canCenterTitle == false) 0f else 1f,
        animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
        label = "expandedBarTitleCenter",
    )

    Layout(
        modifier = modifier
            .windowInsetsPadding(
                WindowInsets.displayCutout.union(WindowInsets.navigationBarsIgnoringVisibility)
                    .only(WindowInsetsSides.Horizontal),
            )
            .windowInsetsPadding(
                WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.captionBar)
                    .only(WindowInsetsSides.Top),
            ),
        content = {
            Box(Modifier.padding(start = ExpandedBarHorizontalPadding)) { navigationIcon() }
            Row(
                modifier = Modifier.padding(end = ExpandedBarHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
            Text(
                text = title,
                modifier = Modifier.graphicsLayer {
                    val alpha = titleAlpha.value
                    this.alpha = alpha
                    translationY = titleRise.value
                    val radius = blurRadius * 0.5f * (1f - alpha).coerceIn(0f, 1f)
                    renderEffect = if (radius > 0.1f) {
                        BlurEffect(radius, radius, TileMode.Decal)
                    } else {
                        null
                    }
                },
                color = MiuixTheme.colorScheme.onSurface,

                fontSize = MiuixTheme.textStyles.title3.fontSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box { bottomContent() }
            CollapsingExpandedContent(
                scrollBehavior = scrollBehavior,
                blurRadius = blurRadius,
                clipTop = clipTop,
                content = expandedContent,
            )
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val leading = measurables[0].measure(loose)
        val trailing = measurables[1].measure(loose)

        val spacing = TopAppBarDefaults.TitleControlSpacing.roundToPx()
        val titlePadding = TopAppBarDefaults.TitlePadding.roundToPx()
        val start = leading.width + if (leading.width > 0) spacing else titlePadding
        val end = constraints.maxWidth - trailing.width -
            if (trailing.width > 0) spacing else titlePadding
        val titleMaxWidth = (end - start).coerceAtLeast(0)

        val heading = measurables[2].measure(loose.copy(maxWidth = titleMaxWidth))
        val bottom = measurables[3].measure(loose)
        val expanded = measurables[4].measure(loose)

        val collapsedHeight = TopAppBarDefaults.CollapsedHeight.roundToPx()
        val center = collapsedHeight / 2
        val contentTop = collapsedHeight + ExpandedContentGap.roundToPx()
        val centeredStart = (constraints.maxWidth - heading.width) / 2
        canCenterTitle = centeredStart >= start && centeredStart + heading.width <= end

        layout(constraints.maxWidth, contentTop + expanded.height + bottom.height) {
            expanded.placeRelative(0, contentTop, zIndex = -1f)
            leading.placeRelative(0, center - leading.height / 2)
            trailing.placeRelative(constraints.maxWidth - trailing.width, center - trailing.height / 2)
            if (titleMaxWidth > 0) {
                val centeredX = (constraints.maxWidth - heading.width) / 2
                val x = (start + (centeredX - start) * centeredFraction)
                    .toInt()
                    .coerceIn(start, (end - heading.width).coerceAtLeast(start))
                heading.placeRelative(x, center - heading.height / 2)
            }
            bottom.placeRelative(0, contentTop + expanded.height)
        }
    }
}

@Composable
private fun CollapsingExpandedContent(
    scrollBehavior: ScrollBehavior,
    blurRadius: Float,
    clipTop: Float,
    content: @Composable () -> Unit,
) {
    val state = scrollBehavior.state
    Box(
        modifier = Modifier
            .drawWithContent {
                clipRect(top = -clipTop) { this@drawWithContent.drawContent() }
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val offset = state.heightOffset
                val height = (placeable.height + offset).toInt().coerceIn(0, placeable.height)
                layout(placeable.width, height) {
                    if (height > 0) placeable.placeRelative(0, height - placeable.height)
                }
            },
    ) {
        Box(
            modifier = Modifier
                .onSizeChanged { size ->
                    if (size.height <= 0) return@onSizeChanged
                    val limit = -size.height.toFloat()
                    if (state.heightOffsetLimit != limit) {
                        val fraction = state.collapsedFraction.coerceIn(0f, 1f)
                        state.heightOffsetLimit = limit
                        state.heightOffset = limit * fraction
                    }
                }
                .graphicsLayer {
                    val fade = (state.collapsedFraction * TitleFadeFactor).coerceIn(0f, 1f)
                    alpha = 1f - fade
                    val radius = blurRadius * fade
                    renderEffect = if (radius > 0.1f) {
                        BlurEffect(radius, radius, TileMode.Decal)
                    } else {
                        null
                    }
                },
        ) {
            content()
        }
    }
}
