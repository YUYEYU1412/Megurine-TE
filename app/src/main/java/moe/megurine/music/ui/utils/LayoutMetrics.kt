package moe.megurine.music.ui.utils
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import moe.megurine.music.music.store.LocalRailContentInset

data class WindowSizeDp(val width: Dp, val height: Dp)

@Composable
fun searchTopInsets(): WindowInsets = safeTopInsets()

@Composable
fun safeTopInsets(): WindowInsets =
    WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top)

@Composable
fun stableWindowInsets(): WindowInsets =
    WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.captionBar)

@Composable
fun safeWindowInsets(): WindowInsets =
    WindowInsets.systemBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)

@Composable
fun horizontalSafeInsets(): WindowInsets =
    WindowInsets.displayCutout
        .union(WindowInsets.navigationBarsIgnoringVisibility)
        .only(WindowInsetsSides.Horizontal)

@Composable
fun pageContentWindowInsets(): WindowInsets =
    WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

@Composable
fun displayCutoutPadding(): PaddingValues = WindowInsets.displayCutout.asPaddingValues()

@Composable
fun navigationBarsBottomPadding(): Dp =
    WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()

@Composable
fun safeWindowPaddingValues(): PaddingValues = safeWindowInsets().asPaddingValues()

@Composable
fun cutoutCaptionPaddingValues(): PaddingValues =
    WindowInsets.displayCutout.union(WindowInsets.captionBar).asPaddingValues()

@Composable
@ReadOnlyComposable
fun rememberWindowSizeDp(): WindowSizeDp {
    val info = LocalWindowInfo.current
    val density = LocalDensity.current
    return with(density) {
        WindowSizeDp(info.containerSize.width.toDp(), info.containerSize.height.toDp())
    }
}

fun isCompactWindow(size: WindowSizeDp): Boolean =
    size.width > size.height || size.height < 600.dp

@Composable
fun rememberIsSmallWindow(): Boolean {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val info = LocalWindowInfo.current
    return remember(context, info.containerSize, configuration.screenWidthDp, configuration.screenHeightDp) {
        val activity = context.findActivity() ?: return@remember false
        if (activity.isInMultiWindowMode || activity.isInPictureInPictureMode) return@remember true
        val current = activity.windowManager.currentWindowMetrics.bounds
        val maximum = activity.windowManager.maximumWindowMetrics.bounds
        current.width() < maximum.width() || current.height() < maximum.height()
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
fun rememberImmersiveCoverAllowed(): Boolean {
    val size = rememberWindowSizeDp()
    if (size.width > size.height || minOf(size.width, size.height) >= 600.dp) return false
    if (isCompactWindow(size)) return false
    return !rememberIsSmallWindow()
}

@ReadOnlyComposable
fun isLargeScreen(size: WindowSizeDp): Boolean {
    if (size.width <= 0.dp) return false
    return size.width >= 840.dp || (size.width >= 600.dp && size.height / size.width < 1.2f)
}

fun responsiveColumnCount(
    availableWidth: Dp,
    horizontalPadding: Dp = 32.dp,
    minimumCellWidth: Dp = 280.dp,
    spacing: Dp = 12.dp,
    minimumColumns: Int = 1,
    maximumColumns: Int = 4,
): Int {
    if (availableWidth <= 0.dp) return minimumColumns
    val contentWidth = (availableWidth - horizontalPadding).coerceAtLeast(0.dp)
    val measured = ((contentWidth + spacing) / (minimumCellWidth + spacing)).toInt()
    return measured.coerceIn(minimumColumns, maximumColumns)
}

@Composable
fun songColumns(): Int {
    val size = rememberWindowSizeDp()
    if (size.width <= 0.dp) return 1
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val available = (
        size.width - LocalRailContentInset.current() -
            cutout.calculateStartPadding(LayoutDirection.Ltr) -
            cutout.calculateEndPadding(LayoutDirection.Ltr)
        ).coerceAtLeast(0.dp)

    return responsiveColumnCount(available, maximumColumns = 2)
}

@Composable
fun artistAlbumColumns(): Int {
    val size = rememberWindowSizeDp()
    if (size.width <= 0.dp) return 3
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val available = (
        size.width - LocalRailContentInset.current() -
            cutout.calculateStartPadding(LayoutDirection.Ltr) -
            cutout.calculateEndPadding(LayoutDirection.Ltr)
        ).coerceAtLeast(0.dp)
    return responsiveColumnCount(
        availableWidth = available,
        horizontalPadding = 24.dp,
        minimumCellWidth = 110.dp,
        spacing = 12.dp,
        minimumColumns = 3,
        maximumColumns = 8,
    )
}

@Composable
fun playlistColumns(): Int {
    val size = rememberWindowSizeDp()
    if (size.width <= 0.dp) return 2
    val cutout = WindowInsets.displayCutout.asPaddingValues()
    val available = (
        size.width - LocalRailContentInset.current() -
            cutout.calculateStartPadding(LayoutDirection.Ltr) -
            cutout.calculateEndPadding(LayoutDirection.Ltr)
        ).coerceAtLeast(0.dp)
    return responsiveColumnCount(
        availableWidth = available,
        horizontalPadding = 32.dp,
        minimumCellWidth = 150.dp,
        spacing = 12.dp,
        minimumColumns = 2,
        maximumColumns = 6,
    )
}

fun contentFraction(columns: Int): Float = if (columns >= 2) 0.9f else 1f

@Composable
@ReadOnlyComposable
fun horizontalContentPadding(): Dp =
    if (isLargeScreen(rememberWindowSizeDp())) 24.dp else 16.dp

const val BottomFloatingWidthFraction = 0.88f

val BottomFloatingHeight: Dp = 52.dp

val BottomFloatingPadding: Dp = 3.dp

internal val PlayBarTopReserve: Dp = 133.dp

@Composable
fun rememberBottomDockInset(): Dp {
    val density = LocalDensity.current
    val inset = WindowInsets.navigationBarsIgnoringVisibility
        .union(WindowInsets.captionBar)
        .union(WindowInsets.displayCutout)
        .getBottom(density)
    return with(density) { inset.toDp() }.coerceAtLeast(24.dp)
}

private const val LimitedTabRowWidthFraction = 2f / 3f

@Composable
fun isTabRowWidthLimited(): Boolean {
    val size = rememberWindowSizeDp()
    if (size.width <= size.height) return false
    val insets = WindowInsets.navigationBarsIgnoringVisibility
    val density = LocalDensity.current
    val sideInsets = with(density) {
        insets.getLeft(this, LayoutDirection.Ltr) + insets.getRight(this, LayoutDirection.Ltr)
    }
    return sideInsets == 0
}

fun Modifier.globalTabRowWidth(limited: Boolean): Modifier =
    if (limited) {
        fillMaxWidth()
            .wrapContentWidth(Alignment.CenterHorizontally)
            .fillMaxWidth(LimitedTabRowWidthFraction)
    } else {
        fillMaxWidth()
    }
