package moe.megurine.music.ui.screens
import moe.megurine.music.ui.actions.LocalAppActions
import moe.megurine.music.ui.components.PillTabFlow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import moe.megurine.music.music.playback.EqualizerFrequencies
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.ui.components.AutoEqPresetSheet
import moe.megurine.music.ui.components.EqualizerPickerSheet
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalSlider
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.theme.AppColors

private const val BandsPerPage = 8
private val BandSliderHeight = 224.dp
private val BandRailWidth = 18.dp

private val DisabledAlpha = 0.35f

@Composable
fun EqualizerScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val appActions = LocalAppActions.current
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val resetInteraction = remember { MutableInteractionSource() }
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    var pickerVisible by remember { mutableStateOf(false) }
    var autoEqSheetVisible by remember { mutableStateOf(false) }
    val equalizerInteractive = !settings.advancedEffectsEnabled
    val eqPageCount = (EqualizerFrequencies.size + BandsPerPage - 1) / BandsPerPage
    val eqPagerState = rememberPagerState(pageCount = { eqPageCount })

    SettingsPage(
        title = "均衡器",
        onBack = onBack,
        backdrop = backdrop,
        topPadding = 0.dp,
    ) {
                SettingsSection(
                    title = "均衡器调节",
                    footnote = "共 ${MusicSettings.EQUALIZER_BAND_COUNT} 段，左右翻页调节全部频段",
                    titleTrailing = {
                        Text(
                            text = "重置",
                            style = MiuixTheme.textStyles.subtitle,
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(
                                    enabled = equalizerInteractive,
                                    interactionSource = resetInteraction,
                                    indication = null,
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    appActions.library.resetEqualizer()
                                }
                                .padding(start = 12.dp, top = 6.dp, end = 16.dp, bottom = 6.dp),
                        )
                    },
                ) {
                    GlassScrollableTabRow(
                        tabs = MusicSettings.EQUALIZER_PRESET_TABS,
                        selectedIndex = settings.equalizerPreset,
                        onSelect = { index ->
                            if (equalizerInteractive && index != settings.equalizerPreset) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                appActions.library.selectEqualizerPreset(index)
                            }
                        },
                        backdrop = if (advancedMaterial) backdrop else null,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .alpha(if (equalizerInteractive) 1f else DisabledAlpha),
                        colors = GlassTabRowDefaults.primaryColors(),
                    )
                    HorizontalPager(
                        state = eqPagerState,
                        modifier = Modifier.fillMaxWidth(),
                        beyondViewportPageCount = 1,
                    ) { page ->
                        val from = page * BandsPerPage
                        val to = minOf(from + BandsPerPage, EqualizerFrequencies.size)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            for (band in from until to) {
                                val frequency = EqualizerFrequencies[band]
                                val gain = settings.equalizerGains.getOrElse(band) { 0f }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    EqualizerBandSlider(
                                        gain = gain,
                                        enabled = equalizerInteractive,
                                        onGainChange = { appActions.library.setEqualizerGain(band, it) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(BandSliderHeight)
                                            .alpha(if (equalizerInteractive) 1f else DisabledAlpha),
                                    )
                                    Text(
                                        text = equalizerFrequencyLabel(frequency),
                                        modifier = Modifier.padding(top = 4.dp),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        textAlign = TextAlign.Center,
                                        style = MiuixTheme.textStyles.footnote2,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = gainLabel(gain),
                                        modifier = Modifier.padding(top = 4.dp),
                                        color = MiuixTheme.colorScheme.primary,
                                        textAlign = TextAlign.Center,
                                        style = MiuixTheme.textStyles.footnote2,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                    EqualizerPageDots(
                        pagerState = eqPagerState,
                        pageCount = eqPageCount,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                SettingsSection(title = "AutoEQ 耳机补偿") {
                    ArrowPreference(
                        title = "选择耳机型号",
                        summary = settings.autoEqProfileName.ifBlank {
                            "基于 AutoEq 开源数据的 ${MusicSettings.EQUALIZER_BAND_COUNT} 段频响补偿曲线"
                        },
                        enabled = equalizerInteractive,
                        onClick = { autoEqSheetVisible = true },
                    )
                    if (settings.autoEqProfileName.isNotBlank()) {
                        ArrowPreference(
                            title = "清除补偿并重置均衡器",
                            enabled = equalizerInteractive,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                appActions.library.resetEqualizer()
                            },
                        )
                    }
                }
                SettingsSection(title = "高级音效") {
                    SwitchPreference(
                        title = "启用高级音效",
                        checked = settings.advancedEffectsEnabled,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            appActions.library.setAdvancedEffectsEnabled(it)
                        },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (settings.advancedEffectsEnabled) 1f else DisabledAlpha),
                    ) {
                        PillTabFlow(
                            titles = MusicSettings.ADVANCED_EFFECT_TITLES,
                            isSelected = { index -> settings.advancedEffect == index },
                            enabled = settings.advancedEffectsEnabled,
                            onSelect = { index ->
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                appActions.library.setAdvancedEffect(index)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
                        )
                    }
                }
                SettingsSection {
                    ArrowPreference(
                        title = "外部均衡器",
                        onClick = { pickerVisible = true },
                    )
                }
    }

    EqualizerPickerSheet(
        visible = pickerVisible,
        onDismiss = { pickerVisible = false },
    )

    AutoEqPresetSheet(
        visible = autoEqSheetVisible,
        currentProfile = settings.autoEqProfileName,
        onDismiss = { autoEqSheetVisible = false },
        onSelect = { profile ->
            appActions.library.applyAutoEqProfile(profile.name, profile.gains)
            autoEqSheetVisible = false
        },
    )
}

/** MIUIX 风格分页指示点：跟随翻页进度平滑伸缩的高亮胶囊。 */
@Composable
private fun EqualizerPageDots(
    pagerState: PagerState,
    pageCount: Int,
    modifier: Modifier = Modifier,
) {
    if (pageCount <= 1) return
    val scope = rememberCoroutineScope()
    val colors = MiuixTheme.colorScheme
    val dotSize = 7.dp
    val activeWidth = 20.dp
    val gap = 8.dp
    val totalWidth = dotSize * pageCount + gap * (pageCount - 1) + (activeWidth - dotSize)
    val progress = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, (pageCount - 1).toFloat())
    Box(
        modifier = modifier.fillMaxWidth().height(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.width(totalWidth),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pageCount) { page ->
                val weight = (1f - abs(progress - page)).coerceIn(0f, 1f)
                val width = dotSize + (activeWidth - dotSize) * weight
                val dotAlpha = 0.28f + 0.72f * weight
                Box(
                    modifier = Modifier
                        .width(width)
                        .height(dotSize)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = dotAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            scope.launch { pagerState.animateScrollToPage(page) }
                        },
                )
            }
        }
    }
}

