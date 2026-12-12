package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.Song
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    // Each counted play says so, for the progress bar's glow.
    @Test
    fun aCountedPlayIsAnnounced() {
        val before = PlayCounts.serial
        PlayCounts.heard(song(1))
        assertEquals("s1", PlayCounts.lastHeardId)
        assertEquals(before + 1, PlayCounts.serial)
    }

    // A song is counted once its play is heard after it began; the start
    // stays put for the same song and round, and moves on for the next.
    @Test
    fun theStartOfASongIsKeptUntilTheNextOne() {
        val start = PlayCounts.serialAtStart(key = 7, round = 0)
        PlayCounts.heard(song(2))
        assertEquals(start, PlayCounts.serialAtStart(key = 7, round = 0))
        assertTrue(PlayCounts.serial > start)
        assertEquals(PlayCounts.serial, PlayCounts.serialAtStart(key = 7, round = 1))
        assertEquals(PlayCounts.serial, PlayCounts.serialAtStart(key = 8, round = 0))
    }
}
