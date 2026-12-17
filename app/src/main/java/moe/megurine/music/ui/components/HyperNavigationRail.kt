package moe.megurine.music.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.FavoritesFill
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.MultiSplitScreen
import top.yukonga.miuix.kmp.icon.symbol.Recording
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.InsuranceFinance
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector

private const val TAB_COUNT = 4

@Composable
internal fun HyperNavigationRail(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenPlaylist: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
    state: GlassNavigationRailState,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val tabs = remember {
        listOf(
            MiuixIcons.Symbol.Recording.toImageVector() to "首页",
            MiuixIcons.Symbol.InsuranceFinance.toImageVector() to "榜单",
            MiuixIcons.Symbol.MultiSplitScreen.toImageVector() to "曲库",
            MiuixIcons.Symbol.AccountsSync.toImageVector() to "我的",
            MiuixIcons.Symbol.AppSettings.toImageVector() to "设置",
            MiuixIcons.Symbol.Search.toImageVector(SymbolWeights.Demibold) to "搜索",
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
            .windowInsetsPadding(
                WindowInsets.statusBarsIgnoringVisibility.only(WindowInsetsSides.Top),
            )
            .consumeWindowInsets(
                WindowInsets.statusBars.only(WindowInsetsSides.Top),
            ),
    )
}
