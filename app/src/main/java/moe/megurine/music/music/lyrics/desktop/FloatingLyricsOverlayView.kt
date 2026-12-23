@file:Suppress("ViewConstructor")
package moe.megurine.music.music.lyrics.desktop

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.ui.player.easeOutCubic
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.JumpNext
import top.yukonga.miuix.kmp.icon.symbol.JumpPrevious
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Pause
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.toImageVector

internal enum class FloatingLyricsControlAction {
    LOCK,
    PREV,
    PLAY_PAUSE,
    NEXT,
    FONT_DEC,
    FONT_INC,
    CLOSE,
}

internal data class FloatingLyricsRenderState(
    val visible: Boolean = false,
    val isPlaying: Boolean = false,
    val accentArgb: Int = 0xFF7FA6F2.toInt(),
    val lineKey: String = "",
    val primaryText: String = "",
    val secondaryText: String = "",
    val secondaryIsTranslation: Boolean = false,
    val isFallbackTitle: Boolean = false,
    val activeLineStartMs: Long = 0L,
    val activeLineEndMs: Long = 0L,
    val positionMs: Long = 0L,
    val positionAnchorElapsedMs: Long = 0L,
    val playbackSpeed: Float = 1f,
)

internal interface FloatingLyricsOverlayCallbacks {
    fun onControlAction(action: FloatingLyricsControlAction)
    fun onDragVerticalDelta(deltaYPx: Float)
    fun onDragFinished()
    fun onControlsExpandedChanged(expanded: Boolean)
    fun onBackgroundCardVisibilityChanged(visible: Boolean)
}

