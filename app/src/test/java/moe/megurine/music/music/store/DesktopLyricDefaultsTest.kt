package moe.megurine.music.music.store

import moe.megurine.music.music.MusicSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopLyricDefaultsTest {
    @Test
    fun desktopLyricDefaultFontSizeAndWidth() {
        val settings = MusicSettings()
        assertEquals(12f, settings.desktopLyricFontSize, 0.001f)
        assertEquals(100, settings.desktopLyricWidthPercent)
        assertEquals(1f, settings.desktopLyricOpacity, 0.001f)
        assertEquals("transparent", settings.desktopLyricBackground)
    }
}
