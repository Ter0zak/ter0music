package app.winters.octo.playback

import app.winters.octo.covers.PlaylistCoverStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarMixArtTest {
    @Test
    fun webPictureDetectsHttpAndHttpsUrls() {
        assertTrue(isWebPicture("https://www.theaudiodb.com/images/media/artist/thumb/abc.jpg"))
        assertTrue(isWebPicture("http://example.com/art.png"))
        assertFalse(isWebPicture("server:1:cover123"))
        assertFalse(isWebPicture("station-art:name|key||"))
        assertFalse(isWebPicture(""))
    }

    @Test
    fun artistMixStationArtOrdersPhotoThenCoverThenSeed() {
        val encoded = StationArt(
            name = "CHUU Mix",
            key = "mix-artist-1",
            artwork = "https://www.theaudiodb.com/images/media/artist/thumb/chuu.jpg",
            logos = listOf("server:1:artist-cover", "server:1:seed-cover"),
        ).encode()

        val decoded = stationArtOf(encoded)
        assertNotNull(decoded)
        assertEquals(
            listOf(
                "https://www.theaudiodb.com/images/media/artist/thumb/chuu.jpg",
                "server:1:artist-cover",
                "server:1:seed-cover",
            ),
            decoded!!.pictures,
        )
    }

    @Test
    fun nonArtistMixPlaylistArtUsesDesignedStyleAndSeedCovers() {
        val covers = listOf("server:1:a", "server:1:b", "server:1:c")
        val encoded = PlaylistArtRef(
            style = PlaylistCoverStyle.Designed,
            id = "daily",
            name = "Daily Mix".removeSuffix(" Mix"),
            line = "Mix",
            footer = null,
            glyph = null,
            covers = covers,
        ).encode()

        val decoded = playlistArtOf(encoded)
        assertNotNull(decoded)
        assertEquals(PlaylistCoverStyle.Designed, decoded!!.style)
        assertEquals("Daily", decoded.name)
        assertEquals("Mix", decoded.line)
        assertEquals(covers, decoded.covers)
    }
}
