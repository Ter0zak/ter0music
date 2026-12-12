package app.winters.octo.desktop.ter0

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
}
