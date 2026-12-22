package moe.megurine.music.ui.components
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import moe.megurine.music.ui.utils.isAppDarkTheme
import moe.megurine.music.ui.theme.AppColors

val BottomScrimHeight: Dp = 96.dp

private val BottomScrimLightColor = AppColors.ScrimLight
private val BottomScrimDarkColor = AppColors.ScrimDark

@Composable
fun BottomScrim(
    modifier: Modifier = Modifier,
    height: Dp = BottomScrimHeight,
    color: Color? = null,
) {
    val scrimColor = color ?: if (isAppDarkTheme()) BottomScrimDarkColor else BottomScrimLightColor
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height),
    ) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(scrimColor.copy(alpha = 0f), scrimColor),
                startY = 0f,
                endY = size.height,
            ),
        )
    }
}
