package moe.megurine.music.ui.search
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import moe.megurine.music.music.store.LocalIsWideScreen
import moe.megurine.music.music.store.LocalRailContentInset
import moe.megurine.music.music.Song
import moe.megurine.music.music.store.WallpaperBackground
import moe.megurine.music.ui.utils.globalTabRowWidth
import moe.megurine.music.ui.utils.isTabRowWidthLimited
import moe.megurine.music.ui.utils.searchTopInsets
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.utils.displayCutoutPadding

internal data class SearchLayout(
    val wideScreen: Boolean,
    val searchBarBottom: Dp,
    val contentStartPadding: Dp,
    val contentEndPadding: Dp,
    val tabTop: Dp,
    val listTop: Dp,
)

internal fun Song.matchesSearchKeyword(keyword: String): Boolean =
    name.contains(keyword, ignoreCase = true) ||
        artists.any { it.contains(keyword, ignoreCase = true) } ||
        album.contains(keyword, ignoreCase = true)

@Composable
internal fun rememberSearchLayout(): SearchLayout {
    val density = LocalDensity.current
    val wideScreen = LocalIsWideScreen.current
    val railTopShift = if (wideScreen) {
        val railProgress = (
            LocalRailContentInset.current() /
                (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth)
            ).coerceIn(0f, 1f)
        (GlassNavigationRailDefaults.CollapsedTop + GlassNavigationRailDefaults.CollapsedHeight + 4.dp) *
            (1f - railProgress)
    } else {
        0.dp
    }
    val searchTopInset = with(density) { searchTopInsets().getTop(density).toDp() }
    val searchBarBottom = searchTopInset + SearchBarBlockHeight + railTopShift
    val cutout = displayCutoutPadding()
    val contentStartPadding = LocalRailContentInset.current() +
        cutout.calculateStartPadding(LayoutDirection.Ltr)
    val contentEndPadding = cutout.calculateEndPadding(LayoutDirection.Ltr)
    val tabTop = searchBarBottom + SearchTabRowGap
    val listTop = tabTop + GlassTabRowDefaults.Height + SearchTabRowGap
    return SearchLayout(
        wideScreen = wideScreen,
        searchBarBottom = searchBarBottom,
        contentStartPadding = contentStartPadding,
        contentEndPadding = contentEndPadding,
        tabTop = tabTop,
        listTop = listTop,
    )
}

@Composable
internal fun SearchResultBackdrop(wideScreen: Boolean, wallpaperShowing: Boolean) {
    if (wideScreen) return
    if (wallpaperShowing) {
        WallpaperBackground()
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface),
        )
    }
}

@Composable
internal fun SearchScrollStrengthEffect(
    scrolled: Float,
    onStrengthChange: (Float) -> Unit,
    label: String,
) {
    val strength by animateFloatAsState(
        targetValue = scrolled,
        animationSpec = tween(200),
        label = label,
    )
    LaunchedEffect(Unit) {
        snapshotFlow { strength }.collect(onStrengthChange)
    }
}

@Composable
internal fun SearchTabRowLayer(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    tabTop: Dp,
    contentStartPadding: Dp,
    contentEndPadding: Dp,
    modifier: Modifier = Modifier,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    val tabRowWidthLimited = isTabRowWidthLimited()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = tabTop)
            .padding(
                start = contentStartPadding + GlassTopAppBarDefaults.HorizontalPadding,
                end = contentEndPadding + GlassTopAppBarDefaults.HorizontalPadding,
            )
            .zIndex(2f),
    ) {
        GlassTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = null,
            modifier = Modifier.globalTabRowWidth(tabRowWidthLimited),
            colors = GlassTabRowDefaults.primaryColors(),
        )
        extra()
    }
}
