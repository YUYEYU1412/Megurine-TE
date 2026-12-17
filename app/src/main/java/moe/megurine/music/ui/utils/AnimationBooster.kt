package moe.megurine.music.ui.utils
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.PerformanceHintManager
import android.os.Process
import android.view.Choreographer
import android.view.Window

object AnimationBooster {
    private const val STANDARD = 0
    private const val ELEVATED = 1
    private const val CRITICAL = 2

    private var manager: PerformanceHintManager? = null
    private var session: PerformanceHintManager.Session? = null
    private var targetNanos = 16_666_666L
    private var boostUntil = 0L
    private var level = STANDARD
    private var active = false

    private var window: Window? = null
    private var maxRefreshRate = 120f

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!active) return
            val current = session
            if (current != null) {
                val factor = when (level) {
                    CRITICAL -> 1.75f
                    ELEVATED -> 1.5f
                    else -> 1.25f
                }
                current.reportActualWorkDuration((targetNanos * factor).toLong())
            }
            if (System.nanoTime() < boostUntil) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                current?.close()
                session = null
                active = false
                resetFrameRate()
            }
        }
    }

    fun initialize(context: Context, window: Window? = null) {
        this.window = window
        manager = context.getSystemService(PerformanceHintManager::class.java)
        val rate = manager?.preferredUpdateRateNanos ?: 0L
        if (rate > 0L) targetNanos = rate
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val fromDisplays = dm?.displays?.maxOfOrNull { it.refreshRate }?.takeIf { it > 0f }
        val fromContext = run {
            @Suppress("DEPRECATION")
            context.display.refreshRate
        }.takeIf { it > 0f }
        maxRefreshRate = maxOf(fromDisplays ?: 0f, fromContext ?: 0f).coerceAtLeast(120f)
    }

    fun standard(durationMs: Long = 450L) = boost(STANDARD, durationMs)

    fun elevated(durationMs: Long = 600L) = boost(ELEVATED, durationMs)

    fun critical(durationMs: Long = 900L) = boost(CRITICAL, durationMs)

    private fun boost(requestedLevel: Int, durationMs: Long) {
        val mgr = manager
        val now = System.nanoTime()
        val until = now + durationMs * 1_000_000L
        if (active) {
            if (requestedLevel >= level) {
                level = requestedLevel
                boostUntil = maxOf(boostUntil, until)
            }
            return
        }
        level = requestedLevel
        boostUntil = until
        applyFrameRate()
        if (mgr != null) {
            session = runCatching {
                mgr.createHintSession(intArrayOf(Process.myTid()), targetNanos)
            }.getOrNull()
        }
        active = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun applyFrameRate() {
        val w = window ?: return
        try {
            val params = w.attributes
            val field = params.javaClass.getDeclaredField("frameRate")
            field.isAccessible = true
            field.setFloat(params, maxRefreshRate)
            w.attributes = params
        } catch (_: Throwable) {
        }
    }

    private fun resetFrameRate() {
        val w = window ?: return
        try {
            val params = w.attributes
            val field = params.javaClass.getDeclaredField("frameRate")
            field.isAccessible = true
            field.setFloat(params, 0f)
            w.attributes = params
        } catch (_: Throwable) {
        }
    }
}
