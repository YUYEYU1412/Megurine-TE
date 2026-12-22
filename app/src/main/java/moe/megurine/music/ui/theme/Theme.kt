package moe.megurine.music.ui.theme
import moe.megurine.music.ui.actions.AppActions
import moe.megurine.music.ui.actions.LocalAppActions
import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import moe.megurine.music.music.store.CoverSize
import moe.megurine.music.music.MusicSettings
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
import top.yukonga.miuix.kmp.theme.defaultTextStyles
import top.yukonga.miuix.kmp.theme.lightColorScheme

private const val THEME_COLOR_KEY = "theme_color"

private const val SEED_ARTWORK_URL_KEY = "dynamic_seed_artwork_url"

private const val SEED_ARTWORK_COLOR_KEY = "dynamic_seed_artwork_color"

private const val THEME_COLOR_MIKU = "miku"

private const val THEME_COLOR_DEFAULT = "default"

private const val THEME_COLOR_LUKA = "luka"

private const val THEME_COLOR_KAGAMINE = "kagamine"

private const val THEME_COLOR_ACCENT_RED = "red"

private const val ThemeSeedTransitionDelayMs = 420L

private fun defaultLightColors(): Colors = lightColorScheme(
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

private fun defaultDarkColors(): Colors = darkColorScheme(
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

@Composable
fun MegurineTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.themePreferences() }
    val themeMode = remember { mutableStateOf(prefs.savedThemeMode()) }
    val themeColor = remember {
        mutableStateOf(prefs.getString(THEME_COLOR_KEY, THEME_COLOR_DEFAULT) ?: THEME_COLOR_DEFAULT)
    }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                ThemeModeKey -> {
                    themeMode.value = prefs.savedThemeMode()
                }
                THEME_COLOR_KEY -> {
                    themeColor.value = prefs.getString(THEME_COLOR_KEY, THEME_COLOR_DEFAULT)
                        ?: THEME_COLOR_DEFAULT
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
            else -> if (dark) defaultDarkColors() else defaultLightColors()
        }
    }

    val dynamicColor = rememberDynamicColorConfig()
    val useArtworkSeed = dynamicColor.enabled &&
        dynamicColor.source == MusicSettings.DYNAMIC_COLOR_SOURCE_ARTWORK
    val useDesktopSeed = dynamicColor.enabled &&
        dynamicColor.source == MusicSettings.DYNAMIC_COLOR_SOURCE_DESKTOP
    val artworkSeed = rememberArtworkSeedColor(enabled = useArtworkSeed, prefs = prefs)
    val desktopSeed = rememberDesktopWallpaperSeedColor(enabled = useDesktopSeed)
    val keyColor = when {
        useArtworkSeed -> artworkSeed
        useDesktopSeed -> desktopSeed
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

    val seedArgb = keyColor?.toArgb()
    val colorCategory = if (useMonetColors) {
        "monet|$dark|${dynamicColor.source}|$controllerMode"
    } else {
        "preset|$dark|${themeColor.value}"
    }
    var displayColors by remember { mutableStateOf(targetColors) }
    var lastCategory by remember { mutableStateOf(colorCategory) }
    var lastSeedArgb by remember { mutableStateOf(seedArgb) }
    LaunchedEffect(colorCategory, seedArgb) {
        val categoryChanged = lastCategory != colorCategory
        val seedChanged = lastSeedArgb != seedArgb
        lastCategory = colorCategory
        lastSeedArgb = seedArgb
        val start = displayColors
        val target = targetColors
        if (start == target) return@LaunchedEffect
        if (!categoryChanged && seedChanged && useMonetColors) {
            delay(ThemeSeedTransitionDelayMs)
            displayColors = target
            return@LaunchedEffect
        }
        val anim = Animatable(0f)
        anim.animateTo(1f, tween(360, easing = FastOutSlowInEasing)) {
            displayColors = lerpColors(start, target, value)
        }
    }

    val baseTextStyles = remember { defaultTextStyles() }
    val textStyles = remember(baseTextStyles) {
        baseTextStyles.copy(
            title3 = baseTextStyles.title3.copy(fontSize = baseTextStyles.title4.fontSize),
        )
    }
    val animatedColors = miuixLocalColors
    val themedContent: @Composable () -> Unit = {
        CompositionLocalProvider(animatedColors provides displayColors, content = content)
    }
    MiuixTheme(controller = themeController, textStyles = textStyles, content = themedContent)
}

