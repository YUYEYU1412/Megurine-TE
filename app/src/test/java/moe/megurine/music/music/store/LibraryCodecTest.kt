package moe.megurine.music.music.store

import moe.megurine.music.music.FavoriteAlbum
import moe.megurine.music.music.FollowedArtist
import moe.megurine.music.music.Playlist
import moe.megurine.music.music.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryCodecTest {
    private fun song(id: String, source: String = "mf@kw@plugin") = Song(
        id = id,
        name = "歌名 $id",
        artists = listOf("歌手一", "歌手二"),
        album = "专辑",
        picId = "pic",
        lyricId = "lyric",
        durationMs = 12345L,
        source = source,
        cover = "https://example.com/$id.jpg",
        artistIds = listOf("a1", "a2"),
        popularity = 7,
        albumId = "alb",
        albumMid = "mid",
        songMid = "smid",
        bitrateKbps = 320,
        sampleRateHz = 44100,
        bitDepth = 24,
        qualityLabel = "SQ",
        fileSizeBytes = 999L,
        addedAtMs = 111L,
    )

    @Test
    fun songsRoundTrip() {
        val list = listOf(song("1"), song("2", "mfauto"))
        val decoded = decodeSongs(encodeSongs(list))
        assertEquals(list.size, decoded.size)
        assertEquals(list[0].id, decoded[0].id)
        assertEquals(list[0].name, decoded[0].name)
        assertEquals(list[0].artists, decoded[0].artists)
        assertEquals(list[0].artistIds, decoded[0].artistIds)
        assertEquals(list[0].durationMs, decoded[0].durationMs)
        assertEquals(list[0].source, decoded[0].source)
        assertEquals(list[0].bitrateKbps, decoded[0].bitrateKbps)
        assertEquals(list[1].source, decoded[1].source)
    }

    @Test
    fun playlistsRoundTrip() {
        val list = listOf(
            Playlist(id = "p1", name = "列表", songs = listOf(song("1")), createdAt = 123L, cover = "cover"),
            Playlist(id = "p2", name = "空列表", createdAt = 456L),
        )
        val decoded = decodePlaylistsChecked(encodePlaylists(list)).items
        assertEquals(2, decoded.size)
        assertEquals("列表", decoded[0].name)
        assertEquals(1, decoded[0].songs.size)
        assertEquals("1", decoded[0].songs[0].id)
        assertEquals(123L, decoded[0].createdAt)
        assertEquals("cover", decoded[0].cover)
        assertTrue(decoded[1].songs.isEmpty())
    }

    @Test
    fun favoriteAlbumsAndArtistsRoundTrip() {
        val albums = listOf(
            FavoriteAlbum(id = "al1", name = "专辑A", artist = "歌手", cover = "c", mid = "m", pluginId = "p", addedAt = 9L),
        )
        val decodedAlbums = decodeFavoriteAlbumsChecked(encodeFavoriteAlbums(albums)).items
        assertEquals(albums, decodedAlbums)
        val artists = listOf(FollowedArtist(name = "歌手", id = "art", pluginId = "p", avatar = "a"))
        assertEquals(artists, decodeFollowedArtistsChecked(encodeFollowedArtists(artists)).items)
    }

    @Test
    fun blankIsEmptyNotFailure() {
        val blank = decodeSongsChecked("")
        assertTrue(blank.items.isEmpty())
        assertFalse(blank.failed)
        val nullResult = decodePlaylistsChecked(null)
        assertTrue(nullResult.items.isEmpty())
        assertFalse(nullResult.failed)
    }

    @Test
    fun malformedJsonReportsFailureAndKeepsEmpty() {
        assertEquals(emptyList<Song>(), decodeSongs("{broken"))
        assertTrue(decodeSongsChecked("[1,2,").failed)
        assertTrue(decodePlaylistsChecked("{\"not\":\"array\"}").failed)
        assertTrue(decodeFavoriteAlbumsChecked("not-json").failed)
        assertTrue(decodeFollowedArtistsChecked("[{").failed)
        val valid = decodeSongsChecked("[{\"id\":\"x\",\"name\":\"n\",\"source\":\"mf@kw@1\"}]")
        assertFalse(valid.failed)
        assertEquals(1, valid.items.size)
    }

    @Test
    fun emptyArrayIsValid() {
        val result = decodePlaylistsChecked("[]")
        assertFalse(result.failed)
        assertTrue(result.items.isEmpty())
    }
}
