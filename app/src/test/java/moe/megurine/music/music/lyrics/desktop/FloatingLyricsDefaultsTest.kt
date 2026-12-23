package moe.megurine.music.music.lyrics.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingLyricsDefaultsTest {
    @Test
    fun defaultConfigMatchesExpectedPreset() {
        val config = FloatingLyricsConfig()
        assertEquals(FloatingLyricsStyle.FROSTED_GLASS, config.style)
        assertEquals(FloatingLyricsLineMode.DUAL_LINE, config.lineMode)
        assertTrue(config.showTranslation)
        assertFalse(config.textShadow)
        assertEquals(FloatingLyricsAlignment.CENTER, config.alignment)
        assertEquals(FloatingLyricsColorMode.FOLLOW_COVER, config.colorMode)
        assertEquals(18f, config.fontSizeSp, 0.001f)
        assertEquals(100, config.opacityPercent)
        assertFalse(config.locked)
        assertFalse(config.hideInApp)
        assertFalse(config.hideWhenPaused)
        assertFalse(config.hideInLandscape)
    }
}
