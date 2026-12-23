package moe.megurine.music.ui.components
import android.provider.Settings
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.glassSurfaceMaterial
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.utils.overScrollVertical
import moe.megurine.music.ui.utils.navigationBarsBottomPadding


internal const val SheetCardAlpha = 0.45f

val LocalSheetContentBottomInset = staticCompositionLocalOf { 0.dp }

@Composable
fun AppSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    insideMargin: DpSize = DpSize(12.dp, 0.dp),
    followIme: Boolean = false,

    immersive: Boolean = false,

    bodyScroll: Boolean = false,

    bodyScrollState: ScrollState? = null,

    innerScroll: Boolean = false,

    backdrop: Backdrop? = null,

    progressiveBlur: Boolean = false,

    material: GlassMaterial? = null,

    onDismissFinished: (() -> Unit)? = null,

    scrollOffset: (() -> Float)? = null,
    startAction: (@Composable () -> Unit)? = null,
    endAction: (@Composable () -> Unit)? = null,
    headerBottomContent: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val context = LocalContext.current
    val navBottom = navigationBarsBottomPadding()

    val gestureNavigation = remember(context) {
        runCatching {
            Settings.Secure.getInt(context.contentResolver, "navigation_mode", 2) == 2
        }.getOrDefault(true)
    }

    val bottomGap = when {
        navBottom <= 0.dp -> 0.dp
        gestureNavigation -> navBottom + 12.dp
        else -> navBottom
    }

    val popupBackdrop = rememberPopupBackdrop()

    var heldBackdrop by remember { mutableStateOf<Backdrop?>(null) }
    SideEffect { if (visible) heldBackdrop = backdrop ?: popupBackdrop }
    val sheetBackdrop = if (visible) {
        backdrop ?: popupBackdrop
    } else {
        heldBackdrop ?: backdrop ?: popupBackdrop
    }

    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    GlassBottomSheet(
        show = visible,
        onDismissRequest = onDismiss,
        backdrop = if (advancedMaterial) sheetBackdrop else null,

        modifier = modifier,
        progressiveBlur = progressiveBlur,
        scrollOffset = scrollOffset,
        onDismissFinished = onDismissFinished,
        title = title,
        startAction = startAction,
        endAction = endAction,
        headerBottomContent = headerBottomContent ?: {},
        cornerRadius = 32.dp,
        material = material ?: glassSurfaceMaterial(),
        insideMargin = insideMargin,
        outsideMargin = DpSize(0.dp, 0.dp),

        defaultWindowInsetsPadding = followIme,
        content = { innerPadding ->
            when {
                immersive -> Column(modifier = Modifier.fillMaxWidth()) { content(innerPadding) }

                innerScroll -> CompositionLocalProvider(
                    LocalSheetContentBottomInset provides bottomGap,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) { content(innerPadding) }
                }

                bodyScroll -> {
                    val fallbackScrollState = rememberScrollState()
                    val scrollState = bodyScrollState ?: fallbackScrollState
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .overScrollVertical(isEnabled = { scrollState.maxValue > 0 })
                            .verticalScroll(scrollState, overscrollEffect = null)

                            .padding(innerPadding)
                            .padding(bottom = bottomGap),
                    ) {
                        content(innerPadding)
                    }
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = innerPadding.calculateTopPadding())
                        .padding(bottom = bottomGap),
                ) {
                    content(innerPadding)
                }
            }
        },
    )
}

