package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.ShownSongFields
import app.winters.octo.desktop.library.SongColumn
import app.winters.octo.desktop.library.clicking
import app.winters.octo.query.LibraryQuery
import app.winters.octo.query.QuerySort
import app.winters.octo.subsonic.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistSongsTest {
    private val original = listOf(
        Song("one", "Zebra", album = "Alpha", artist = "Guest", year = 2021, playCount = 12, duration = 150),
        Song("two", "Ángel", album = "Bravo", artist = "Host", year = 2025, playCount = 3, duration = 220),
    )
    private val fields = ShownSongFields({ it.id == "one" }, { 0 })
    private fun rows(query: LibraryQuery) = artistSongRows(original, query, fields)

    @Test
    fun keepsAlbumTracksAndMatchesAcrossFields() {
        assertEquals(original, rows(LibraryQuery()))
        assertEquals(original.take(1), rows(LibraryQuery(text = "guest alpha")))
        assertEquals(original.takeLast(1), rows(LibraryQuery(text = "angel")))
        assertEquals(emptyList<Song>(), rows(LibraryQuery(text = "absent")))
    }

    @Test
    fun eachHeadingSortsBothWays() {
        for (column in listOf(SongColumn.Title, SongColumn.Album, SongColumn.Year, SongColumn.Plays, SongColumn.Favourite, SongColumn.Length)) {
            val order = artistAlbumOrder.clicking(column)
            val first = if (column in listOf(SongColumn.Title, SongColumn.Year, SongColumn.Length)) original.reversed() else original
            val query = LibraryQuery(sort = QuerySort.of(order))
            assertEquals(column.title, first, rows(query))
            assertEquals(column.title, first.reversed(), rows(query.copy(sort = QuerySort.of(order.clicking(column)))))
            assertEquals(first, rows(query.copy(text = "a").cleared()))
        }
    }
}
