package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import android.app.Activity
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import moe.megurine.music.music.store.LocalIsWideScreen
import moe.megurine.music.music.lyrics.desktop.DesktopLyricService
import moe.megurine.music.music.lyrics.LyricoPlugins
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.components.ConfirmDialog
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.effects.miuix.cardGlass
import moe.megurine.music.ui.effects.miuix.cardGlassColors
import moe.megurine.music.ui.utils.ThemeModeDark
import moe.megurine.music.ui.utils.ThemeModeKey
import moe.megurine.music.ui.utils.ThemeModeLight
import moe.megurine.music.ui.utils.ThemeModeSystem
import moe.megurine.music.ui.utils.applyThemeAwareSystemBars
import moe.megurine.music.ui.utils.resolveDarkTheme
import moe.megurine.music.ui.utils.savedThemeMode
import moe.megurine.music.ui.utils.themePreferences
import top.yukonga.miuix.kmp.basic.BasicComponentColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.theme.AppColors

@Composable
fun PlayerSettingsScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val appActions = LocalAppActions.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val settings by appActions.library.settings.collectAsStateWithLifecycle()

    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val dropdownBackdrop = if (advancedMaterial) backdrop else null
    val cardShape = RoundedCornerShape(20.dp)

    val themePrefs = remember { context.themePreferences() }
    var themeMode by remember {
        mutableStateOf(themePrefs.savedThemeMode())
    }
    fun normalizeThemeColor(value: String?): String =
        if (value in setOf("default", "miku", "luka", "kagamine", "red")) value!! else "default"
    var themeColor by remember {
        mutableStateOf(normalizeThemeColor(themePrefs.getString("theme_color", "default")))
    }
    DisposableEffect(themePrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                ThemeModeKey -> themeMode = themePrefs.savedThemeMode()
                "theme_color" -> themeColor = normalizeThemeColor(themePrefs.getString("theme_color", "default"))
            }
        }
        themePrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { themePrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    fun pickTheme(mode: String) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        themeMode = mode
        themePrefs.edit().putString(ThemeModeKey, mode).apply()
        (context as? Activity)?.applyThemeAwareSystemBars()
    }
    fun pickThemeColor(color: String) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        themeColor = color
        themePrefs.edit().putString("theme_color", color).apply()
    }

    val systemDark = isSystemInDarkTheme()
    val effectiveDark = resolveDarkTheme(themeMode, systemDark)

    SettingsPage(
        title = "主题与个性化",
        onBack = onBack,
        backdrop = backdrop,
    ) {
                ThemeModeSelector(
                    darkSelected = effectiveDark,
                    onPick = { pickTheme(if (it) ThemeModeDark else ThemeModeLight) },
                )
                Card(
                    cornerRadius = 20.dp,
                    modifier = Modifier.fillMaxWidth().cardGlass(cardShape),
                    insideMargin = PaddingValues(0.dp),
                    colors = cardGlassColors(),
                ) {
                    SwitchPreference(
                        title = "跟随系统",
                        checked = themeMode == ThemeModeSystem,
                        onCheckedChange = { checked ->
                            pickTheme(if (checked) ThemeModeSystem else if (systemDark) ThemeModeDark else ThemeModeLight)
                        },
                    )
                }

                SettingsSection(title = "颜色与材质") {
                    OverlayDropdownMenu(
                        title = "主题颜色",

                        enabled = !settings.dynamicColor,
                        entry = remember(themeColor) {
                            DropdownEntry(
                                items = listOf(
                                    DropdownItem(
                                    text = "澎湃蓝",
                                    selected = themeColor == "default",
                                    onClick = { pickThemeColor("default") },
                                ),
                                DropdownItem(
                                    text = "初音绿",
                                    selected = themeColor == "miku",
                                    onClick = { pickThemeColor("miku") },
                                ),
                                DropdownItem(
                                    text = "巡音粉",
                                    selected = themeColor == "luka",
                                    onClick = { pickThemeColor("luka") },
                                ),
                                DropdownItem(
                                    text = "镜音橙",
                                    selected = themeColor == "kagamine",
                                    onClick = { pickThemeColor("kagamine") },
                                ),
                                DropdownItem(
                                    text = "重音红",
                                    selected = themeColor == "red",
                                    onClick = { pickThemeColor("red") },
                                ),
                                ),
                            )
                        },
                        backdrop = dropdownBackdrop,
                    )
                    SwitchPreference(
                        title = "动态取色",
                        summary = "根据来源调整应用配色",
                        checked = settings.dynamicColor,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setDynamicColor(it)
                        },
                    )
                    AnimatedVisibility(
                        visible = settings.dynamicColor,
                        modifier = Modifier.fillMaxWidth(),
                        enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                        exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
                    ) {
                        OverlayDropdownMenu(
                            title = "颜色来源",
                            entry = remember(settings.dynamicColorSource) {
                                DropdownEntry(
                                    items = MusicSettings.DYNAMIC_COLOR_SOURCES.mapIndexed { index, source ->
                                        DropdownItem(
                                            text = MusicSettings.DYNAMIC_COLOR_SOURCE_LABELS[index],
                                            selected = settings.dynamicColorSource == source,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                appActions.library.setDynamicColorSource(source)
                                            },
                                        )
                                    },
                                )
                            },
                            backdrop = dropdownBackdrop,
                        )
                    }
                    SwitchPreference(
                        title = "高级材质",
                        summary = "开启后会同时启用歌词模糊",
                        checked = settings.advancedMaterial,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setAdvancedMaterial(it)
                        },
                    )
                }

                SettingsSection(title = "主界面") {
                    SwitchPreference(
                        title = "歌曲列表隐藏时长数据",
                        checked = settings.hideSongDuration,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setHideSongDuration(it)
                        },
                    )
                    SwitchPreference(
                        title = "预测性返回手势",
                        checked = settings.predictiveBack,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setPredictiveBack(it)
                        },
                    )
                }

                SettingsSection(title = "播放界面") {
                    PlayInterfaceThemeRows(
                        settings = settings,
                        dropdownBackdrop = dropdownBackdrop,
                    )
                }

    }
}

