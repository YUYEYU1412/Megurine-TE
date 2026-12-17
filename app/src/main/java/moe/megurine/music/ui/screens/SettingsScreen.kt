package moe.megurine.music.ui.screens
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.music.AudioQuality
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.effects.miuix.rememberPopupBackdrop
import moe.megurine.music.ui.theme.rememberDynamicColorEnabled
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AfterSalesPolicy
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.BackupData
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.MyDevice
import top.yukonga.miuix.kmp.icon.symbol.PhoneIcon
import top.yukonga.miuix.kmp.icon.symbol.Rocket
import top.yukonga.miuix.kmp.icon.symbol.SoundVibration
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.icon.symbol.SystemPersonalization
import top.yukonga.miuix.kmp.icon.symbol.SystemUpdate
import top.yukonga.miuix.kmp.icon.symbol.Wallpaper
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    scrollBehavior: ScrollBehavior? = null,
    onOpenWallpaper: () -> Unit = {},
    onOpenPlayerSettings: () -> Unit = {},
    onOpenPlayInterfaceSettings: () -> Unit = {},
    onOpenLyricsSettings: () -> Unit = {},
    onOpenPlaybackSettings: () -> Unit = {},
    onOpenSourceSettings: () -> Unit = {},
    onOpenDownloadSettings: () -> Unit = {},
    onOpenDataSettings: () -> Unit = {},
    onOpenLabSettings: () -> Unit = {},
    onOpenScanMusic: () -> Unit = {},
    onOpenCloudServerSettings: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenCheckUpdate: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val musicSettings by MusicLibrary.settings.collectAsState()

    val dropdownBackdrop = rememberPopupBackdrop().takeIf { LocalAdvancedMaterialEnabled.current }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .overScrollVertical()
            .scrollEndHaptic(hapticFeedbackType = HapticFeedbackType.TextHandleMove)
            .then(
                scrollBehavior?.let { Modifier.nestedScroll(it.nestedScrollConnection) } ?: Modifier
            ),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = topInset,
            bottom = secondaryBottomInset()
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SettingsSection {
                ArrowPreference(
                    title = "播放与音频",
                    startAction = { SettingsBadge(SettingsBadgeBlue, MiuixIcons.Symbol.SoundVibration) },
                    onClick = onOpenPlaybackSettings,
                )
                ArrowPreference(
                    title = "在线音源",
                    startAction = { SettingsBadge(SettingsBadgeRed, MiuixIcons.Symbol.SoundWave) },
                    onClick = onOpenSourceSettings,
                )
            }
        }
        item {
            SettingsSection {
                val homeTab = MusicLibrary.defaultHomeTab.collectAsState().value
                OverlayDropdownMenu(
                    title = "默认主页",
                    entry = remember(homeTab) {
                        DropdownEntry(
                            items = listOf(
                                DropdownItem(
                                    text = "首页",
                                    selected = homeTab == 0,
                                    onClick = { MusicLibrary.setDefaultHomeTab(0) },
                                ),
                                DropdownItem(
                                    text = "榜单",
                                    selected = homeTab == 1,
                                    onClick = { MusicLibrary.setDefaultHomeTab(1) },
                                ),
                                DropdownItem(
                                    text = "曲库",
                                    selected = homeTab == 2,
                                    onClick = { MusicLibrary.setDefaultHomeTab(2) },
                                ),
                            ),
                        )
                    },
                    backdrop = dropdownBackdrop,
                    startAction = { SettingsBadge(SettingsBadgeYellow, MiuixIcons.Symbol.HomeScreen) },
                )
                ArrowPreference(
                    title = "更换壁纸",
                    startAction = { SettingsBadge(SettingsBadgePink, MiuixIcons.Symbol.Wallpaper) },
                    onClick = onOpenWallpaper,
                )
                ArrowPreference(
                    title = "主题风格",
                    startAction = { InterfaceSettingsBadge() },
                    onClick = onOpenPlayerSettings,
                )
                ArrowPreference(
                    title = "界面交互",
                    startAction = { SettingsBadge(SettingsBadgeGreen, MiuixIcons.Symbol.PhoneIcon) },
                    onClick = onOpenPlayInterfaceSettings,
                )
                ArrowPreference(
                    title = "歌词设置",
                    startAction = { SettingsBadge(SettingsBadgeRed, MiuixIcons.Symbol.AfterSalesPolicy) },
                    onClick = onOpenLyricsSettings,
                )
            }
        }
        item {
            SettingsSection {
                ArrowPreference(
                    title = "下载设置",
                    startAction = { SettingsBadge(SettingsBadgeGreen, MiuixIcons.Symbol.ArrowDown) },
                    onClick = onOpenDownloadSettings,
                )
                ArrowPreference(
                    title = "本地曲库",
                    startAction = { SettingsBadge(SettingsBadgeOrange, MiuixIcons.Symbol.FolderFill) },
                    onClick = onOpenScanMusic,
                )
                ArrowPreference(
                    title = "云端服务器",
                    startAction = { SettingsBadge(SettingsBadgeYellow, MiuixIcons.Symbol.CloudFill) },
                    onClick = onOpenCloudServerSettings,
                )
                ArrowPreference(
                    title = "数据管理",
                    startAction = { SettingsBadge(SettingsBadgeBlue, MiuixIcons.Symbol.BackupData) },
                    onClick = onOpenDataSettings,
                )
            }
        }
        item {
            SettingsSection {
                ArrowPreference(
                    title = "实验室",
                    startAction = { SettingsBadge(SettingsBadgeOrange, MiuixIcons.Symbol.Rocket) },
                    onClick = onOpenLabSettings,
                )
            }
        }
        item {
            SettingsSection {
                ArrowPreference(
                    title = "关于应用",
                    startAction = { SettingsBadge(SettingsBadgeGray, MiuixIcons.Symbol.MyDevice) },
                    onClick = onOpenAbout,
                )
                ArrowPreference(
                    title = "检查更新",
                    startAction = { SettingsBadge(SettingsBadgePurple, MiuixIcons.Symbol.SystemUpdate) },
                    onClick = onOpenCheckUpdate,
                )
            }
        }
    }
}

