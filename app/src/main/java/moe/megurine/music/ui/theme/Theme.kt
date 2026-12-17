package moe.megurine.music.ui.theme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.content.SharedPreferences
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import moe.megurine.music.music.CoverSize
import moe.megurine.music.music.MusicLibrary
import moe.megurine.music.music.MusicSettings
import moe.megurine.music.music.PlaybackController
import moe.megurine.music.music.StreamApi
import moe.megurine.music.music.WallpaperManager
import moe.megurine.music.ui.player.PlayerArtwork
import moe.megurine.music.ui.utils.ThemeModeKey
import moe.megurine.music.ui.utils.resolveDarkTheme
import moe.megurine.music.ui.utils.savedThemeMode
import moe.megurine.music.ui.utils.themePreferences
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

private const val THEME_COLOR_KEY = "theme_color"

private const val SEED_ARTWORK_URL_KEY = "dynamic_seed_artwork_url"

private const val SEED_ARTWORK_COLOR_KEY = "dynamic_seed_artwork_color"

private const val SEED_WALLPAPER_VERSION_KEY = "dynamic_seed_wallpaper_version"

private const val SEED_WALLPAPER_COLOR_KEY = "dynamic_seed_wallpaper_color"

private const val THEME_COLOR_MIKU = "miku"

private const val THEME_COLOR_HYPEROS = "hyperos"

private const val THEME_COLOR_LUKA = "luka"

private const val THEME_COLOR_KAGAMINE = "kagamine"

private const val THEME_COLOR_ACCENT_RED = "red"

private const val ThemeSeedTransitionDelayMs = 420L

private fun hyperOsLightColors(): Colors = lightColorScheme(
    primary = Color(0xFF3482FF),
    primaryVariant = Color(0xFF3482FF),
    disabledPrimary = Color(0xFFC2D9FF),
    disabledOnPrimary = Color(0xFFF3F8FF),
    disabledPrimaryButton = Color(0xFFC2D9FF),
    disabledOnPrimaryButton = Color(0xFFFFFFFF),
    disabledPrimarySlider = Color(0xFFB8CFF5),
    primaryContainer = Color(0xFF5D9BFF),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Color(0xFFEAF2FF),
    onTertiaryContainer = Color(0xFF3482FF),
    sliderKeyPointForeground = Color(0xFF6EB5FF),
)

private fun hyperOsDarkColors(): Colors = darkColorScheme(
    primary = Color(0xFF277AF7),
    primaryVariant = Color(0xFF0073DD),
    disabledPrimary = Color(0xFF253E64),
    disabledOnPrimary = Color(0xFF677993),
    disabledPrimaryButton = Color(0xFF253E64),
    disabledOnPrimaryButton = Color(0xFF677893),
    disabledPrimarySlider = Color(0xFF44587C),
    primaryContainer = Color(0xFF338FE4),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Color(0xFF2B3B54),
    onTertiaryContainer = Color(0xFF4788ff),
    sliderKeyPointForeground = Color(0xFF5DAAFF),
)

private fun mikuLightColors(): Colors = lightColorScheme(
    primary = Color(0xFF39C5BB),
    primaryVariant = Color(0xFF39C5BB),
    disabledPrimary = Color(0xFFB2E6E1),
    disabledOnPrimary = Color(0xFFE6F8F5),
    disabledPrimaryButton = Color(0xFFB2E6E1),
    disabledOnPrimaryButton = Color(0xFFFFFFFF),
    disabledPrimarySlider = Color(0xFF9BDAD3),
    primaryContainer = Color(0xFF5FD6CD),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Color(0xFFE6F8F5),
    onTertiaryContainer = Color(0xFF39C5BB),
    sliderKeyPointForeground = Color(0xFF52CFC4),
)

private fun mikuDarkColors(): Colors = darkColorScheme(
    primary = Color(0xFF2FB8AE),
    primaryVariant = Color(0xFF1AA89E),
    disabledPrimary = Color(0xFF1F4A47),
    disabledOnPrimary = Color(0xFF6FA8A3),
    disabledPrimaryButton = Color(0xFF1F4A47),
    disabledOnPrimaryButton = Color(0xFF6FA8A3),
    disabledPrimarySlider = Color(0xFF2E5F5B),
    primaryContainer = Color(0xFF3AC4BA),
    onPrimaryContainer = Color.White,
    tertiaryContainer = Color(0xFF1F4A47),
    onTertiaryContainer = Color(0xFF52CFC4),
    sliderKeyPointForeground = Color(0xFF40C9BE),
)

