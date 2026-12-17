package moe.megurine.music.ui.components
import android.os.Build
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.megurine.music.ui.GlassCapsule
import moe.megurine.music.ui.effects.miuix.LocalAdvancedMaterialEnabled
import moe.megurine.music.ui.utils.BottomFloatingHeight
import moe.megurine.music.ui.utils.BottomFloatingPadding
import moe.megurine.music.ui.utils.BottomFloatingWidthFraction
import moe.megurine.music.ui.utils.rememberBottomDockInset
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class SelectionAction(
    val label: String,
    val icon: ImageVector,
    val tint: Color = Color.Unspecified,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

data class SelectionBarState(
    val count: Int,
    val actions: List<SelectionAction>,
    val singleAction: SelectionAction? = null,
    val selectAllAction: SelectionAction? = null,
    val onExit: () -> Unit,
)

@Composable
fun SelectionActionBar(
    state: SelectionBarState,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
    widthFraction: Float = BottomFloatingWidthFraction,
) {
    val bottomInset = (rememberBottomDockInset() - 0.5.dp).coerceAtLeast(0.dp)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomInset),
        contentAlignment = Alignment.Center,
    ) {
        val portraitWidth = LocalConfiguration.current.smallestScreenWidthDp.dp
        val maxBarWidth = (portraitWidth * widthFraction).coerceAtMost(maxWidth)
        val buttonCount = state.actions.size
        val pitch = (maxBarWidth - BottomFloatingPadding * 2) / 4

        val targetWidth = (pitch * buttonCount)
            .coerceIn(BottomFloatingHeight, maxBarWidth)
        val barWidth by animateFloatAsState(
            targetValue = targetWidth.value,
            animationSpec = spring(dampingRatio = 0.86f, stiffness = 260f),
            label = "selectionBarWidth",
        )

        Box(
            modifier = Modifier
                .width(barWidth.dp)
                .height(BottomFloatingHeight)
                .floatingBarShadow(),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .width(barWidth.dp)
                    .height(BottomFloatingHeight)
                    .then(selectionBarSurface(backdrop)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.actions.forEach { action ->
                    SelectionBarButton(
                        icon = action.icon,
                        label = action.label,
                        tint = if (action.tint == Color.Unspecified) {
                            MiuixTheme.colorScheme.onSurface
                        } else {
                            action.tint
                        },
                        enabled = action.enabled,
                        onClick = action.onClick,
                        modifier = Modifier.width(pitch),
                    )
                }
            }
        }
    }
}

@Composable
private fun selectionBarSurface(backdrop: Backdrop?): Modifier {
    val advanced = LocalAdvancedMaterialEnabled.current
    return Modifier
        .floatingBarGlass(
            backdrop = backdrop,
            shape = GlassCapsule(),
            enabled = advanced && Build.VERSION.SDK_INT >= 33,
        )
}

@Composable
private fun SelectionBarButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val displayTint = if (enabled) {
        tint.copy(alpha = 0.92f)
    } else {
        MiuixTheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.38f)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val active = pressed && enabled

    val pillProgress by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = if (active) {
            spring(dampingRatio = 0.46f, stiffness = 700f)
        } else {
            tween(durationMillis = 150, easing = FastOutLinearInEasing)
        },
        label = "selectionBarPillProgress",
    )

    val pillAlpha = pillProgress.coerceIn(0f, 1f)
    val pillScale = (0.55f + 0.45f * pillProgress).coerceAtMost(1f)
    val pillInset = with(LocalDensity.current) { 12.toDp() }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pillInset)
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = pillScale
                        scaleY = pillScale
                    }
                    .background(
                        color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                        shape = RoundedCornerShape(percent = 50),
                    ),
            )
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(26.dp),
                    colorFilter = ColorFilter.tint(displayTint),
                )
                Text(
                    text = label,
                    color = displayTint,
                    fontSize = 11.sp,
                )
            }
        }
    }
}
