package moe.megurine.music.ui.activities

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect

/**
 * 诊断专用：记录根 Composable 的重组节奏与耗时。
 * 仅在 diag 构建（BuildConfig.DEBUG 或包名 .diag）启用，正式版不打日志。
 * 用法：在 MegurineApp() 开头调用 PerfProbe.mark("root")。
 */
object PerfProbe {
    const val TAG = "PERF_PROBE"
    @Volatile
    var enabled = false
    private var lastMarkNs = 0L
    private var lastLabel = ""
    private var count = 0

    @Composable
    fun mark(label: String) {
        if (!enabled) return
        SideEffect {
            val now = System.nanoTime()
            val deltaMs = if (lastMarkNs == 0L) 0L else (now - lastMarkNs) / 1_000_000L
            count++
            // 两次重组间隔 > 8ms 或每 20 次打一条，避免日志爆炸
            if (deltaMs > 8L || count % 20 == 0) {
                Log.d(TAG, "$label #$count gap=${deltaMs}ms from=$lastLabel")
            }
            lastMarkNs = now
            lastLabel = label
        }
    }

    fun event(label: String, startNs: Long) {
        val costMs = (System.nanoTime() - startNs) / 1_000_000L
        Log.d(TAG, "EVENT $label cost=${costMs}ms")
    }

    fun now(): Long = System.nanoTime()
}
