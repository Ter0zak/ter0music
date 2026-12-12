package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.listening.LoggedPlay
import app.winters.octo.desktop.listening.LoggedSong
import app.winters.octo.subsonic.Artist
import app.winters.octo.subsonic.Song
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OneTwoTest {
    @Test
    fun onlyANewerReleaseIsOffered() {
        assertTrue(Updater.isNewer("ter0-v1.2.0", "1.1.0"))
        assertTrue(Updater.isNewer("ter0-v1.10.0", "1.9.3"))
        assertFalse(Updater.isNewer("ter0-v1.1.0", "1.1.0"))
        assertFalse(Updater.isNewer("ter0-v1.0.9", "1.1.0"))
        assertFalse(Updater.isNewer("ter0-archive-mobile", "1.1.0"))
    }

    // The script that installs after quitting is valid shell and waits for the app.
    @Test
    fun theUpdateScriptIsValidShell() {
        val script = Updater.script(1234, "/usr/bin/gh", "/home/u/.local/opt/ter0music/bin/ter0music", "/tmp/u.log")
        assertTrue(script.startsWith("while kill -0 1234"))
        assertTrue(script.contains("release download --repo Ter0zak/ter0music"))
        val file = File.createTempFile("upd", ".sh").apply { writeText(script); deleteOnExit() }
        val check = ProcessBuilder("sh", "-n", file.path).redirectErrorStream(true).start()
        assertEquals(check.inputStream.bufferedReader().readText(), 0, check.waitFor())
    }

    @Test
    fun mixesComeFromWhatYouPlay() {
        val songs = listOf(
            Song("a1", "A1", artistId = "x", artist = "X", playCount = 50), Song("a2", "A2", artistId = "x", artist = "X", playCount = 40),
            Song("b1", "B1", artistId = "y", artist = "Y", playCount = 10),
        )
        val index = LibraryIndex(songs, emptyList(), listOf(Artist("x", "X", coverArt = "cx"), Artist("y", "Y")))
        val now = 1_000_000_000_000L
        val log = listOf(LoggedPlay(now - 1000, 1, LoggedSong("b1", "B1")), LoggedPlay(now - 2000, 1, LoggedSong("b1", "B1")))
        val mixes = mixesOf(index, log, now)
        assertEquals(listOf("Daily mix", "Y mix", "X mix"), mixes.map { it.title })
        assertEquals("b1", mixes[0].seeds.first().id)
        assertEquals("cx", mixes[2].coverArt)
        val mixed = interleave(listOf(songs[0]), listOf(listOf(songs[1], songs[2]), listOf(songs[2], Song("c", "C"))), size = 4)
        assertEquals(listOf("a1", "a2", "b1", "c"), mixed.map { it.id })
    }
}
