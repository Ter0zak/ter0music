package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.playlists.SidebarPlaylistRow
import app.winters.octo.subsonic.Playlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class YearFoldersTest {
    private val names = listOf(
        "On Repeat — Monthly", "26 HoF", "26_12", "26_11 November", "26_04 April Change Up",
        "25 HoF", "25_04 Birthday April 🎉", "4*+", "Korean", "50 Cent",
    )
    private val years = monthlyYears(names, thisYear = 2026)

    @Test
    fun onlyYearsWithMonthlyPlaylistsCount() {
        assertEquals(setOf(2025, 2026), years)
    }

    @Test
    fun namesLoseTheirDatePrefix() {
        Locale.setDefault(Locale.US)
        assertEquals("April Change Up", shownName("26_04 April Change Up", years))
        assertEquals("HoF", shownName("26 HoF", years))
        assertEquals("December", shownName("26_12", years))
        assertEquals("Birthday April 🎉", shownName("25_04 Birthday April 🎉", years))
        assertEquals("4*+", shownName("4*+", years))
        assertEquals("50 Cent", shownName("50 Cent", years))
        assertEquals("Korean", shownName("Korean", years))
        assertNull(datedName("26_13 Nope"))
    }

    private fun playlist(name: String) = Playlist(id = name, name = name)

    @Test
    fun aYearsFolderSitsWhereItsFirstPlaylistWould() {
        val lists = names.map(::playlist)
        val folded = yearFolderRows(lists, emptyList(), emptySet(), rail = false, years)
        val shown = folded.map { if (it is SidebarPlaylistRow.Folder) "[${it.folder.name} ${it.playlists}]" else (it as SidebarPlaylistRow.Item).playlist.name }
        assertEquals(listOf("On Repeat — Monthly", "[2026 4]", "[2025 2]", "4*+", "Korean", "50 Cent"), shown)
        val open = yearFolderRows(lists, emptyList(), setOf("${YEAR_FOLDER}2026"), rail = false, years)
        val inside = open.filterIsInstance<SidebarPlaylistRow.Item>().filter { it.depth == 1 }.map { it.playlist.name }
        assertEquals(listOf("26 HoF", "26_12", "26_11 November", "26_04 April Change Up"), inside)
    }
}
