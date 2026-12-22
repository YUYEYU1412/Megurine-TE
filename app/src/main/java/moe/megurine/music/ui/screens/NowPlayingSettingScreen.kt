package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.roundToInt
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
internal fun TitlePositionRow(backdrop: LayerBackdrop?) {
    val appActions = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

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
                            appActions.library.setTitleCentered(true)
                        },
                    ),
                    DropdownItem(
                        text = "左对齐",
                        selected = !settings.titleCentered,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setTitleCentered(false)
                        },
                    ),
                ),
            )
        },
        backdrop = backdrop?.takeIf { advancedMaterial },
    )
}

@Composable
internal fun LyricsPositionRows(backdrop: LayerBackdrop?) {
    val appActions2 = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    val settings by appActions2.library.settings.collectAsStateWithLifecycle()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    OverlayDropdownMenu(
        title = "歌词位置",
        entry = remember(settings.lyricCentered) {
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "居中",
                        selected = settings.lyricCentered,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions2.library.setLyricCentered(true)
                        },
                    ),
                    DropdownItem(
                        text = "左对齐",
                        selected = !settings.lyricCentered,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions2.library.setLyricCentered(false)
                        },
                    ),
                ),
            )
        },
        backdrop = backdrop?.takeIf { advancedMaterial },
    )
}

@Composable
internal fun LyricsFontRows(dropEmptyTitle: String = "删除歌词中的空白行") {
    val appActions3 = LocalAppActions.current
    val settings by appActions3.library.settings.collectAsStateWithLifecycle()

    SliderPreference(
        value = settings.lyricFontSize,
        onValueChange = { appActions3.library.setLyricFontSize(it) },
        title = "歌词字体大小",
        valueText = "${settings.lyricFontSize.toInt()}sp",
        valueRange = 14f..36f,
        steps = 21,
    )
    SliderPreference(
        value = settings.lyricFontWeight.toFloat(),
        onValueChange = { raw ->
            appActions3.library.setLyricFontWeight(raw.roundToInt())
        },
        title = "歌词字重",
        valueText = "${settings.lyricFontWeight}",
        valueRange = MusicSettings.LYRIC_FONT_WEIGHT_MIN.toFloat()..
            MusicSettings.LYRIC_FONT_WEIGHT_MAX.toFloat(),
        steps = (MusicSettings.LYRIC_FONT_WEIGHT_MAX - MusicSettings.LYRIC_FONT_WEIGHT_MIN) /
            MusicSettings.LYRIC_FONT_WEIGHT_STEP - 1,
        showKeyPoints = true,
    )
    SwitchPreference(
        title = dropEmptyTitle,
        checked = settings.dropEmptyLyricLines,
        onCheckedChange = { appActions3.library.setDropEmptyLyricLines(it) },
    )
}

@Composable
internal fun LyricsTranslationRows(
    translationTitle: String = "歌词翻译",
) {
    val appActions4 = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    val settings by appActions4.library.settings.collectAsStateWithLifecycle()

    SwitchPreference(
        title = translationTitle,
        checked = settings.showLyricsTranslation,
        onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            appActions4.library.setShowLyricsTranslation(it)
        },
    )
}

/**
 * 日语歌词罗马音（椒盐式三态下拉）：自动 / 开 / 关。
 * 数据层按 settings.lyricRomanMode 透传给 buildLyrics(romanMode = ...)：
 * 「自动」= 整首歌词含假名才生成，因此 UI 侧不再需要独立的「显示音译」开关与「音译显示方式」下拉。
 * 日语歌用 Kuromoji 自动生成逐词罗马音；粤语/其他语种走歌词源自带的 roman 轨。
 */
@Composable
internal fun LyricRomanRows(backdrop: LayerBackdrop? = null) {
    val appActions4 = LocalAppActions.current
    val haptic = LocalHapticFeedback.current
    val settings by appActions4.library.settings.collectAsStateWithLifecycle()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    OverlayDropdownMenu(
        title = "日语歌词罗马音",
        entry = remember(settings.lyricRomanMode) {
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "自动",
                        selected = settings.lyricRomanMode == MusicSettings.LYRIC_ROMAN_MODE_AUTO,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions4.library.setLyricRomanMode(MusicSettings.LYRIC_ROMAN_MODE_AUTO)
                        },
                    ),
                    DropdownItem(
                        text = "开",
                        selected = settings.lyricRomanMode == MusicSettings.LYRIC_ROMAN_MODE_ON,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions4.library.setLyricRomanMode(MusicSettings.LYRIC_ROMAN_MODE_ON)
                        },
                    ),
                    DropdownItem(
                        text = "关",
                        selected = settings.lyricRomanMode == MusicSettings.LYRIC_ROMAN_MODE_OFF,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions4.library.setLyricRomanMode(MusicSettings.LYRIC_ROMAN_MODE_OFF)
                        },
                    ),
                ),
            )
        },
        backdrop = backdrop?.takeIf { advancedMaterial },
    )
}
