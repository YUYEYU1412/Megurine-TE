package moe.megurine.music.ui.components
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.utils.BottomFloatingHeight
import moe.megurine.music.ui.utils.BottomFloatingWidthFraction
import moe.megurine.music.ui.utils.rememberBottomDockInset
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.InsuranceFinance
import top.yukonga.miuix.kmp.icon.symbol.MultiSplitScreen
import top.yukonga.miuix.kmp.icon.symbol.Recording
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import moe.megurine.music.ui.utils.safeTopInsets
private val BottomNavIconScale = 27f / 25f

private val NavContentPadding = 8.dp

private const val NavContentFadeEnd = 0.5f

private const val CollapsedIconFadeStart = 0.46f

private val CollapsedIconSize = 30.dp

private fun String.unbreakableLabel(): String =
    if (length <= 1) this else chunked(1).joinToString("\u2060")

private fun ImageVector.scaledBottomBarIcon(): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = defaultWidth,
        defaultHeight = defaultHeight,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
    )
    val centerX = viewportWidth / 2f
    val centerY = viewportHeight / 2f

    fun addGroup(group: VectorGroup, isRoot: Boolean) {
        builder.addGroup(
            group.name,
            group.rotation,
            if (isRoot) centerX else group.pivotX,
            if (isRoot) centerY else group.pivotY,
            if (isRoot) group.scaleX * BottomNavIconScale else group.scaleX,
            if (isRoot) group.scaleY * BottomNavIconScale else group.scaleY,
            group.translationX,
            group.translationY,
            group.clipPathData,
        )
        group.forEach { node ->
            when (node) {
                is VectorGroup -> addGroup(node, false)
                is VectorPath -> builder.addPath(
                    node.pathData,
                    node.pathFillType,
                    node.name,
                    node.fill,
                    node.fillAlpha,
                    node.stroke,
                    node.strokeAlpha,
                    node.strokeLineWidth,
                    node.strokeLineCap,
                    node.strokeLineJoin,
                    node.strokeLineMiter,
                    node.trimPathStart,
                    node.trimPathEnd,
                    node.trimPathOffset,
                )
            }
        }
        builder.clearGroup()
    }

    addGroup(root, true)
    return builder.build()
}

@Composable
private fun CollapsedTabIcon(
    icons: List<ImageVector>,
    index: Int,
    iconAlpha: Float,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    var shown by remember { mutableIntStateOf(index) }
    var outgoing by remember { mutableIntStateOf(-1) }
    val stretch = remember { Animatable(1f) }

    LaunchedEffect(index) {
        if (index == shown) return@LaunchedEffect
        val from = shown
        shown = index
        outgoing = from
        stretch.snapTo(0f)
        stretch.animateTo(
            targetValue = 1f,

            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = 324f,
                visibilityThreshold = 0.001f,
            ),
        )
        outgoing = -1
    }

    val p = stretch.value.coerceIn(0f, 1f)
    val scale = 0.86f + 0.14f * iconAlpha
    Box(
        modifier = modifier
            .size(CollapsedIconSize)
            .graphicsLayer {
                alpha = iconAlpha
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            },
        contentAlignment = Alignment.Center,
    ) {
        val previous = outgoing
        if (previous >= 0) {
            Icon(
                imageVector = icons[previous],
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val k = (p / 0.6f).coerceIn(0f, 1f)
                        scaleX = 1f - k
                        scaleY = 1f - 0.12f * k
                        alpha = 1f - k
                        transformOrigin = TransformOrigin.Center
                    },
            )
        }
        Icon(
            imageVector = icons[shown],
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val grow = (p / 0.7f).coerceIn(0f, 1f)
                    scaleX = 0.06f + 0.94f * grow
                    scaleY = 0.9f + 0.1f * grow
                    alpha = (p * 1.4f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin.Center
                },
        )
    }
}

