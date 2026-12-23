package moe.megurine.music.music.playback

import moe.megurine.music.music.lyrics.BarLyricLine
import moe.megurine.music.music.lyrics.LyricLine
import moe.megurine.music.music.lyrics.currentLineIndex

internal data class LiveLyricProjection(
    val text: String,
    val translation: String,
    val barLine: BarLyricLine?,
    val prev: String = "",
    val next: String = "",
)

internal fun projectLiveLyric(lines: List<LyricLine>, positionMs: Long): LiveLyricProjection {
    val index = currentLineIndex(lines, positionMs)
    val current = lines.getOrNull(index)
    val text = current?.text.orEmpty()
    val translation = current?.translation.orEmpty()
    val barLine = current?.takeIf { it.text.isNotBlank() }?.let { lyricLine ->
        val nextStart = lines.getOrNull(index + 1)?.timeMs
        val endTimeMs = if (nextStart != null && nextStart > lyricLine.timeMs) {
            nextStart
        } else {
            lyricLine.timeMs + 8_000L
        }
        BarLyricLine(lyricLine, endTimeMs)
    }
    return LiveLyricProjection(
        text = text,
        translation = translation,
        barLine = barLine,
        prev = lines.getOrNull(index - 1)?.text.orEmpty(),
        next = lines.getOrNull(index + 1)?.text.orEmpty(),
    )
}
