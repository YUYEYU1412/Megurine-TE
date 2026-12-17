package moe.megurine.music.ui.screens
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.ShizukuPermissionHelper
import moe.megurine.music.music.SuperIslandLyricBridge
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
fun LabSettingsScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val settings by MusicLibrary.settings.collectAsState()

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            MusicLibrary.setLiveLyricNotification(true)
        }
    }

    val dropdownBackdrop = backdrop

    DetailPage(
        title = "实验室",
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
                    SwitchPreference(
                        title = "实时通知歌词",
                        summary = "调用 Android 实时通知机制，在状态栏以实时通知/信息岛的方式显示歌词，此功能对 Android 16 及以上系统有效",
                        checked = settings.liveLyricNotification,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            if (!enabled) {
                                MusicLibrary.setLiveLyricNotification(false)
                                return@SwitchPreference
                            }
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                MusicLibrary.setLiveLyricNotification(true)
                            } else {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                    AnimatedVisibility(
                        visible = settings.liveLyricNotification,
                        modifier = Modifier.fillMaxWidth(),
                        enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                        exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
                    ) {
                        SwitchPreference(
                            title = "显示翻译",
                            checked = settings.liveLyricNotificationTranslation,
                            enabled = settings.showLyricsTranslation,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                MusicLibrary.setLiveLyricNotificationTranslation(it)
                            },
                        )
                    }
                }

                SettingsSection {
                    SwitchPreference(
                        title = "小米超级岛歌词",
                        summary = "通过 Shizuku 临时阻断小米服务框架，实现在小米设备上显示焦点歌词，在小米澎湃OS3及更高版本上可在状态栏实时预览歌词",
                        checked = settings.xiaomiSuperIslandEnabled,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            if (!enabled) {
                                MusicLibrary.setXiaomiSuperIslandEnabled(false)
                                return@SwitchPreference
                            }
                            scope.launch {
                                val granted = ShizukuPermissionHelper.ensurePermission()
                                MusicLibrary.setXiaomiSuperIslandEnabled(granted)
                            }
                        },
                    )
                    AnimatedVisibility(
                        visible = settings.xiaomiSuperIslandEnabled,
                        modifier = Modifier.fillMaxWidth(),
                        enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                        exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
                    ) {
                        Column {
                            OverlayDropdownMenu(
                                title = "歌词显示方式",
                                backdrop = dropdownBackdrop,
                                entry = remember(settings.xiaomiSuperIslandMode) {
                                    DropdownEntry(
                                        items = listOf(
                                            DropdownItem(
                                                text = "只显示原文",
                                                selected = settings.xiaomiSuperIslandMode == SuperIslandLyricBridge.MODE_SPLIT,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    MusicLibrary.setXiaomiSuperIslandMode(SuperIslandLyricBridge.MODE_SPLIT)
                                                },
                                            ),
                                            DropdownItem(
                                                text = "原文与翻译分列展示",
                                                selected = settings.xiaomiSuperIslandMode == SuperIslandLyricBridge.MODE_BILINGUAL,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    MusicLibrary.setXiaomiSuperIslandMode(SuperIslandLyricBridge.MODE_BILINGUAL)
                                                },
                                            ),
                                            DropdownItem(
                                                text = "原文与翻译滚动显示",
                                                selected = settings.xiaomiSuperIslandMode == SuperIslandLyricBridge.MODE_SCROLL,
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    MusicLibrary.setXiaomiSuperIslandMode(SuperIslandLyricBridge.MODE_SCROLL)
                                                },
                                            ),
                                        ),
                                    )
                                },
                            )
                            SwitchPreference(
                                title = "在超级岛显示封面",
                                checked = settings.xiaomiSuperIslandCover,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    MusicLibrary.setXiaomiSuperIslandCover(it)
                                },
                            )
                            SwitchPreference(
                                title = "歌词主题色",
                                summary = "根据专辑封面的颜色适配歌词颜色",
                                checked = settings.xiaomiSuperIslandThemeColor,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    MusicLibrary.setXiaomiSuperIslandThemeColor(it)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
