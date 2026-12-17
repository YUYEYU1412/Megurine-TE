package moe.megurine.music.ui.components
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.RichTooltip
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TooltipBox
import top.yukonga.miuix.kmp.basic.TooltipDefaults
import top.yukonga.miuix.kmp.basic.TooltipState
import top.yukonga.miuix.kmp.basic.rememberTooltipState
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun rememberRightAlignedTooltipPositionProvider(): PopupPositionProvider {
    val density = LocalDensity.current
    return remember(density) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val edgePx = with(density) { 8.dp.roundToPx() }
                val spacingPx = with(density) {
                    TooltipDefaults.SpacingBetweenTooltipAndAnchor.roundToPx()
                }
                val x = (windowSize.width - popupContentSize.width - edgePx).coerceAtLeast(0)
                val below = anchorBounds.bottom + spacingPx
                val above = anchorBounds.top - popupContentSize.height - spacingPx
                val y = if (below + popupContentSize.height <= windowSize.height || above < 0) {
                    below
                } else {
                    above
                }
                return IntOffset(x, y.coerceAtLeast(0))
            }
        }
    }
}

@Composable
internal fun AppTooltip(
    text: String,
    state: TooltipState,
    content: @Composable () -> Unit,
) {
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = state.isVisible,
        onBackCompleted = { state.dismiss() },
    )
    TooltipBox(
        positionProvider = rememberRightAlignedTooltipPositionProvider(),
        tooltip = {
            RichTooltip {
                Text(
                    text = text,
                    color = TooltipDefaults.richTooltipColors().contentColor,
                    style = MiuixTheme.textStyles.body2,
                )
            }
        },
        state = state,
        focusable = true,
        content = content,
    )
}

@Composable
fun AppTooltipIconButton(
    lines: List<String>,
    contentDescription: String = "说明",
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val tooltipState = rememberTooltipState(isPersistent = true)
    AppTooltip(text = lines.joinToString("\n"), state = tooltipState) {
        GlassIconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                scope.launch { tooltipState.show() }
            },
        ) {
            TopBarIcon(
                symbol = MiuixIcons.Symbol.Info,
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
    }
}
