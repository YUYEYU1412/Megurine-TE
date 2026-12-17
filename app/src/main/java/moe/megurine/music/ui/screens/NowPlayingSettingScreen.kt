package moe.megurine.music.ui.screens
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.abs
import kotlin.math.roundToInt
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.ui.basic.OverlayDropdownMenu
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Composable
internal fun TitlePositionRow(backdrop: LayerBackdrop?) {
    val haptic = LocalHapticFeedback.current
    val settings by MusicLibrary.settings.collectAsState()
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
                            MusicLibrary.setTitleCentered(true)
                        },
                    ),
                    DropdownItem(
                        text = "左对齐",
                        selected = !settings.titleCentered,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setTitleCentered(false)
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
    val haptic = LocalHapticFeedback.current
    val settings by MusicLibrary.settings.collectAsState()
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
                            MusicLibrary.setLyricCentered(true)
                        },
                    ),
                    DropdownItem(
                        text = "左对齐",
                        selected = !settings.lyricCentered,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setLyricCentered(false)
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
    val settings by MusicLibrary.settings.collectAsState()

    SliderPreference(
        value = settings.lyricFontSize,
        onValueChange = { MusicLibrary.setLyricFontSize(it) },
        title = "歌词字体大小",
        valueText = "${settings.lyricFontSize.toInt()}sp",
        valueRange = 14f..36f,
        steps = 21,
    )
    SliderPreference(
        value = settings.lyricFontWeight.toFloat(),
        onValueChange = { raw ->
            val snapped = (raw / 100f).roundToInt() * 100
            MusicLibrary.setLyricFontWeight(snapped.coerceIn(300, 900))
        },
        title = "歌词字重",
        valueText = LyricWeights
            .minByOrNull { abs(it.first - settings.lyricFontWeight) }?.second,
        valueRange = 300f..900f,
        steps = LyricWeights.size - 2,
        showKeyPoints = true,
    )
    SwitchPreference(
        title = dropEmptyTitle,
        checked = settings.dropEmptyLyricLines,
        onCheckedChange = { MusicLibrary.setDropEmptyLyricLines(it) },
    )
}

@Composable
internal fun LyricsTranslationRows(
    translationTitle: String = "歌词翻译",
    includeRomanMode: Boolean = false,
    backdrop: LayerBackdrop? = null,
) {
    val haptic = LocalHapticFeedback.current
    val settings by MusicLibrary.settings.collectAsState()
    val advancedMaterial = LocalAdvancedMaterialEnabled.current

    SwitchPreference(
        title = translationTitle,
        checked = settings.showLyricsTranslation,
        onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            MusicLibrary.setShowLyricsTranslation(it)
        },
    )
    SwitchPreference(
        title = "显示罗马音和粤语拼音",
        checked = settings.showLyricRoman,
        enabled = settings.showLyricsTranslation,
        onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            MusicLibrary.setShowLyricRoman(it)
        },
    )
    AnimatedVisibility(
        visible = includeRomanMode && settings.showLyricsTranslation && settings.showLyricRoman,
        modifier = Modifier.fillMaxWidth(),
        enter = fadeIn(tween(200)) + expandVertically(tween(240), expandFrom = Alignment.Top),
        exit = fadeOut(tween(140)) + shrinkVertically(tween(200), shrinkTowards = Alignment.Top),
    ) {
        OverlayDropdownMenu(
            title = "音译显示方式",
            entry = remember(settings.lyricRomanMode) {
                DropdownEntry(
                    items = listOf(
                        DropdownItem(
                            text = "替代翻译行",
                            selected = settings.lyricRomanMode != "parallel",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                MusicLibrary.setLyricRomanMode("replace")
                            },
                        ),
                        DropdownItem(
                            text = "并行显示",
                            selected = settings.lyricRomanMode == "parallel",
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                MusicLibrary.setLyricRomanMode("parallel")
                            },
                        ),
                    ),
                )
            },
            backdrop = if (advancedMaterial) backdrop else null,
        )
    }
}

private val LyricWeights = listOf(
    300 to "细",
    400 to "常规",
    500 to "中等",
    600 to "半粗",
    700 to "粗",
    800 to "特粗",
    900 to "极粗",
)
