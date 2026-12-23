package moe.megurine.music.music.lyrics.desktop

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import androidx.core.graphics.ColorUtils
import kotlin.math.roundToInt

/** Ported from LuoH-AN/lyrics-android OverlayAppearance, aligned with MIUIX colors. */
data class DesktopOverlayTextStyle(
    val alignment: String = DesktopLyricAppearance.CENTER,
    val gradientEnd: Int? = null,
    val gradientVertical: Boolean = false,
)

object DesktopLyricAppearance {
    const val LEFT = "left"
    const val CENTER = "center"
    const val RIGHT = "right"

    const val BACKGROUND_TRANSPARENT = "transparent"
    const val BACKGROUND_LOW = "low"
    const val BACKGROUND_MEDIUM = "medium"
    const val BACKGROUND_HIGH = "high"

    const val TRANSLATION_ORIGINAL = "original"
    const val TRANSLATION_BILINGUAL = "bilingual"
    const val TRANSLATION_TRANSLATED = "translated"

    const val DEFAULT_BACKGROUND_OPACITY = 60
    const val DEFAULT_CORNER_RADIUS = 18
    const val DEFAULT_WIDTH_PERCENT = 90
    const val MIN_FONT_WEIGHT = 300
    const val MAX_FONT_WEIGHT = 900
    const val DEFAULT_FONT_WEIGHT = 400
    const val DEFAULT_LYRIC_COLOR = "#F4F6FA"
    const val DEFAULT_GRADIENT_END = "#9FD8FF"

    private val typefaces = mutableMapOf<Int, Typeface>()

    fun normalizeWeight(value: Int): Int =
        ((value.coerceIn(MIN_FONT_WEIGHT, MAX_FONT_WEIGHT) + 50) / 100) * 100

    fun typeface(value: Int): Typeface {
        val weight = normalizeWeight(value)
        return typefaces.getOrPut(weight) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Typeface.create(Typeface.SANS_SERIF, weight, false)
            } else {
                val family = when {
                    weight <= 300 -> "sans-serif-light"
                    weight <= 400 -> "sans-serif"
                    weight <= 600 -> "sans-serif-medium"
                    weight <= 700 -> "sans-serif"
                    else -> "sans-serif-black"
                }
                Typeface.create(family, if (weight == 700) Typeface.BOLD else Typeface.NORMAL)
            }
        }
    }

    fun alignment(value: String?): String = when (value) {
        LEFT -> LEFT
        RIGHT -> RIGHT
        else -> CENTER
    }

    fun parseColor(value: String?, fallback: Int = Color.WHITE): Int =
        runCatching { Color.parseColor(value.orEmpty()) }.getOrDefault(fallback) or (0xFF shl 24)

    fun normalizeBackground(value: String?): String = when (value) {
        BACKGROUND_LOW, BACKGROUND_MEDIUM, BACKGROUND_HIGH -> value
        else -> BACKGROUND_TRANSPARENT
    }

    fun backgroundColor(
        mode: String?,
        lyricColor: Int,
        opacityPercent: Int = DEFAULT_BACKGROUND_OPACITY,
    ): Int {
        val alpha = when (mode) {
            BACKGROUND_LOW, BACKGROUND_MEDIUM ->
                (opacityPercent.coerceIn(10, 90) * 255f / 100).roundToInt()
            BACKGROUND_HIGH -> 255
            else -> 0
        }
        val base = if (ColorUtils.calculateLuminance(lyricColor) > 0.35) {
            Color.rgb(17, 19, 24)
        } else {
            Color.rgb(247, 248, 252)
        }
        return ColorUtils.setAlphaComponent(base, alpha)
    }

    fun backgroundBorderColor(lyricColor: Int): Int = ColorUtils.setAlphaComponent(
        if (ColorUtils.calculateLuminance(lyricColor) > 0.35) Color.WHITE else Color.BLACK,
        28,
    )

    fun background(
        context: Context,
        mode: String?,
        lyricColor: Int,
        opacityPercent: Int = DEFAULT_BACKGROUND_OPACITY,
        radiusDp: Int = DEFAULT_CORNER_RADIUS,
    ) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusDp.coerceIn(0, 32) * context.resources.displayMetrics.density
        val color = backgroundColor(mode, lyricColor, opacityPercent)
        setColor(color)
        if (Color.alpha(color) != 0) {
            setStroke(
                context.resources.displayMetrics.density.roundToInt().coerceAtLeast(1),
                backgroundBorderColor(lyricColor),
            )
        }
    }
}
