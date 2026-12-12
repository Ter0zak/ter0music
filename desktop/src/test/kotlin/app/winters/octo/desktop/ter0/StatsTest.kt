package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.listening.LoggedPlay
import app.winters.octo.desktop.listening.LoggedSong
import app.winters.octo.desktop.nav.Page
import app.winters.octo.subsonic.Song
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {
    private fun song(id: String, artist: String, album: String, plays: Long, seconds: Int = 200) =
        Song(id, "Song $id", album = album, albumId = "al-$album", artist = artist, artistId = "ar-$artist", duration = seconds, playCount = plays)

    private val songs = listOf(
        song("1", "IU", "Palette", 30), song("2", "IU", "Palette", 10), song("3", "STAYC", "2LOVE", 25),
        song("4", "Aimer", "daydream", 0),
    )

    @Test
    fun allTimeCountsNavidromesPlays() {
        val stats = allTimeStats(songs, mapOf("ar-IU" to "아이유").let { it::get })
        assertEquals(65L, stats.plays)
        assertEquals(3, stats.songs)
        assertEquals(2, stats.artists)
        assertEquals(65L * 200 * 1000, stats.heardMs)
        assertEquals(listOf("Song 1", "Song 3", "Song 2"), stats.topSongs.map { it.title })
        assertEquals(listOf("아이유", "STAYC"), stats.topArtists.map { it.title })
        assertEquals(Page.Artist("ar-IU", "아이유"), stats.topArtists.first().open)
        assertEquals(listOf(40L, 25L), stats.topAlbums.map { it.plays })
    }

    // A stretch counts the plays logged here since it began; a song gone
    // from the library still counts, as the log kept it.
    @Test
    fun aStretchCountsThisComputersPlays() {
        val from = 1_000L
        fun play(at: Long, id: String) = LoggedPlay(at, 60_000, LoggedSong(id, "Song $id", "STAYC", "ar-STAYC", "2LOVE", "al-2LOVE"))
        val log = listOf(play(500, "3"), play(1_500, "3"), play(2_000, "3"), play(2_500, "gone"))
        val stats = periodStats(log, from, songs.associateBy { it.id })
        assertEquals(3L, stats.plays)
        assertEquals(180_000L, stats.heardMs)
        assertEquals(listOf("Song 3", "Song gone"), stats.topSongs.map { it.title })
        assertEquals(listOf(3L), stats.topAlbums.map { it.plays })
    }

    @Test
    fun stretchesStartWhereTheySay() {
        val zone = ZoneId.of("America/New_York")
        val day = LocalDate.of(2026, 12, 12)
        assertEquals(LocalDate.of(2026, 12, 1).atStartOfDay(zone).toInstant().toEpochMilli(), StatsPeriod.Month.from(day, zone))
        assertEquals(LocalDate.of(2026, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli(), StatsPeriod.Year.from(day, zone))
        assertEquals(LocalDate.of(2026, 12, 6).atStartOfDay(zone).toInstant().toEpochMilli(), StatsPeriod.Week.from(day, zone))
        assertEquals("1 h 5 min", listenedText(65 * 60_000L))
    }
}
