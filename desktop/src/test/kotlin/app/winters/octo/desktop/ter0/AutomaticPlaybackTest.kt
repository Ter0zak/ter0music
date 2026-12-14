package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.playback.QueueSource
import app.winters.octo.playback.encoded
import app.winters.octo.playback.queueSourceOf
import app.winters.octo.query.FilterPresets
import app.winters.octo.query.LibraryQuery
import app.winters.octo.query.QueryMatch
import app.winters.octo.query.apply
import app.winters.octo.subsonic.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticPlaybackTest {
    private val track = Song("1", "Kataomoi", artist = "Aimer", album = "daydream", musicBrainzId = "rec", isrc = listOf("JPU901602293"))
    private val copy = track.copy(id = "2", album = "blanc")
    private val live = track.copy(id = "3", musicBrainzId = "live", isrc = listOf("JPU902203942"))
    private val tags = listOf("Instrumental", "Interlude", "Nonstop Mix")
    private val blocked = tags.map { Song(it, "Ordinary", genres = listOf("Pop", it)) }

    @Test
    fun bothCopiesCanVetoAndTheSwitchIsReversible() {
        val index = LibraryIndex(blocked + track, emptyList(), emptyList())
        val sparse = blocked.map { it.copy(genres = emptyList()) }
        val candidates = sparse + track + live.copy(genre = "Pop; NONSTOP MIX")
        assertEquals(listOf(track), candidates.automaticSongs(index, enabled = true))
        assertEquals(candidates, candidates.automaticSongs(index, enabled = false))
        assertTrue((sparse + blocked).automaticSongs(null, enabled = true).isEmpty())
        assertFalse(track.copy(title = "Interlude", genre = "Instrumental Rock").skipTag())
        assertTrue(track.copy(genres = listOf("Pop", " interLUDE ")).skipTag())
    }

    @Test
    fun separateReleasesShareAnIdentityButDifferentPerformancesSurvive() {
        val versions = listOf(track, copy.copy(isrc = emptyList()), copy.copy(id = "4", musicBrainzId = null), live)
        assertEquals(listOf(track, live), versions.automaticSongs(null, enabled = true))
        assertEquals(listOf(live), versions.automaticSongs(null, listOf(track), enabled = true))
        assertEquals(versions, versions.automaticSongs(null, enabled = false))
    }

    @Test
    fun defaultsMatchSecondaryGenresAndRoundTripAsEditableRules() {
        val defaults = LibraryQuery().withAutomaticDefaults()
        assertEquals(tags, defaults.rules.map { it.text })
        assertEquals(listOf(track), defaults.apply(blocked + track, 0))
        val json = checkNotNull(navidromeRules(defaults).first)
        assertEquals(defaults, queryFromNavidrome(json).first)
        assertEquals(defaults, defaults.withAutomaticDefaults())
        val explicit = LibraryQuery(listOf(FilterPresets.genre("Interlude")))
        assertEquals(explicit, explicit.withAutomaticDefaults())
        val any = explicit.copy(match = QueryMatch.Any)
        assertEquals(any, any.withAutomaticDefaults())
        val source = QueueSource.Played("Interlude", explicit = true)
        assertEquals(source, queueSourceOf(source.encoded()))
    }
}
