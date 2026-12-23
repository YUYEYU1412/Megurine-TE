package moe.megurine.music.music.store

import moe.megurine.music.music.Song
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class HomeRecommendStoreTest {
    @Before
    fun setUp() = HomeRecommendStore.clear()

    private fun song(id: String) = Song(
        id = id,
        name = "Song $id",
        artists = listOf("A"),
        album = "",
        picId = "",
        lyricId = "",
    )

    @Test
    fun onlineUpdateDoesNotTouchOfflineBatch() {
        val pool = (1..12).map { song("$it") }
        val offline = HomeRecommendStore.ensureProcessBatch(pool)
        assertEquals(10, offline.size)

        val online = listOf(song("online-1"), song("online-2"))
        HomeRecommendStore.update(online)

        assertEquals(online, HomeRecommendStore.onlineSongs.value)
        assertEquals(emptyList<Song>(), HomeRecommendStore.offlineSongs.value)
        assertEquals(offline, HomeRecommendStore.ensureProcessBatch(pool))
    }

    @Test
    fun offlineRefreshDoesNotTouchOnlineRecommendations() {
        val online = listOf(song("online-1"))
        HomeRecommendStore.update(online)

        val pool = (1..12).map { song("$it") }
        val refreshed = HomeRecommendStore.refreshWith(pool)
        assertEquals(10, refreshed.size)
        assertEquals(online, HomeRecommendStore.onlineSongs.value)
        assertEquals(refreshed, HomeRecommendStore.offlineSongs.value)
        assertEquals(refreshed, HomeRecommendStore.ensureProcessBatch(pool))
    }

    @Test
    fun onlineBatchContainsOnlyOnlineSongs() {
        val local = song("local-1").copy(localUri = "content://audio/1")
        val online = (1..12).map { song("online-$it") }
        HomeRecommendStore.warmOnlinePool(listOf(local) + online)

        val batch = HomeRecommendStore.ensureOnlineBatch()
        assertEquals(10, batch.size)
        assertEquals(true, batch.all { !it.isLocal })
        assertEquals(batch, HomeRecommendStore.onlineSongs.value)
        assertEquals(emptyList<Song>(), HomeRecommendStore.offlineSongs.value)
    }
}
