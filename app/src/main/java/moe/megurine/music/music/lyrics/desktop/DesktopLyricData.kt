package moe.megurine.music.music.lyrics.desktop

import kotlin.math.abs

/** Ported from LuoH-AN/lyrics-android: shared lyric document, timing and monotonic clock. */
data class DesktopLyricWord(val startMs: Long, val durationMs: Long, val text: String)

data class DesktopLyricLine(
    val startMs: Long,
    val text: String,
    val translation: String = "",
    val endMs: Long? = null,
    val words: List<DesktopLyricWord> = emptyList(),
)

data class DesktopLyricDocument(val lines: List<DesktopLyricLine>, val timed: Boolean)

object DesktopLyricTiming {
    fun activeIndex(lines: List<DesktopLyricLine>, positionMs: Long): Int {
        var low = 0
        var high = lines.lastIndex
        var result = -1
        while (low <= high) {
            val middle = (low + high) ushr 1
            if (lines[middle].startMs <= positionMs) {
                result = middle
                low = middle + 1
            } else {
                high = middle - 1
            }
        }
        return result
    }

    fun lineEnd(line: DesktopLyricLine): Long = line.endMs?.takeIf { it > line.startMs }
        ?: (line.startMs + (line.text.length * 400L + 1500L).coerceIn(3000L, 8000L))

    private fun wordDuration(line: DesktopLyricLine, index: Int): Long {
        val word = line.words[index]
        return word.durationMs.takeIf { it > 0L }
            ?: line.words.getOrNull(index + 1)?.let { it.startMs - word.startMs }?.takeIf { it > 0L }
            ?: 500L
    }

    fun sungCharacters(line: DesktopLyricLine, positionMs: Long): Float {
        if (line.words.isEmpty()) return 0f
        val total = line.words.sumOf { it.text.length }.coerceAtLeast(1)
        var done = 0f
        for ((index, word) in line.words.withIndex()) {
            if (positionMs < word.startMs) break
            val duration = wordDuration(line, index)
            val fraction = ((positionMs - word.startMs).toDouble() / duration).coerceIn(0.0, 1.0)
            done += word.text.length * fraction.toFloat()
            if (fraction < 1.0) break
        }
        return (done / total * line.text.length).coerceIn(0f, line.text.length.toFloat())
    }
}

object DesktopLyricSelection {
    fun activeIndex(document: DesktopLyricDocument, positionMs: Long, durationMs: Long): Int {
        if (document.lines.isEmpty()) return -1
        if (!document.timed) {
            if (durationMs <= 0L) return -1
            return ((positionMs.coerceAtLeast(0L) * document.lines.size) / durationMs)
                .toInt().coerceIn(0, document.lines.lastIndex)
        }
        return DesktopLyricTiming.activeIndex(document.lines, positionMs)
    }

    fun contextIndices(size: Int, index: Int, before: Int, after: Int): List<Int> {
        if (index < 0 || size <= 0) return emptyList()
        return (maxOf(0, index - before.coerceIn(0, 2))..minOf(size - 1, index + after.coerceIn(0, 2))).toList()
    }
}

class DesktopLyricClock(private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L }) {
    var durationMs: Long = 0L
    var playing: Boolean = false
        private set
    var speed: Float = 1f
        private set
    private var anchorMs = 0L
    private var anchoredAtMs = nowMs()
    private var initialized = false

    fun sync(positionMs: Long, playing: Boolean, speed: Float = 1f, force: Boolean = false) {
        val now = nowMs()
        val extrapolated = positionAt(now)
        val reported = positionMs.coerceAtLeast(0L)
        anchorMs = if (!force && initialized && this.playing && playing &&
            abs(reported - extrapolated) <= 700L
        ) extrapolated else reported
        anchoredAtMs = now
        this.playing = playing
        this.speed = speed.takeIf { it.isFinite() && it > 0f } ?: 1f
        initialized = true
    }

    fun positionMs(): Long = positionAt(nowMs())

    private fun positionAt(now: Long): Long {
        val elapsed = if (playing) ((now - anchoredAtMs).coerceAtLeast(0L) * speed).toLong() else 0L
        val position = (anchorMs + elapsed).coerceAtLeast(0L)
        return if (durationMs > 0L) position.coerceAtMost(durationMs) else position
    }

    fun reset() {
        anchorMs = 0L
        anchoredAtMs = nowMs()
        durationMs = 0L
        playing = false
        speed = 1f
        initialized = false
    }
}

/** A display mode as exposed by WindowManager; used to pick the highest refresh rate at the same resolution. */
data class DesktopOverlayDisplayMode(
    val modeId: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
)

fun preferredDesktopOverlayRefreshRate(
    modes: List<DesktopOverlayDisplayMode>,
    current: DesktopOverlayDisplayMode,
): Float {
    val sameSize = modes.filter { it.width == current.width && it.height == current.height }
    val candidates = sameSize.ifEmpty { modes }
    val fastest = candidates.maxOfOrNull { it.refreshRate } ?: current.refreshRate
    return fastest.takeIf { it > 0f } ?: 0f
}
