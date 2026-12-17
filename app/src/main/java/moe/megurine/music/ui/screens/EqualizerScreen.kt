package moe.megurine.music.ui.screens
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import moe.megurine.music.music.EqualizerFrequencies
import moe.megurine.music.music.LocalFixedWallpaperBackdrop
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.ui.components.EqualizerPickerSheet
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.VerticalSlider
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassTabRowDefaults
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val BandLabels = listOf("141", "234", "469", "844", "1.3k", "2.2k", "3.7k", "5.8k", "9k", "13.8k")

private val BandSliderHeight = 224.dp
private val BandRailWidth = 18.dp

private val DisabledAlpha = 0.35f

private val EffectTileGap = 8.dp
private val EffectTileMinWidth = 92.dp

@Composable
fun EqualizerScreen(
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
) {
    val settings by MusicLibrary.settings.collectAsState()
    val haptic = LocalHapticFeedback.current
    val resetInteraction = remember { MutableInteractionSource() }
    val advancedMaterial = LocalAdvancedMaterialEnabled.current
    val fixedWallpaperBackdrop = LocalFixedWallpaperBackdrop.current
    var pickerVisible by remember { mutableStateOf(false) }
    val equalizerInteractive = !settings.advancedEffectsEnabled

    DetailPage(
        title = "均衡器",
        onBack = onBack,
        backdrop = backdrop,
        header = {},
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 0.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsSection(
                    title = "均衡器调节",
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
                                    MusicLibrary.resetEqualizer()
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
                                MusicLibrary.selectEqualizerPreset(index)
                            }
                        },
                        backdrop = if (advancedMaterial) fixedWallpaperBackdrop else null,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .alpha(if (equalizerInteractive) 1f else DisabledAlpha),
                        colors = GlassTabRowDefaults.primaryColors(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        EqualizerFrequencies.forEachIndexed { band, _ ->
                            val gain = settings.equalizerGains.getOrElse(band) { 0f }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                EqualizerBandSlider(
                                    gain = gain,
                                    enabled = equalizerInteractive,
                                    onGainChange = { MusicLibrary.setEqualizerGain(band, it) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(BandSliderHeight)
                                        .alpha(if (equalizerInteractive) 1f else DisabledAlpha),
                                )
                                Text(
                                    text = BandLabels[band],
                                    modifier = Modifier.padding(top = 4.dp),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                    style = MiuixTheme.textStyles.footnote2,
                                    maxLines = 1,
                                )
                                Text(
                                    text = gainLabel(gain),
                                    modifier = Modifier.padding(top = 4.dp),
                                    textAlign = TextAlign.Center,
                                    style = MiuixTheme.textStyles.footnote2,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                SettingsSection(title = "高级音效") {
                    SwitchPreference(
                        title = "启用高级音效",
                        checked = settings.advancedEffectsEnabled,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            MusicLibrary.setAdvancedEffectsEnabled(it)
                        },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (settings.advancedEffectsEnabled) 1f else DisabledAlpha),
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
                        ) {
                            val columns = if (maxWidth >= EffectTileMinWidth * 6 + EffectTileGap * 5) 6 else 3
                            val tileWidth = (maxWidth - EffectTileGap * (columns - 1)) / columns.toFloat()
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(EffectTileGap),
                            ) {
                                MusicSettings.ADVANCED_EFFECT_TITLES.indices
                                    .chunked(columns)
                                    .forEach { indices ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(EffectTileGap),
                                        ) {
                                            indices.forEach { index ->
                                                EffectTile(
                                                    title = MusicSettings.ADVANCED_EFFECT_TITLES[index],
                                                    selected = settings.advancedEffect == index,
                                                    enabled = settings.advancedEffectsEnabled,
                                                    modifier = Modifier.width(tileWidth),
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                        MusicLibrary.setAdvancedEffect(index)
                                                    },
                                                )
                                            }
                                        }
                                    }
                            }
                        }
                    }
                }
                SettingsSection {
                    ArrowPreference(
                        title = "外部均衡器",
                        onClick = { pickerVisible = true },
                    )
                }
            }
        }
    }

    EqualizerPickerSheet(
        visible = pickerVisible,
        onDismiss = { pickerVisible = false },
    )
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
            steps = 23,
            hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            colors = SliderDefaults.sliderColors(
                foregroundColor = Color.Transparent,
                backgroundColor = Color.Transparent,
                thumbColor = Color.Transparent,
            ),
        )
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

@Composable
private fun EffectTile(
    title: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.aspectRatio(2f),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primary else colors.secondaryContainer,
        contentColor = if (selected) colors.onPrimary else colors.onSecondaryContainer,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.subtitle,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
