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
    fun anEmptyFolderShowsFirst() {
        LocalFolders.save("n", "New", null)
        val rows = localFolderRows(lists.take(2), emptyList(), tree(), emptySet(), rail = false)
        assertEquals(listOf("[New]", "On Repeat", "26 HoF"), shown(rows))
    }
}
