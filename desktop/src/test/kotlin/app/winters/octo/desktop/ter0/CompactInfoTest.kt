package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.SongFact
import app.winters.octo.desktop.player.SongFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class CompactInfoTest {
    private val hidden = listOf("Track gain", "Track peak", "Album gain", "Album peak", "ISRC", "ISRCs", "Recording MBID")
    private val facts = (hidden + listOf("Format", "File type", "Sample rate", "Bit depth", "Source", "Bitrate"))
        .map { SongFact(it, "value") }

    @Test
    fun playingTrackKeepsOnlyTheExtraDetails() {
        val format = SongFormat("flac", true, 44100, 16)
        assertEquals(listOf("Bitrate"), compactInfo(facts, format, "server-id").map { it.label })
    }

    @Test
    fun externalTracksKeepStreamingDetails() {
        assertEquals(listOf("Format", "File type", "Sample rate", "Bit depth", "Source", "Bitrate"),
            compactInfo(facts, null, "remote", outside = true).map { it.label })
    }

    @Test
    fun detailsMissingFromTheHeaderStayAvailable() {
        assertEquals(listOf("Format", "Sample rate", "Bit depth", "Source", "Bitrate"),
            compactInfo(facts, null, "file:local").map { it.label })
        assertEquals(listOf("Bit depth", "Bitrate"),
            compactInfo(facts, SongFormat("flac", true, 44100), "server-id").map { it.label })
    }
}