private const val THEME_COLOR_LUKA_BASE = 0xFFFAAFBE

private const val THEME_COLOR_KAGAMINE_BASE = 0xFFFFA500

private const val THEME_COLOR_ACCENT_RED_BASE = 0xFFD93A49

private fun accentLightColors(accent: Color): Colors = lightColorScheme(
    primary = accent,
    primaryVariant = accent,
    disabledPrimary = lerp(accent, Color.White, 0.70f),
    disabledOnPrimary = lerp(accent, Color.White, 0.90f),
    disabledPrimaryButton = lerp(accent, Color.White, 0.70f),
    disabledOnPrimaryButton = Color.White,
    disabledPrimarySlider = lerp(accent, Color.White, 0.55f),
    primaryContainer = lerp(accent, Color.White, 0.22f),
    onPrimaryContainer = Color.White,
    tertiaryContainer = lerp(accent, Color.White, 0.88f),
    onTertiaryContainer = accent,
    sliderKeyPointForeground = lerp(accent, Color.White, 0.14f),
)

private fun accentDarkColors(accent: Color): Colors = darkColorScheme(
    primary = accent,
    primaryVariant = lerp(accent, Color.Black, 0.16f),
    disabledPrimary = lerp(accent, Color.Black, 0.72f),
    disabledOnPrimary = lerp(accent, Color.Black, 0.45f),
    disabledPrimaryButton = lerp(accent, Color.Black, 0.72f),
    disabledOnPrimaryButton = lerp(accent, Color.Black, 0.45f),
    disabledPrimarySlider = lerp(accent, Color.Black, 0.62f),
    primaryContainer = lerp(accent, Color.Black, 0.10f),
    onPrimaryContainer = Color.White,
    tertiaryContainer = lerp(accent, Color.Black, 0.76f),
    onTertiaryContainer = lerp(accent, Color.White, 0.12f),
    sliderKeyPointForeground = lerp(accent, Color.White, 0.08f),
)

private fun SharedPreferences.lastArtworkSeedColor(): Color? {
    if (getString(SEED_ARTWORK_URL_KEY, null).isNullOrBlank()) return null
    val argb = getInt(SEED_ARTWORK_COLOR_KEY, 0)
    return if (argb == 0) null else Color(argb)
}

private fun SharedPreferences.artworkSeedColor(url: String): Color? {
    if (getString(SEED_ARTWORK_URL_KEY, null) != url) return null
    val argb = getInt(SEED_ARTWORK_COLOR_KEY, 0)
    return if (argb == 0) null else Color(argb)
}

private fun SharedPreferences.putArtworkSeedColor(url: String, color: Color) {
    edit()
        .putString(SEED_ARTWORK_URL_KEY, url)
        .putInt(SEED_ARTWORK_COLOR_KEY, color.toArgb())
        .apply()
}

private fun SharedPreferences.wallpaperSeedColor(version: Int): Color? {
    if (getInt(SEED_WALLPAPER_VERSION_KEY, -1) != version) return null
    val argb = getInt(SEED_WALLPAPER_COLOR_KEY, 0)
    return if (argb == 0) null else Color(argb)
}

private fun SharedPreferences.putWallpaperSeedColor(version: Int, color: Color) {
    edit()
        .putInt(SEED_WALLPAPER_VERSION_KEY, version)
        .putInt(SEED_WALLPAPER_COLOR_KEY, color.toArgb())
        .apply()
}

