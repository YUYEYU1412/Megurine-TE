package moe.megurine.music.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * 对比度工具：用于封面派生配色与遮罩场景的 WCAG 2.1 可读性校验。
 *
 * 关键换算（白色文字 L=1.0）：
 * 对比度 = (1.05) / (L背景 + 0.05)，要满足 4.5:1 需要 L背景 ≤ 0.183。
 * 黑色与白色对同一背景的对比度在 L≈0.179 处相等，此时两者都约为 4.58:1，
 * 所以「取黑/白中对比度更高者」天然能保证 ≥4.58:1。
 */

/** WCAG 2.1 对比度，范围 1.0（同色）~ 21.0（纯黑对纯白） */
internal fun contrastRatio(first: Color, second: Color): Float {
    val a = first.luminance() + 0.05f
    val b = second.luminance() + 0.05f
    return if (a >= b) a / b else b / a
}

/**
 * 在给定背景上挑一个可读实色（黑或白）。
 * 无论背景明暗，返回值与背景的对比度都不低于 4.58:1。
 */
internal fun readableOnBackground(background: Color): Color =
    if (background.luminance() > 0.179f) Color.Black else Color.White

/**
 * 把前景色朝「远离背景」的方向插值，直到对比度达到 [minRatio]。
 *
 * 用于封面主色派生出来的 token 被当作正文/图标色时的兜底：
 * 例如浅色封面派生出的 primary 在浅色页面上可能只有 2:1，需要压暗到 4.5:1。
 * 若原色本身已达标则原样返回，不会改变既有视觉。
 */
internal fun ensureReadableText(
    color: Color,
    background: Color,
    minRatio: Float = 4.5f,
): Color {
    if (contrastRatio(color, background) >= minRatio) return color
    val target = readableOnBackground(background)
    val steps = 20
    for (step in 1..steps) {
        val candidate = lerp(color, target, step / steps.toFloat())
        if (contrastRatio(candidate, background) >= minRatio) return candidate
    }
    return target
}

/**
 * 装饰性 tonal 元素（序号圆填充这类非文字块）用的反解：求一个「恰好达到 [minRatio] 可辨度」的淡色。
 *
 * 和 [ensureReadableText] 不同，这里要的是**刚好能看见**而不是越清楚越好：
 * 用于序号圆的实心填充这类不需要 4.5:1 的装饰元素（文字可读性另有 4.5:1 的要求）。
 * 实现为沿 [foreground] 的 alpha 做二分：alpha 越大越接近 foreground、对比度越高，
 * 二分收敛到「对比度 == minRatio」的**最小** alpha，返回合成后的实色（已含背景）。
 * 因为方向永远是「朝 foreground（页面文字色）靠近」，浅色页面得到略深的浅灰、
 * 深色页面得到略浅的深灰，明暗两种底色都不需要额外分支。
 *
 * 注意二分方向：`contrast(mid) >= minRatio` 时答案在**左**半边（可以更淡），
 * 所以收敛 `high = mid`。上一版这里写反了（达标反而抬高下界），
 * 结果 alpha 一路涨到 1.0，反解出来的是「几乎不透明的 onSurface」，
 * 这就是截图里序号圆那圈很重的黑/深灰圆环的来源。
 */
internal fun contrastTonalColor(
    foreground: Color,
    background: Color,
    minRatio: Float = 1.25f,
): Color {
    var low = 0f // 对比度不足
    var high = 1f // 对比度达标
    repeat(18) {
        val mid = (low + high) / 2f
        val candidate = foreground.copy(alpha = mid).compositeOver(background)
        if (contrastRatio(candidate, background) >= minRatio) high = mid else low = mid
    }
    val alpha = (low + high) / 2f
    return foreground.copy(alpha = alpha).compositeOver(background)
}
