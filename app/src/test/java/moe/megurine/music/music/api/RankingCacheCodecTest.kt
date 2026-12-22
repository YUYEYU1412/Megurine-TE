package moe.megurine.music.music.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RankingCacheCodecTest {
    private val items = listOf(
        StreamApi.RankingItem("#top:1", "热歌榜", "https://example.com/1.jpg"),
        StreamApi.RankingItem("#top:2", "新歌榜", "https://example.com/2.jpg"),
    )

    @Test
    fun boardRoundTripKeepsSheetRaw() {
        val raw = RankingCacheCodec.encodeBoard("kw", items, mapOf("#top:1" to "{\"id\":\"#top:1\"}"))
        val decoded = RankingCacheCodec.decodeBoard(raw)
        assertEquals("kw", decoded?.sourceId)
        assertEquals(items, decoded?.items)
        assertEquals(mapOf("#top:1" to "{\"id\":\"#top:1\"}"), decoded?.sheetRaw)
    }

    @Test
    fun rankingRoundTripAndSourceFilter() {
        val raw = RankingCacheCodec.encodeRanking("qq", items)
        val decoded = RankingCacheCodec.decodeRanking(raw, "qq")
        assertEquals("qq", decoded?.sourceId)
        assertEquals(items, decoded?.items)
        assertNull(RankingCacheCodec.decodeRanking(raw, "kw"))
        assertEquals(items, RankingCacheCodec.decodeRanking(raw)?.items)
    }

    @Test
    fun emptyOrMalformedReturnsNull() {
        assertNull(RankingCacheCodec.decodeBoard("{}"))
        assertNull(RankingCacheCodec.decodeBoard("not-json"))
        assertNull(RankingCacheCodec.decodeRanking("{\"sourceId\":\"kw\",\"items\":[{}]}"))
        assertNull(RankingCacheCodec.decodeRanking("bad"))
        assertEquals(emptyList<StreamApi.RankingItem>(), RankingCacheCodec.decodeBoard("{\"items\":[]}")?.items ?: emptyList<StreamApi.RankingItem>())
    }
}
