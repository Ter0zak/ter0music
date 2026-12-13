package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistExtrasTest {
    private fun song(id: String, plays: Long) = Song(id, id, playCount = plays)

    private val lastFm = listOf(song("hit", 2), song("deep", 0), song("single", 1))
    private val own = listOf(song("hit", 2), song("deep", 0), song("single", 1), song("mine", 40), song("b-side", 30))

    @Test
    fun eachMixPicksItsOwnWay() {
        assertEquals(listOf("hit", "deep", "single"), popularSongs(PopularMix.Community, lastFm, own).map { it.id })
        assertEquals(listOf("mine", "b-side", "hit", "single"), popularSongs(PopularMix.Personal, lastFm, own).map { it.id })
        // Half Last.fm's place, half the plays: Last.fm's top song, played
        // here too, then the most played here, then the rest by both.
        val mixed = popularSongs(PopularMix.Mixed, lastFm, own).map { it.id }
        assertEquals(listOf("hit", "mine", "b-side", "deep", "single"), mixed)
        assertTrue(mixed.indexOf("hit") < mixed.indexOf("single"))
    }

    // With no ranking from Last.fm, Mixed is the listener's own.
    @Test
    fun withoutLastFmMixedIsYours() {
        assertEquals(popularSongs(PopularMix.Personal, emptyList(), own), popularSongs(PopularMix.Mixed, emptyList(), own))
    }

    @Test
    fun artistAudioMuseUsesTheFirstEligibleRankedTrackThenAlbumTracks() {
        val external = song("online", 3).copy(isExternal = true)
        val tagged = own.first().copy(genres = listOf("Pop", "Instrumental"))
        val ranked = listOf(external, own.first(), own.last())
        assertEquals(own.last(), artistSonicSeed(ranked, listOf(tagged)))
        assertEquals(own.first(), artistSonicSeed(emptyList(), own))
        assertEquals(null, artistSonicSeed(listOf(external), listOf(tagged)))
    }

    @Test
    fun linksGoToTheArtist() {
        val links = artistLinks("Sigur Rós", null, "mbid-1").toMap()
        assertEquals("https://www.last.fm/music/Sigur+R%C3%B3s", links["Last.fm"])
        assertEquals("https://musicbrainz.org/artist/mbid-1", links["MusicBrainz"])
        assertEquals("https://open.spotify.com/search/Sigur%20R%C3%B3s/artists", links["Spotify"])
    }
}
