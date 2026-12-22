package moe.megurine.music.ui.components
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

internal data class GlassMenuEntry(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

internal data class GlassMenuOption(
    val label: String,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val onClick: () -> Unit,
)

internal data class GlassMenuSection(val options: List<GlassMenuOption>)

@Composable
internal fun GlassPopupHost(
    expanded: Boolean,
    anchor: GlassPopupAnchor,
    anchorContent: @Composable () -> Unit,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    content: @Composable (onItemClick: () -> Unit) -> Unit,
) {
    val mounted = rememberPopupMounted(expanded)
    if (!mounted.value) return

    val advanced = LocalAdvancedMaterialEnabled.current
    val haptic = LocalHapticFeedback.current
    val show = remember { mutableStateOf(false) }

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = true,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LaunchedEffect(expanded) {
                show.value = expanded
            }
            GlassTransformPopup(
                show = show.value,
                onDismissRequest = onDismiss,
                anchor = anchor,
                backdrop = backdrop?.takeIf { advanced },
                anchorContent = anchorContent,
            ) {
                content {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onDismiss()
                }
            }
        }
    }
}

@Composable
internal fun GlassMenuPopup(
    expanded: Boolean,
    anchor: GlassPopupAnchor,
    anchorContent: @Composable () -> Unit,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    items: List<GlassMenuEntry>,
) {
    GlassPopupHost(expanded, anchor, anchorContent, backdrop, onDismiss) { onItemClick ->
        items.forEach { item ->
            GlassPopupItem(
                text = item.label,
                icon = item.icon,
                onClick = {
                    onItemClick()
                    item.onClick()
                },
            )
        }
    }
}

@Composable
internal fun GlassDropdownMenuPopup(
    expanded: Boolean,
    anchorBounds: Rect,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    items: List<GlassMenuEntry>,
) {
    val mounted = rememberPopupMounted(expanded)
    if (!mounted.value) return

    val advanced = LocalAdvancedMaterialEnabled.current
    val haptic = LocalHapticFeedback.current
    val show = remember { mutableStateOf(false) }

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = true,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LaunchedEffect(expanded) {
                show.value = expanded
            }
            GlassDropdownPopup(
                show = show.value,
                onDismissRequest = onDismiss,
                anchorBounds = anchorBounds,
                backdrop = backdrop?.takeIf { advanced },
            ) {
                items.forEach { item ->
                    GlassPopupItem(
                        text = item.label,
                        icon = item.icon,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onDismiss()
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun GlassMenuSectionsPopup(
    expanded: Boolean,
    anchor: GlassPopupAnchor,
    anchorContent: @Composable () -> Unit,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    sections: List<GlassMenuSection>,
) {
    GlassPopupHost(expanded, anchor, anchorContent, backdrop, onDismiss) { onItemClick ->
        sections.forEachIndexed { sectionIndex, section ->
            if (sectionIndex > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 7.75.dp)
                        .height(0.5.dp)
                        .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                )
            }
            section.options.forEach { option ->
                GlassPopupItem(
                    text = option.label,
                    icon = option.icon,
                    selected = option.selected,
                    selectedContentColor = MiuixTheme.colorScheme.primary,
                    onClick = {
                        onItemClick()
                        option.onClick()
                    },
                )
            }
        }
    }
}

@Composable
internal fun rememberPopupMounted(
    expanded: Boolean,
    exitMs: Long = 320L,
): MutableState<Boolean> {
    val mounted = remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            mounted.value = true
        } else if (mounted.value) {
            delay(exitMs)
            mounted.value = false
        }
    }
    return mounted
}
