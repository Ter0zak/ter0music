package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.ArtistShelf
import app.winters.octo.subsonic.Album
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleasesTest {
    private fun album(id: String, year: Int) = Album(id = id, name = id, year = year)

    @Test
    fun theArtistsOwnShelvesBecomeOneNewestFirst() {
        val shelves = listOf(
            ArtistShelf("Albums", "Albums", listOf(album("a2020", 2020), album("a2024", 2024))),
            ArtistShelf("SinglesAndEps", "Singles and EPs", listOf(album("s2025", 2025), album("e2019", 2019))),
            ArtistShelf("AppearsOn", "Appears on", listOf(album("x", 2023))),
        )
        val condensed = condenseShelves(shelves)
        assertEquals(listOf("Releases", "Appears on"), condensed.map { it.title })
        assertEquals(listOf("s2025", "a2024", "a2020", "e2019"), condensed.first().albums.map { it.id })
        assertTrue(togglesReleases(condensed, condensed.first()))
        assertFalse(togglesReleases(condensed, condensed.last()))
        assertTrue(togglesReleases(shelves, shelves.first()))
    }

    @Test
    fun aSingleShelfStaysAsItIs() {
        val shelves = listOf(ArtistShelf("Albums", "Albums", listOf(album("a", 2020))))
        assertEquals(shelves, condenseShelves(shelves))
        assertFalse(togglesReleases(shelves, shelves.first()))
    }
}
