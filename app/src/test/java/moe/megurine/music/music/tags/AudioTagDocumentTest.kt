package moe.megurine.music.music.tags

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioTagDocumentTest {
    private val empty = AudioTagDocument(AudioTagField.entries.associateWith { "" }, null)

    @Test
    fun singleLineFieldsCollapseLineBreaks() {
        val edited = empty.edited(AudioTagField.ALBUM, "专辑\n名\r")
        assertEquals("专辑 名 ", edited[AudioTagField.ALBUM])
    }

    @Test
    fun multilineFieldsKeepLineBreaks() {
        val lyrics = "[00:01.00]第一行\n[00:02.00]第二行"
        val edited = empty.edited(AudioTagField.LYRICS, lyrics)
        assertEquals(lyrics, edited[AudioTagField.LYRICS])
        val comment = empty.edited(AudioTagField.COMMENT, "注释一\n注释二")
        assertEquals("注释一\n注释二", comment[AudioTagField.COMMENT])
    }

    @Test
    fun trackNumberAcceptsDigitsOnly() {
        assertTrue(AudioTagField.TRACK.accepts("05"))
        assertFalse(AudioTagField.TRACK.accepts("5a"))
        assertFalse(AudioTagField.TRACK.accepts("3/12"))
        assertTrue(AudioTagField.TITLE.accepts("任意标题"))
        val edited = empty.edited(AudioTagField.TRACK, "7")
        assertEquals("7", edited[AudioTagField.TRACK])
        runCatching { empty.edited(AudioTagField.TRACK, "x") }.let { result ->
            assertTrue(result.isFailure)
        }
    }

    @Test
    fun onlineCandidateMapsTagFieldsAndSkipsBlankTrack() {
        val candidate = OnlineTagCandidate(
            source = OnlineMetadataSource.QQ_MUSIC,
            id = "003aAYrm3GE0Ac",
            title = "稻香",
            artist = "周杰伦",
            album = "魔杰座",
            year = "2008",
            releaseDate = "2008-10-15",
            trackNumber = "8x",
            lyrics = "[00:00.00]作词：周杰伦\n[00:01.00]曲：周杰伦",
            coverUrl = "https://example.com/cover.jpg",
        )
        assertEquals("稻香", candidate.fieldValue(AudioTagField.TITLE))
        assertEquals("8", candidate.fieldValue(AudioTagField.TRACK))
        assertEquals("2008-10-15", candidate.fieldValue(AudioTagField.RELEASE_DATE))
        assertEquals("", candidate.fieldValue(AudioTagField.COMMENT))
        assertTrue(candidate.availableFields().contains(AudioTagField.LYRICS))
        assertTrue(candidate.availableFields().contains(AudioTagField.TRACK))
        assertEquals(AudioTagField.LYRICS, candidate.availableFields().last())
        assertEquals(
            listOf("网易云音乐", "酷狗音乐", "QQ音乐", "Apple Music", "MusicBrainz"),
            listOf(
                OnlineMetadataSource.NETEASE.label,
                OnlineMetadataSource.KUGOU.label,
                OnlineMetadataSource.QQ_MUSIC.label,
                OnlineMetadataSource.APPLE_MUSIC.label,
                OnlineMetadataSource.MUSICBRAINZ.label,
            ),
        )
    }
}