@Composable
fun HyperTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.themePreferences() }
    val themeMode = remember { mutableStateOf(prefs.savedThemeMode()) }
    val themeColor = remember {
        mutableStateOf(prefs.getString(THEME_COLOR_KEY, THEME_COLOR_HYPEROS) ?: THEME_COLOR_HYPEROS)
    }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                ThemeModeKey -> {
                    themeMode.value = prefs.savedThemeMode()
                }
                THEME_COLOR_KEY -> {
                    themeColor.value = prefs.getString(THEME_COLOR_KEY, THEME_COLOR_HYPEROS)
                        ?: THEME_COLOR_HYPEROS
                }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    val systemDark = isSystemInDarkTheme()
    val dark = resolveDarkTheme(themeMode.value, systemDark)
    val presetColors = remember(themeMode.value, themeColor.value, dark) {
        when (themeColor.value) {
            THEME_COLOR_MIKU -> if (dark) mikuDarkColors() else mikuLightColors()
            THEME_COLOR_LUKA -> {
                val accent = Color(THEME_COLOR_LUKA_BASE)
                if (dark) accentDarkColors(accent) else accentLightColors(accent)
            }
            THEME_COLOR_KAGAMINE -> {
                val accent = Color(THEME_COLOR_KAGAMINE_BASE)
                if (dark) accentDarkColors(accent) else accentLightColors(accent)
            }
            THEME_COLOR_ACCENT_RED -> {
                val accent = Color(THEME_COLOR_ACCENT_RED_BASE)
                if (dark) accentDarkColors(accent) else accentLightColors(accent)
            }
            else -> if (dark) hyperOsDarkColors() else hyperOsLightColors()
        }
    }

    val dynamicColor = rememberDynamicColorConfig()
    val useArtworkSeed = dynamicColor.enabled &&
        dynamicColor.source == MusicSettings.DYNAMIC_COLOR_SOURCE_ARTWORK
    val useWallpaperSeed = dynamicColor.enabled &&
        dynamicColor.source == MusicSettings.DYNAMIC_COLOR_SOURCE_DESKTOP
    val artworkSeed = rememberArtworkSeedColor(enabled = useArtworkSeed, prefs = prefs)
    val wallpaperSeed = rememberWallpaperSeedColor(enabled = useWallpaperSeed, prefs = prefs)
    val keyColor = when {
        useArtworkSeed -> artworkSeed
        useWallpaperSeed -> wallpaperSeed
        else -> null
    }
    val useMonetColors = dynamicColor.enabled && keyColor != null

    val controllerMode = if (useMonetColors) {
        if (dark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
    } else {
        if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light
    }
    val themeController = remember(controllerMode, keyColor) {
        ThemeController(colorSchemeMode = controllerMode, keyColor = keyColor)
    }
    val targetColors = if (useMonetColors) themeController.currentColors() else presetColors

    val paletteKey = "${themeMode.value}|${themeColor.value}|$dark|${dynamicColor.enabled}|" +
        "${dynamicColor.source}"
    val themeKey = "$paletteKey|${targetColors.primary.toArgb()}|${keyColor?.toArgb() ?: 0}"
    var displayColors by remember { mutableStateOf(targetColors) }
    var lastPaletteKey by remember { mutableStateOf(paletteKey) }
    var themeEffectArmed by remember { mutableStateOf(false) }
    LaunchedEffect(themeKey) {
        if (!themeEffectArmed) {
            themeEffectArmed = true
            lastPaletteKey = paletteKey
            displayColors = targetColors
            return@LaunchedEffect
        }

        val seedOnlyChange = lastPaletteKey == paletteKey
        lastPaletteKey = paletteKey
        val start = displayColors
        val target = targetColors
        if (start == target) return@LaunchedEffect
        if (seedOnlyChange) {
            // Track changes already animate the title, cover and player background.
            // Lerping a full-app Colors scheme during those animations recomposes
            // the whole UI every frame and makes every transition stutter, so let
            // those animations settle first and then apply the new palette in one
            // frame instead of animating it across the entire screen tree.
            delay(ThemeSeedTransitionDelayMs)
            displayColors = target
            return@LaunchedEffect
        }
        val anim = Animatable(0f)
        anim.animateTo(1f, tween(360, easing = FastOutSlowInEasing)) {
            displayColors = lerpColors(start, target, value)
        }
    }

    val animatedColors = miuixLocalColors
    val themedContent: @Composable () -> Unit = {
        CompositionLocalProvider(animatedColors provides displayColors, content = content)
    }
    MiuixTheme(controller = themeController, content = themedContent)
}

