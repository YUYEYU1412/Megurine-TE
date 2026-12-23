package moe.megurine.music.music.lyrics

import moe.megurine.music.music.store.LocalLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTest {
    private val lrc = """
        [00:01.00]Hello <00:01.50>world <00:02.00>again
        [00:03.00][00:05.00]chorus
        [00:07.50]
    """.trimIndent()

    @Test
    fun wordByWordIndexAndEnglishTranslation() {
        val lines = buildLyrics(
            raw = lrc,
            translationRaw = "[00:01.00]你好\n[00:03.00]副歌",
            romanRaw = "[00:01.00]ni hao",
            dropEmptyLines = true,
            wordByWord = true,
        )
        assertEquals(3, lines.size)
        val first = lines[0]
        assertEquals(1000L, first.timeMs)
        assertEquals("Hello world again", first.text)
        assertEquals("你好", first.translation)
        assertEquals("ni hao", first.roman)
        assertEquals(3, first.words.size)
        assertEquals(LyricWord(1000L, 1500L, "Hello", true), first.words[0])
        assertEquals(LyricWord(1500L, 2000L, "world", true), first.words[1])
        assertEquals(LyricWord(2000L, 3000L, "again", false), first.words[2])
        assertTrue(lines[1].words.isEmpty())
        assertEquals("chorus", lines[1].text)
        assertEquals("副歌", lines[1].translation)
        assertEquals(5000L, lines[2].timeMs)
    }

    @Test
    fun wordByWordDisabledDropsWordTimings() {
        val lines = buildLyrics(lrc, null, wordByWord = false)
        assertEquals(3, lines.size)
        assertTrue(lines.all { it.words.isEmpty() && it.romanWords.isEmpty() })
    }

    @Test
    fun emptyLinesKeptOnlyWhenRequested() {
        val withoutEmpty = buildLyrics(lrc, null, dropEmptyLines = true)
        assertEquals(3, withoutEmpty.size)
        val withEmpty = buildLyrics(lrc, null, dropEmptyLines = false)
        assertEquals(4, withEmpty.size)
        assertEquals(7500L, withEmpty.last().timeMs)
        assertEquals("", withEmpty.last().text)
        assertFalse(withEmpty.last().words.isNotEmpty())
    }

    @Test
    fun currentLineIndexHonorsOffsetAndBounds() {
        val lines = buildLyrics(lrc, null)
        assertEquals(0, currentLineIndex(lines, 0L))
        assertEquals(0, currentLineIndex(lines, 880L))
        assertEquals(1, currentLineIndex(lines, 2_880L))
        assertEquals(1, currentLineIndex(lines, 4_879L))
        assertEquals(2, currentLineIndex(lines, 4_880L))
        assertEquals(2, currentLineIndex(lines, 5_000L))
        assertEquals(-1, currentLineIndex(emptyList(), 100L))
    }

    @Test
    fun inlineTimestampOnlyLineStillProducesWords() {
        val lines = buildLyrics("[00:10.00]<00:10.00>一<00:10.50>二", null)
        assertEquals(1, lines.size)
        assertEquals("一二", lines[0].text)
        assertEquals(2, lines[0].words.size)
        assertEquals(10_000L, lines[0].words[0].startTimeMs)
        assertEquals(10_500L, lines[0].words[1].startTimeMs)
        assertEquals(15_000L, lines[0].words[1].endTimeMs)
    }

    @Test
    fun romanModeOffDoesNotGenerate() {
        val jp = "[00:01.00]見続けよう"
        val lines = buildLyrics(jp, null, romanMode = "off")
        assertEquals("", lines[0].roman)
        assertTrue(lines[0].romanTokens.isEmpty())
    }

    @Test
    fun romanModeOnGeneratesHepburnAndTokens() {
        val jp = "[00:01.00]こんにちは世界"
        val lines = buildLyrics(jp, null, romanMode = "on")
        // 赫本式：こんにちは = konnichiha，含汉字「世界」由 Kuromoji 读 sekai
        assertEquals("konnichihasekai", lines[0].roman)
        assertTrue(lines[0].romanTokens.isNotEmpty())
        assertTrue(lines[0].romanTokens.any { it.text == "世界" && it.roman == "sekai" })
    }

    @Test
    fun romanModeAutoDetectsJapaneseByKana() {
        val jp = "[00:01.00]さようなら"
        val auto = buildLyrics(jp, null, romanMode = "auto")
        assertTrue(auto[0].roman.isNotBlank())
        val chinese = "[00:01.00]你好世界"
        val autoCn = buildLyrics(chinese, null, romanMode = "auto")
        // 无假名 → 不判为日语歌 → 不生成
        assertEquals("", autoCn[0].roman)
        assertTrue(autoCn[0].romanTokens.isEmpty())
    }

    @Test
    fun romanModeOnKeepsExistingTrack() {
        // 已有独立 roman 轨时原样保留，不覆盖
        val lines = buildLyrics("[00:01.00]こんにちは", null, "[00:01.00]explicit-roman", romanMode = "on")
        assertEquals("explicit-roman", lines[0].roman)
        assertTrue(lines[0].romanTokens.isEmpty())
    }

    @Test
    fun japaneseFullWidthSpaceIsNotSplitIntoTranslation() {
        val raw = """
            [00:39.70]このまま夜になっても
            [00:45.58]何かを食べて眠くなっても
            [00:51.34]今更　寂しくなっても
            [00:57.23]ただ　今は思い出すだけ
        """.trimIndent()
        val lines = buildLyrics(raw, null)
        assertEquals(4, lines.size)
        assertTrue(lines.all { it.translation.isEmpty() })
        assertEquals("このまま夜になっても", lines[0].text)
        assertEquals("今更　寂しくなっても", lines[2].text)
        assertEquals("ただ　今は思い出すだけ", lines[3].text)
    }

    @Test
    fun sameTimestampJapaneseLinesAreNotTranslation() {
        val lines = buildLyrics("[00:51.34]今更\n[00:51.34]寂しくなっても", null)
        assertEquals(2, lines.size)
        assertEquals("今更", lines[0].text)
        assertEquals("", lines[0].translation)
        assertEquals("寂しくなっても", lines[1].text)
        assertEquals("", lines[1].translation)
    }

    @Test
    fun thinSpaceInlineTranslationStillSplits() {
        val lines = buildLyrics("[00:01.00]Hello\u2009你好", null)
        assertEquals("Hello", lines[0].text)
        assertEquals("你好", lines[0].translation)
    }

    @Test
    fun independentTranslationTrackStillWins() {
        val lines = buildLyrics(
            "[00:51.34]今更　寂しくなっても",
            "[00:51.34]事到如今　即使寂寞",
        )
        assertEquals("今更　寂しくなっても", lines[0].text)
        assertEquals("事到如今　即使寂寞", lines[0].translation)
    }

    @Test
    fun id3ReadSizeCoversUsltAfterLargeCover() {
        // 真实样本：ID3v2.3 标签 525248 字节，521KB APIC 之后是 3160 字节 USLT 歌词。
        val header = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0,
            0x00, 0x20, 0x07, 0x40,
        )
        assertEquals(525258, LocalLyrics.id3ReadSize(header))
        assertEquals(512 * 1024, LocalLyrics.id3ReadSize(ByteArray(10)))
    }

    @Test
    fun wavHeaderDetectsRiffWaveOnly() {
        val wav = "RIFF".toByteArray(Charsets.US_ASCII) + byteArrayOf(0, 0, 0, 0) +
            "WAVE".toByteArray(Charsets.US_ASCII)
        assertTrue(LocalLyrics.isWavHeader(wav))
        val mp3 = ByteArray(12) { 0 }
        "ID3".toByteArray(Charsets.US_ASCII).copyInto(mp3)
        assertFalse(LocalLyrics.isWavHeader(mp3))
        assertFalse(LocalLyrics.isWavHeader(wav.copyOf(10)))
    }

    @Test
    fun id3ParseRecoversUsltAfterCorruptFrame() {
        val lyric = "[00:01.00]hello"
        val usltBody = byteArrayOf(3, 'e'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte(), 0) +
            lyric.toByteArray(Charsets.UTF_8)
        val badFrame = "BADF".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(0, 0, 0, 3, 0, 0, 1, 2, 3)
        val usltFrame = "USLT".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(0, 0, 0, usltBody.size.toByte()) + byteArrayOf(0, 0) + usltBody
        val payload = badFrame + usltFrame
        val tag = "ID3".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(3, 0, 0) +
            byteArrayOf(
                ((payload.size ushr 21) and 0x7f).toByte(),
                ((payload.size ushr 14) and 0x7f).toByte(),
                ((payload.size ushr 7) and 0x7f).toByte(),
                (payload.size and 0x7f).toByte(),
            ) + payload
        assertEquals(lyric, LocalLyrics.parse(tag)?.lyric)
    }

    @Test
    fun extensionFromMimeFallsBackForAudioTypes() {
        assertEquals("mp3", LocalLibrary.extensionFromMime("audio/mpeg"))
        assertEquals("flac", LocalLibrary.extensionFromMime("audio/flac"))
        assertEquals("wav", LocalLibrary.extensionFromMime("audio/x-wav"))
        assertEquals("m4a", LocalLibrary.extensionFromMime("audio/mp4"))
        assertEquals("", LocalLibrary.extensionFromMime(null))
        assertEquals("", LocalLibrary.extensionFromMime("application/octet-stream"))
    }
}
