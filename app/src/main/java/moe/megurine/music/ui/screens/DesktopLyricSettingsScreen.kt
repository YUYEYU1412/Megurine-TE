package moe.megurine.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.megurine.music.music.lyrics.desktop.DesktopLyricService
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsAlignment
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsColorMode
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsLineMode
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsSettings
import moe.megurine.music.music.lyrics.desktop.FloatingLyricsStyle
import moe.megurine.music.music.playback.PlaybackController
import moe.megurine.music.ui.actions.LocalAppActions
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import kotlin.math.roundToInt

/**
 * 桌面歌词（Aura 悬浮歌词）设置页。
 * 固定深色模糊胶囊：13dp 模糊、30% 背景、32dp 圆角、11% 边框；无高光与逐字流光，浮窗内无设置按钮。
 */
@Composable
fun DesktopLyricSettingsScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner
    val appActions = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val dropdownBackdrop = if (advancedMaterial) backdrop else null

    val store = remember { FloatingLyricsSettings.instance(context) }
    val config by store.state.collectAsStateWithLifecycle()
    val previewColor by store.previewColor.collectAsStateWithLifecycle()
    val playback by PlaybackController.state.collectAsStateWithLifecycle()
    val lyricLines by PlaybackController.liveLyricLinesState.collectAsStateWithLifecycle()
    val previewCover = rememberFloatingPreviewCover(playback.song)
    val previewText = remember(playback.song?.id, playback.positionMs, lyricLines, config.showTranslation) {
        val pos = playback.positionMs
        var activeIndex = 0
        for (i in lyricLines.indices) {
            if (lyricLines[i].timeMs <= pos) activeIndex = i else break
        }
        val active = lyricLines.getOrNull(activeIndex)
        if (active != null) {
            val translationOrRoman = if (config.showTranslation) {
                active.translation.takeIf { it.isNotBlank() } ?: active.roman.takeIf { it.isNotBlank() }
            } else null
            val secondary = translationOrRoman ?: lyricLines.getOrNull(activeIndex + 1)?.text.orEmpty()
            active.text.ifBlank { playback.song?.name.orEmpty() } to secondary
        } else {
            val title = playback.song?.name?.takeIf { it.isNotBlank() } ?: "City lights"
            val artist = playback.song?.artists?.joinToString(" / ")?.takeIf { it.isNotBlank() } ?: "城市灯火"
            title to artist
        }
    }

    var permissionGranted by remember { mutableStateOf(DesktopLyricService.canDrawOverlays(context)) }
    var pendingEnable by remember { mutableStateOf(false) }
    var customColorSheet by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionGranted = DesktopLyricService.canDrawOverlays(context)
                DesktopLyricService.onOverlayPermissionMayHaveChanged()
                if (pendingEnable) {
                    pendingEnable = false
                    if (permissionGranted) appActions.library.setDesktopLyricEnabled(true)
                }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
            store.setPreviewColor(null)
        }
    }

    fun requestOverlayPermission(thenEnable: Boolean = false) {
        pendingEnable = thenEnable
        DesktopLyricService.requestPermission(context) { granted ->
            if (granted) permissionGranted = true
        }
    }

    fun setEnabled(enabled: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        if (enabled && !permissionGranted) {
            requestOverlayPermission(thenEnable = true)
        } else {
            appActions.library.setDesktopLyricEnabled(enabled)
        }
    }

    SettingsPage(
        title = "桌面歌词",
        onBack = onBack,
        backdrop = backdrop,
        topPadding = 0.dp,
    ) {
        SettingsSection(title = "权限授予") {
            ArrowPreference(
                title = "悬浮窗权限",
                summary = if (permissionGranted) {
                    "已授予「显示在其他应用上层」权限"
                } else {
                    "未授予悬浮窗权限，点击前往系统设置开启"
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    requestOverlayPermission(thenEnable = config.enabled)
                },
            )
            SwitchPreference(
                title = "启用悬浮歌词",
                summary = "在应用外悬浮显示歌词，轻触展开控制条，上下拖动调整位置",
                checked = config.enabled && permissionGranted,
                onCheckedChange = ::setEnabled,
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            SmallTitle(
                text = "效果预览",
                modifier = Modifier.offset(x = (-12).dp),
            )
            DesktopLyricPreview(
                config = config,
                previewColor = previewColor,
                cover = previewCover,
                primaryText = previewText.first,
                secondaryText = previewText.second,
            )
        }
        AnimatedVisibility(
            visible = config.enabled && permissionGranted,
            modifier = Modifier.fillMaxWidth(),
            enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
        ) {
            Column {
                SettingsSection(title = "外观与动效") {
                    OverlayDropdownMenu(
                        title = "浮窗形态",
                        entry = remember(config.style) {
                            DropdownEntry(
                                items = listOf(
                                    FloatingLyricsStyle.FLOATING_TEXT to "悬浮纯字（轻触展开）",
                                    FloatingLyricsStyle.FROSTED_GLASS to "常驻背景胶囊",
                                ).map { (value, label) ->
                                    DropdownItem(
                                        text = label,
                                        selected = config.style == value,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            store.update { it.copy(style = value) }
                                        },
                                    )
                                },
                            )
                        },
                        backdrop = dropdownBackdrop,
                    )
                    OverlayDropdownMenu(
                        title = "歌词行数",
                        entry = remember(config.lineMode) {
                            DropdownEntry(
                                items = listOf(
                                    FloatingLyricsLineMode.DUAL_LINE to "双行歌词",
                                    FloatingLyricsLineMode.SINGLE_LINE to "单行歌词",
                                ).map { (value, label) ->
                                    DropdownItem(
                                        text = label,
                                        selected = config.lineMode == value,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            store.update { it.copy(lineMode = value) }
                                        },
                                    )
                                },
                            )
                        },
                        backdrop = dropdownBackdrop,
                    )
                    AnimatedVisibility(visible = config.lineMode == FloatingLyricsLineMode.DUAL_LINE) {
                        SwitchPreference(
                            title = "第二行优先显示翻译 / 音译",
                            summary = "存在翻译或音译时优先显示，否则自动预览下一句歌词",
                            checked = config.showTranslation,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                store.update { item -> item.copy(showTranslation = it) }
                            },
                        )
                    }
                    SwitchPreference(
                        title = "文本阴影",
                        summary = "为歌词文字添加柔和投影与描边，亮色背景下更易读",
                        checked = config.textShadow,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            store.update { item -> item.copy(textShadow = it) }
                        },
                    )
                    OverlayDropdownMenu(
                        title = "文本对齐",
                        entry = remember(config.alignment) {
                            DropdownEntry(
                                items = listOf(
                                    FloatingLyricsAlignment.CENTER to "居中对齐",
                                    FloatingLyricsAlignment.LEFT to "左对齐",
                                    FloatingLyricsAlignment.RIGHT to "右对齐",
                                ).map { (value, label) ->
                                    DropdownItem(
                                        text = label,
                                        selected = config.alignment == value,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            store.update { item -> item.copy(alignment = value) }
                                        },
                                    )
                                },
                            )
                        },
                        backdrop = dropdownBackdrop,
                    )
                    OverlayDropdownMenu(
                        title = "高亮歌词颜色",
                        entry = remember(config.colorMode) {
                            DropdownEntry(
                                items = listOf(
                                    FloatingLyricsColorMode.FOLLOW_COVER to "跟随封面取色",
                                    FloatingLyricsColorMode.FOLLOW_THEME to "跟随主题色",
                                    FloatingLyricsColorMode.CLASSIC_WHITE to "经典纯白",
                                    FloatingLyricsColorMode.CUSTOM to "自定义颜色",
                                ).map { (value, label) ->
                                    DropdownItem(
                                        text = label,
                                        selected = config.colorMode == value,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            store.setPreviewColor(null)
                                            store.update { item -> item.copy(colorMode = value) }
                                        },
                                    )
                                },
                            )
                        },
                        backdrop = dropdownBackdrop,
                    )
                    AnimatedVisibility(visible = config.colorMode == FloatingLyricsColorMode.CUSTOM) {
                        ArrowPreference(
                            title = "自定义高亮颜色",
                            summary = desktopLyricColorName(config.customColor),
                            startAction = {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(config.customColor))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                )
                            },
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                customColorSheet = true
                            },
                        )
                    }
                    SliderPreference(
                        title = "字体大小",
                        value = config.fontSizeSp,
                        onValueChange = { store.update { item -> item.copy(fontSizeSp = it) } },
                        valueText = "${config.fontSizeSp.roundToInt()}sp",
                        valueRange = 10f..28f,
                        steps = 35,
                    )
                    SliderPreference(
                        title = "歌词不透明度",
                        value = config.opacityPercent.toFloat(),
                        onValueChange = { store.update { item -> item.copy(opacityPercent = it.roundToInt()) } },
                        valueText = "${config.opacityPercent}%",
                        valueRange = 35f..100f,
                        steps = 64,
                    )
                }
                SettingsSection(title = "交互与行为") {
                    SwitchPreference(
                        title = "锁定悬浮歌词（防误触穿透）",
                        summary = "锁定后点击穿透至下层应用，可在通知栏或此处解锁",
                        checked = config.locked,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setDesktopLyricLocked(it)
                        },
                    )
                    SwitchPreference(
                        title = "应用内自动隐藏",
                        summary = "处于本应用内时自动隐藏悬浮歌词",
                        checked = config.hideInApp,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            store.update { item -> item.copy(hideInApp = it) }
                        },
                    )
                    SwitchPreference(
                        title = "暂停播放时自动隐藏",
                        summary = "暂停片刻后柔和淡出，恢复播放时自动浮现",
                        checked = config.hideWhenPaused,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            store.update { item -> item.copy(hideWhenPaused = it) }
                        },
                    )
                    SwitchPreference(
                        title = "横屏时自动隐藏",
                        checked = config.hideInLandscape,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            store.update { item -> item.copy(hideInLandscape = it) }
                        },
                    )
                    ArrowPreference(
                        title = "重置悬浮歌词位置",
                        summary = "将悬浮歌词恢复至屏幕顶部安全区默认高度",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.resetDesktopLyricPosition()
                        },
                    )
                }
            }
        }
        DesktopLyricColorSheet(
            visible = customColorSheet,
            title = "自定义高亮颜色",
            backdrop = dropdownBackdrop,
            onSelect = { hex ->
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                val color = hex.removePrefix("#").toIntOrNull(16)
                if (color != null) {
                    store.update { item -> item.copy(colorMode = FloatingLyricsColorMode.CUSTOM, customColor = color or 0xFF000000.toInt()) }
                }
                customColorSheet = false
            },
            onDismiss = { customColorSheet = false },
        )
    }
}