@Composable
internal fun rememberDynamicColorEnabled(): Boolean {
    val flow = remember {
        MusicLibrary.settings.map { it.dynamicColor }.distinctUntilChanged()
    }
    val enabled by flow.collectAsState(MusicLibrary.settings.value.dynamicColor)
    return enabled
}

private data class DynamicColorConfig(
    val enabled: Boolean,
    val source: String,
)

@Composable
private fun rememberDynamicColorConfig(): DynamicColorConfig {
    val flow = remember {
        MusicLibrary.settings
            .map { DynamicColorConfig(it.dynamicColor, it.dynamicColorSource) }
            .distinctUntilChanged()
    }
    val initial = MusicLibrary.settings.value
    val config by flow.collectAsState(DynamicColorConfig(initial.dynamicColor, initial.dynamicColorSource))
    return config
}

private fun currentPlayingCoverUrl(): String? =
    PlaybackController.state.value.song?.let {
        StreamApi.coverUrl(it, CoverSize.LARGE.request).ifBlank { null }
    }

@Composable
private fun rememberPlayingCoverUrl(): String? {
    val initial = remember { currentPlayingCoverUrl() }
    val flow = remember {
        PlaybackController.state
            .map { state -> state.song }
            .distinctUntilChanged()
            .map { song ->
                song?.let { StreamApi.coverUrl(it, CoverSize.LARGE.request).ifBlank { null } }
            }
            .distinctUntilChanged()
    }
    val url by flow.collectAsState(initial)
    return url
}

@Composable
private fun rememberArtworkSeedColor(enabled: Boolean, prefs: SharedPreferences): Color? {
    if (!enabled) return null
    val url = rememberPlayingCoverUrl()
    var seed by remember {
        mutableStateOf(prefs.lastArtworkSeedColor())
    }
    LaunchedEffect(url) {
        if (url.isNullOrBlank()) {
            seed = null
            return@LaunchedEffect
        }
        val cached = prefs.artworkSeedColor(url)
        if (cached != null) {
            seed = cached
            return@LaunchedEffect
        }
        val loaded = runCatching { PlayerArtwork.seed(url) }.getOrNull()
        if (loaded != null) {
            seed = loaded
            prefs.putArtworkSeedColor(url, loaded)
        } else {
            seed = null
        }
    }
    return seed
}

@Composable
private fun rememberWallpaperSeedColor(enabled: Boolean, prefs: SharedPreferences): Color? {
    val state by WallpaperManager.state.collectAsState()
    val initialState = remember { WallpaperManager.state.value }
    var seed by remember {
        mutableStateOf(
            if (initialState.showing) prefs.wallpaperSeedColor(initialState.version) else null,
        )
    }
    LaunchedEffect(enabled, state.showing, state.version) {
        if (!enabled || !state.showing) {
            seed = null
            return@LaunchedEffect
        }
        val cached = prefs.wallpaperSeedColor(state.version)
        if (cached != null) {
            seed = cached
            return@LaunchedEffect
        }
        val bitmap = withContext(Dispatchers.IO) { WallpaperManager.loadBitmap() }
        val loaded = if (bitmap == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                runCatching { bitmap.asAndroidBitmap().extractArtworkColor() }.getOrNull()
            }
        }
        if (loaded != null) {
            seed = loaded
            prefs.putWallpaperSeedColor(state.version, loaded)
        } else {
            seed = null
        }
    }
    return seed
}

