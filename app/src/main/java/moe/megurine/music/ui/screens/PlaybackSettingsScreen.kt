package moe.megurine.music.ui.screens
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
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
    val haptic = LocalHapticFeedback.current
    val musicSettings by MusicLibrary.settings.collectAsState()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val dropdownBackdrop = if (advancedMaterial) backdrop else null

    DetailPage(
        title = "播放与音频",
        onBack = onBack,
        backdrop = backdrop,
        header = {},
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsSection {
                    SliderPreference(
                        title = "应用音量调节",
                        value = musicSettings.volume,
                        onValueChange = { v ->
                            MusicLibrary.setVolume(v)
                            PlaybackController.setVolume(v)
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
                            MusicLibrary.setHighPrecisionOutput(it)
                        },
                    )
                    SwitchPreference(
                        title = "K歌模式",
                        checked = musicSettings.karaokeEnabled,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setKaraokeEnabled(it)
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
                            onValueChange = { MusicLibrary.setKaraokeStrength(it) },
                            valueText = "${(musicSettings.karaokeStrength * 100).roundToInt()}%",
                            valueRange = 0f..1f,
                            steps = 0,
                        )
                    }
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
                                MusicLibrary.setPlaybackSpeed(target)
                                PlaybackController.setPlaybackSpeed(target)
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
                            MusicLibrary.setNativePreviousSwitch(it)
                        },
                    )
                    SwitchPreference(
                        title = "启动应用时恢复播放",
                        checked = musicSettings.autoResume,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setAutoResume(it)
                        },
                    )
                    SwitchPreference(
                        title = "启停播放时淡入淡出",
                        checked = musicSettings.audioFade,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setAudioFade(it)
                        },
                    )
                    SwitchPreference(
                        title = "允许与其他应用一起播放",
                        checked = musicSettings.allowPlayWithOthers,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setAllowPlayWithOthers(it)
                            PlaybackController.applyAudioFocus()
                        },
                    )
                }
            }
        }
    }
}
