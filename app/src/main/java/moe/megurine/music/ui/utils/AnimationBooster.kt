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

    // 实验开关（v-fluent）：关闭反射强制刷新率（frameRate 120Hz↔默认反复切换会让
    // 部分 MIUI/高刷屏上的动画出现忽快忽慢），并让 hint 上报真实帧间隔而非固定放大的
    // target*factor（旧逻辑等于每帧告诉系统"我很慢"，可能触发降频。
    // 设为 true 即恢复原版行为。
    private const val LEGACY_BOOST = true

    private var manager: PerformanceHintManager? = null
    private var session: PerformanceHintManager.Session? = null
    private var targetNanos = 16_666_666L
    private var boostUntil = 0L
    private var level = STANDARD
    private var active = false

    private var window: Window? = null
    private var maxRefreshRate = 120f
    private var lastFrameNanos = 0L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!active) return
            val current = session
            if (current != null) {
                if (LEGACY_BOOST) {
                    val factor = when (level) {
                        CRITICAL -> 1.75f
                        ELEVATED -> 1.5f
                        else -> 1.25f
                    }
                    current.reportActualWorkDuration((targetNanos * factor).toLong())
                } else {
                    // 上报本帧真实耗时，避免虚高数值导致系统误判为持续掉帧而降频。
                    val actual = if (lastFrameNanos > 0L) frameTimeNanos - lastFrameNanos else targetNanos
                    current.reportActualWorkDuration(actual.coerceIn(1L, targetNanos * 2))
                }
            }
            lastFrameNanos = frameTimeNanos
            if (System.nanoTime() < boostUntil) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                current?.close()
                session = null
                active = false
                if (LEGACY_BOOST) resetFrameRate()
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
        lastFrameNanos = 0L
        if (LEGACY_BOOST) applyFrameRate()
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
