package moe.megurine.music.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val PickerSheetCardShape = RoundedCornerShape(20.dp)
internal val PickerSheetStateHeight = 220.dp

internal sealed interface PickerSheetPhase {
    data class Loading(val text: String) : PickerSheetPhase

    data class Empty(val icon: ImageVector?, val text: String) : PickerSheetPhase

    data object Content : PickerSheetPhase
}

@Stable
internal class PickerSheetState(initial: PickerSheetPhase = PickerSheetPhase.Content) {
    var phase: PickerSheetPhase by mutableStateOf(initial)
        private set

    fun loading(text: String) {
        phase = PickerSheetPhase.Loading(text)
    }

    fun empty(icon: ImageVector?, text: String) {
        phase = PickerSheetPhase.Empty(icon, text)
    }

    fun content() {
        phase = PickerSheetPhase.Content
    }

    fun <T> submit(items: List<T>, emptyIcon: ImageVector?, emptyText: String) {
        phase = if (items.isEmpty()) {
            PickerSheetPhase.Empty(emptyIcon, emptyText)
        } else {
            PickerSheetPhase.Content
        }
    }
}

@Composable
internal fun rememberPickerSheetState(
    initial: PickerSheetPhase = PickerSheetPhase.Content,
): PickerSheetState = remember { PickerSheetState(initial) }

@Composable
internal fun PickerSheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    backdrop: Backdrop? = null,
    state: PickerSheetState = rememberPickerSheetState(),
    scrollState: ScrollState? = null,
    endAction: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(vertical = 8.dp),
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    HyperSheet(
        visible = visible,
        onDismiss = onDismiss,
        backdrop = backdrop,
        title = title,
        progressiveBlur = true,
        bodyScroll = true,
        bodyScrollState = scrollState,
        startAction = {
            TopBarGlassAction(
                imageVector = MiuixIcons.Symbol.Close1.toTopBarVector(),
                description = "关闭",
                onClick = onDismiss,
                modifier = Modifier.padding(start = 12.dp),
            )
        },
        endAction = endAction?.let { action ->
            {
                Box(modifier = Modifier.padding(end = 12.dp)) {
                    action()
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PickerSheetCardShape)
                .background(MiuixTheme.colorScheme.surfaceContainer.copy(alpha = SheetCardAlpha))
                .padding(contentPadding),
        ) {
            when (val phase = state.phase) {
                is PickerSheetPhase.Loading -> PickerStateBox {
                    RefreshIndicator(text = phase.text)
                }

                is PickerSheetPhase.Empty -> PickerStateBox {
                    EmptyState(icon = phase.icon, text = phase.text)
                }

                PickerSheetPhase.Content -> {
                    content()
                    footer?.invoke()
                }
            }
        }
    }
}

@Composable
private fun PickerStateBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(PickerSheetStateHeight),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