@Composable
internal fun BottomNavigation(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    /** 第二页文案（榜单/专辑）：跟随 TagSettings.effectiveSecondTab()，其余页不变 */
    secondTabLabel: String = "榜单",
    /** 第二页是否为「专辑」态：专辑时换专辑图标，榜单时用榜单图标 */
    secondTabIsAlbum: Boolean = false,
    onExpandCollapsed: () -> Unit = {},
    backdrop: Backdrop? = null,
    widthFraction: Float = BottomFloatingWidthFraction,

    width: Dp? = null,
    expandedWidth: Dp? = null,
    collapse: Float = 0f,
    trailingAction: (@Composable () -> Unit)? = null,
    offsetX: Dp = 0.dp,
    offsetY: () -> Float = { 0f },
    collapsed: Boolean = false,
    presence: () -> Float = { 1f },
) {
    if (backdrop == null) return

    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val barBackdrop = if (advancedMaterial) backdrop else null
    val bottomDockInset = rememberBottomDockInset()

    val tabIcons = remember(secondTabIsAlbum) {
        listOf(
            MiuixIcons.Symbol.Recording.toImageVector().scaledBottomBarIcon(),
            (if (secondTabIsAlbum) MiuixIcons.Symbol.Album2 else MiuixIcons.Symbol.InsuranceFinance)
                .toImageVector().scaledBottomBarIcon(),
            MiuixIcons.Symbol.MultiSplitScreen.toImageVector().scaledBottomBarIcon(),
            MiuixIcons.Symbol.AccountsSync.toImageVector().scaledBottomBarIcon(),
        )
    }
    val allItems = remember(tabIcons, secondTabLabel, secondTabIsAlbum) {
        listOf(
            GlassNavigationItem(icon = tabIcons[0], label = "首页".unbreakableLabel(), contentDescription = "首页"),
            GlassNavigationItem(
                icon = tabIcons[1],
                label = secondTabLabel.unbreakableLabel(),
                contentDescription = secondTabLabel,
            ),
            GlassNavigationItem(icon = tabIcons[2], label = "曲库".unbreakableLabel(), contentDescription = "曲库"),
            GlassNavigationItem(icon = tabIcons[3], label = "我的".unbreakableLabel(), contentDescription = "我的"),
        )
    }
    val currentIndex = selectedTab.coerceIn(allItems.indices)
    val p = collapse.coerceIn(0f, 1f)

    val slotWidth = if (expandedWidth != null) {
        ((expandedWidth - NavContentPadding * 2) / allItems.size).coerceAtLeast(0.dp)
    } else {
        0.dp
    }

    val contentAlpha = (1f - p / NavContentFadeEnd).coerceIn(0f, 1f)
    val shapeAlpha = (p / NavContentFadeEnd).coerceIn(0f, 1f)
    val iconAlpha = ((p - CollapsedIconFadeStart) / (1f - CollapsedIconFadeStart)).coerceIn(0f, 1f)

    val collapsing = p > 0.001f

    val navShift: Dp = if (width != null && expandedWidth != null && expandedWidth > 0.dp) {
        val slotCenter = NavContentPadding + slotWidth * (currentIndex + 0.5f)
        (width / 2f - slotCenter) * p
    } else {
        0.dp
    }

    val collapseShadow = Modifier.floatingBarShadow(shapeAlpha)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = bottomDockInset)
            .offset(x = offsetX)
            .graphicsLayer {
                val shift = offsetY()
                if (shift != 0f) translationY = shift
            },
        contentAlignment = Alignment.Center,
    ) {
            Box(
                modifier = Modifier
                    .then(
                        if (width != null) {
                            Modifier.width(width)
                        } else {
                            Modifier.fillMaxWidth(widthFraction)
                        },
                    )
                    .height(BottomFloatingHeight)
                    .dockPresenceLayer(presence)
                    .then(collapseShadow),
            ) {
                if (shapeAlpha > 0.002f) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = shapeAlpha }
                            .floatingBarGlass(
                                backdrop = barBackdrop,
                                shape = GlassCapsule(),
                                enabled = advancedMaterial,
                            )
                            .clip(GlassCapsule()),
                    )
                }

                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (collapsing) Modifier.clip(GlassCapsule()) else Modifier),
                ) {
                    if (contentAlpha > 0.002f) {
                        GlassNavigationBar(
                            items = allItems,
                            selectedIndex = currentIndex,
                            onSelect = onTabSelected,
                            backdrop = barBackdrop,
                            modifier = Modifier
                                .then(
                                    if (expandedWidth != null) {
                                        Modifier.width(expandedWidth)
                                    } else {
                                        Modifier.fillMaxWidth()
                                    },
                                )
                                .offset(x = navShift)
                                .graphicsLayer { alpha = contentAlpha },
                            defaultWindowInsetsPadding = false,
                            height = BottomFloatingHeight,
                            trailingAction = trailingAction,
                        )
                    }

                    if (iconAlpha > 0.002f) {
                        CollapsedTabIcon(
                            icons = tabIcons,
                            index = currentIndex,
                            iconAlpha = iconAlpha,
                            tint = MiuixTheme.colorScheme.onSurfaceContainer,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    if (contentAlpha <= 0.002f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onExpandCollapsed,
                                ),
                        )
                    }
                }
            }
    }
}

private const val TAB_COUNT = 4

@Composable
internal fun NavigationRail(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenPlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    state: GlassNavigationRailState,
    backdrop: Backdrop?,
    /** 第二页文案（榜单/专辑）：跟随 TagSettings.effectiveSecondTab()，与竖屏底部栏一致 */
    secondTabLabel: String = "榜单",
    /** 第二页是否为「专辑」态：专辑时换专辑图标，榜单时用榜单图标 */
    secondTabIsAlbum: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tabs = remember(secondTabLabel, secondTabIsAlbum) {
        listOf(
            MiuixIcons.Symbol.Recording.toImageVector() to "首页",
            (if (secondTabIsAlbum) MiuixIcons.Symbol.Album2 else MiuixIcons.Symbol.InsuranceFinance)
                .toImageVector() to secondTabLabel,
            MiuixIcons.Symbol.MultiSplitScreen.toImageVector() to "曲库",
            MiuixIcons.Symbol.AccountsSync.toImageVector() to "我的",
            MiuixIcons.Symbol.AppSettings.toImageVector() to "设置",
            MiuixIcons.Symbol.Search.toImageVector(SymbolWeights.Medium) to "搜索",
        )
    }
    val secondary = remember {
        listOf(
            MiuixIcons.Symbol.FavoritesFill.toImageVector() to "收藏",
            MiuixIcons.Symbol.Item.toImageVector() to "歌单",
        )
    }
    val items = remember(tabs) {
        tabs.map { (icon, label) -> GlassNavigationItem(icon = icon, label = label) }
    }
    val secondaryItems = remember(secondary) {
        secondary.map { (icon, label) -> GlassNavigationItem(icon = icon, label = label) }
    }
    GlassNavigationRail(
        items = items,
        secondaryItems = secondaryItems,
        selectedIndex = selectedTab,
        onSelect = { index ->
            when {
                index < TAB_COUNT -> onTabSelected(index)
                index == TAB_COUNT -> onOpenSettings()
                index == TAB_COUNT + 1 -> onOpenSearch()
                index == TAB_COUNT + 2 -> onOpenFavorites()
                else -> onOpenPlaylist()
            }
        },
        backdrop = backdrop,
        state = state,
        modifier = modifier
            .windowInsetsPadding(safeTopInsets())
            .consumeWindowInsets(
                WindowInsets.statusBars.only(WindowInsetsSides.Top),
            ),
    )
}