@Composable
private fun ThemeModeSelector(
    darkSelected: Boolean,
    onPick: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ThemeModePreview(
                dark = false,
                isSelected = !darkSelected,
                onClick = { onPick(false) },
                modifier = Modifier.weight(1f),
            )
            ThemeModePreview(
                dark = true,
                isSelected = darkSelected,
                onClick = { onPick(true) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ThemeModePreview(
    dark: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = AppColors.Transparent),
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(
                    width = 3.dp,
                    color = if (isSelected) MiuixTheme.colorScheme.primary else AppColors.Transparent,
                    cornerRadius = 26.dp,
                )
                .padding(6.dp),
        ) {
            ThemeModeIllustration(dark = dark)
        }
        Text(
            text = if (dark) "深色模式" else "浅色模式",
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (isSelected) MiuixTheme.colorScheme.primary
            else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeModeIllustration(
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val primary = MiuixTheme.colorScheme.primary

    val wide = LocalIsWideScreen.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(if (wide) 2f else 1f)
            .squircleClip(20.dp),
    ) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(primary, lerp(primary, AppColors.White, 0.45f)),
            ),
        )
        val illustrationWidth = size.width * if (wide) 0.7f else 1f
        val start = (size.width - illustrationWidth) / 2f
        val unitX = illustrationWidth / 680f
        val unitY = size.height / 680f
        val cornerUnit = minOf(unitX, unitY)
        val panelColor = if (dark) AppColors.Black.copy(alpha = 0.2f) else AppColors.White.copy(alpha = 0.2f)
        val lineColor = if (dark) AppColors.White.copy(alpha = 0.35f)
        else lerp(primary, AppColors.Black, 0.48f).copy(alpha = 0.6f)
        for (top in listOf(148f, 356f)) {
            drawRoundRect(
                color = panelColor,
                topLeft = Offset(start + 48f * unitX, top * unitY),
                size = Size(584f * unitX, 176f * unitY),
                cornerRadius = CornerRadius(44f * cornerUnit),
            )
            for ((offset, width) in listOf(52f to 460f, 100f to 312f)) {
                drawRoundRect(
                    color = lineColor,
                    topLeft = Offset(start + 112f * unitX, (top + offset) * unitY),
                    size = Size(width * unitX, 24f * unitY),
                    cornerRadius = CornerRadius(12f * cornerUnit),
                )
            }
        }
    }
}

