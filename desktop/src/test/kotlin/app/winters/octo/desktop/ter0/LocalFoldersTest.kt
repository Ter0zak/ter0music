package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.playlists.SidebarPlaylistRow
import app.winters.octo.playlists.PlaylistFolderTree
import app.winters.octo.subsonic.Playlist
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class LocalFoldersTest {
    private var before = LocalFolderSave()

    @Before
    fun inMemory() {
        LocalFolders.keep = false
        before = LocalFolders.saved
        LocalFolders.saved = LocalFolderSave()
    }

    @After
    fun back() {
        LocalFolders.saved = before
        LocalFolders.keep = true
        FolderDrag.folder = null
    }

    private val names = listOf("On Repeat", "26 HoF", "26_12", "26_04 April Change Up", "25_04 Birthday April", "4*+", "Korean")
    private val lists = names.map { Playlist(id = it, name = it) }
    private val years = monthlyYears(names, thisYear = 2026)

    private fun tree() = LocalFolders.answer().let { PlaylistFolderTree(it.folders, it.places) }

    private fun shown(rows: List<SidebarPlaylistRow>) =
        rows.map { if (it is SidebarPlaylistRow.Folder) "[${it.folder.name}]" else (it as SidebarPlaylistRow.Item).let { i -> "  ".repeat(i.depth) + i.playlist.name } }

    @Test
    fun datedPlaylistsAreFiledByYearAndFoldersSitWhereTheirFirstWould() {
        LocalFolders.fileByYear(lists, years, on = true)
        val rows = localFolderRows(lists, emptyList(), tree(), setOf(yearFolderId(2026)), rail = false)
        assertEquals(listOf("On Repeat", "[2026]", "  26 HoF", "  26_12", "  26_04 April Change Up", "[2025]", "4*+", "Korean"), shown(rows))
        // Nothing more to file the second time.
        assertNull(LocalFolders.fileByYear(lists, years, on = true))
    }

    @Test
    fun aPlaylistMovedByHandStaysWhereItWasPut() {
        LocalFolders.fileByYear(lists, years, on = true)
        LocalFolders.place(listOf("26 HoF"), null)
        LocalFolders.fileByYear(lists, years, on = true)
        assertNull(tree().folderOf("26 HoF"))
        // Off, the year folders give back what they filed and go.
        LocalFolders.fileByYear(lists, years, on = false)
        assertEquals(emptyList<String>(), LocalFolders.saved.folders.map { it.name })
    }

    @Test
    fun aDeletedYearFolderIsNotMadeAgain() {
        LocalFolders.fileByYear(lists, years, on = true)
        LocalFolders.delete(yearFolderId(2025))
        LocalFolders.fileByYear(lists, years, on = true)
        assertEquals(listOf("2026"), LocalFolders.saved.folders.map { it.name })
        assertNull(tree().folderOf("25_04 Birthday April"))
    }

    @Test
    fun aFolderDroppedOnAFolderGoesInIt() {
        LocalFolders.save("k", "K-pop", null)
        LocalFolders.place(listOf("Korean"), "k")
        LocalFolders.save("a", "Asia", null)
        FolderDrag.folder = "k"
        LocalFolders.place(listOf("Korean"), "a")
        assertEquals("a", LocalFolders.saved.folders.first { it.id == "k" }.parent)
        assertEquals("k", tree().folderOf("Korean"))
        // Never into itself.
        FolderDrag.folder = "a"
        LocalFolders.place(listOf("Korean"), "k")
        assertNull(LocalFolders.saved.folders.first { it.id == "a" }.parent)
    }

    @Test
    fun pinsKeepFoldersTogetherAndUnpinRestoresOrder() {
        val year = yearFolderId(2025)
        LocalFolders.fileByYear(lists, years, on = true)
        LocalFolders.save("k", "Korean", null)
        LocalFolders.place(listOf("Korean"), "k")
        fun rows() = shown(localFolderRows(lists, listOf("4*+"), tree(), setOf(year), false, LocalFolders.saved.pinnedFolders))
        val original = rows()
        LocalFolders.togglePin(year)
        LocalFolders.togglePin("k")
        assertEquals(listOf("4*+", "[2025]", "  25_04 Birthday April", "[Korean]", "On Repeat", "[2026]"), rows())
        LocalFolders.togglePin(year)
        LocalFolders.togglePin("k")
        assertEquals(original, rows())
        LocalFolders.togglePin("k")
        LocalFolders.save("k", "K-pop", year)
        assertEquals(listOf("4*+", "On Repeat", "[2026]", "[2025]", "[K-pop]", "  25_04 Birthday April"), rows())
        LocalFolders.delete("k")
        assertEquals(emptyList<String>(), LocalFolders.saved.pinnedFolders)
    }

    @Test
    fun mixedPinsKeepContentsAndSortAcrossMoves() {
        val year = yearFolderId(2025)
        LocalFolders.fileByYear(lists, years, on = true)
        LocalFolders.togglePin(year)
        LocalFolders.save("k", "Korean", null)
        LocalFolders.togglePin("k")
        val pins = listOf("25_04 Birthday April", "4*+")
        fun keys() = localFolderRows(lists, pins, tree(), setOf(year), false,
            LocalFolders.saved.pinnedFolders, LocalFolders.saved.pinOrder).map { it.key }
        val initial = keys()
        LocalFolders.movePin(pins, "pf:$year", "pin:25_04 Birthday April", false)
        assertEquals(listOf("pf:$year", "pl:25_04 Birthday April", "pin:25_04 Birthday April", "pin:4*+", "pf:k"), keys().take(5))
        LocalFolders.movePin(pins, "pin:4*+", "pf:k", true)
        assertEquals("pin:4*+", keys()[4])
        LocalFolders.movePin(pins, "pf:k", "pf:$year", false)
        assertEquals("pf:k", keys().first())
        assertEquals(initial.toSet(), keys().toSet())
        assertEquals(year, tree().folderOf(pins.first()))
        LocalFolders.delete("k")
        assertEquals(false, "pf:k" in LocalFolders.saved.pinOrder)
    }

    @Test
    fun anEmptyFolderShowsFirst() {
        LocalFolders.save("n", "New", null)
        val rows = localFolderRows(lists.take(2), emptyList(), tree(), emptySet(), rail = false)
        assertEquals(listOf("[New]", "On Repeat", "26 HoF"), shown(rows))
    }

    // A folder dragged out to the top level, between playlists there.
    @Test
    fun aFolderDraggedOutGoesBackToTheTop() {
        LocalFolders.save("a", "Asia", null)
        LocalFolders.save("k", "K-pop", "a")
        LocalFolders.place(listOf("Korean"), "k")
        FolderDrag.folder = "k"
        LocalFolders.place(listOf("Korean"), null)
        assertNull(LocalFolders.saved.folders.first { it.id == "k" }.parent)
        assertEquals("k", tree().folderOf("Korean"))
    }

    // Dropped above a folder, they go just before its first playlist.
    @Test
    fun droppedAboveAFolderTheyGoJustBeforeIt() {
        val shown = listOf("a", "b", "f1", "f2", "c")
        assertEquals(listOf("a", "c", "b", "f1", "f2"), reorderedBefore(shown, listOf("c"), "b"))
        assertEquals(listOf("b", "a", "f1", "f2", "c"), reorderedBefore(shown, listOf("a"), "f1"))
    }

    // Dropped on a row's bottom half, they go just after it.
    @Test
    fun droppedBelowARowTheyGoJustAfterIt() {
        val shown = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "c", "a", "d"), reorderedAfter(shown, listOf("a"), "c"))
        assertEquals(listOf("a", "d", "b", "c"), reorderedAfter(shown, listOf("d"), "a"))
    }
}

