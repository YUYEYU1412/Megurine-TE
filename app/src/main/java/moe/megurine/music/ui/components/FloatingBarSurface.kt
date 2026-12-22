package moe.megurine.music.ui.components
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import moe.megurine.music.ui.theme.rememberDynamicColorEnabled
import moe.megurine.music.ui.utils.isAppDarkTheme
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassShadow
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
import moe.megurine.music.ui.theme.AppColors

@Composable
internal fun floatingBarSurfaceColor(): Color {
    val isLightTheme = !isAppDarkTheme()

    if (rememberDynamicColorEnabled()) return MiuixTheme.colorScheme.surfaceContainer
    return if (isLightTheme) AppColors.FloatingSurfaceLight.copy(0.88f) else AppColors.FloatingSurfaceDark.copy(0.84f)
}

@Composable
internal fun Modifier.floatingBarGlass(
    backdrop: Backdrop?,
    shape: GlassShape,
    enabled: Boolean,
): Modifier {
    val material: GlassMaterial = GlassNavigationBarDefaults.material()
    return this.glassPanel(
        backdrop = if (enabled) backdrop else null,
        shape = shape,
        alpha = 1f,
        material = material,
        stroke = GlassNavigationBarDefaults.stroke(),
        shadow = null,
        shading = false,
        fallback = Modifier.clip(shape).background(floatingBarSurfaceColor().copy(alpha = 1f)),
    )
}

@Composable
internal fun Modifier.floatingBarShadow(progress: Float = 1f): Modifier {
    return this.glassShadow(
        shape = GlassCapsule(),
        shadow = GlassShadows.Float,
        alpha = progress.coerceIn(0f, 1f),
    )
}
