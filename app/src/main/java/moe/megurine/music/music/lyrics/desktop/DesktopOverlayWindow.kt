package moe.megurine.music.music.lyrics.desktop

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.hardware.input.InputManager
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import moe.megurine.music.R
import moe.megurine.music.music.MusicSettings
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Ported from LuoH-AN/lyrics-android OverlayWindow (including OverlayTouchMode).
 * Uses our app's WindowManager geometry, MIUIX-styled chrome and MusicLibrary settings.
 */
@SuppressLint("ClickableViewAccessibility", "InflateParams")
internal class DesktopOverlayWindow(
    private val context: Context,
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
    private val onLock: () -> Unit,
    private val onClose: () -> Unit,
    private val onUnlockByLongPress: () -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val geometry = DesktopOverlayGeometry(context, windowManager)
    private val prefs: SharedPreferences =
        context.getSharedPreferences("megurine_desktop_lyric_overlay", Context.MODE_PRIVATE)

    private var root: FrameLayout? = null
    private var content: FrameLayout? = null
    private var chrome: LinearLayout? = null
    private var dragArea: View? = null
    private var lockButton: ImageButton? = null
    private var lyrics: CompactLyricsView? = null
    private var lp: WindowManager.LayoutParams? = null
    private var chromeHideTask: Runnable? = null
    private var longPressUnlockTask: Runnable? = null

    private var positionLocked = false
    private var clickThrough = false
    private var autoHideMenu = true
    private var keepScreenOn = false
    private var nativeContentHeight = 0
    private var lastDisplayWidth = 0
    private var lastDisplayHeight = 0
    private var currentSettings: MusicSettings? = null
    private var appliedWidthPercent = -1

    // Pending content is applied before the window view is attached, so the first frame
    // already has the correct lyric height and position (no open-time jump).
    private var pendingDocument: DesktopLyricDocument? = null
    private var pendingMessage = ""
    private var pendingDurationMs = 0L
    private var pendingPlayback: PendingPlayback? = null

    private data class PendingPlayback(
        val key: String,
        val positionMs: Long,
        val duration: Long,
        val isPlaying: Boolean,
        val speed: Float,
    )

    val isOpen: Boolean get() = root != null

    fun show(settings: MusicSettings) {
        if (isOpen) return
        applySettings(settings)
        val (screenWidth, screenHeight) = geometry.currentDisplaySize()
        val safe = geometry.currentSafeDisplayBounds(null)
        lastDisplayWidth = screenWidth
        lastDisplayHeight = screenHeight
        val initialWidth = preferredWidth(settings, safe)
        val initialHeight = preferredHeight(safe)
        val size = geometry.fittedOverlaySize(initialWidth, initialHeight, safe)
        val params = WindowManager.LayoutParams(
            size.first, size.second,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            preferredRefreshRate = geometry.highestOverlayRefreshRate()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                setFitInsetsTypes(0)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            x = prefs.getInt(PREF_X, safe.right - size.first - dp(12))
                .coerceIn(safe.left, max(safe.left, safe.right - size.first))
            y = prefs.getInt(PREF_Y, safe.top + dp(96))
                .coerceIn(safe.top, max(safe.top, safe.bottom - size.second))
        }
        lp = params
        appliedWidthPercent = settings.desktopLyricWidthPercent

        val outer = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            setBackgroundColor(Color.TRANSPARENT)
        }
        root = outer
        outer.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                hideChrome(immediate = true)
            }
            false
        }
        outer.setOnApplyWindowInsetsListener { _, insets ->
            mainHandler.post {
                val p = lp ?: return@post
                val bounds = geometry.currentSafeDisplayBounds(outer)
                val x = p.x.coerceIn(bounds.left, max(bounds.left, bounds.right - p.width))
                val y = p.y.coerceIn(bounds.top, max(bounds.top, bounds.bottom - p.height))
                if (x != p.x || y != p.y) {
                    p.x = x; p.y = y
                    try { windowManager.updateViewLayout(outer, p) } catch (_: Exception) {}
                }
            }
            insets
        }

        val contentView = FrameLayout(context).apply {
            clipToOutline = true
            background = overlayBackground()
        }
        content = contentView
        outer.addView(contentView, geometry.contentLayoutParams(params.width, params.height))

        val lyricView = CompactLyricsView(context).apply {
            onContentSizeChanged = { _, _, height ->
                nativeContentHeight = height
                resizeCompactWindow()
            }
        }
        lyrics = lyricView
        // Apply cached document/playback BEFORE attachment so the first measured height is final.
        pendingDocument?.let { lyricView.setDocument(it, pendingMessage, pendingDurationMs) }
        pendingPlayback?.let { lyricView.setPlayback(it.key, it.positionMs, it.duration, it.isPlaying, it.speed) }
        pendingDocument = null
        pendingPlayback = null
        contentView.addView(
            lyricView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        applyAppearance()

        val drag = View(context)
        dragArea = drag
        attachDragHandler(drag)

        val bar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(0xEE242430.toInt())
                setStroke(dp(1), 0x2EFFFFFF.toInt())
            }
        }
        chrome = bar
        val lock = ImageButton(context).apply {
            scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
            background = null
            contentDescription = "锁定桌面歌词"
            setOnClickListener { onLock() }
        }
        lockButton = lock
        val close = ImageButton(context).apply {
            setImageResource(R.drawable.desktop_lyric_close)
            scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
            background = null
            contentDescription = "关闭桌面歌词"
            setOnClickListener { onClose() }
        }
        bar.addView(lock, LinearLayout.LayoutParams(dp(44), dp(40)))
        bar.addView(close, LinearLayout.LayoutParams(dp(44), dp(40)))
        // Chrome floats above the lyric content without changing its height.
        outer.addView(drag, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT,
        ))
        outer.addView(bar, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END,
        ).apply {
            topMargin = dp(4)
            rightMargin = dp(6)
        })
        bar.translationZ = dp(4).toFloat()
        updateLockControl(reveal = false)
        applyTouchMode()
        outer.alpha = 0f
        windowManager.addView(outer, params)
        outer.animate().alpha(1f).setDuration(220).start()
        revealChrome()
    }

    fun applySettings(settings: MusicSettings) {
        currentSettings = settings
        positionLocked = settings.desktopLyricLocked
        clickThrough = settings.desktopLyricClickThrough
        autoHideMenu = settings.desktopLyricAutoHideMenu
        if (isOpen) {
            applyAppearance()
            applyTouchMode()
            if (appliedWidthPercent != settings.desktopLyricWidthPercent) {
                appliedWidthPercent = settings.desktopLyricWidthPercent
                applyWidthPercent(settings)
            }
            resizeCompactWindow()
            updateLockControl(reveal = true)
        }
    }

    fun setDocument(document: DesktopLyricDocument, message: String = "", fallbackDurationMs: Long = 0L) {
        val view = lyrics
        if (view == null) {
            pendingDocument = document
            pendingMessage = message
            pendingDurationMs = fallbackDurationMs
        } else {
            view.setDocument(document, message, fallbackDurationMs)
        }
    }

    fun setPlayback(key: String, positionMs: Long, duration: Long, isPlaying: Boolean, speed: Float) {
        val view = lyrics
        if (view == null) {
            pendingPlayback = PendingPlayback(key, positionMs, duration, isPlaying, speed)
        } else {
            view.setPlayback(key, positionMs, duration, isPlaying, speed)
            setKeepScreenOn(isPlaying)
        }
    }

    fun resetPosition() {
        val outer = root ?: return
        val p = lp ?: return
        val safe = geometry.currentSafeDisplayBounds(outer)
        p.x = (safe.left + (safe.width() - p.width) / 2f).roundToInt()
            .coerceIn(safe.left, max(safe.left, safe.right - p.width))
        p.y = (safe.top + dp(96)).coerceIn(safe.top, max(safe.top, safe.bottom - p.height))
        try { windowManager.updateViewLayout(outer, p) } catch (_: Exception) {}
        saveGeometry(p)
    }

    fun adaptToDisplay() {
        val outer = root ?: return
        val p = lp ?: return
        val (screenWidth, screenHeight) = geometry.currentDisplaySize()
        val safe = geometry.currentSafeDisplayBounds(outer)
        val prevW = max(1, lastDisplayWidth)
        val prevH = max(1, lastDisplayHeight)
        val centerX = (p.x + p.width / 2f) / prevW
        val centerY = (p.y + p.height / 2f) / prevH
        val settings = currentSettings ?: return
        val desiredWidth = (safe.width() * settings.desktopLyricWidthPercent / 100f).roundToInt()
        val size = geometry.fittedOverlaySize(desiredWidth, desiredCompactHeight(), safe)
        p.width = size.first
        p.height = size.second
        p.preferredRefreshRate = geometry.highestOverlayRefreshRate()
        p.x = (centerX * screenWidth - p.width / 2f).roundToInt()
            .coerceIn(safe.left, max(safe.left, safe.right - p.width))
        p.y = (centerY * screenHeight - p.height / 2f).roundToInt()
            .coerceIn(safe.top, max(safe.top, safe.bottom - p.height))
        lastDisplayWidth = screenWidth
        lastDisplayHeight = screenHeight
        saveGeometry(p)
        content?.layoutParams = geometry.contentLayoutParams(p.width, p.height)
        try { windowManager.updateViewLayout(outer, p) } catch (_: Exception) {}
    }

    fun close() {
        val outer = root ?: return
        chromeHideTask?.let(mainHandler::removeCallbacks)
        longPressUnlockTask?.let(mainHandler::removeCallbacks)
        chromeHideTask = null
        longPressUnlockTask = null
        try { windowManager.removeView(outer) } catch (_: Exception) {}
        root = null
        content = null
        chrome = null
        dragArea = null
        lockButton = null
        lyrics = null
        lp = null
        appliedWidthPercent = -1
        pendingDocument = null
        pendingPlayback = null
    }

    private fun attachDragHandler(dragArea: View) {
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        dragArea.setOnTouchListener { _, event ->
            val p = lp ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (positionLocked) {
                        if (clickThrough) return@setOnTouchListener false
                        // Locked + long-press unlock: consume only to detect a long press.
                        longPressUnlockTask?.let(mainHandler::removeCallbacks)
                        longPressUnlockTask = Runnable {
                            onUnlockByLongPress()
                            revealChrome()
                        }
                        mainHandler.postDelayed(longPressUnlockTask!!, 650L)
                        downRawX = event.rawX
                        downRawY = event.rawY
                        return@setOnTouchListener true
                    }
                    chromeWasVisible = chrome?.visibility == View.VISIBLE && (chrome?.alpha ?: 0f) > 0.05f
                    hideChrome(immediate = true)
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downX = p.x
                    downY = p.y
                    moving = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (positionLocked) {
                        if (clickThrough) return@setOnTouchListener false
                        if (abs(event.rawX - downRawX) > touchSlop || abs(event.rawY - downRawY) > touchSlop) {
                            longPressUnlockTask?.let(mainHandler::removeCallbacks)
                            longPressUnlockTask = null
                        }
                        return@setOnTouchListener true
                    }
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!moving && max(abs(dx), abs(dy)) <= touchSlop) return@setOnTouchListener true
                    moving = true
                    val safe = geometry.currentSafeDisplayBounds(root)
                    p.x = (downX + dx).roundToInt().coerceIn(safe.left, max(safe.left, safe.right - p.width))
                    p.y = (downY + dy).roundToInt().coerceIn(safe.top, max(safe.top, safe.bottom - p.height))
                    root?.let { try { windowManager.updateViewLayout(it, p) } catch (_: Exception) {} }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    longPressUnlockTask?.let(mainHandler::removeCallbacks)
                    longPressUnlockTask = null
                    if (positionLocked) {
                        return@setOnTouchListener !clickThrough
                    }
                    val wasMoving = moving
                    if (wasMoving) saveGeometry(p)
                    moving = false
                    // Tap toggles chrome: visible -> dismiss immediately; hidden -> show for 3.5s.
                    // After a drag, show chrome again so lock/close remain reachable.
                    if (wasMoving || !chromeWasVisible) revealChrome()
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    longPressUnlockTask?.let(mainHandler::removeCallbacks)
                    longPressUnlockTask = null
                    if (positionLocked) return@setOnTouchListener !clickThrough
                    moving = false
                    revealChrome()
                    true
                }
                MotionEvent.ACTION_OUTSIDE -> {
                    // Tapping anywhere outside the lyric window dismisses the chrome immediately.
                    hideChrome(immediate = true)
                    false
                }
                else -> false
            }
        }
    }

    private var downRawX = 0f
    private var downRawY = 0f
    private var downX = 0
    private var downY = 0
    private var moving = false
    private var chromeWasVisible = false

    /**
     * Ported from lyrics-android OverlayTouchMode:
     * A locked lyric window passes every touch through, including its transparent areas.
     * Android 12+ blocks touches through opaque overlays even with FLAG_NOT_TOUCHABLE,
     * so the window alpha must also respect maximumObscuringOpacityForTouch.
     */
    private fun applyTouchMode() {
        val p = lp ?: return
        val maximumOpacity = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                context.getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch
            } catch (_: Exception) {
                null
            }
        } else null
        val touchThrough = positionLocked && clickThrough
        p.flags = if (touchThrough) {
            p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        }
        p.alpha = if (touchThrough && maximumOpacity != null) {
            maximumOpacity.coerceIn(0f, 1f)
        } else 1f
        root?.takeIf { it.isAttachedToWindow }?.let {
            try { windowManager.updateViewLayout(it, p) } catch (_: Exception) {}
        }
    }

    private fun revealChrome(retainMs: Long = 3_500L) {
        val bar = chrome ?: return
        chromeHideTask?.let(mainHandler::removeCallbacks)
        bar.animate().cancel()
        if (positionLocked) {
            hideChrome(immediate = true)
            return
        }
        bar.visibility = View.VISIBLE
        bar.alpha = 0f
        bar.animate().alpha(1f).setDuration(180).start()
        if (!autoHideMenu) return
        val task = Runnable { hideChrome() }
        chromeHideTask = task
        mainHandler.postDelayed(task, retainMs)
    }

    private fun hideChrome(immediate: Boolean = false) {
        val bar = chrome ?: return
        chromeHideTask?.let(mainHandler::removeCallbacks)
        chromeHideTask = null
        bar.animate().cancel()
        if (immediate) {
            bar.alpha = 0f
            bar.visibility = View.INVISIBLE
            return
        }
        bar.animate().alpha(0f).setDuration(220).withEndAction {
            if (chromeHideTask == null) bar.visibility = View.INVISIBLE
        }.start()
    }

    private fun updateLockControl(reveal: Boolean = true) {
        lockButton?.apply {
            setImageResource(
                if (positionLocked) R.drawable.desktop_lyric_lock else R.drawable.desktop_lyric_unlock,
            )
            contentDescription = if (positionLocked) "解锁桌面歌词" else "锁定桌面歌词"
        }
        if (reveal) revealChrome()
    }

    private fun overlayBackground(): GradientDrawable {
        val s = currentSettings
        return DesktopLyricAppearance.background(
            context,
            s?.desktopLyricBackground ?: DesktopLyricAppearance.BACKGROUND_LOW,
            DesktopLyricAppearance.parseColor(s?.desktopLyricTextColor),
            s?.desktopLyricBackgroundOpacity ?: DesktopLyricAppearance.DEFAULT_BACKGROUND_OPACITY,
            s?.desktopLyricCornerRadius ?: DesktopLyricAppearance.DEFAULT_CORNER_RADIUS,
        )
    }

    private fun applyAppearance() {
        val s = currentSettings ?: return
        val color = DesktopLyricAppearance.parseColor(s.desktopLyricTextColor)
        content?.background = overlayBackground()
        // Overall opacity applies to the lyric content (background + text), keeping chrome legible.
        content?.alpha = s.desktopLyricOpacity.coerceIn(0.35f, 1f)
        val scale = (s.desktopLyricFontSize / 20f * 100f).roundToInt().coerceIn(35, 150)
        lyrics?.setAppearance(
            percent = scale,
            color = color,
            mode = s.desktopLyricTranslationMode,
            contextBefore = s.desktopLyricContextBefore,
            contextAfter = s.desktopLyricContextAfter,
            weight = s.desktopLyricFontWeight,
            style = DesktopOverlayTextStyle(
                alignment = s.desktopLyricAlign,
                gradientEnd = if (s.desktopLyricGradient) {
                    DesktopLyricAppearance.parseColor(s.desktopLyricGradientEnd)
                } else null,
                gradientVertical = s.desktopLyricGradientVertical,
            ),
        )
    }

    private fun preferredWidth(settings: MusicSettings, safe: android.graphics.Rect): Int {
        val stored = prefs.getInt(PREF_WIDTH, -1)
        val expected = (safe.width() * settings.desktopLyricWidthPercent / 100f).roundToInt()
        return if (stored > 0 && abs(stored - expected) <= dp(24)) {
            stored.coerceIn(dp(160), safe.width())
        } else expected
    }

    private fun preferredHeight(safe: android.graphics.Rect): Int {
        val stored = prefs.getInt(PREF_HEIGHT, -1)
        val hint = if (nativeContentHeight > 0) nativeContentHeight else desiredCompactHeight()
        return if (stored > 0 && abs(stored - hint) <= dp(40)) stored else hint
    }

    private fun applyWidthPercent(settings: MusicSettings) {
        val outer = root ?: return
        val p = lp ?: return
        val safe = geometry.currentSafeDisplayBounds(outer)
        val desiredWidth = (safe.width() * settings.desktopLyricWidthPercent / 100f).roundToInt()
        val size = geometry.fittedOverlaySize(desiredWidth, desiredCompactHeight(), safe)
        p.width = size.first
        p.x = p.x.coerceIn(safe.left, max(safe.left, safe.right - p.width))
        content?.layoutParams = geometry.contentLayoutParams(p.width, p.height)
        if (outer.isAttachedToWindow) try { windowManager.updateViewLayout(outer, p) } catch (_: Exception) {}
        saveGeometry(p)
    }

    private fun desiredCompactHeight(): Int {
        if (nativeContentHeight > 0) return nativeContentHeight
        val s = currentSettings ?: return dp(64)
        val secondary = s.desktopLyricContextBefore + s.desktopLyricContextAfter +
            (if (s.desktopLyricTranslationMode == DesktopLyricAppearance.TRANSLATION_BILINGUAL) 1 else 0)
        val scale = s.desktopLyricFontSize / 20f
        return dp(ceil(12f + (34.5f + 26.45f * secondary) * scale).toInt().coerceAtLeast(48))
    }

    private fun resizeCompactWindow() {
        val outer = root ?: return
        val p = lp ?: return
        val safe = geometry.currentSafeDisplayBounds(outer)
        val height = desiredCompactHeight().coerceAtMost(geometry.availableHeight(safe.height()))
        if (p.height == height) return
        p.height = height
        p.y = p.y.coerceIn(safe.top, max(safe.top, safe.bottom - p.height))
        content?.layoutParams = geometry.contentLayoutParams(p.width, p.height)
        if (outer.isAttachedToWindow) try { windowManager.updateViewLayout(outer, p) } catch (_: Exception) {}
        saveGeometry(p)
    }

    private fun saveGeometry(p: WindowManager.LayoutParams) {
        prefs.edit()
            .putInt(PREF_X, p.x)
            .putInt(PREF_Y, p.y)
            .putInt(PREF_WIDTH, p.width)
            .putInt(PREF_HEIGHT, p.height)
            .apply()
    }

    private fun setKeepScreenOn(enabled: Boolean) {
        val p = lp ?: return
        val outer = root ?: return
        if (keepScreenOn == enabled) return
        keepScreenOn = enabled
        p.flags = if (enabled) {
            p.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        } else {
            p.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
        }
        if (outer.isAttachedToWindow) try { windowManager.updateViewLayout(outer, p) } catch (_: Exception) {}
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        const val PREF_X = "compact_x_v1"
        const val PREF_Y = "compact_y_v1"
        const val PREF_WIDTH = "compact_width_v1"
        const val PREF_HEIGHT = "compact_height_v3"
    }
}