@Composable
private fun EqualizerBandSlider(
    gain: Float,
    enabled: Boolean,
    onGainChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = modifier.drawBehind {
            val trackWidth = BandRailWidth.toPx().coerceAtMost(size.width)
            val radius = trackWidth / 2f
            val limit = MusicSettings.EQUALIZER_GAIN_LIMIT
            val travel = ((size.height - trackWidth) / 2f).coerceAtLeast(0f)
            val position = center.y - gain.coerceIn(-limit, limit) / limit * travel
            val left = center.x - radius
            val corners = CornerRadius(radius)
            drawRoundRect(
                color = colors.sliderBackground,
                topLeft = Offset(left, 0f),
                size = Size(trackWidth, size.height),
                cornerRadius = corners,
            )
            drawRoundRect(
                color = colors.primary,
                topLeft = Offset(left, minOf(position, center.y) - radius),
                size = Size(trackWidth, abs(position - center.y) + trackWidth),
                cornerRadius = corners,
            )
            if (gain != 0f) {
                drawCircle(colors.onPrimary.copy(alpha = 0.45f), 1.5.dp.toPx(), center)
            }
            drawCircle(colors.onPrimary, radius * 0.72f, Offset(center.x, position))
        },
        contentAlignment = Alignment.Center,
    ) {
        VerticalSlider(
            value = gain,
            onValueChange = onGainChange,
            modifier = Modifier.fillMaxSize(),
            enabled = enabled,
            valueRange = -MusicSettings.EQUALIZER_GAIN_LIMIT..MusicSettings.EQUALIZER_GAIN_LIMIT,
            width = BandRailWidth,
            steps = ((2 * MusicSettings.EQUALIZER_GAIN_LIMIT / MusicSettings.EQUALIZER_GAIN_STEP) - 1).toInt(),
            hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            colors = SliderDefaults.sliderColors(
                foregroundColor = AppColors.Transparent,
                backgroundColor = AppColors.Transparent,
                thumbColor = AppColors.Transparent,
            ),
        )
    }
}

private fun equalizerFrequencyLabel(frequency: Int): String = when {
    frequency < 1000 -> frequency.toString()
    else -> {
        val kilo = frequency / 1000.0
        val text = if (kilo < 10) (Math.round(kilo * 10) / 10.0).toString() else kilo.toInt().toString()
        "${text}k"
    }
}

private fun gainLabel(gain: Float): String {
    val halfSteps = (gain * 2).roundToInt()
    val decibels = if (halfSteps % 2 == 0) {
        (halfSteps / 2).toString()
    } else {
        (halfSteps / 2f).toString()
    }
    return if (halfSteps > 0) "+$decibels" else decibels
}
