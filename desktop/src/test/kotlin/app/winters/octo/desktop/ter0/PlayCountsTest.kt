package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.Song
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayCountsTest {
    @After fun clean() = PlayCounts.forget()

    private fun song(plays: Long?) = Song(id = "s1", title = "S", playCount = plays)

    @Test
    fun aCountedPlayShowsAtOnce() {
        PlayCounts.heard(song(4))
        assertEquals(5L, PlayCounts.of(song(4)))
        PlayCounts.heard(song(4))
        assertEquals(6L, PlayCounts.of(song(4)))
    }

    // The page read again from the server already has the play: no double count.
    @Test
    fun theServersNewerCountIsNotAddedTo() {
        PlayCounts.heard(song(4))
        assertEquals(5L, PlayCounts.of(song(5)))
        assertEquals(9L, PlayCounts.of(song(9)))
    }

    @Test
    fun aSongNeverHeardHereShowsTheServersCount() {
        assertEquals(3L, PlayCounts.of(song(3)))
        assertEquals(null, PlayCounts.of(song(null)))
        PlayCounts.heard(song(null))
        assertEquals(1L, PlayCounts.of(song(null)))
    }
}
