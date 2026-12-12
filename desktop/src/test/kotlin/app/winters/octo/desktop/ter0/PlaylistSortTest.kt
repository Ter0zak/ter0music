package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.Playlist
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistSortTest {
    private fun p(name: String, changed: String = "", created: String = "", songs: Int = 0) =
        Playlist(id = name, name = name, changed = changed, created = created, songCount = songs)

    private val lists = listOf(
        p("25_Gym", "2025-03-01", "2025-01-01", 40),
        p("9_Old", "2019-01-01", "2009-01-01", 5),
        p("24_Gym", "2026-11-01", "2024-01-01", 80),
        p("Éte", "2024-06-01", "2024-06-01", 10),
        p("apple", "2023-01-01", "2023-01-01", 20),
    )

    private fun names(choice: PlaylistSortChoice) = sortPlaylists(lists, choice).map { it.name }

    @Test
    fun serverOrderKeepsTheServersOrder() {
        assertEquals(lists.map { it.name }, names(PlaylistSortChoice()))
    }

    // Digits by value, case and accents aside.
    @Test
    fun namesSortAsPeopleReadThem() {
        assertEquals(listOf("9_Old", "24_Gym", "25_Gym", "apple", "Éte"), names(PlaylistSortChoice(PlaylistOrder.Name)))
        assertEquals(listOf("Éte", "apple", "25_Gym", "24_Gym", "9_Old"), names(PlaylistSortChoice(PlaylistOrder.Name, reversed = true)))
    }

    @Test
    fun datesAndSizesPutTheMostFirst() {
        assertEquals("24_Gym", names(PlaylistSortChoice(PlaylistOrder.Updated)).first())
        assertEquals("25_Gym", names(PlaylistSortChoice(PlaylistOrder.Created)).first())
        assertEquals("24_Gym", names(PlaylistSortChoice(PlaylistOrder.Songs)).first())
        assertEquals("9_Old", names(PlaylistSortChoice(PlaylistOrder.Songs, reversed = true)).first())
    }
}

class PlaylistCustomOrderTest {
    private val shown = listOf("a", "b", "c", "d", "e")

    // Dragged down, they land below the row dropped on; dragged up, above it.
    @Test
    fun aDropLandsOnTheSideItCameFrom() {
        assertEquals(listOf("b", "c", "a", "d", "e"), reordered(shown, listOf("a"), "c"))
        assertEquals(listOf("a", "e", "b", "c", "d"), reordered(shown, listOf("e"), "b"))
    }

    @Test
    fun severalPlaylistsMoveTogetherInTheirOrder() {
        assertEquals(listOf("c", "d", "a", "b", "e"), reordered(shown, listOf("a", "b"), "d"))
    }

    @Test
    fun aDropOnItselfMovesNothing() {
        assertEquals(null, reordered(shown, listOf("c"), "c"))
    }

    // Playlists made since the order was set come first.
    @Test
    fun newPlaylistsComeFirst() {
        val lists = listOf("x", "a", "b").map { Playlist(id = it, name = it) }
        val sorted = sortPlaylists(lists, PlaylistSortChoice(PlaylistOrder.Custom), listOf("b", "a"))
        assertEquals(listOf("x", "b", "a"), sorted.map { it.id })
    }
}
