package moe.megurine.music.music.lyrics.desktop

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import kotlin.math.roundToInt

/** 移植自 ColdP/AuraPlayer 的悬浮歌词配置，按 Megurine TE 要求固定背景材质与动效。 */
enum class FloatingLyricsStyle {
    FLOATING_TEXT,
    FROSTED_GLASS,
}

enum class FloatingLyricsLineMode {
    DUAL_LINE,
    SINGLE_LINE,
}

enum class FloatingLyricsAlignment {
    CENTER,
    LEFT,
    RIGHT,
}

enum class FloatingLyricsColorMode {
    FOLLOW_COVER,
    FOLLOW_THEME,
    CLASSIC_WHITE,
    CUSTOM,
}

internal const val FLOATING_BLUR_RADIUS_DP = 13
internal const val FLOATING_BACKGROUND_OPACITY_PERCENT = 30
internal const val FLOATING_CORNER_RADIUS_DP = 32
internal const val FLOATING_BORDER_OPACITY_PERCENT = 11
internal const val FLOATING_SURFACE_COLOR = 0xFF141720.toInt()

private const val FONT_SIZE_MIN_SP = 10f
private const val FONT_SIZE_MAX_SP = 28f
private const val FONT_SIZE_DEFAULT_SP = 18f
private const val DEFAULT_CUSTOM_COLOR = 0xFF7FA6F2.toInt()
private const val DEFAULT_VERTICAL_FRACTION = 0.14f

data class FloatingLyricsConfig(
    val enabled: Boolean = false,
    val style: FloatingLyricsStyle = FloatingLyricsStyle.FROSTED_GLASS,
    val lineMode: FloatingLyricsLineMode = FloatingLyricsLineMode.DUAL_LINE,
    val showTranslation: Boolean = true,
    val textShadow: Boolean = false,
    val alignment: FloatingLyricsAlignment = FloatingLyricsAlignment.CENTER,
    val colorMode: FloatingLyricsColorMode = FloatingLyricsColorMode.FOLLOW_COVER,
    val customColor: Int = DEFAULT_CUSTOM_COLOR,
    val fontSizeSp: Float = FONT_SIZE_DEFAULT_SP,
    val opacityPercent: Int = 100,
    val locked: Boolean = false,
    val hideInApp: Boolean = false,
    val hideWhenPaused: Boolean = false,
    val hideInLandscape: Boolean = false,
    val verticalFraction: Float = DEFAULT_VERTICAL_FRACTION,
) {
    fun normalized(): FloatingLyricsConfig = copy(
        customColor = customColor or 0xFF000000.toInt(),
        fontSizeSp = if (fontSizeSp.isFinite()) {
            (fontSizeSp * 2f).roundToInt() / 2f
        } else {
            FONT_SIZE_DEFAULT_SP
        }.coerceIn(FONT_SIZE_MIN_SP, FONT_SIZE_MAX_SP),
        opacityPercent = opacityPercent.coerceIn(35, 100),
        verticalFraction = if (verticalFraction.isFinite()) {
            verticalFraction.coerceIn(0f, 1f)
        } else {
            DEFAULT_VERTICAL_FRACTION
        },
    )

    fun resetPosition(): FloatingLyricsConfig = copy(verticalFraction = DEFAULT_VERTICAL_FRACTION)
}

internal object FloatingLyricsCodec {
    fun encode(config: FloatingLyricsConfig): String {
        val c = config.normalized()
        return JSONObject()
            .put("enabled", c.enabled)
            .put("style", c.style.name)
            .put("lineMode", c.lineMode.name)
            .put("showTranslation", c.showTranslation)
            .put("textShadow", c.textShadow)
            .put("alignment", c.alignment.name)
            .put("colorMode", c.colorMode.name)
            .put("customColor", c.customColor)
            .put("fontSizeSp", c.fontSizeSp.toDouble())
            .put("opacityPercent", c.opacityPercent)
            .put("locked", c.locked)
            .put("hideInApp", c.hideInApp)
            .put("hideWhenPaused", c.hideWhenPaused)
            .put("hideInLandscape", c.hideInLandscape)
            .put("verticalFraction", c.verticalFraction.toDouble())
            .toString()
    }

    fun decode(raw: String?): FloatingLyricsConfig {
        if (raw.isNullOrBlank()) return FloatingLyricsConfig()
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return FloatingLyricsConfig()
        val d = FloatingLyricsConfig()
        return FloatingLyricsConfig(
            enabled = json.optBoolean("enabled", d.enabled),
            style = enumOf(json.optString("style"), d.style),
            lineMode = enumOf(json.optString("lineMode"), d.lineMode),
            showTranslation = json.optBoolean("showTranslation", d.showTranslation),
            textShadow = json.optBoolean("textShadow", d.textShadow),
            alignment = enumOf(json.optString("alignment"), d.alignment),
            colorMode = enumOf(json.optString("colorMode"), d.colorMode),
            customColor = json.optInt("customColor", d.customColor),
            fontSizeSp = json.optDouble("fontSizeSp", d.fontSizeSp.toDouble()).toFloat(),
            opacityPercent = json.optInt("opacityPercent", d.opacityPercent),
            locked = json.optBoolean("locked", d.locked),
            hideInApp = json.optBoolean("hideInApp", d.hideInApp),
            hideWhenPaused = json.optBoolean("hideWhenPaused", d.hideWhenPaused),
            hideInLandscape = json.optBoolean("hideInLandscape", d.hideInLandscape),
            verticalFraction = json.optDouble("verticalFraction", d.verticalFraction.toDouble()).toFloat(),
        ).normalized()
    }

    private inline fun <reified T : Enum<T>> enumOf(name: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: fallback
}

/** 悬浮歌词独立配置源（Aura 风格），外观参数固定为深色模糊胶囊。 */
class FloatingLyricsSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("megurine.floating_lyrics", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(FloatingLyricsCodec.decode(prefs.getString("config", null)))
    val state: StateFlow<FloatingLyricsConfig> = mutable.asStateFlow()

    private val mutablePreviewColor = MutableStateFlow<Int?>(null)
    val previewColor: StateFlow<Int?> = mutablePreviewColor.asStateFlow()

    fun setPreviewColor(color: Int?) {
        mutablePreviewColor.value = color?.let { it or 0xFF000000.toInt() }
    }

    fun update(transform: (FloatingLyricsConfig) -> FloatingLyricsConfig) {
        val next = transform(mutable.value).normalized()
        mutable.value = next
        prefs.edit().putString("config", FloatingLyricsCodec.encode(next)).apply()
    }

    fun resetPosition() = update { it.resetPosition() }

    companion object {
        @Volatile private var shared: FloatingLyricsSettings? = null

        fun init(context: Context): FloatingLyricsSettings {
            shared?.let { return it }
            return synchronized(this) {
                shared ?: FloatingLyricsSettings(context).also { shared = it }
            }
        }

        fun instance(context: Context): FloatingLyricsSettings = shared ?: init(context)
    }
}
