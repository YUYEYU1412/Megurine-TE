package moe.megurine.music.ui.components
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.megurine.music.music.DEFAULT_PROFILE_LAYOUT
import moe.megurine.music.music.ProfileSection
import moe.megurine.music.ui.actions.LocalAppActions
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Menu
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ProfileLayoutSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    backdrop: Backdrop? = null,
) {
    val appActions = LocalAppActions.current
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val scheme = MiuixTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var draft by remember { mutableStateOf(settings.profileLayout) }
    LaunchedEffect(visible) {
        if (visible) draft = settings.profileLayout
    }

    val dragState = rememberDragReorderState { from, to ->
        if (from in draft.indices && to in draft.indices && from != to) {
            draft = draft.toMutableList().apply { add(to, removeAt(from)) }
        }
    }
    val bounds = remember { mutableStateMapOf<ProfileSection, Rect>() }
    var container by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun snapshot(): List<ReorderGeom> = draft.mapIndexedNotNull { index, item ->
        bounds[item.section]?.let { rect ->
            ReorderGeom(index, rect.left, rect.top, rect.width, rect.height)
        }
    }

    AppSheet(
        visible = visible,
        onDismiss = onDismiss,
        backdrop = backdrop,
        title = "自定义",
        insideMargin = DpSize(0.dp, 0.dp),
        progressiveBlur = true,
        bodyScroll = true,
        startAction = {
            TopBarGlassAction(
                imageVector = MiuixIcons.Symbol.Close1.toTopBarVector(),
                description = "关闭",
                onClick = onDismiss,
                modifier = Modifier.padding(start = 12.dp),
            )
        },
        endAction = {
            Row(modifier = Modifier.padding(end = 12.dp)) {
                TopBarGlassAction(
                    imageVector = MiuixIcons.Symbol.Ok.toTopBarVector(),
                    description = "保存",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        appActions.library.setProfileLayout(draft)
                        onDismiss()
                    },
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(top = 4.dp, bottom = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { container = it },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    draft.forEachIndexed { index, item ->
                        key(item.section) {
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        val parent = container
                                        if (parent != null && parent.isAttached && coords.isAttached) {
                                            val pos = parent.localPositionOf(coords, Offset.Zero)
                                            bounds[item.section] = Rect(
                                                pos.x,
                                                pos.y,
                                                pos.x + coords.size.width,
                                                pos.y + coords.size.height,
                                            )
                                        }
                                    }
                                    .profileDragItem(index, dragState),
                                insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .pointerInput(item.section, index) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        dragState.start(index) { snapshot() }
                                                    },
                                                    onDrag = { change, delta ->
                                                        change.consume()
                                                        dragState.drag(delta)
                                                    },
                                                    onDragEnd = { dragState.end() },
                                                    onDragCancel = { dragState.end() },
                                                )
                                            },
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        Icon(
                                            imageVector = MiuixIcons.Symbol.Menu.toImageVector(),
                                            contentDescription = null,
                                            tint = scheme.disabledOnSecondaryVariant,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = item.section.title,
                                        color = scheme.onSurface,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Checkbox(
                                        state = if (item.visible) ToggleableState.On else ToggleableState.Off,
                                        onClick = {
                                            draft = draft.map {
                                                if (it.section == item.section) {
                                                    it.copy(visible = !it.visible)
                                                } else {
                                                    it
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }

                    GlassCard(
                        onClick = { draft = DEFAULT_PROFILE_LAYOUT },
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 17.dp),
                    ) {
                        Text(
                            text = "重置",
                            color = scheme.primary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.profileDragItem(
    index: Int,
    state: DragReorderState,
): Modifier {
    val dragged = state.draggingIndex == index
    val dragging = state.isDragging
    val shift = state.offsetFor(index)
    val shiftY by animateFloatAsState(
        targetValue = if (dragging) shift.y else 0f,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "profileDragShift",
    )
    return this
        .zIndex(if (dragged) 1f else 0f)
        .graphicsLayer {
            translationY = when {
                !dragging -> 0f
                dragged && state.settling -> state.settleY.value
                dragged -> state.dragOffset.y
                else -> shiftY
            }
        }
}
