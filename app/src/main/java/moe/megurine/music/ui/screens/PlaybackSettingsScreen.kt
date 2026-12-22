package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
fun PlaybackSettingsScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onOpenEqualizer: () -> Unit = {},
) {
    val appActions = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    val musicSettings by appActions.library.settings.collectAsStateWithLifecycle()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val dropdownBackdrop = if (advancedMaterial) backdrop else null

    SettingsPage(
        title = "播放与音频",
        onBack = onBack,
        backdrop = backdrop,
    ) {
        SettingsSection {
            SliderPreference(
                title = "应用音量调节",
                value = musicSettings.volume,
                onValueChange = { v ->
                    appActions.library.setVolume(v)
                    appActions.playback.setVolume(v)
                },
                valueText = "${(musicSettings.volume * 100).toInt()}%",
                valueRange = 0f..1f,
                steps = 99,
            )
        }

        SettingsSection(title = "音频输出") {
            ArrowPreference(
                title = "均衡器",
                onClick = onOpenEqualizer,
            )
            SwitchPreference(
                title = "高精度输出",
                checked = musicSettings.highPrecisionOutput,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setHighPrecisionOutput(it)
                },
            )
            SwitchPreference(
                title = "K歌模式",
                checked = musicSettings.karaokeEnabled,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setKaraokeEnabled(it)
                },
            )
            AnimatedVisibility(
                visible = musicSettings.karaokeEnabled,
                modifier = Modifier.fillMaxWidth(),
                enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
            ) {
                SliderPreference(
                    title = "人声消除强度",
                    value = musicSettings.karaokeStrength,
                    onValueChange = { appActions.library.setKaraokeStrength(it) },
                    valueText = "${(musicSettings.karaokeStrength * 100).roundToInt()}%",
                    valueRange = 0f..1f,
                    steps = 0,
                )
            }
        }

        SettingsSection(title = "媒体控制器") {
            SwitchPreference(
                title = "实时歌词",
                summary = "将歌词实时广播到系统媒体控制器以及智能穿戴、车载蓝牙等设备上",
                checked = musicSettings.liveLyric,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setLiveLyric(it)
                    appActions.playback.refreshLiveLyric()
                },
            )
            SwitchPreference(
                title = "隐藏控制器图标",
                checked = musicSettings.hideControllerIcons,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setHideControllerIcons(it)
                },
            )
            OverlayDropdownMenu(
                title = "右侧图标",
                enabled = !musicSettings.hideControllerIcons,
                entry = remember(musicSettings.controllerRightIcon) {
                    DropdownEntry(
                        items = listOf(
                            DropdownItem(
                                text = "收藏",
                                selected = musicSettings.controllerRightIcon == MusicSettings.CONTROLLER_ICON_FAVORITE,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    appActions.library.setControllerRightIcon(MusicSettings.CONTROLLER_ICON_FAVORITE)
                                },
                            ),
                            DropdownItem(
                                text = "关闭应用",
                                selected = musicSettings.controllerRightIcon == MusicSettings.CONTROLLER_ICON_CLOSE,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    appActions.library.setControllerRightIcon(MusicSettings.CONTROLLER_ICON_CLOSE)
                                },
                            ),
                        ),
                    )
                },
                backdrop = dropdownBackdrop,
            )
        }

        SettingsSection(title = "播放行为") {
            val speedOptions = MusicSettings.PLAYBACK_SPEEDS
            SliderPreference(
                title = "倍速播放",
                value = speedOptions.indexOf(musicSettings.playbackSpeed)
                    .coerceAtLeast(0)
                    .toFloat(),
                onValueChange = { index ->
                    val target = speedOptions[index.toInt().coerceIn(speedOptions.indices)]
                    if (target != musicSettings.playbackSpeed) {
                        appActions.library.setPlaybackSpeed(target)
                        appActions.playback.setPlaybackSpeed(target)
                    }
                },
                valueText = MusicSettings.PLAYBACK_SPEED_LABELS[
                    speedOptions.indexOf(musicSettings.playbackSpeed).coerceAtLeast(0)
                ],
                valueRange = 0f..speedOptions.lastIndex.toFloat(),
                steps = (speedOptions.size - 2).coerceAtLeast(0),
                keyPoints = speedOptions.indices.map { it.toFloat() },
                showKeyPoints = true,
            )
            OverlayDropdownMenu(
                title = "播放音质",
                summary = "实际音质以音源为准",
                entry = qualityDropdownEntry(musicSettings, isDownload = false),
                backdrop = dropdownBackdrop,
            )
            SwitchPreference(
                title = "原生切换机制",
                summary = "歌曲播放超过3秒时，点击上一首将从头播放该歌曲，否则切换到上一首",
                checked = musicSettings.nativePreviousSwitch,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setNativePreviousSwitch(it)
                },
            )
            SwitchPreference(
                title = "启动应用时恢复播放",
                checked = musicSettings.autoResume,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setAutoResume(it)
                },
            )
            SwitchPreference(
                title = "播放或暂停时淡入淡出",
                checked = musicSettings.audioFade,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setAudioFade(it)
                },
            )
            SwitchPreference(
                title = "允许与其他应用一起播放",
                checked = musicSettings.allowPlayWithOthers,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    appActions.library.setAllowPlayWithOthers(it)
                    appActions.playback.applyAudioFocus()
                },
            )
        }
    }
}
