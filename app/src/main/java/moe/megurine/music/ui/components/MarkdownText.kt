package moe.megurine.music.ui.components
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun MarkdownText(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        text.lineSequence().forEach { raw ->
            val line = raw.trimEnd()
            when {
                line.isBlank() -> Spacer(Modifier.height(6.dp))
                line.startsWith("### ") -> Text(
                    text = inlineMarkdown(line.removePrefix("### "), color),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = color,
                    modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                )
                line.startsWith("## ") -> Text(
                    text = inlineMarkdown(line.removePrefix("## "), color),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
                line.startsWith("# ") -> Text(
                    text = inlineMarkdown(line.removePrefix("# "), color),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                )
                line.startsWith("- ") || line.startsWith("* ") -> Text(
                    text = inlineMarkdown("• " + line.drop(2), color),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = color,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                )
                else -> Text(
                    text = inlineMarkdown(line, color),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = color,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
    }
}

private fun inlineMarkdown(text: String, base: Color): AnnotatedString = buildAnnotatedString {
    val token = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    var cursor = 0
    token.findAll(text).forEach { match ->
        append(text.substring(cursor, match.range.first))
        val value = match.value
        if (value.startsWith("**")) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(value.removeSurrounding("**"))
            }
        } else {
            withStyle(
                SpanStyle(
                    color = base.copy(alpha = 0.85f),
                    fontFamily = FontFamily.Monospace,
                ),
            ) {
                append(value.removeSurrounding("`"))
            }
        }
        cursor = match.range.last + 1
    }
    append(text.substring(cursor))
}
