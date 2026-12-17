package moe.megurine.music.ui.components
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LoadingDialog(show: Boolean, text: String) {
    var label by remember { mutableStateOf(text) }
    if (text.isNotBlank() && text != label) label = text

    OverlayDialog(
        show = show,
        backgroundColor = MiuixTheme.colorScheme.surface,

        enableWindowDim = true,
        onDismissRequest = {},
        renderInRootScaffold = true,

        insideMargin = DpSize(22.dp, 18.dp),

        cornerRadius = 29.dp,
        content = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InfiniteProgressIndicator(
                    color = MiuixTheme.colorScheme.onSurface,
                    size = 23.dp,
                    strokeWidth = 2.3.dp,
                    orbitingDotSize = 2.3.dp,
                )
                Spacer(Modifier.width(18.dp))
                Text(
                    text = label,
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        },
    )
}
