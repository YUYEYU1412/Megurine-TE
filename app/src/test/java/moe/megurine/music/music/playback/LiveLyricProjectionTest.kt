package moe.megurine.music.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import moe.megurine.music.music.lyrics.LyricLine

class LiveLyricProjectionTest {
    @Test
    fun projectsCurrentLyricAndBoundsBarLine() {
        val first = LyricLine(timeMs = 1_000L, text = "first", translation = "translation")
        val second = LyricLine(timeMs = 3_000L, text = "second")

        val projection = projectLiveLyric(listOf(first, second), 1_500L)

        assertEquals("first", projection.text)
        assertEquals("translation", projection.translation)
        assertEquals(first, projection.barLine?.line)
        assertEquals(3_000L, projection.barLine?.endTimeMs)
    }

    @Test
    fun blankOrEmptyLyricDoesNotCreateBarLine() {
        assertNull(projectLiveLyric(emptyList(), 0L).barLine)
        assertNull(projectLiveLyric(listOf(LyricLine(1_000L, "  ")), 1_500L).barLine)
    }
}