@Composable
fun LyricsSettingsScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    onOpenDesktopLyricSettings: () -> Unit,
) {
    val appActions3 = LocalAppActions.current
    val context = LocalContext.current
    val settings by appActions3.library.settings.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val dropdownBackdrop = if (advancedMaterial) backdrop else null
    val scope = rememberCoroutineScope()
    val lyricPlugins by LyricoPlugins.state.collectAsStateWithLifecycle()
    var showRemoveLyricPlugins by remember { mutableStateOf(false) }
    val pluginSummary = when {
        lyricPlugins.busy -> "正在获取插件..."
        lyricPlugins.failed -> "下载插件失败，请稍后重试"
        lyricPlugins.installed -> {
            val version = lyricPlugins.versionName.trim().trimStart('v', 'V')
            val date = lyricDateText(lyricPlugins.updatedAt)
            when {
                version.isBlank() -> "更新于 $date"
                date.isBlank() -> "版本号 v$version"
                else -> "版本号 v$version | 更新于 $date"
            }
        }
        else -> "点击从云端下载插件"
    }
    SettingsPage(
        title = "歌词设置",
        onBack = onBack,
        backdrop = backdrop,
        topPadding = 0.dp,
    ) {
                SettingsSection(title = "界面显示") {
                    OverlayDropdownMenu(
                        title = "标题位置",
                        entry = remember(settings.titleCentered) {
                            DropdownEntry(
                                items = listOf(
                                    DropdownItem(
                                        text = "居中",
                                        selected = settings.titleCentered,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            appActions3.library.setTitleCentered(true)
                                        },
                                    ),
                                    DropdownItem(
                                        text = "左对齐",
                                        selected = !settings.titleCentered,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            appActions3.library.setTitleCentered(false)
                                        },
                                    ),
                                ),
                            )
                        },
                        backdrop = dropdownBackdrop,
                    )
                    LyricsPositionRows(backdrop = dropdownBackdrop)
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    LyricsFontRows(dropEmptyTitle = "删除空白行")
                    SwitchPreference(
                        title = "播放栏歌词",
                        checked = settings.playBarLyrics,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions3.library.setPlayBarLyrics(it)
                        },
                    )
                    AnimatedVisibility(
                        visible = settings.playBarLyrics,
                        modifier = Modifier.fillMaxWidth(),
                        enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
                        exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
                    ) {
                        SwitchPreference(
                            title = "播放栏显示歌词翻译",
                            checked = settings.playBarLyricsTranslation,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                appActions3.library.setPlayBarLyricsTranslation(it)
                            },
                        )
                    }
                }
                SettingsSection(title = "桌面歌词") {
                    ArrowPreference(
                        title = "桌面歌词",
                        summary = if (DesktopLyricService.canDrawOverlays(context)) {
                            "跨应用悬浮显示歌词，支持自定义外观与交互"
                        } else {
                            "点击进入并授予悬浮窗权限"
                        },
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onOpenDesktopLyricSettings()
                        },
                    )
                }
                SettingsSection(title = "歌词翻译") {
                    LyricsTranslationRows(
                        translationTitle = "启用歌词翻译",
                    )
                    LyricRomanRows(backdrop = dropdownBackdrop)
                }
                SettingsSection(title = "歌词优化") {
                    ArrowPreference(
                        title = "从 Lyrico 获取歌词插件",
                        summary = pluginSummary,
                        enabled = !lyricPlugins.busy,
                        onClick = {
                            if (lyricPlugins.busy) return@ArrowPreference
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            scope.launch { LyricoPlugins.downloadAll() }
                        },
                    )
                    ArrowPreference(
                        title = "移除歌词插件",
                        titleColor = lyricErrorTitleColors(),
                        enabled = lyricPlugins.installed,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            showRemoveLyricPlugins = true
                        },
                    )
                }
    }

    ConfirmDialog(
        show = showRemoveLyricPlugins,
        title = "移除歌词插件",
        summary = "确定移除下载的 Lyrico 歌词插件吗？移除后将无法使用歌词优化",
        confirmText = "移除",
        onConfirm = {
            showRemoveLyricPlugins = false
            LyricoPlugins.clear()
        },
        onDismiss = { showRemoveLyricPlugins = false },
        backdrop = backdrop,
    )
}

