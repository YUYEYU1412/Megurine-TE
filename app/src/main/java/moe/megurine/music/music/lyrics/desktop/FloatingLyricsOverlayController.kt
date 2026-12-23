@file:Suppress("ViewConstructor")
package moe.megurine.music.music.lyrics.desktop

import android.app.Dialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.megurine.music.R
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.music.playback.ArtworkProvider
import moe.megurine.music.music.playback.PlaybackController
import moe.megurine.music.music.playback.PlaybackUiState
import moe.megurine.music.music.store.MusicLibrary
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 移植自 ColdP/AuraPlayer 的悬浮歌词控制器，绑定 Megurine TE 的播放/歌词状态。
 * 固定深色模糊胶囊：13dp 模糊、30% 背景、32dp 圆角、11% 边框，无高光与逐字流光。
 */
internal class FloatingLyricsOverlayController(
    private val app: Context,
    private val store: FloatingLyricsSettings,
) {
    companion object {
        private const val LOCK_CHANNEL_ID = "megurine.floating_lyrics.lock"
        private const val LOCK_NOTIFICATION_ID = 4208
        private const val PAUSE_HIDE_GRACE_MS = 2_400L
        private const val MAX_WINDOW_WIDTH_DP = 440f
        private const val SIDE_MARGIN_DP = 10f
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile private var screenInteractive = true
    @Volatile private var pausedSinceElapsedMs = 0L
    @Volatile private var coverAccentArgb: Int? = null
    private var coverAccentKey: String? = null
    private var coverExtractJob: Job? = null
    private var tickJob: Job? = null
    private var receiversRegistered = false

    private var playback: PlaybackUiState = PlaybackUiState()
    private var lines: List<LyricLine> = emptyList()

    private var overlayDialog: Dialog? = null
    private var overlayBackgroundDrawable: GradientDrawable? = null
    private var overlayView: FloatingLyricsOverlayView? = null
    private var overlayLayoutParams: WindowManager.LayoutParams? = null
    private var overlayWindowManager: WindowManager? = null
    private var reconciling = false
    private var reconcileRequested = false
    private var attachingOverlay = false
    private var lastAppliedLocked: Boolean? = null
    private var lastAppliedControlsSlot = false
    private var lastAppliedCardVisible = false
    private var lastAppliedBlurPx = -1
    private var lastAppliedFontSizeSp = -1f
    private var lastAppliedLineMode: FloatingLyricsLineMode? = null
    private var lastDragY = 0f

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> {
                    screenInteractive = true
                    reconcileRunningState()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    reconcileRunningState()
                }
            }
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                mainHandler.post {
                    updateOverlayGeometry(force = true)
                    refreshRenderState()
                }
            }
        }
    }

    private val viewCallbacks = object : FloatingLyricsOverlayCallbacks {
        override fun onControlAction(action: FloatingLyricsControlAction) {
            when (action) {
                FloatingLyricsControlAction.LOCK -> {
                    MusicLibrary.setDesktopLyricLocked(true)
                    Toast.makeText(app, "悬浮歌词已锁定，可在通知栏解锁", Toast.LENGTH_SHORT).show()
                }
                FloatingLyricsControlAction.PREV -> ignoreException { PlaybackController.previous() }
                FloatingLyricsControlAction.PLAY_PAUSE -> ignoreException { PlaybackController.toggle() }
                FloatingLyricsControlAction.NEXT -> ignoreException { PlaybackController.next() }
                FloatingLyricsControlAction.FONT_DEC -> store.update {
                    it.copy(fontSizeSp = (it.fontSizeSp - 1.5f).coerceAtLeast(10f))
                }
                FloatingLyricsControlAction.FONT_INC -> store.update {
                    it.copy(fontSizeSp = (it.fontSizeSp + 1.5f).coerceAtMost(28f))
                }
                FloatingLyricsControlAction.CLOSE -> {
                    MusicLibrary.setDesktopLyricEnabled(false)
                }
            }
        }

        override fun onDragVerticalDelta(deltaYPx: Float) {
            val window = overlayDialog?.window ?: return
            val wm = overlayWindowManager ?: return
            val params = overlayLayoutParams ?: return
            val bounds = computeSafeVerticalBounds(wm, params.height)
            lastDragY = (lastDragY + deltaYPx).coerceIn(bounds.minY.toFloat(), bounds.maxY.toFloat())
            val nextY = lastDragY.roundToInt()
            if (params.y != nextY) {
                params.y = nextY
                ignoreException {  window.attributes = params  }
            }
        }

        override fun onDragFinished() {
            val wm = overlayWindowManager ?: return
            val params = overlayLayoutParams ?: return
            val bounds = computeSafeVerticalBounds(wm, params.height)
            val span = (bounds.maxY - bounds.minY).coerceAtLeast(1)
            val fraction = ((params.y - bounds.minY).toFloat() / span.toFloat()).coerceIn(0f, 1f)
            store.update { it.copy(verticalFraction = fraction) }
        }

        override fun onControlsExpandedChanged(expanded: Boolean) {
            lastAppliedControlsSlot = expanded
            updateOverlayGeometry(force = true)
        }

        override fun onBackgroundCardVisibilityChanged(visible: Boolean) {
            if (lastAppliedCardVisible != visible) {
                lastAppliedCardVisible = visible
                updateOverlayGeometry(force = true)
            }
        }
    }

    init {
        screenInteractive = runCatching {
            (app.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)?.isInteractive != false
        }.getOrDefault(true)

        scope.launch {
            store.state.collect {
                reconcileRunningState()
                refreshRenderState()
            }
        }
        scope.launch {
            store.previewColor.collect { refreshRenderState() }
        }
        scope.launch {
            combine(
                PlaybackController.state,
                PlaybackController.liveLyricLinesState,
            ) { state, lyricLines -> state to lyricLines }
                .collect { (state, lyricLines) ->
                    playback = state
                    lines = lyricLines
                    refreshRenderState()
                }
        }
    }

    fun onConfigurationChanged() {
        mainHandler.post {
            updateOverlayGeometry(force = true)
            refreshRenderState()
        }
    }

    fun onOverlayPermissionMayHaveChanged() {
        mainHandler.post { reconcileRunningState() }
    }

    fun unlockFromNotification() {
        mainHandler.post {
            MusicLibrary.setDesktopLyricLocked(false)
        }
    }

    private fun reconcileRunningState() {
        if (reconciling) {
            reconcileRequested = true
            return
        }
        reconciling = true
        try {
            do {
                reconcileRequested = false
                reconcileRunningStateOnce()
            } while (reconcileRequested)
        } finally {
            reconciling = false
        }
    }

    private fun reconcileRunningStateOnce() {
        val config = store.state.value
        if (!config.enabled || !DesktopLyricService.canDrawOverlays(app)) {
            stopTickLoop()
            unregisterReceivers()
            detachSystemOverlay()
            cancelLockedNotification()
            return
        }
        registerReceivers()
        attachOrUpdateSystemOverlay(config)
        updateLockedNotification(config)
        refreshRenderState()
        ensureTickLoopIfNeeded()
    }

    private fun ensureTickLoopIfNeeded() {
        val config = store.state.value
        val shouldPoll = config.enabled && screenInteractive && overlayDialog != null
        if (!shouldPoll) {
            stopTickLoop()
            return
        }
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (true) {
                refreshRenderState()
                val delayMs = when {
                    !store.state.value.enabled || !screenInteractive -> 500L
                    playback.isPlaying -> 120L
                    else -> 400L
                }
                delay(delayMs)
            }
        }
    }

    private fun isAppInForeground(): Boolean = runCatching {
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }.getOrDefault(false)

    private fun ignoreException(block: () -> Unit) {
        try { block() } catch (_: Exception) {}
    }

    private fun stopTickLoop() {
        tickJob?.cancel()
        tickJob = null
    }

    private fun registerReceivers() {
        if (receiversRegistered) return
        ignoreException {
            app.registerReceiver(
                systemReceiver,
                IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) },
                Context.RECEIVER_EXPORTED,
            )
        }
        ignoreException {
            app.getSystemService(DisplayManager::class.java)?.registerDisplayListener(displayListener, mainHandler)
        }
        receiversRegistered = true
    }

    private fun unregisterReceivers() {
        if (!receiversRegistered) return
        ignoreException {  app.unregisterReceiver(systemReceiver)  }
        ignoreException {  app.getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)  }
        receiversRegistered = false
    }

    private fun attachOrUpdateSystemOverlay(config: FloatingLyricsConfig) {
        if (attachingOverlay) return
        if (overlayDialog == null || overlayView == null) {
            attachingOverlay = true
            try {
                createSystemOverlay(config)
            } finally {
                attachingOverlay = false
            }
        } else {
            updateOverlayGeometry(force = false)
        }
    }

    private fun createSystemOverlay(config: FloatingLyricsConfig) {
        val dm = app.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val baseCtx = if (display != null) {
            runCatching {
                app.createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            }.getOrDefault(app)
        } else app
        val themedCtx = ContextThemeWrapper(baseCtx, android.R.style.Theme_Translucent_NoTitleBar)
        val wm = baseCtx.getSystemService(WindowManager::class.java) ?: return
        val view = FloatingLyricsOverlayView(themedCtx, viewCallbacks)
        val showControlsSlot = !config.locked && lastAppliedControlsSlot
        val windowWidth = computeWindowWidthPx(wm)
        val windowHeight = view.computeDesiredWindowHeightPx(config, showControlsSlot)
        val bounds = computeSafeVerticalBounds(wm, windowHeight)
        val initialY = bounds.yForFraction(config.verticalFraction)
        lastDragY = initialY.toFloat()

        val cornerPx = FLOATING_CORNER_RADIUS_DP * app.resources.displayMetrics.density
        val blurPx = resolveWindowBlurRadiusPx(wm, view.isBackgroundCardExpectedVisible())
        val bgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(if (blurPx > 0) 0x01000000 else Color.TRANSPARENT)
            cornerRadius = cornerPx
        }

        val dialog = Dialog(themedCtx, android.R.style.Theme_Translucent_NoTitleBar).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCancelable(false)
            setCanceledOnTouchOutside(false)
            setContentView(
                view,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        val window = dialog.window ?: return
        window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND or WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        window.setDimAmount(0f)
        window.decorView.setPadding(0, 0, 0, 0)
        window.setBackgroundDrawable(bgDrawable)
        window.setLayout(windowWidth, windowHeight)
        ignoreException { window.setBackgroundBlurRadius(blurPx) }

        val params = WindowManager.LayoutParams().apply {
            copyFrom(window.attributes)
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            format = PixelFormat.TRANSLUCENT
            width = windowWidth
            height = windowHeight
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = initialY
            flags = buildWindowFlags(config.locked)
            dimAmount = 0f
            blurBehindRadius = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            title = "MegurineFloatingLyrics"
        }
        window.attributes = params

        if (!runCatching { dialog.show() }.isSuccess) {
            forceRemoveDecor(dialog, wm)
            return
        }
        window.setLayout(windowWidth, windowHeight)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND or WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        window.attributes = params
        ignoreException { window.setBackgroundBlurRadius(blurPx) }

        overlayDialog = dialog
        overlayBackgroundDrawable = bgDrawable
        overlayView = view
        overlayLayoutParams = params
        overlayWindowManager = wm
        lastAppliedLocked = config.locked
        lastAppliedBlurPx = blurPx
        lastAppliedFontSizeSp = config.fontSizeSp
        lastAppliedLineMode = config.lineMode
    }

    private fun forceRemoveDecor(dialog: Dialog, wm: WindowManager) {
        val decor = dialog.window?.decorView ?: return
        ignoreException { dialog.window?.setBackgroundBlurRadius(0) }
        ignoreException { dialog.dismiss() }
        if (decor.isAttachedToWindow) {
            ignoreException { wm.removeViewImmediate(decor) }
        }
    }

    private fun updateOverlayGeometry(force: Boolean) {
        val dialog = overlayDialog ?: return
        val window = dialog.window ?: return
        val view = overlayView ?: return
        val wm = overlayWindowManager ?: return
        val params = overlayLayoutParams ?: return
        val config = store.state.value
        val showControlsSlot = !config.locked && lastAppliedControlsSlot
        val targetBlurPx = resolveWindowBlurRadiusPx(
            wm,
            lastAppliedCardVisible || view.isBackgroundCardExpectedVisible(),
        )
        val needsRelayout = force ||
            lastAppliedLocked != config.locked ||
            lastAppliedBlurPx != targetBlurPx ||
            lastAppliedFontSizeSp != config.fontSizeSp ||
            lastAppliedLineMode != config.lineMode
        if (!needsRelayout) return

        val nextWidth = computeWindowWidthPx(wm)
        val nextHeight = view.computeDesiredWindowHeightPx(config, showControlsSlot)
        val bounds = computeSafeVerticalBounds(wm, nextHeight)
        val nextY = bounds.yForFraction(config.verticalFraction)
        lastDragY = nextY.toFloat()

        if (lastAppliedBlurPx != targetBlurPx || force) {
            overlayBackgroundDrawable?.cornerRadius = FLOATING_CORNER_RADIUS_DP * app.resources.displayMetrics.density
            overlayBackgroundDrawable?.setColor(if (targetBlurPx > 0) 0x01000000 else Color.TRANSPARENT)
            ignoreException {  window.setBackgroundDrawable(overlayBackgroundDrawable)  }
            ignoreException {  window.setBackgroundBlurRadius(targetBlurPx)  }
        }
        params.width = nextWidth
        params.height = nextHeight
        params.y = nextY
        params.flags = buildWindowFlags(config.locked)
        params.dimAmount = 0f
        params.blurBehindRadius = 0
        window.setLayout(nextWidth, nextHeight)
        ignoreException {  window.attributes = params  }
        lastAppliedLocked = config.locked
        lastAppliedBlurPx = targetBlurPx
        lastAppliedFontSizeSp = config.fontSizeSp
        lastAppliedLineMode = config.lineMode
    }

    private fun detachSystemOverlay() {
        val dialog = overlayDialog
        val view = overlayView
        val wm = overlayWindowManager ?: app.getSystemService(WindowManager::class.java)
        overlayDialog = null
        overlayBackgroundDrawable = null
        overlayView = null
        overlayWindowManager = null
        overlayLayoutParams = null
        lastAppliedLocked = null
        lastAppliedControlsSlot = false
        lastAppliedCardVisible = false
        lastAppliedBlurPx = -1
        lastAppliedFontSizeSp = -1f
        lastAppliedLineMode = null
        view?.stopAnimating()
        if (dialog != null && wm != null) {
            forceRemoveDecor(dialog, wm)
        }
    }

    private fun buildWindowFlags(locked: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (locked) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return flags
    }

    private fun resolveWindowBlurRadiusPx(wm: WindowManager, cardVisible: Boolean): Int {
        if (!cardVisible || FLOATING_BLUR_RADIUS_DP <= 0) return 0
        val supported = runCatching { wm.isCrossWindowBlurEnabled }.getOrDefault(false)
        if (!supported) return 0
        return (FLOATING_BLUR_RADIUS_DP * app.resources.displayMetrics.density)
            .roundToInt().coerceIn(0, 140)
    }

    private fun refreshRenderState() {
        val config = store.state.value
        val view = overlayView ?: return
        if (!config.enabled || !screenInteractive) {
            view.updateState(config, FloatingLyricsRenderState(visible = false))
            return
        }

        val song = playback.song
        val isPlaying = playback.isPlaying
        val nowElapsed = SystemClock.elapsedRealtime()
        if (isPlaying) {
            pausedSinceElapsedMs = 0L
        } else if (pausedSinceElapsedMs == 0L) {
            pausedSinceElapsedMs = nowElapsed
        }

        val wm = overlayWindowManager ?: app.getSystemService(WindowManager::class.java)
        val bounds = wm?.currentWindowMetrics?.bounds
        val isLandscape = if (bounds != null && bounds.width() != bounds.height()) {
            bounds.width() > bounds.height()
        } else {
            app.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        }
        val visible = !(config.hideInLandscape && isLandscape) &&
            !(config.hideInApp && isAppInForeground()) &&
            !(config.hideWhenPaused && !isPlaying &&
                (nowElapsed - pausedSinceElapsedMs >= PAUSE_HIDE_GRACE_MS || song == null)) &&
            (song != null || config.enabled)

        overlayDialog?.window?.let { win ->
            val desired = if (visible) View.VISIBLE else View.GONE
            if (win.decorView.visibility != desired) {
                win.decorView.visibility = desired
                if (visible) updateOverlayGeometry(force = true)
                else ignoreException { win.setBackgroundBlurRadius(0) }
            }
        }
        if (!visible) {
            view.updateState(config, FloatingLyricsRenderState(visible = false, isPlaying = isPlaying))
            return
        }

        val posMs = playback.positionMs +
            if (isPlaying && playback.positionUpdateElapsedRealtimeMs > 0L) {
                (nowElapsed - playback.positionUpdateElapsedRealtimeMs).coerceIn(0L, 10_000L)
            } else 0L

        val accentArgb = resolveLyricsAccentColor(config, song)
        val activeIndex = findActiveLyricIndex(lines, posMs)
        val active = lines.getOrNull(activeIndex)
        val state = if (active != null) {
            val translationOrRoman = if (config.showTranslation) {
                active.translation.takeIf { it.isNotBlank() } ?: active.roman.takeIf { it.isNotBlank() }
            } else null
            val secondary = translationOrRoman ?: lines.getOrNull(activeIndex + 1)?.text.orEmpty()
            val nextStart = lines.getOrNull(activeIndex + 1)?.timeMs ?: (active.timeMs + 4_000L)
            FloatingLyricsRenderState(
                visible = true,
                isPlaying = isPlaying,
                accentArgb = accentArgb,
                lineKey = "${song?.id.orEmpty()}#$activeIndex:${active.timeMs}",
                primaryText = active.text,
                secondaryText = secondary,
                secondaryIsTranslation = translationOrRoman != null,
                isFallbackTitle = false,
                activeLineStartMs = active.timeMs,
                activeLineEndMs = nextStart,
                positionMs = posMs,
                positionAnchorElapsedMs = nowElapsed,
                playbackSpeed = 1f,
            )
        } else {
            FloatingLyricsRenderState(
                visible = true,
                isPlaying = isPlaying,
                accentArgb = accentArgb,
                lineKey = "fallback:${song?.id.orEmpty()}",
                primaryText = song?.name?.takeIf { it.isNotBlank() } ?: "暂无播放歌曲",
                secondaryText = song?.artists?.joinToString(" / ")?.takeIf { it.isNotBlank() } ?: "暂无同步歌词",
                secondaryIsTranslation = false,
                isFallbackTitle = true,
                positionMs = posMs,
                positionAnchorElapsedMs = nowElapsed,
                playbackSpeed = 1f,
            )
        }
        view.updateState(config, state)
    }

    private fun findActiveLyricIndex(lines: List<LyricLine>, posMs: Long): Int {
        var active = 0
        for (i in lines.indices) {
            if (lines[i].timeMs <= posMs) active = i else break
        }
        return active
    }

    private fun resolveLyricsAccentColor(config: FloatingLyricsConfig, song: moe.megurine.music.music.Song?): Int {
        store.previewColor.value?.let { return it }
        return when (config.colorMode) {
            FloatingLyricsColorMode.CUSTOM -> config.customColor
            FloatingLyricsColorMode.FOLLOW_COVER -> {
                ensureCoverAccentExtracted(song)
                coverAccentArgb ?: DEFAULT_ACCENT
            }
            FloatingLyricsColorMode.FOLLOW_THEME -> DEFAULT_ACCENT
            FloatingLyricsColorMode.CLASSIC_WHITE -> Color.WHITE
        }
    }

    private fun ensureCoverAccentExtracted(song: moe.megurine.music.music.Song?) {
        val key = song?.id.orEmpty()
        if (key.isBlank() || key == coverAccentKey) return
        coverAccentKey = key
        coverAccentArgb = null
        coverExtractJob?.cancel()
        val uri = song?.let { ArtworkProvider.artworkUri(it, 96) } ?: return
        coverExtractJob = scope.launch {
            val extracted = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                        val bitmap = BitmapFactory.decodeStream(input, null, options) ?: return@runCatching null
                        val small = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
                        var r = 0L
                        var g = 0L
                        var b = 0L
                        var count = 0
                        for (y in 0 until small.height) {
                            for (x in 0 until small.width) {
                                val c = small.getPixel(x, y)
                                if ((c ushr 24) < 128) continue
                                r += (c ushr 16) and 0xFF
                                g += (c ushr 8) and 0xFF
                                b += c and 0xFF
                                count++
                            }
                        }
                        if (count == 0) return@runCatching null
                        val hsv = FloatArray(3)
                        Color.colorToHSV(
                            Color.rgb((r / count).toInt(), (g / count).toInt(), (b / count).toInt()),
                            hsv,
                        )
                        hsv[1] = hsv[1].coerceIn(0.35f, 0.85f)
                        hsv[2] = hsv[2].coerceAtLeast(0.86f)
                        Color.HSVToColor(0xFF, hsv)
                    }
                }.getOrNull()
            }
            if (coverAccentKey == key) {
                coverAccentArgb = extracted
                refreshRenderState()
            }
        }
    }

    private fun updateLockedNotification(config: FloatingLyricsConfig) {
        if (!config.enabled || !config.locked) {
            cancelLockedNotification()
            return
        }
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            nm.getNotificationChannel(LOCK_CHANNEL_ID) == null
        ) {
            nm.createNotificationChannel(
                NotificationChannel(LOCK_CHANNEL_ID, "悬浮歌词", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                    enableVibration(false)
                    setSound(null, null)
                },
            )
        }
        val unlockIntent = PendingIntent.getService(
            app, 4209,
            Intent(app, DesktopLyricService::class.java).setAction(DesktopLyricService.ACTION_UNLOCK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification: Notification = NotificationCompat.Builder(app, LOCK_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("悬浮歌词已锁定")
            .setContentText("点击穿透中，点此解锁并恢复拖动")
            .setContentIntent(unlockIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        ignoreException {  nm.notify(LOCK_NOTIFICATION_ID, notification)  }
    }

    private fun cancelLockedNotification() {
        ignoreException {  app.getSystemService(NotificationManager::class.java)?.cancel(LOCK_NOTIFICATION_ID)  }
    }

    private data class SafeVerticalBounds(val minY: Int, val maxY: Int) {
        fun yForFraction(fraction: Float): Int =
            minY + ((maxY - minY).coerceAtLeast(0) * fraction.coerceIn(0f, 1f)).roundToInt()
    }

    private fun computeWindowWidthPx(wm: WindowManager): Int {
        val dm = app.resources.displayMetrics
        val screenW = wm.currentWindowMetrics.bounds.width().takeIf { it > 0 } ?: dm.widthPixels
        val marginPx = (SIDE_MARGIN_DP * dm.density).roundToInt() * 2
        val maxPx = (MAX_WINDOW_WIDTH_DP * dm.density).roundToInt()
        return min((screenW - marginPx).coerceAtLeast((220f * dm.density).roundToInt()), maxPx)
    }

    private fun computeSafeVerticalBounds(wm: WindowManager, windowHeightPx: Int): SafeVerticalBounds {
        val dm = app.resources.displayMetrics
        val metrics = wm.currentWindowMetrics
        val screenH = metrics.bounds.height().takeIf { it > 0 } ?: dm.heightPixels
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.statusBars() or
                WindowInsets.Type.navigationBars() or
                WindowInsets.Type.displayCutout(),
        )
        val extraPad = (6f * dm.density).roundToInt()
        val minY = max(insets.top + extraPad, extraPad)
        val maxY = max(minY, screenH - insets.bottom - windowHeightPx - extraPad)
        return SafeVerticalBounds(minY, maxY)
    }
}

private const val DEFAULT_ACCENT = 0xFF7FA6F2.toInt()
