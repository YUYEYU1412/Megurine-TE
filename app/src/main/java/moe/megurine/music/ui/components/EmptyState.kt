package moe.megurine.music.ui.components
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

object EmptyStateSpec {
    val IconSize = 56.dp

    val IconSpacing = 14.dp

    val TextSize = 17.sp
    val TextWeight = FontWeight.Normal

    val TextAlpha = 0.7f
}

enum class EmptyStateLayout {
    Centered,

    Inline,
}

@Composable
fun EmptyStateIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = EmptyStateSpec.IconSize,
) {
    Image(
        imageVector = icon,
        contentDescription = null,
        modifier = modifier.size(size),
        colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.disabledOnSecondaryVariant),
    )
}

@Composable
fun EmptyStateText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = EmptyStateSpec.TextAlpha),
        fontSize = EmptyStateSpec.TextSize,
        fontWeight = EmptyStateSpec.TextWeight,
        textAlign = TextAlign.Center,
    )
}

@Composable
fun EmptyState(
    icon: ImageVector?,
    text: String,
    modifier: Modifier = Modifier,
    layout: EmptyStateLayout = EmptyStateLayout.Centered,
    inlineTopPadding: Dp = 120.dp,
) {
    val content: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                EmptyStateIcon(icon = icon)
                Spacer(Modifier.height(EmptyStateSpec.IconSpacing))
            }
            EmptyStateText(text = text)
        }
    }
    when (layout) {
        EmptyStateLayout.Centered -> BoxWithConstraints(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            val fill = if (constraints.hasBoundedHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
            Box(modifier = fill, contentAlignment = Alignment.Center) { content() }
        }
        EmptyStateLayout.Inline -> Box(
            modifier = modifier.fillMaxWidth().padding(top = inlineTopPadding),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
fun BoxScope.EmptyStateOverlay(
    icon: ImageVector?,
    text: String,
    modifier: Modifier = Modifier,
) {
    EmptyState(
        icon = icon,
        text = text,
        modifier = Modifier.align(Alignment.Center).then(modifier),
        layout = EmptyStateLayout.Centered,
    )
}