private fun lyricDateText(millis: Long): String {
    if (millis <= 0L) return ""
    return SimpleDateFormat("yyyy.MM.dd", Locale.CHINA).format(Date(millis))
}

@Composable
private fun lyricErrorTitleColors() = BasicComponentColors(
    color = MiuixTheme.colorScheme.error,
    disabledColor = MiuixTheme.colorScheme.error.copy(alpha = 0.5f),
)

@Composable
private fun PlayInterfaceThemeRows(
    settings: MusicSettings,
    dropdownBackdrop: LayerBackdrop?,
) {
    val appActions4 = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    OverlayDropdownMenu(
        title = "背景风格",
        entry = remember(settings.playerBackground) {
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "封面模糊",
                        selected = settings.playerBackground == "blur",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions4.library.setPlayerBackground("blur")
                        },
                    ),
                    DropdownItem(
                        text = "动态流光",
                        selected = settings.playerBackground == "flow",
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions4.library.setPlayerBackground("flow")
                        },
                    ),
                ),
            )
        },
        backdrop = dropdownBackdrop,
    )
    AnimatedVisibility(
        visible = settings.playerBackground == "flow",
        modifier = Modifier.fillMaxWidth(),
        enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
    ) {
        OverlayDropdownMenu(
            title = "流光样式",
            entry = remember(settings.flowStyle) {
                DropdownEntry(
                    items = listOf(
                        DropdownItem(
                            text = "跟随应用设置",
                            selected = settings.flowStyle == "system",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                appActions4.library.setFlowStyle("system")
                            },
                        ),
                        DropdownItem(
                            text = "深色流光",
                            selected = settings.flowStyle == "dark",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                appActions4.library.setFlowStyle("dark")
                            },
                        ),
                        DropdownItem(
                            text = "浅色流光",
                            selected = settings.flowStyle == "light",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                appActions4.library.setFlowStyle("light")
                            },
                        ),
                    ),
                )
            },
            backdrop = dropdownBackdrop,
        )
    }
    OverlayDropdownMenu(
        title = "封面形状",
        entry = remember(settings.coverCircular, settings.immersiveCover) {
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "矩形",
                        selected = !settings.coverCircular && !settings.immersiveCover,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions4.library.setCoverCircular(false)
                            appActions4.library.setImmersiveCover(false)
                        },
                    ),
                    DropdownItem(
                        text = "圆形",
                        selected = settings.coverCircular && !settings.immersiveCover,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions4.library.setCoverCircular(true)
                            appActions4.library.setImmersiveCover(false)
                        },
                    ),
                    DropdownItem(
                        text = "沉浸",
                        selected = settings.immersiveCover,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions4.library.setCoverCircular(false)
                            appActions4.library.setImmersiveCover(true)
                        },
                    ),
                ),
            )
        },
        backdrop = dropdownBackdrop,
    )
    AnimatedVisibility(
        visible = settings.coverCircular && !settings.immersiveCover,
        modifier = Modifier.fillMaxWidth(),
        enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
    ) {
        SwitchPreference(
            title = "封面旋转",
            checked = settings.coverRotate,
            enabled = !settings.immersiveCover,
            onCheckedChange = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                appActions4.library.setCoverRotate(it)
            },
        )
    }
}
