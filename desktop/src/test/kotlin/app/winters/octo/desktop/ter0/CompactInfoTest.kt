package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.SongFact
import app.winters.octo.desktop.player.SongFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class CompactInfoTest {
    private val facts = listOf("Format", "File type", "Sample rate", "Bit depth", "Source", "Bitrate", "Track gain")
        .map { SongFact(it, "value") }

    @Test
    fun playingTrackKeepsOnlyTheExtraDetails() {
        val format = SongFormat("flac", true, 44100, 16)
        assertEquals(listOf("Bitrate", "Track gain"), compactInfo(facts, format, "server-id").map { it.label })
    }

    @Test
    fun detailsMissingFromTheHeaderStayAvailable() {
        assertEquals(listOf("Format", "Sample rate", "Bit depth", "Source", "Bitrate", "Track gain"),
            compactInfo(facts, null, "file:local").map { it.label })
        assertEquals(listOf("Bit depth", "Bitrate", "Track gain"),
            compactInfo(facts, SongFormat("flac", true, 44100), "server-id").map { it.label })
    }
}
