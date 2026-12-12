package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.Artist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleSearchTest {
    private val artists = listOf(Artist("1", "Beyoncé"), Artist("2", "Bey"), Artist("3", "Sigur Rós"))

    // The artist named just as typed, accents and case aside.
    @Test
    fun theTopResultIsTheArtistNamed() {
        assertEquals("1", topArtist("beyonce", artists)?.id)
        assertEquals("3", topArtist("SIGUR ROS ", artists)?.id)
        assertNull(topArtist("beyon", artists))
        assertNull(topArtist("b", artists))
    }

    @Test
    fun theListUnderTheFieldOnlyHoldsRecentSearchesAndCommands() {
        assertEquals(true, searchListShown("", on = true))
        assertEquals(true, searchListShown("> theme", on = true))
        assertFalse(searchListShown("radiohead", on = true))
    }

    // Composers and other credit-only names stay out of search.
    @Test
    fun creditOnlyArtistsAreLeftOut() {
        assertTrue(performs(app.winters.octo.subsonic.Artist("a", "Justin Bieber", roles = listOf("albumartist", "artist", "composer"))))
        assertTrue(performs(app.winters.octo.subsonic.Artist("b", "2 Chainz", roles = listOf("artist"))))
        assertTrue(performs(app.winters.octo.subsonic.Artist("c", "No roles")))
        assertFalse(performs(app.winters.octo.subsonic.Artist("d", "Justin Reinstein", roles = listOf("composer", "lyricist"))))
    }
}

