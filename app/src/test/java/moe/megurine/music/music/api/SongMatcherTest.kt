package moe.megurine.music.music.api

import moe.megurine.music.music.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongMatcherTest {
    private fun song(
        id: String,
        name: String,
        artists: List<String> = listOf("歌手"),
        durationMs: Long = 200_000L,
    ) = Song(
        id = id,
        name = name,
        artists = artists,
        album = "",
        picId = "",
        lyricId = "",
        durationMs = durationMs,
        source = "mf@kw@1",
    )

    @Test
    fun durationToleranceBoundary() {
        assertTrue(SongMatcher.durationClose(0L, 1000L))
        assertTrue(SongMatcher.durationClose(1000L, 0L))
        assertTrue(SongMatcher.durationClose(200_000L, 203_000L))
        assertTrue(SongMatcher.durationClose(203_000L, 200_000L))
        assertFalse(SongMatcher.durationClose(200_000L, 203_001L))
    }

    @Test
    fun foldNormalizesWidthAndCase() {
        assertEquals("abcd123", SongText.fold("ＡＢＣＤ 123"))
        assertEquals("晴天", SongText.fold("晴 天"))
        assertTrue(SongText.sameTitle("Hello", "ｈｅｌｌｏ"))
        assertFalse(SongText.sameTitle("", ""))
        assertTrue(SongText.sameTitle("晴天 (Live)", "晴天 (Live)"))
        assertEquals("晴天", SongText.stripTrailingChineseBrackets("晴天（现场版）"))
        assertEquals("晴天 (Live)", SongText.stripTrailingChineseBrackets("晴天 (Live)"))
    }

    @Test
    fun pickMatchedPrefersArtistAndDuration() {
        val candidates = listOf(
            song("1", "晴天", listOf("周杰伦"), 200_000L),
            song("2", "晴天", listOf("路人"), 200_000L),
            song("3", "晴天", listOf("周杰伦"), 260_000L),
        )
        val hit = SongMatcher.pickMatched(candidates, "晴天", listOf("周杰伦"), 201_000L)
        assertEquals("1", hit?.id)
        val hitNoArtist = SongMatcher.pickMatched(candidates, "晴天", listOf("周杰伦"), 260_000L)
        assertEquals("3", hitNoArtist?.id)
    }

    @Test
    fun pickMatchedRequiresUniqueWhenArtistMissing() {
        val single = listOf(song("1", "晴天"))
        assertEquals("1", SongMatcher.pickMatched(single, "晴天", listOf("周杰伦"), 200_000L)?.id)
        assertNull(SongMatcher.pickMatched(single, "晴天", listOf("周杰伦"), 250_000L))
        val duplicate = listOf(song("1", "晴天"), song("2", "晴天", listOf("他人")))
        assertNull(SongMatcher.pickMatched(duplicate, "晴天", listOf("周杰伦"), 200_000L))
        assertNull(SongMatcher.pickMatched(listOf(song("x", "七里香")), "晴天", listOf("周杰伦"), 200_000L))
    }

    @Test
    fun belongsToArtistMatchesFoldedNamesAndMultiArtists() {
        val names = setOf("周杰伦", "Jay Chou")
        assertTrue(SongMatcher.belongsToArtist("周杰伦", "", names))
        assertTrue(SongMatcher.belongsToArtist("周杰伦 / 费玉清", "", names))
        assertTrue(SongMatcher.belongsToArtist("jay chou", "", names))
        assertFalse(SongMatcher.belongsToArtist("林俊杰", "", names))
        assertTrue(SongMatcher.belongsToArtist("", "", emptySet()))
        assertFalse(SongMatcher.belongsToArtist("", "", names))
    }

    @Test
    fun adoptSourceMetadataFillsMissingFields() {
        val original = song("1", "原歌", emptyList(), 0L).copy(album = "")
        val matched = song("9", "新歌", listOf("新歌手"), 1000L).copy(album = "新专辑", lyricId = "l9")
        val adopted = SongMatcher.adoptSourceMetadata(original, matched)
        assertEquals("新歌", adopted.name)
        assertEquals(listOf("新歌手"), adopted.artists)
        assertEquals("新专辑", adopted.album)
        assertEquals("l9", adopted.lyricId)
    }
}
