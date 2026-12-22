package moe.megurine.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import moe.megurine.music.ui.actions.LocalAppActions
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class PlayerStyleOption(val label: String, val summary: String) {
    Square("方形封面", "经典方形唱片封面"),
    Circle("圆形封面", "黑胶唱片样式"),
    Immersive("沉浸封面", "封面铺满播放页"),
}

@Composable
fun PlayerStyleSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    backdrop: Backdrop? = null,
) {
    val appActions = LocalAppActions.current
    val settings by appActions.library.settings.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val scheme = MiuixTheme.colorScheme

    val current = when {
        settings.immersiveCover -> PlayerStyleOption.Immersive
        settings.coverCircular -> PlayerStyleOption.Circle
        else -> PlayerStyleOption.Square
    }

    fun apply(option: PlayerStyleOption) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        appActions.library.setCoverCircular(option == PlayerStyleOption.Circle)
        appActions.library.setImmersiveCover(option == PlayerStyleOption.Immersive)
        onDismiss()
    }

    AppSheet(
        visible = visible,
        onDismiss = onDismiss,
        backdrop = backdrop,
        title = "播放界面样式",
        insideMargin = DpSize(0.dp, 0.dp),
        progressiveBlur = true,
        startAction = {
            TopBarGlassAction(
                imageVector = MiuixIcons.Symbol.Close1.toTopBarVector(),
                description = "关闭",
                onClick = onDismiss,
                modifier = Modifier.padding(start = 12.dp),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(scheme.surfaceContainer.copy(alpha = SheetCardAlpha))
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            PlayerStyleOption.entries.forEach { option ->
                val selected = option == current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) scheme.onSurface.copy(alpha = 0.08f)
                            else androidx.compose.ui.graphics.Color.Transparent,
                        )
                        .clickable { apply(option) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = when (option) {
                            PlayerStyleOption.Square -> MiuixIcons.Symbol.GridView.toImageVector()
                            PlayerStyleOption.Circle -> MiuixIcons.Symbol.ContactsCircle.toImageVector()
                            PlayerStyleOption.Immersive -> MiuixIcons.Symbol.SoundWave.toImageVector()
                        },
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = scheme.onSurface,
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.label,
                            color = scheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        Text(
                            text = option.summary,
                            color = scheme.onSurfaceVariantSummary,
                            fontSize = 13.sp,
                            maxLines = 1,
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                            contentDescription = "当前样式",
                            modifier = Modifier.size(22.dp),
                            tint = scheme.primary,
                        )
                    }
                }
            }
        }
    }
}