internal fun lerpColors(from: Colors, to: Colors, fraction: Float): Colors {
    val f = fraction.coerceIn(0f, 1f)
    fun c(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color) = lerp(a, b, f)
    return from.copy(
        primary = c(from.primary, to.primary),
        onPrimary = c(from.onPrimary, to.onPrimary),
        primaryVariant = c(from.primaryVariant, to.primaryVariant),
        onPrimaryVariant = c(from.onPrimaryVariant, to.onPrimaryVariant),
        error = c(from.error, to.error),
        onError = c(from.onError, to.onError),
        errorContainer = c(from.errorContainer, to.errorContainer),
        onErrorContainer = c(from.onErrorContainer, to.onErrorContainer),
        disabledPrimary = c(from.disabledPrimary, to.disabledPrimary),
        disabledOnPrimary = c(from.disabledOnPrimary, to.disabledOnPrimary),
        disabledPrimaryButton = c(from.disabledPrimaryButton, to.disabledPrimaryButton),
        disabledOnPrimaryButton = c(from.disabledOnPrimaryButton, to.disabledOnPrimaryButton),
        disabledPrimarySlider = c(from.disabledPrimarySlider, to.disabledPrimarySlider),
        primaryContainer = c(from.primaryContainer, to.primaryContainer),
        onPrimaryContainer = c(from.onPrimaryContainer, to.onPrimaryContainer),
        secondary = c(from.secondary, to.secondary),
        onSecondary = c(from.onSecondary, to.onSecondary),
        secondaryVariant = c(from.secondaryVariant, to.secondaryVariant),
        onSecondaryVariant = c(from.onSecondaryVariant, to.onSecondaryVariant),
        disabledSecondary = c(from.disabledSecondary, to.disabledSecondary),
        disabledOnSecondary = c(from.disabledOnSecondary, to.disabledOnSecondary),
        disabledSecondaryVariant = c(from.disabledSecondaryVariant, to.disabledSecondaryVariant),
        disabledOnSecondaryVariant = c(from.disabledOnSecondaryVariant, to.disabledOnSecondaryVariant),
        secondaryContainer = c(from.secondaryContainer, to.secondaryContainer),
        onSecondaryContainer = c(from.onSecondaryContainer, to.onSecondaryContainer),
        secondaryContainerVariant = c(from.secondaryContainerVariant, to.secondaryContainerVariant),
        onSecondaryContainerVariant = c(from.onSecondaryContainerVariant, to.onSecondaryContainerVariant),
        tertiaryContainer = c(from.tertiaryContainer, to.tertiaryContainer),
        onTertiaryContainer = c(from.onTertiaryContainer, to.onTertiaryContainer),
        tertiaryContainerVariant = c(from.tertiaryContainerVariant, to.tertiaryContainerVariant),
        background = c(from.background, to.background),
        onBackground = c(from.onBackground, to.onBackground),
        onBackgroundVariant = c(from.onBackgroundVariant, to.onBackgroundVariant),
        surface = c(from.surface, to.surface),
        onSurface = c(from.onSurface, to.onSurface),
        surfaceVariant = c(from.surfaceVariant, to.surfaceVariant),
        onSurfaceSecondary = c(from.onSurfaceSecondary, to.onSurfaceSecondary),
        onSurfaceVariantSummary = c(from.onSurfaceVariantSummary, to.onSurfaceVariantSummary),
        onSurfaceVariantActions = c(from.onSurfaceVariantActions, to.onSurfaceVariantActions),
        disabledOnSurface = c(from.disabledOnSurface, to.disabledOnSurface),
        surfaceContainer = c(from.surfaceContainer, to.surfaceContainer),
        onSurfaceContainer = c(from.onSurfaceContainer, to.onSurfaceContainer),
        onSurfaceContainerVariant = c(from.onSurfaceContainerVariant, to.onSurfaceContainerVariant),
        surfaceContainerHigh = c(from.surfaceContainerHigh, to.surfaceContainerHigh),
        onSurfaceContainerHigh = c(from.onSurfaceContainerHigh, to.onSurfaceContainerHigh),
        surfaceContainerHighest = c(from.surfaceContainerHighest, to.surfaceContainerHighest),
        onSurfaceContainerHighest = c(from.onSurfaceContainerHighest, to.onSurfaceContainerHighest),
        outline = c(from.outline, to.outline),
        dividerLine = c(from.dividerLine, to.dividerLine),
        windowDimming = c(from.windowDimming, to.windowDimming),
        sliderKeyPoint = c(from.sliderKeyPoint, to.sliderKeyPoint),
        sliderKeyPointForeground = c(from.sliderKeyPointForeground, to.sliderKeyPointForeground),
        sliderBackground = c(from.sliderBackground, to.sliderBackground),
    )
}