/** 移植自 AuraPlayer 的悬浮歌词画布：固定深色模糊胶囊，MIUIX 图标，无高光与逐字流光动画。 */
@SuppressLint("ViewConstructor")
internal class FloatingLyricsOverlayView(
    context: Context,
    private val callbacks: FloatingLyricsOverlayCallbacks,
) : View(context) {

    private val density = resources.displayMetrics.density
    private val fontScale = resources.configuration.fontScale.coerceIn(0.85f, 1.45f)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

    private var config = FloatingLyricsConfig()
    private var target = FloatingLyricsRenderState()

    private var currentAlpha = 0f
    private var currentAccentArgb = 0xFF7FA6F2.toInt()
    private var controlsProgress = 0f
    private var glassPresence = 0f
    private var dragLiftProgress = 0f
    private var controlsExpanded = false
    private var isDragging = false
    private var reportedCardVisible = false

    private var displayedLineKey = ""
    private var outgoingPrimary = ""
    private var outgoingSecondary = ""
    private var outgoingSecondaryIsTranslation = false
    private var lineTransitionStartMs = 0L
    private var lineTransitionProgress = 1f

    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawY = 0f
    private var pressedButtonIndex = -1
    private var rippleButtonIndex = -1
    private var rippleAlpha = 0f

    private var lastFrameNanos = 0L
    private var animating = false

    private val cardRect = RectF()
    private val outlineRect = RectF()
    private var outlineRadiusPx = 0f
    private val clipRect = RectF()
    private val buttonRects = Array(CONTROL_ACTIONS.size) { RectF() }

    private val primaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, 700, false)
    }
    private val primaryStrokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, 700, false)
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val secondaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, 500, false)
    }
    private val secondaryStrokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, 500, false)
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val surfaceFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val frameRunnable = Runnable {
        animating = false
        stepAnimation()
    }

    private val autoHideControlsRunnable = Runnable {
        if (controlsExpanded && !isDragging) setControlsExpanded(false)
    }

    init {
        setWillNotDraw(false)
        setLayerType(LAYER_TYPE_HARDWARE, null)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val r = outlineRadiusPx.coerceAtLeast(0f)
                if (outlineRect.width() > 1f && outlineRect.height() > 1f) {
                    outline.setRoundRect(
                        outlineRect.left.roundToInt(),
                        outlineRect.top.roundToInt(),
                        outlineRect.right.roundToInt(),
                        outlineRect.bottom.roundToInt(),
                        r,
                    )
                } else {
                    outline.setRoundRect(0, 0, view.width, view.height, r)
                }
            }
        }
        clipToOutline = true
    }

    fun computeDesiredWindowHeightPx(cfg: FloatingLyricsConfig, includeToolbarSlot: Boolean): Int {
        val primaryPx = sp(cfg.fontSizeSp)
        primaryPaint.textSize = primaryPx
        val primaryFm = primaryPaint.fontMetrics
        val primaryLineH = primaryFm.descent - primaryFm.ascent
        val secondaryLineH = if (cfg.lineMode == FloatingLyricsLineMode.DUAL_LINE) {
            secondaryPaint.textSize = primaryPx * 0.78f
            val secondaryFm = secondaryPaint.fontMetrics
            (secondaryFm.descent - secondaryFm.ascent) + dp(4f)
        } else 0f
        val topPad = dp(12f)
        val bottomPad = dp(11f)
        val toolbarBand = if (includeToolbarSlot) dp(TOOLBAR_HEIGHT_DP + 8f) else 0f
        return (topPad + primaryLineH + secondaryLineH + bottomPad + toolbarBand)
            .roundToInt().coerceAtLeast(1)
    }

    fun isBackgroundCardExpectedVisible(): Boolean =
        config.style == FloatingLyricsStyle.FROSTED_GLASS || controlsExpanded || isDragging

    fun updateState(nextConfig: FloatingLyricsConfig, nextTarget: FloatingLyricsRenderState) {
        val prevLocked = config.locked
        config = nextConfig
        if (nextConfig.locked && controlsExpanded) {
            setControlsExpanded(false, notifyCallback = false)
        } else if (prevLocked && !nextConfig.locked) {
            scheduleAnimation()
        }

        val lineChanged = nextTarget.lineKey != displayedLineKey
        if (lineChanged) {
            if (displayedLineKey.isNotEmpty() && target.primaryText.isNotBlank()) {
                outgoingPrimary = target.primaryText
                outgoingSecondary = target.secondaryText
                outgoingSecondaryIsTranslation = target.secondaryIsTranslation
                lineTransitionStartMs = SystemClock.uptimeMillis()
                lineTransitionProgress = 0f
            } else {
                outgoingPrimary = ""
                outgoingSecondary = ""
                lineTransitionProgress = 1f
            }
            displayedLineKey = nextTarget.lineKey
        }

        target = nextTarget
        if (nextTarget.visible && visibility != VISIBLE) visibility = VISIBLE
        notifyCardVisibilityIfChanged()
        scheduleAnimation()
    }

    fun stopAnimating() {
        removeCallbacks(frameRunnable)
        removeCallbacks(autoHideControlsRunnable)
        animating = false
    }

    private fun notifyCardVisibilityIfChanged() {
        val nowVisible = target.visible && isBackgroundCardExpectedVisible()
        if (nowVisible != reportedCardVisible) {
            reportedCardVisible = nowVisible
            callbacks.onBackgroundCardVisibilityChanged(nowVisible)
        }
    }

    private fun setControlsExpanded(expanded: Boolean, notifyCallback: Boolean = true) {
        removeCallbacks(autoHideControlsRunnable)
        val changed = controlsExpanded != expanded
        controlsExpanded = expanded
        if (expanded) postDelayed(autoHideControlsRunnable, CONTROLS_AUTO_HIDE_MS)
        notifyCardVisibilityIfChanged()
        if (changed && notifyCallback) callbacks.onControlsExpandedChanged(expanded)
        scheduleAnimation()
    }

    private fun resetControlsAutoHideTimer() {
        if (controlsExpanded) {
            removeCallbacks(autoHideControlsRunnable)
            postDelayed(autoHideControlsRunnable, CONTROLS_AUTO_HIDE_MS)
        }
    }

    private fun scheduleAnimation() {
        if (!animating) {
            animating = true
            lastFrameNanos = System.nanoTime()
            postOnAnimation(frameRunnable)
        }
        invalidate()
    }

    private fun stepAnimation() {
        val nowNanos = System.nanoTime()
        val dt = ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = nowNanos

        val targetAlpha = if (target.visible) 1f else 0f
        val alphaRate = if (target.visible) 14f else 11f
        currentAlpha = expLerp(currentAlpha, targetAlpha, alphaRate, dt)
        currentAccentArgb = lerpArgb(currentAccentArgb, target.accentArgb, 1f - exp(-9f * dt))

        val targetControls = if (controlsExpanded && !config.locked) 1f else 0f
        controlsProgress = expLerp(controlsProgress, targetControls, 15f, dt)
        val targetGlass = if (isBackgroundCardExpectedVisible()) 1f else 0f
        glassPresence = expLerp(glassPresence, targetGlass, 14f, dt)
        val targetLift = if (isDragging) 1f else 0f
        dragLiftProgress = expLerp(dragLiftProgress, targetLift, 18f, dt)

        if (rippleAlpha > 0.005f && pressedButtonIndex < 0) {
            rippleAlpha = expLerp(rippleAlpha, 0f, 12f, dt)
            if (rippleAlpha < 0.006f) {
                rippleAlpha = 0f
                rippleButtonIndex = -1
            }
        }

        if (lineTransitionProgress < 1f) {
            val elapsed = (SystemClock.uptimeMillis() - lineTransitionStartMs).coerceAtLeast(0L)
            lineTransitionProgress = (elapsed / LINE_TRANSITION_MS).coerceIn(0f, 1f)
            if (lineTransitionProgress >= 1f) {
                outgoingPrimary = ""
                outgoingSecondary = ""
            }
        }

        val alphaSettled = abs(currentAlpha - targetAlpha) < 0.004f
        val colorSettled = currentAccentArgb == target.accentArgb
        val controlsSettled = abs(controlsProgress - targetControls) < 0.004f
        val glassSettled = abs(glassPresence - targetGlass) < 0.004f
        val liftSettled = abs(dragLiftProgress - targetLift) < 0.004f
        val lineSettled = lineTransitionProgress >= 0.999f
        val rippleSettled = rippleAlpha <= 0.005f && pressedButtonIndex < 0

        if (alphaSettled) currentAlpha = targetAlpha
        if (controlsSettled) controlsProgress = targetControls
        if (glassSettled) glassPresence = targetGlass
        if (liftSettled) dragLiftProgress = targetLift

        if (currentAlpha <= 0.003f && !target.visible) {
            if (visibility != GONE) visibility = GONE
            return
        }
        invalidate()

        val needsContinuousScroll = target.visible && target.isPlaying && isPrimaryTextOverflowing()
        if (!alphaSettled || !colorSettled || !controlsSettled || !glassSettled ||
            !liftSettled || !lineSettled || !rippleSettled || needsContinuousScroll
        ) {
            animating = true
            postOnAnimation(frameRunnable)
        }
    }

    private fun isPrimaryTextOverflowing(): Boolean {
        val text = target.primaryText
        if (text.isEmpty() || width <= 0) return false
        val avail = (width - dp(36f)).coerceAtLeast(1f)
        primaryPaint.textSize = sp(config.fontSizeSp)
        return primaryPaint.measureText(text) > avail
    }

    private fun interpolatedPositionMs(): Long {
        if (!target.isPlaying || target.positionAnchorElapsedMs <= 0L) return target.positionMs
        val elapsed = (SystemClock.elapsedRealtime() - target.positionAnchorElapsedMs).coerceIn(0L, 10_000L)
        return (target.positionMs + (elapsed * target.playbackSpeed).roundToInt()).coerceAtLeast(0L)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (config.locked || !target.visible) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawY = event.rawY
                isDragging = false
                pressedButtonIndex = findToolbarButtonAt(event.x, event.y)
                if (pressedButtonIndex >= 0) {
                    rippleButtonIndex = pressedButtonIndex
                    rippleAlpha = 1f
                    resetControlsAutoHideTimer()
                    scheduleAnimation()
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!isDragging && (abs(dy) > touchSlop || abs(dx) > touchSlop * 1.25f)) {
                    isDragging = true
                    pressedButtonIndex = -1
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    removeCallbacks(autoHideControlsRunnable)
                    notifyCardVisibilityIfChanged()
                    scheduleAnimation()
                }
                if (isDragging) {
                    val stepY = event.rawY - lastRawY
                    lastRawY = event.rawY
                    if (abs(stepY) > 0.25f) callbacks.onDragVerticalDelta(stepY)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (isDragging) {
                    isDragging = false
                    callbacks.onDragFinished()
                    if (controlsExpanded) resetControlsAutoHideTimer()
                    notifyCardVisibilityIfChanged()
                    scheduleAnimation()
                } else {
                    val hitIdx = findToolbarButtonAt(event.x, event.y)
                    if (pressedButtonIndex >= 0 && hitIdx == pressedButtonIndex) {
                        val action = CONTROL_ACTIONS[hitIdx]
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        callbacks.onControlAction(action)
                        if (action != FloatingLyricsControlAction.LOCK && action != FloatingLyricsControlAction.CLOSE) {
                            resetControlsAutoHideTimer()
                        }
                    } else {
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        setControlsExpanded(!controlsExpanded)
                    }
                }
                pressedButtonIndex = -1
                scheduleAnimation()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (isDragging) {
                    isDragging = false
                    callbacks.onDragFinished()
                    notifyCardVisibilityIfChanged()
                }
                pressedButtonIndex = -1
                scheduleAnimation()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun findToolbarButtonAt(x: Float, y: Float): Int {
        if (controlsProgress < 0.45f) return -1
        for (i in buttonRects.indices) {
            if (buttonRects[i].contains(x, y)) return i
        }
        return -1
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (currentAlpha <= 0.003f || width <= 0 || height <= 0) return

        val opacityFactor = (config.opacityPercent / 100f).coerceIn(0.35f, 1f)
        val masterAlpha = (currentAlpha * opacityFactor).coerceIn(0f, 1f)

        val primaryTextPx = sp(config.fontSizeSp)
        val secondaryTextPx = primaryTextPx * 0.78f
        primaryPaint.textSize = primaryTextPx
        primaryStrokePaint.textSize = primaryTextPx
        primaryStrokePaint.strokeWidth = dp(2.2f)
        secondaryPaint.textSize = secondaryTextPx
        secondaryStrokePaint.textSize = secondaryTextPx
        secondaryStrokePaint.strokeWidth = dp(1.7f)

        val primaryFm = primaryPaint.fontMetrics
        val primaryLineH = primaryFm.descent - primaryFm.ascent
        val dualLine = config.lineMode == FloatingLyricsLineMode.DUAL_LINE
        val secondaryFm = secondaryPaint.fontMetrics
        val secondaryLineH = if (dualLine) secondaryFm.descent - secondaryFm.ascent else 0f
        val lineGap = if (dualLine) dp(4f) else 0f

        val cardPadTop = dp(12f)
        val lyricsBlockHeight = primaryLineH + (if (dualLine) lineGap + secondaryLineH else 0f)

        cardRect.set(0f, 0f, width.toFloat(), height.toFloat())
        val cornerRadiusPx = dp(FLOATING_CORNER_RADIUS_DP.toFloat())
            .coerceAtMost(min(cardRect.width(), cardRect.height()) * 0.5f)
        syncOutlineIfChanged(cardRect, cornerRadiusPx)

        if (glassPresence > 0.01f) {
            drawBackground(canvas, cardRect, cornerRadiusPx, masterAlpha * glassPresence)
        }

        val textPaddingH = dp(16f)
        val textLeft = cardRect.left + textPaddingH
        val textRight = cardRect.right - textPaddingH
        val textWidth = (textRight - textLeft).coerceAtLeast(1f)
        val lyricsTop = cardRect.top + cardPadTop
        val primaryBaseline = lyricsTop - primaryFm.ascent
        val secondaryBaseline = lyricsTop + primaryLineH + lineGap - secondaryFm.ascent

        clipRect.set(textLeft - dp(4f), cardRect.top + dp(3f), textRight + dp(4f), lyricsTop + lyricsBlockHeight + dp(6f))
        val saveTextClip = canvas.save()
        canvas.clipRect(clipRect)

        val posMs = interpolatedPositionMs()
        val t = easeOutCubic(lineTransitionProgress)

        if (outgoingPrimary.isNotEmpty() && lineTransitionProgress < 0.999f) {
            val outAlpha = masterAlpha * (1f - t)
            val outOffsetY = -dp(11f) * t
            val outScale = 1f - 0.04f * t
            if (outAlpha > 0.01f) {
                val saveOut = canvas.save()
                canvas.translate(0f, outOffsetY)
                canvas.scale(outScale, outScale, cardRect.centerX(), primaryBaseline)
                drawPrimaryLine(
                    canvas, outgoingPrimary, 0L, 0L, posMs, textLeft, textWidth,
                    primaryBaseline, outAlpha, false,
                )
                if (dualLine && outgoingSecondary.isNotEmpty()) {
                    drawSecondaryLine(
                        canvas, outgoingSecondary, outgoingSecondaryIsTranslation,
                        textLeft, textWidth, secondaryBaseline, outAlpha,
                    )
                }
                canvas.restoreToCount(saveOut)
            }
        }

        val inAlpha = masterAlpha * (if (lineTransitionProgress < 1f) t else 1f)
        val inOffsetY = if (lineTransitionProgress < 1f) dp(12f) * (1f - t) else 0f
        val inScale = if (lineTransitionProgress < 1f) 0.96f + 0.04f * t else 1f
        if (inAlpha > 0.01f && target.primaryText.isNotEmpty()) {
            val saveIn = canvas.save()
            canvas.translate(0f, inOffsetY)
            canvas.scale(inScale, inScale, cardRect.centerX(), primaryBaseline)
            drawPrimaryLine(
                canvas, target.primaryText, target.activeLineStartMs, target.activeLineEndMs,
                posMs, textLeft, textWidth, primaryBaseline, inAlpha, target.isFallbackTitle,
            )
            if (dualLine && target.secondaryText.isNotEmpty()) {
                drawSecondaryLine(
                    canvas, target.secondaryText, target.secondaryIsTranslation,
                    textLeft, textWidth, secondaryBaseline, inAlpha,
                )
            }
            canvas.restoreToCount(saveIn)
        }
        canvas.restoreToCount(saveTextClip)

        if (controlsProgress > 0.03f && !config.locked) {
            val toolbarTop = lyricsTop + lyricsBlockHeight + dp(8f)
            drawControlToolbar(
                canvas,
                cardRect.left + dp(10f),
                cardRect.right - dp(10f),
                toolbarTop,
                cardRect.bottom - dp(5f),
                currentAlpha * controlsProgress,
            )
        }
    }

    private fun syncOutlineIfChanged(rect: RectF, radius: Float) {
        if (abs(outlineRect.left - rect.left) > 0.5f ||
            abs(outlineRect.top - rect.top) > 0.5f ||
            abs(outlineRect.right - rect.right) > 0.5f ||
            abs(outlineRect.bottom - rect.bottom) > 0.5f ||
            abs(outlineRadiusPx - radius) > 0.5f
        ) {
            outlineRect.set(rect)
            outlineRadiusPx = radius
            invalidateOutline()
        }
    }

    /** 固定深色 + 30% 背景不透明度 + 11% 白色边框，无高光。 */
    private fun drawBackground(canvas: Canvas, rect: RectF, cornerRadiusPx: Float, presenceAlpha: Float) {
        val fillAlpha = (FLOATING_BACKGROUND_OPACITY_PERCENT / 100f * presenceAlpha).coerceIn(0f, 0.9f)
        if (fillAlpha > 0.005f) {
            surfaceFillPaint.color = withAlpha(FLOATING_SURFACE_COLOR, fillAlpha)
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, surfaceFillPaint)
        }
        if (FLOATING_BORDER_OPACITY_PERCENT > 0) {
            borderPaint.strokeWidth = dp(0.9f)
            borderPaint.color = withAlpha(Color.WHITE, FLOATING_BORDER_OPACITY_PERCENT / 100f * presenceAlpha)
            canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, borderPaint)
        }

        val handleVisibility = max(controlsProgress, dragLiftProgress) * presenceAlpha
        if (handleVisibility > 0.05f) {
            val pillW = dp(30f)
            val pillH = dp(3f)
            val pillTop = rect.top + dp(5f)
            handlePaint.color = withAlpha(Color.WHITE, handleVisibility * 0.34f)
            canvas.drawRoundRect(
                rect.centerX() - pillW / 2f, pillTop,
                rect.centerX() + pillW / 2f, pillTop + pillH,
                pillH / 2f, pillH / 2f, handlePaint,
            )
        }
    }

    private fun drawPrimaryLine(
        canvas: Canvas,
        text: String,
        lineStartMs: Long,
        lineEndMs: Long,
        posMs: Long,
        left: Float,
        availWidth: Float,
        baseline: Float,
        alpha: Float,
        isFallback: Boolean,
    ) {
        val textWidth = primaryPaint.measureText(text)
        val lineFraction = when {
            lineEndMs > lineStartMs -> ((posMs - lineStartMs).toFloat() / (lineEndMs - lineStartMs).toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
        val startX = if (textWidth > availWidth) {
            val overflow = textWidth - availWidth
            val panFraction = ((lineFraction - 0.22f) / 0.62f).coerceIn(0f, 1f)
            left - overflow * smoothStep(panFraction)
        } else {
            when (config.alignment) {
                FloatingLyricsAlignment.LEFT -> left
                FloatingLyricsAlignment.CENTER -> left + (availWidth - textWidth) / 2f
                FloatingLyricsAlignment.RIGHT -> left + availWidth - textWidth
            }
        }

        val activeColor = resolvePrimaryActiveColor(isFallback)
        val litColor = withAlpha(activeColor, alpha)

        if (config.textShadow) {
            primaryStrokePaint.color = withAlpha(0xFF06080E.toInt(), alpha * 0.56f)
            primaryStrokePaint.setShadowLayer(
                dp(4.8f), 0f, dp(1.4f),
                Color.argb((alpha * 165f).roundToInt().coerceIn(0, 200), 0, 0, 0),
            )
            canvas.drawText(text, startX, baseline, primaryStrokePaint)
            primaryPaint.setShadowLayer(
                dp(4f), 0f, dp(1.2f),
                Color.argb((alpha * 120f).roundToInt().coerceIn(0, 150), 0, 0, 0),
            )
        } else {
            primaryPaint.clearShadowLayer()
        }
        primaryPaint.color = litColor
        canvas.drawText(text, startX, baseline, primaryPaint)
        primaryPaint.clearShadowLayer()
    }

    private fun drawSecondaryLine(
        canvas: Canvas,
        text: String,
        isTranslation: Boolean,
        left: Float,
        availWidth: Float,
        baseline: Float,
        alpha: Float,
    ) {
        val display = TextUtils.ellipsize(text, secondaryPaint, availWidth, TextUtils.TruncateAt.END).toString()
        val textWidth = secondaryPaint.measureText(display)
        val startX = when (config.alignment) {
            FloatingLyricsAlignment.LEFT -> left
            FloatingLyricsAlignment.CENTER -> left + (availWidth - textWidth) / 2f
            FloatingLyricsAlignment.RIGHT -> left + availWidth - textWidth
        }

        if (config.textShadow) {
            secondaryStrokePaint.color = withAlpha(0xFF06080E.toInt(), alpha * 0.46f)
            secondaryStrokePaint.setShadowLayer(
                dp(3.5f), 0f, dp(1.1f),
                Color.argb((alpha * 140f).roundToInt().coerceIn(0, 175), 0, 0, 0),
            )
            canvas.drawText(display, startX, baseline, secondaryStrokePaint)
            secondaryPaint.setShadowLayer(
                dp(3f), 0f, dp(1f),
                Color.argb((alpha * 110f).roundToInt().coerceIn(0, 140), 0, 0, 0),
            )
        } else {
            secondaryPaint.clearShadowLayer()
        }
        val secondaryAlpha = alpha * (if (isTranslation) 0.84f else 0.64f)
        secondaryPaint.color = withAlpha(Color.WHITE, secondaryAlpha)
        canvas.drawText(display, startX, baseline, secondaryPaint)
        secondaryPaint.clearShadowLayer()
    }

    private fun drawControlToolbar(
        canvas: Canvas,
        left: Float,
        right: Float,
        top: Float,
        bottom: Float,
        alpha: Float,
    ) {
        if (bottom <= top + dp(8f)) return
        val rowTop = top + dp(3f)
        val rowHeight = (bottom - rowTop).coerceAtLeast(dp(24f))
        val slotW = (right - left) / CONTROL_ACTIONS.size.toFloat()
        val iconSize = min(dp(ICON_SIZE_DP), rowHeight * 0.78f)

        val iconColor = withAlpha(Color.WHITE, alpha * 0.92f)
        val accentIconColor = withAlpha(resolvePrimaryActiveColor(false), alpha)

        for (i in CONTROL_ACTIONS.indices) {
            val btnLeft = left + slotW * i
            buttonRects[i].set(btnLeft, rowTop, btnLeft + slotW, bottom)
            val cx = buttonRects[i].centerX()
            val cy = buttonRects[i].centerY()

            if (i == rippleButtonIndex && rippleAlpha > 0.01f) {
                val r = min(slotW, rowHeight) * 0.44f
                ripplePaint.color = withAlpha(Color.WHITE, alpha * rippleAlpha * 0.22f)
                canvas.drawCircle(cx, cy, r, ripplePaint)
            }

            val action = CONTROL_ACTIONS[i]
            val tint = if (action == FloatingLyricsControlAction.PLAY_PAUSE) accentIconColor else iconColor
            val iconKey = when (action) {
                FloatingLyricsControlAction.LOCK -> "lock"
                FloatingLyricsControlAction.PREV -> "prev"
                FloatingLyricsControlAction.PLAY_PAUSE -> if (target.isPlaying) "pause" else "play"
                FloatingLyricsControlAction.NEXT -> "next"
                FloatingLyricsControlAction.FONT_DEC -> "font_dec"
                FloatingLyricsControlAction.FONT_INC -> "font_inc"
                FloatingLyricsControlAction.CLOSE -> "close"
            }
            if (iconKey == "font_dec") {
                drawMinusIcon(canvas, cx, cy, iconSize, tint)
            } else {
                drawMiuixIcon(canvas, iconKey, cx, cy, iconSize, tint)
            }
        }
    }

    private fun drawMinusIcon(canvas: Canvas, cx: Float, cy: Float, sizePx: Float, color: Int) {
        val barW = sizePx * 0.56f
        val barH = sizePx * 0.10f
        iconFillPaint.color = color
        canvas.drawRoundRect(
            cx - barW / 2f, cy - barH / 2f,
            cx + barW / 2f, cy + barH / 2f,
            barH / 2f, barH / 2f, iconFillPaint,
        )
    }

    private fun drawMiuixIcon(canvas: Canvas, key: String, cx: Float, cy: Float, sizePx: Float, color: Int) {
        val icon = MIUIX_ICONS[key] ?: return
        val bounds = iconBounds[key] ?: return
        val scale = min(sizePx / bounds.width().coerceAtLeast(1f), sizePx / bounds.height().coerceAtLeast(1f))
        val save = canvas.save()
        canvas.translate(
            cx - bounds.centerX() * scale,
            cy - bounds.centerY() * scale,
        )
        canvas.scale(scale, scale)
        iconFillPaint.color = color
        canvas.drawPath(icon, iconFillPaint)
        canvas.restoreToCount(save)
    }

    private fun resolvePrimaryActiveColor(isFallback: Boolean): Int {
        if (isFallback) return Color.WHITE
        return when (config.colorMode) {
            FloatingLyricsColorMode.CLASSIC_WHITE -> Color.WHITE
            FloatingLyricsColorMode.FOLLOW_COVER,
            FloatingLyricsColorMode.FOLLOW_THEME,
            FloatingLyricsColorMode.CUSTOM -> blendArgb(currentAccentArgb, Color.WHITE, 0.24f)
        }
    }

    private fun dp(value: Float): Float = value * density
    private fun sp(value: Float): Float = value * density * fontScale

    companion object {
        private const val TOOLBAR_HEIGHT_DP = 40f
        private const val ICON_SIZE_DP = 16f
        private const val CONTROLS_AUTO_HIDE_MS = 4_500L
        private const val LINE_TRANSITION_MS = 300f

        private val CONTROL_ACTIONS = arrayOf(
            FloatingLyricsControlAction.LOCK,
            FloatingLyricsControlAction.PREV,
            FloatingLyricsControlAction.PLAY_PAUSE,
            FloatingLyricsControlAction.NEXT,
            FloatingLyricsControlAction.FONT_DEC,
            FloatingLyricsControlAction.FONT_INC,
            FloatingLyricsControlAction.CLOSE,
        )

        /** MIUIX Symbol 图标统一 20dp 渲染，浮窗内不再保留设置按钮。 */
        private val MIUIX_ICONS: Map<String, Path> = linkedMapOf(
            "lock" to iconPath(MiuixIcons.Symbol.Lock.toImageVector()),
            "prev" to iconPath(MiuixIcons.Symbol.JumpNext.toImageVector()),
            "play" to iconPath(MiuixIcons.Symbol.Play.toImageVector()),
            "pause" to iconPath(MiuixIcons.Symbol.Pause.toImageVector()),
            "next" to iconPath(MiuixIcons.Symbol.JumpPrevious.toImageVector()),
            "font_inc" to iconPath(MiuixIcons.Symbol.Add.toImageVector()),
            "close" to iconPath(MiuixIcons.Symbol.Close1.toImageVector()),
        )

        private val iconBounds: Map<String, RectF> = MIUIX_ICONS.mapValues { (_, path) ->
            RectF().also { path.computeBounds(it, true) }
        }

        /** MIUIX Symbol 的 PathNode 只含 MoveTo/LineTo/QuadTo/Close，直接转为 Android Path。 */
        private fun iconPath(vector: ImageVector): Path {
            val path = Path()
            var cx = 0f
            var cy = 0f
            var ctrlX = 0f
            var ctrlY = 0f
            fun append(node: VectorNode) {
                when (node) {
                    is VectorGroup -> {
                        if (node.translationX == 0f && node.translationY == 0f &&
                            node.scaleX == 1f && node.scaleY == 1f && node.rotation == 0f
                        ) {
                            for (child in node) append(child)
                        }
                    }
                    is VectorPath -> {
                        path.fillType = when (node.pathFillType) {
                            PathFillType.EvenOdd -> Path.FillType.EVEN_ODD
                            else -> Path.FillType.WINDING
                        }
                        for (command in node.pathData) {
                            when (command) {
                                is PathNode.MoveTo -> {
                                    path.moveTo(command.x, command.y)
                                    cx = command.x
                                    cy = command.y
                                }
                                is PathNode.RelativeMoveTo -> {
                                    cx += command.dx
                                    cy += command.dy
                                    path.moveTo(cx, cy)
                                }
                                is PathNode.LineTo -> {
                                    path.lineTo(command.x, command.y)
                                    cx = command.x
                                    cy = command.y
                                }
                                is PathNode.RelativeLineTo -> {
                                    cx += command.dx
                                    cy += command.dy
                                    path.lineTo(cx, cy)
                                }
                                is PathNode.HorizontalTo -> {
                                    cx = command.x
                                    path.lineTo(cx, cy)
                                }
                                is PathNode.RelativeHorizontalTo -> {
                                    cx += command.dx
                                    path.lineTo(cx, cy)
                                }
                                is PathNode.VerticalTo -> {
                                    cy = command.y
                                    path.lineTo(cx, cy)
                                }
                                is PathNode.RelativeVerticalTo -> {
                                    cy += command.dy
                                    path.lineTo(cx, cy)
                                }
                                is PathNode.QuadTo -> {
                                    path.quadTo(command.x1, command.y1, command.x2, command.y2)
                                    ctrlX = command.x1
                                    ctrlY = command.y1
                                    cx = command.x2
                                    cy = command.y2
                                }
                                is PathNode.RelativeQuadTo -> {
                                    ctrlX = cx + command.dx1
                                    ctrlY = cy + command.dy1
                                    cx += command.dx2
                                    cy += command.dy2
                                    path.quadTo(ctrlX, ctrlY, cx, cy)
                                }
                                is PathNode.CurveTo -> {
                                    path.cubicTo(command.x1, command.y1, command.x2, command.y2, command.x3, command.y3)
                                    ctrlX = command.x2
                                    ctrlY = command.y2
                                    cx = command.x3
                                    cy = command.y3
                                }
                                is PathNode.RelativeCurveTo -> {
                                    val x1 = cx + command.dx1
                                    val y1 = cy + command.dy1
                                    val x2 = cx + command.dx2
                                    val y2 = cy + command.dy2
                                    cx += command.dx3
                                    cy += command.dy3
                                    path.cubicTo(x1, y1, x2, y2, cx, cy)
                                    ctrlX = x2
                                    ctrlY = y2
                                }
                                is PathNode.ReflectiveQuadTo -> {
                                    ctrlX = 2f * cx - ctrlX
                                    ctrlY = 2f * cy - ctrlY
                                    path.quadTo(ctrlX, ctrlY, command.x, command.y)
                                    cx = command.x
                                    cy = command.y
                                }
                                is PathNode.RelativeReflectiveQuadTo -> {
                                    ctrlX = 2f * cx - ctrlX
                                    ctrlY = 2f * cy - ctrlY
                                    cx += command.dx
                                    cy += command.dy
                                    path.quadTo(ctrlX, ctrlY, cx, cy)
                                }
                                is PathNode.Close -> path.close()
                                is PathNode.ArcTo, is PathNode.RelativeArcTo,
                                is PathNode.ReflectiveCurveTo, is PathNode.RelativeReflectiveCurveTo,
                                -> Unit
                            }
                        }
                    }
                }
            }
            append(vector.root)
            return path
        }
    }
}

private fun expLerp(current: Float, target: Float, rate: Float, dt: Float): Float =
    current + (target - current) * (1f - exp(-rate * dt))

private fun smoothStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

private fun withAlpha(argb: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return (a shl 24) or (argb and 0x00FFFFFF)
}

private fun blendArgb(from: Int, to: Int, fraction: Float): Int {
    val t = fraction.coerceIn(0f, 1f)
    val sr = (from ushr 16) and 0xFF
    val sg = (from ushr 8) and 0xFF
    val sb = from and 0xFF
    val er = (to ushr 16) and 0xFF
    val eg = (to ushr 8) and 0xFF
    val eb = to and 0xFF
    val r = (sr + (er - sr) * t).roundToInt().coerceIn(0, 255)
    val g = (sg + (eg - sg) * t).roundToInt().coerceIn(0, 255)
    val b = (sb + (eb - sb) * t).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

private fun lerpArgb(start: Int, end: Int, fraction: Float): Int = blendArgb(start, end, fraction)
