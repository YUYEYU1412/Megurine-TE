package moe.megurine.music.ui.activities
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.megurine.music.ui.components.BottomNavigation
import moe.megurine.music.ui.components.DockMotion
import moe.megurine.music.ui.components.NavigationRail
import moe.megurine.music.ui.utils.rememberBottomDockInset
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShadow
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun TabSwitchEffects(
    selectedTab: MutableIntState,
    isNavigating: State<Boolean>,
    pagerState: PagerState,
    overlayVisible: Boolean,
    onHideKeyboard: () -> Unit,
) {
    LaunchedEffect(pagerState.currentPage, isNavigating.value) {
        if (!isNavigating.value && selectedTab.intValue != pagerState.currentPage) {
            selectedTab.intValue = pagerState.currentPage
        }
    }
    LaunchedEffect(selectedTab.intValue, overlayVisible) {
        if (selectedTab.intValue != 0 || overlayVisible) onHideKeyboard()
    }
}

@Composable
internal fun RailSlot(
    selectedTab: MutableIntState,
    onTabSelected: (Int) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenPlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    state: GlassNavigationRailState,
    backdrop: Backdrop?,
    secondTabLabel: String = "榜单",
    secondTabIsAlbum: Boolean = false,
) {
    NavigationRail(
        selectedTab = selectedTab.intValue,
        onTabSelected = onTabSelected,
        onOpenFavorites = onOpenFavorites,
        onOpenPlaylist = onOpenPlaylist,
        onOpenSettings = onOpenSettings,
        onOpenSearch = onOpenSearch,
        state = state,
        backdrop = backdrop,
        secondTabLabel = secondTabLabel,
        secondTabIsAlbum = secondTabIsAlbum,
    )
}

internal fun dockCollapseShrink(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    val tail = 1f - p
    return 1f - tail * tail * tail * tail * tail
}

internal fun Density.dockShadowOutsets(shadow: GlassShadow): LayerOutsets {
    val sourceScale = density / GlassDefaults.SourceDensity
    val reach = (shadow.radius * sourceScale).coerceAtLeast(1f)
    return LayerOutsets(all = reach.toDp())
}

@Composable
internal fun DockSlot(
    selectedTab: MutableIntState,
    onTabSelected: (Int) -> Unit,
    /** 第二页文案（榜单/专辑），透传给 HyperBottomBar */
    secondTabLabel: String = "榜单",
    /** 第二页是否为专辑态（决定图标），透传给 HyperBottomBar */
    secondTabIsAlbum: Boolean = false,
    onExpandCollapsed: () -> Unit,
    backdrop: Backdrop,
    widthFraction: Float,
    width: Dp?,
    dockInset: Dp,
    shrink: Float,
    searchFraction: Float,
    searchSize: Dp,
    gap: Dp,
    navCollapsedWidth: Dp,
    presence: () -> Float,
    offsetY: () -> Float,
    onSearch: () -> Unit,
    searchBackdrop: Backdrop?,
) {
    val tab = selectedTab.intValue

    val searchSlot = (searchSize + gap) * searchFraction
    val navExpandedWidth = width?.let { w ->
        (w - searchSlot).coerceAtLeast(navCollapsedWidth)
    }
    val bottomDockInset = rememberBottomDockInset()
    val navWidth = if (navExpandedWidth != null) {
        navExpandedWidth - (navExpandedWidth - navCollapsedWidth).coerceAtLeast(0.dp) * shrink
    } else {
        null
    }

    val navOffsetX = if (width != null && navWidth != null) {
        (navWidth - width) / 2
    } else {
        0.dp
    }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        BottomNavigation(
            selectedTab = tab,
            onTabSelected = onTabSelected,
            secondTabLabel = secondTabLabel,
            secondTabIsAlbum = secondTabIsAlbum,
            onExpandCollapsed = onExpandCollapsed,
            backdrop = backdrop,
            widthFraction = widthFraction,
            width = navWidth,
            expandedWidth = navExpandedWidth,
            collapse = shrink,
            offsetX = navOffsetX,
            offsetY = offsetY,
            collapsed = shrink > 0.96f,
            presence = presence,
            trailingAction = null,
        )
        if (searchFraction > 0.001f) {
            val searchPresence = searchFraction.coerceIn(0f, 1f)
            val density = LocalDensity.current

            val shadowOutsets = remember(density) { density.dockShadowOutsets(GlassShadows.Regular) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = dockInset, bottom = bottomDockInset)
                    .size(searchSize)
                    .graphicsLayer {
                        val present = presence().coerceIn(0f, 1f)
                        val scale = searchPresence * (DockMotion.HideScale + (1f - DockMotion.HideScale) * present)
                        outsets = shadowOutsets
                        translationY = offsetY()
                        scaleX = scale
                        scaleY = scale
                        alpha = searchPresence * present
                        val blur = (1f - present) * DockMotion.MaxBlurPx
                        renderEffect = if (blur > 0.5f) {
                            BlurEffect(blur, blur, TileMode.Decal)
                        } else {
                            null
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val haptic = LocalHapticFeedback.current
                GlassIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onSearch()
                    },
                    size = searchSize,
                    backdrop = searchBackdrop,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Search.toImageVector(SymbolWeights.Medium),
                        contentDescription = "搜索",
                        modifier = Modifier.size(26.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceContainer.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}