@Composable
internal fun rememberDynamicColorEnabled(): Boolean {
    val appActions = LocalAppActions.current
    val flow = remember(appActions) {
        appActions.library.settings.map { it.dynamicColor }.distinctUntilChanged()
    }
    val enabled by flow.collectAsStateWithLifecycle(appActions.library.settings.value.dynamicColor)
    return enabled
}

private data class DynamicColorConfig(
    val enabled: Boolean,
    val source: String,
)

@Composable
private fun rememberDynamicColorConfig(): DynamicColorConfig {
    val appActions = LocalAppActions.current
    val flow = remember(appActions) {
        appActions.library.settings
            .map { DynamicColorConfig(it.dynamicColor, it.dynamicColorSource) }
            .distinctUntilChanged()
    }
    val initial = appActions.library.settings.value
    val config by flow.collectAsStateWithLifecycle(DynamicColorConfig(initial.dynamicColor, initial.dynamicColorSource))
    return config
}

private fun currentPlayingCoverUrl(actions: AppActions): String? =
    actions.playback.state.value.song?.let {
        actions.stream.coverUrl(it, CoverSize.LARGE.request).ifBlank { null }
    }

@Composable
private fun rememberPlayingCoverUrl(): String? {
    val appActions = LocalAppActions.current
    val initial = remember(appActions) { currentPlayingCoverUrl(appActions) }
    val flow = remember(appActions) {
        appActions.playback.state
            .map { state -> state.song }
            .distinctUntilChanged()
            .map { song ->
                song?.let { appActions.stream.coverUrl(it, CoverSize.LARGE.request).ifBlank { null } }
            }
            .distinctUntilChanged()
    }
    val url by flow.collectAsStateWithLifecycle(initial)
    return url
}

private const val SystemPaletteSetting = "theme_customization_overlay_packages"
private const val SystemPaletteKey = "android.theme.customization.system_palette"
private const val SystemAccentColorRes = 17170494

private fun readSystemPaletteSetting(resolver: ContentResolver): String? = try {
    Settings.Secure.getString(resolver, SystemPaletteSetting)
} catch (_: SecurityException) {
    null
}

private fun systemPaletteSeedColor(context: Context, raw: String?): Color {
    val palette = if (raw.isNullOrBlank()) {
        ""
    } else {
        runCatching { org.json.JSONObject(raw).optString(SystemPaletteKey, "") }.getOrDefault("")
    }
    val argb = if (palette.isBlank()) {
        context.resources.getColor(SystemAccentColorRes, context.theme)
    } else {
        val hex = if (palette.startsWith("#")) palette else "#$palette"
        android.graphics.Color.parseColor(hex)
    }
    return Color(argb)
}

@Composable
private fun rememberDesktopWallpaperSeedColor(enabled: Boolean): Color? {
    val context = LocalContext.current
    val resolver = context.contentResolver
    var setting by remember { mutableStateOf(readSystemPaletteSetting(resolver)) }
    DisposableEffect(enabled, resolver) {
        if (!enabled) return@DisposableEffect onDispose { }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                setting = readSystemPaletteSetting(resolver)
            }
        }
        resolver.registerContentObserver(
            Settings.Secure.getUriFor(SystemPaletteSetting),
            false,
            observer,
        )
        setting = readSystemPaletteSetting(resolver)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return remember(enabled, setting) { if (enabled) systemPaletteSeedColor(context, setting) else null }
}

@Composable
private fun rememberArtworkSeedColor(enabled: Boolean, prefs: SharedPreferences): Color? {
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
    return if (enabled) seed else null
}

internal fun lerpColors(from: Colors, to: Colors, fraction: Float): Colors {
    val f = fraction.coerceIn(0f, 1f)
    fun c(a: Color, b: Color) = lerp(a, b, f)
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
