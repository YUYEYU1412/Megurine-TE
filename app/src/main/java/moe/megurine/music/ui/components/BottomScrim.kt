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

val BottomScrimHeight: Dp = 96.dp

private val BottomScrimLightColor = Color(0xF5F3F3F3)
private val BottomScrimDarkColor = Color(0xF5000000)

@Composable
fun BottomScrim(
    modifier: Modifier = Modifier,
    height: Dp = BottomScrimHeight,
) {
    val color = if (isAppDarkTheme()) BottomScrimDarkColor else BottomScrimLightColor
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height),
    ) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0f), color),
                startY = 0f,
                endY = size.height,
            ),
        )
    }
}
