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
    fun generatedPlaylistLabelsKeepDatesSeparateFromWordBreaks() {
        assertEquals("Electronic Pop Fast Dance", playlistLabel("Electronic_Pop_Fast__Dance", years))
        assertEquals("April Change", playlistLabel("26_04 April_Change", years))
        assertEquals("26_04 April", playlistLabel("26_04 April", emptySet()))
        assertEquals("Living In Colour", playlistLabel("Living In Colour_automatic", years))
        assertEquals("Pop Rock", playlistLabel("Pop_Rock_automatic", emptySet()))
        assertEquals("Automatic", playlistLabel("Automatic", years))
        assertEquals("Living automatic", playlistLabel("Living automatic", years))
        assertEquals("April", playlistLabel("26_04 April_automatic", years))
        assertEquals("Pop Rock", playlistLabel("Pop_Rock", emptySet()))
    }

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
