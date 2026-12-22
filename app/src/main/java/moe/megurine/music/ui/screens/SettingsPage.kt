package moe.megurine.music.ui.screens
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.LayerBackdrop

@Composable
internal fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    topPadding: Dp = 12.dp,
    endAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    DetailPage(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        backdrop = backdrop,
        header = {},
        endAction = endAction,
        modifier = modifier,
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = topPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}
