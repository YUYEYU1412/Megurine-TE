package moe.megurine.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PillColumns = 3
private val PillHeight = 36.dp
private val PillPaddingHorizontal = 10.dp
private val PillGap = 10.dp
private val PillShape = RoundedCornerShape(percent = 50)
private val PillColorSpec = tween<Color>(durationMillis = 300, easing = FastOutSlowInEasing)

/** 固定 3 列等宽胶囊网格：每行铺满可用宽度，右侧不留空白。 */
@Composable
fun PillTabFlow(
    titles: List<String>,
    isSelected: (Int) -> Boolean,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(PillGap),
    ) {
        for (start in titles.indices step PillColumns) {
            val end = (start + PillColumns).coerceAtMost(titles.size)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PillGap),
            ) {
                for (index in start until end) {
                    PillChip(
                        title = titles[index],
                        selected = isSelected(index),
                        enabled = enabled,
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PillChip(
    title: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.secondaryContainer,
        animationSpec = PillColorSpec,
        label = "pillTabBackground",
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSecondaryContainer,
        animationSpec = PillColorSpec,
        label = "pillTabContent",
    )
    Surface(
        onClick = onClick,
        modifier = modifier.height(PillHeight),
        enabled = enabled,
        shape = PillShape,
        color = background,
        contentColor = content,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier.padding(horizontal = PillPaddingHorizontal),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body2,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
