package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.Album
import app.winters.octo.subsonic.ItemDate
import app.winters.octo.subsonic.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTopTest {
    @Test
    fun theArtistsMostPlayedAndNewestAlbums() {
        val songs = listOf(Song("1", "a", artistId = "x", playCount = 5), Song("2", "b", artistId = "x", playCount = 50), Song("3", "c", artistId = "y", playCount = 99))
        assertEquals(listOf("2", "1"), mostPlayedOf(songs, "x").map { it.id })
        val albums = listOf(
            Album("old", "Old", artistId = "x", year = 2020),
            Album("new", "New", artistId = "x", year = 2026, releaseDate = ItemDate(2026, 10, 8)),
            Album("mid", "Mid", artistId = "x", year = 2026, releaseDate = ItemDate(2026, 2, 1)),
            Album("other", "Other", artistId = "y", year = 2026),
        )
        assertEquals(listOf("new", "mid", "old"), albumsOf(albums, "x").map { it.id })
    }
}