@Composable
private fun SettingsBadge(badgeColor: Color, symbol: VariableSymbol) {
    val icon = remember(symbol) { symbol.toImageVector() }
    val dynamicColor = rememberDynamicColorEnabled()

    val fill = if (dynamicColor) MiuixTheme.colorScheme.primary else badgeColor
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(SettingsBadgeSize)
                .clip(RoundedCornerShape(SettingsBadgeCorner))
                .background(fill),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberVectorPainter(icon),
                contentDescription = null,
                modifier = Modifier.size(SettingsBadgeGlyphSize),
                colorFilter = ColorFilter.tint(SettingsBadgeGlyphColor),
            )
        }
        Spacer(Modifier.width(SettingsBadgeTextGap - 8.dp))
    }
}

@Composable
private fun InterfaceSettingsBadge() {
    SettingsBadge(SettingsBadgePurple, MiuixIcons.Symbol.SystemPersonalization)
}

private val SettingsBadgeSize = 28.dp
private val SettingsBadgeCorner = 7.5.dp
private val SettingsBadgeGlyphSize = 22.4.dp
private val SettingsBadgeBlue = Color(0xFF4980F7)
private val SettingsBadgeRed = Color(0xFFE74B3C)
private val SettingsBadgeGreen = Color(0xFF61CB51)
private val SettingsBadgeYellow = Color(0xFFF5BF45)
private val SettingsBadgeOrange = Color(0xFFED722E)
private val SettingsBadgeGray = Color(0xFF8F9CAD)
private val SettingsBadgePurple = Color(0xFF7468F0)
private val SettingsBadgePink = Color(0xFFED678A)
private val SettingsBadgeGlyphColor = Color.White
private val SettingsBadgeTextGap = 16.dp

@Composable
internal fun SettingsSection(
    title: String? = null,
    footnote: String? = null,
    titleTrailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (title != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallTitle(
                    text = title,
                    modifier = Modifier
                        .weight(1f)
                        .offset(x = (-12).dp),
                )
                titleTrailing?.invoke()
            }
        }
        Card(
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth().cardGlass(RoundedCornerShape(20.dp)),
            insideMargin = PaddingValues(0.dp),
            colors = cardGlassColors(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
        if (footnote != null) {
            Text(
                text = footnote,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
internal fun qualityDropdownEntry(
    musicSettings: MusicSettings,
    isDownload: Boolean,
): DropdownEntry {
    val haptic = LocalHapticFeedback.current
    val selected = if (isDownload) musicSettings.downloadQuality else musicSettings.quality
    return remember(selected, isDownload) {
        DropdownEntry(
            items = AudioQuality.entries.map { quality ->
                DropdownItem(
                    text = quality.label,
                    summary = quality.bitrateText,
                    selected = selected == quality,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        if (isDownload) {
                            MusicLibrary.setDownloadQuality(quality)
                        } else {
                            MusicLibrary.setQuality(quality)
                            PlaybackController.reloadCurrent()
                        }
                    }
                )
            }
        )
    }
}
