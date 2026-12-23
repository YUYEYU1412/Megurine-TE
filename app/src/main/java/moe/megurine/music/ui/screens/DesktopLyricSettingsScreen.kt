package moe.megurine.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.megurine.music.music.lyrics.desktop.DesktopLyricService
import moe.megurine.music.ui.actions.LocalAppActions
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.SmallTitle
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 桌面歌词独立设置页（MIUIX 风格）。
 * 移植自 LuoH-AN/lyrics-android 的桌面歌词自定义能力，视觉与交互与 Megurine TE 统一。
 */
@Composable
fun DesktopLyricSettingsScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner
    val appActions = LocalAppActions.current
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val dropdownBackdrop = if (advancedMaterial) backdrop else null

    var permissionGranted by remember { mutableStateOf(DesktopLyricService.canDrawOverlays(context)) }
    var pendingEnable by remember { mutableStateOf(false) }
    var colorPickerTarget by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = DesktopLyricService.canDrawOverlays(context)
                if (pendingEnable) {
                    pendingEnable = false
                    if (permissionGranted) appActions.library.setDesktopLyricEnabled(true)
                }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    fun requestOverlayPermission(thenEnable: Boolean = false) {
        pendingEnable = thenEnable
        DesktopLyricService.requestPermission(context) { granted ->
            if (granted) permissionGranted = true
        }
    }

    SettingsPage(
        title = "桌面歌词",
        onBack = onBack,
        backdrop = backdrop,
        topPadding = 0.dp,
    ) {
        SettingsSection(title = "权限与开关") {
            ArrowPreference(
                title = "显示在其他应用上层",
                summary = if (permissionGranted) {
                    "已授权，可在任意应用上方显示歌词"
                } else {
                    "未授权，点此前往系统设置开启悬浮窗权限"
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    requestOverlayPermission(thenEnable = settings.desktopLyricEnabled)
                },
            )
            SwitchPreference(
                title = "启用桌面歌词",
                summary = "点按显示工具栏，按住拖动，3.5 秒后自动收起",
                checked = settings.desktopLyricEnabled && permissionGranted,
                onCheckedChange = { enabled ->
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    if (!enabled) {
                        pendingEnable = false
                        appActions.library.setDesktopLyricEnabled(false)
                    } else if (permissionGranted) {
                        appActions.library.setDesktopLyricEnabled(true)
                    } else {
                        requestOverlayPermission(thenEnable = true)
                    }
                },
            )
            AnimatedVisibility(
                visible = settings.desktopLyricEnabled && permissionGranted,
                modifier = Modifier.fillMaxWidth(),
                enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
            ) {
                Column {
                    SwitchPreference(
                        title = "锁定位置",
                        summary = "锁定后工具栏立即消失，长按歌词解锁",
                        checked = settings.desktopLyricLocked,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setDesktopLyricLocked(it)
                        },
                    )
                    SwitchPreference(
                        title = "锁定时点击穿透",
                        summary = "开启后点击完全穿透，需在通知栏或此处解锁（与长按解锁互斥）",
                        checked = settings.desktopLyricClickThrough,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setDesktopLyricClickThrough(it)
                        },
                    )
                    SwitchPreference(
                        title = "自动隐藏工具栏",
                        summary = "无操作 3.5 秒后自动收起锁定/关闭按钮",
                        checked = settings.desktopLyricAutoHideMenu,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setDesktopLyricAutoHideMenu(it)
                        },
                    )
                }
            }
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            SmallTitle(
                text = "效果预览",
                modifier = Modifier.offset(x = (-12).dp),
            )
            DesktopLyricPreview(settings)
        }
        SettingsSection(title = "歌词内容") {
            OverlayDropdownMenu(
                title = "翻译显示",
                entry = remember(settings.desktopLyricTranslationMode) {
                    DropdownEntry(
                        items = listOf(
                            "original" to "仅原文",
                            "bilingual" to "双语显示",
                            "translated" to "仅译文",
                        ).map { (value, label) ->
                            DropdownItem(
                                text = label,
                                selected = settings.desktopLyricTranslationMode == value,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    appActions.library.setDesktopLyricTranslationMode(value)
                                },
                            )
                        },
                    )
                },
                backdrop = dropdownBackdrop,
            )
            OverlayDropdownMenu(
                title = "上方上下文行数",
                entry = remember(settings.desktopLyricContextBefore) {
                    DropdownEntry(
                        items = (0..2).map { count ->
                            DropdownItem(
                                text = if (count == 0) "不显示" else "$count 行",
                                selected = settings.desktopLyricContextBefore == count,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    appActions.library.setDesktopLyricContextBefore(count)
                                },
                            )
                        },
                    )
                },
                backdrop = dropdownBackdrop,
            )
            OverlayDropdownMenu(
                title = "下方上下文行数",
                entry = remember(settings.desktopLyricContextAfter) {
                    DropdownEntry(
                        items = (0..2).map { count ->
                            DropdownItem(
                                text = if (count == 0) "不显示" else "$count 行",
                                selected = settings.desktopLyricContextAfter == count,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    appActions.library.setDesktopLyricContextAfter(count)
                                },
                            )
                        },
                    )
                },
                backdrop = dropdownBackdrop,
            )
        }
        SettingsSection(title = "文字外观") {
            OverlayDropdownMenu(
                title = "对齐方式",
                entry = remember(settings.desktopLyricAlign) {
                    DropdownEntry(
                        items = listOf("center" to "居中", "left" to "左对齐", "right" to "右对齐").map { (value, label) ->
                            DropdownItem(
                                text = label,
                                selected = settings.desktopLyricAlign == value,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    appActions.library.setDesktopLyricAlign(value)
                                },
                            )
                        },
                    )
                },
                backdrop = dropdownBackdrop,
            )
            SliderPreference(
                title = "字重",
                value = settings.desktopLyricFontWeight.toFloat(),
                onValueChange = { appActions.library.setDesktopLyricFontWeight(it.toInt()) },
                valueText = when (settings.desktopLyricFontWeight) {
                    300 -> "细体"
                    400 -> "常规"
                    500 -> "中等"
                    600 -> "半粗"
                    700 -> "粗体"
                    else -> "特粗"
                },
                valueRange = 300f..800f,
                steps = 4,
            )
            ArrowPreference(
                title = "歌词颜色",
                summary = settings.desktopLyricTextColor.uppercase(),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    colorPickerTarget = "text"
                },
            )
            SwitchPreference(
                title = "渐变歌词",
                summary = "歌词从左到右应用渐变色",
                checked = settings.desktopLyricGradient,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setDesktopLyricGradient(it)
                },
            )
            AnimatedVisibility(visible = settings.desktopLyricGradient) {
                Column {
                    ArrowPreference(
                        title = "渐变终点色",
                        summary = settings.desktopLyricGradientEnd.uppercase(),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            colorPickerTarget = "gradient"
                        },
                    )
                    SwitchPreference(
                        title = "纵向渐变",
                        checked = settings.desktopLyricGradientVertical,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setDesktopLyricGradientVertical(it)
                        },
                    )
                }
            }
            SliderPreference(
                title = "文字大小",
                value = settings.desktopLyricFontSize,
                onValueChange = { appActions.library.setDesktopLyricFontSize(it) },
                valueText = "${settings.desktopLyricFontSize.toInt()}sp",
                valueRange = 10f..30f,
                steps = 19,
            )
            SliderPreference(
                title = "整体不透明度",
                value = settings.desktopLyricOpacity,
                onValueChange = { appActions.library.setDesktopLyricOpacity(it) },
                valueText = "${(settings.desktopLyricOpacity * 100).toInt()}%",
                valueRange = 0.35f..1f,
                steps = 12,
            )
        }
        SettingsSection(title = "背景与布局") {
            OverlayDropdownMenu(
                title = "背景样式",
                entry = remember(settings.desktopLyricBackground) {
                    DropdownEntry(
                        items = listOf(
                            "transparent" to "透明",
                            "low" to "半透明",
                            "high" to "不透明",
                        ).map { (value, label) ->
                            DropdownItem(
                                text = label,
                                selected = settings.desktopLyricBackground == value,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    appActions.library.setDesktopLyricBackground(value)
                                },
                            )
                        },
                    )
                },
                backdrop = dropdownBackdrop,
            )
            AnimatedVisibility(visible = settings.desktopLyricBackground == "low") {
                SliderPreference(
                    title = "背景不透明度",
                    value = settings.desktopLyricBackgroundOpacity.toFloat(),
                    onValueChange = { appActions.library.setDesktopLyricBackgroundOpacity(it.toInt()) },
                    valueText = "${settings.desktopLyricBackgroundOpacity}%",
                    valueRange = 10f..90f,
                    steps = 15,
                )
            }
            SliderPreference(
                title = "背景圆角",
                value = settings.desktopLyricCornerRadius.toFloat(),
                onValueChange = { appActions.library.setDesktopLyricCornerRadius(it.toInt()) },
                valueText = "${settings.desktopLyricCornerRadius}dp",
                valueRange = 0f..32f,
                steps = 15,
            )
            SliderPreference(
                title = "歌词宽度",
                value = settings.desktopLyricWidthPercent.toFloat(),
                onValueChange = { appActions.library.setDesktopLyricWidthPercent(it.toInt()) },
                valueText = "${settings.desktopLyricWidthPercent}%",
                valueRange = 40f..100f,
                steps = 12,
            )
        }
        SettingsSection(title = "位置") {
            ArrowPreference(
                title = "重置位置",
                summary = "将桌面歌词恢复到屏幕上方默认位置",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.resetDesktopLyricPosition()
                },
            )
        }
    DesktopLyricColorSheet(
        visible = colorPickerTarget != null,
        title = if (colorPickerTarget == "gradient") "渐变终点色" else "歌词颜色",
        current = if (colorPickerTarget == "gradient") settings.desktopLyricGradientEnd else settings.desktopLyricTextColor,
        backdrop = dropdownBackdrop,
        onSelect = { hex ->
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            if (colorPickerTarget == "gradient") appActions.library.setDesktopLyricGradientEnd(hex)
            else appActions.library.setDesktopLyricTextColor(hex)
            colorPickerTarget = null
        },
        onDismiss = { colorPickerTarget = null },
    )
    }
}
