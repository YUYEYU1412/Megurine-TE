package moe.megurine.music.ui.components
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

val SectionSpacing = 20.dp
val SectionHeadingTopPadding = 4.dp
val SectionHeadingBottomPadding = 12.dp

@Composable
fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier,
    startPadding: Dp = 0.dp,
    endPadding: Dp = 0.dp,
) {
    Text(
        text = text,
        color = MiuixTheme.colorScheme.onSurface,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(
            start = startPadding,
            end = endPadding,
            top = SectionHeadingTopPadding,
            bottom = SectionHeadingBottomPadding,
        ),
    )
}
