package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.subsonic.Album
import app.winters.octo.subsonic.Artist
import app.winters.octo.subsonic.ItemDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NewReleasesTest {
    private fun album(id: String, artist: String, year: Int, month: Int? = null, day: Int? = null) =
        Album(id, "Album $id", artist = artist, artistId = "ar-$artist", year = year, releaseDate = ItemDate(year, month, day))

    @Test
    fun theWholeDateInWords() {
        assertEquals("May 27, 2024", releaseText(album("a", "aespa", 2024, 5, 27)))
        assertEquals("Apr 2021", releaseText(album("b", "STAYC", 2021, 4)))
        assertEquals("2021", releaseText(album("c", "IU", 2021)))
        assertNull(releaseText(Album("d", "No date")))
    }

    // Hearted artists' albums, newest first by the whole date: two releases
    // in one year come in their order.
    @Test
    fun heartedArtistsNewestFirst() {
        val albums = listOf(
            album("1", "DAY6", 2024, 9, 2), album("2", "DAY6", 2024, 11, 1), album("3", "IU", 2025, 1, 5),
            album("4", "Other", 2026, 3, 3),
        )
        val artists = listOf(Artist("ar-DAY6", "DAY6", starred = "2026-01-01"), Artist("ar-IU", "IU", starred = "2026-01-01"), Artist("ar-Other", "Other"))
        val (title, shown) = newReleases(LibraryIndex(emptyList(), albums, artists))!!
        assertEquals("New from artists you love", title)
        assertEquals(listOf("3", "2", "1"), shown.map { it.id })
        val (all, every) = newReleases(LibraryIndex(emptyList(), albums, artists.map { it.copy(starred = null) }))!!
        assertEquals("New releases", all)
        assertEquals("4", every.first().id)
    }

    @Test
    fun datesAreReadAsMuchAsTheySay() {
        assertEquals(Triple(2026, 12, 8), parseDate("2026-12-08"))
        assertEquals(Triple(2021, 4, 0), parseDate("2021-04"))
        assertEquals(Triple(2026, 5, 6), parseDate("2026.05.06"))
        assertEquals(Triple(2021, 0, 0), parseDate("2021"))
        assertNull(parseDate("soon"))
    }
}

