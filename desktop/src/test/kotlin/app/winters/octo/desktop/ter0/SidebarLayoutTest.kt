package app.winters.octo.desktop.ter0

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SidebarLayoutTest {
    private var hidden = emptySet<String>()
    private var order = emptyList<String>()

    @Before
    fun inMemory() {
        Ter0Settings.keep = false
        hidden = Ter0Settings.sidebarHidden
        order = Ter0Settings.sidebarOrder
        Ter0Settings.sidebar(emptySet(), emptyList())
    }

    @After
    fun back() {
        Ter0Settings.sidebar(hidden, order)
        Ter0Settings.keep = true
    }

    private fun shown() = SidebarLayout.arrange(SidebarLayout.Library) { it }

    @Test
    fun entriesMoveAndHide() {
        assertEquals(SidebarLayout.Library, shown())
        SidebarLayout.move("Artists", shown(), -1)
        SidebarLayout.move("Artists", shown(), -1)
        assertEquals(listOf("Mixes", "Artists", "Songs", "Albums", "Genres", "Library health"), shown())
        SidebarLayout.hide("Genres", true)
        assertEquals(listOf("Mixes", "Artists", "Songs", "Albums", "Library health"), shown())
        // The first can't go further up, the last no further down.
        SidebarLayout.move("Mixes", shown(), -1)
        SidebarLayout.move("Library health", shown(), 1)
        assertEquals(listOf("Mixes", "Artists", "Songs", "Albums", "Library health"), shown())
        // Shown again, it comes back where it was.
        SidebarLayout.hide("Genres", false)
        assertEquals(listOf("Mixes", "Artists", "Songs", "Albums", "Genres", "Library health"), shown())
    }

    // The other group's order is its own.
    @Test
    fun eachGroupKeepsItsOwnOrder() {
        SidebarLayout.move("Recently added", SidebarLayout.arrange(SidebarLayout.Yours) { it }, -1)
        SidebarLayout.move("Albums", shown(), -1)
        assertEquals(listOf("Recently added", "Recently played", "Stats", "Downloaded"), SidebarLayout.arrange(SidebarLayout.Yours) { it })
        assertEquals(listOf("Mixes", "Albums", "Songs", "Artists", "Genres", "Library health"), shown())
    }
}
