package app.winters.octo.desktop.ter0

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.winters.octo.desktop.AppState
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

// Monthly playlists named "YY_MM Name" ("26_04 April Change Up") or a
// year's own "YY Name" ("26 HoF") go in a folder for their year (2026,
// one of this app's folders: LocalFolders.kt), and show without the prefix: "April Change Up", "HoF", or the month's
// name for one named "26_12" alone. Only in this app: the names on
// Navidrome (and in Symfonium) stay as they are. A year counts once a
// "YY_MM" playlist has it, so a name like "50 Cent" stays put.

private val Dated = Regex("""^(\d{2})(?:_(\d{2}))?(?:\s+(.*))?$""")

data class DatedName(val year: Int, val month: Int?, val rest: String)

fun datedName(name: String): DatedName? {
    val match = Dated.matchEntire(name.trim()) ?: return null
    val year = 2000 + match.groupValues[1].toInt()
    val month = match.groupValues[2].takeIf { it.isNotEmpty() }?.toInt()
    if (month != null && month !in 1..12) return null
    val rest = match.groupValues[3].trim()
    if (month == null && rest.isEmpty()) return null
    return DatedName(year, month, rest)
}

// The years with at least one "YY_MM" playlist, no later than this one.
fun monthlyYears(names: List<String>, thisYear: Int = LocalDate.now().year): Set<Int> =
    names.mapNotNull(::datedName).filter { it.month != null && it.year <= thisYear }.mapTo(HashSet()) { it.year }

// The year folder a playlist goes in, or null.
fun yearOf(name: String, years: Set<Int>): Int? = datedName(name)?.year?.takeIf { it in years }

// The name as the app shows it.
fun shownName(name: String, years: Set<Int>): String {
    val dated = datedName(name)?.takeIf { it.year in years } ?: return name
    return dated.rest.ifEmpty { Month.of(dated.month!!).getDisplayName(TextStyle.FULL, Locale.getDefault()).replaceFirstChar { it.titlecase() } }
}

const val YEAR_FOLDER = "ter0y:"

private val separators = Regex("""\s*_+\s*""")
private val HofName = Regex("""^(\d{2})[\s_]+HoF$""", RegexOption.IGNORE_CASE)

internal fun playlistLabel(name: String, years: Set<Int>): String {
    // AudioMuse uses the raw suffix to replace generated playlists.
    val clean = name.removeSuffix("_automatic").trimEnd().ifBlank { name }
    HofName.matchEntire(clean.trim())?.let { return "HoF 20${it.groupValues[1]}" }
    val label = shownName(clean, years)
    // Keep visible date prefixes intact when year folders are disabled.
    if ('_' !in label || datedName(label) != null) return label
    return separators.replace(label, " ").trim().ifEmpty { label }
}

object YearFolders {
    var years by mutableStateOf<Set<Int>>(emptySet())
        private set

    val on: Boolean get() = Brand.YEAR_FOLDERS && Ter0Settings.yearFolders

    // A playlist's name as the app shows it (the sidebar, its page, its
    // designed cover).
    fun shown(name: String): String =
        if (Brand.YEAR_FOLDERS) playlistLabel(name, if (on) years else emptySet()) else name

    // Works out the years from the playlists' names, and files the dated
    // ones in their year's folder (LocalFolders) whenever either changes.
    @Composable
    fun Follow(app: AppState) {
        if (!Brand.YEAR_FOLDERS) return
        val names = app.playlists.map { it.name }
        val filing = Ter0Settings.yearFolders
        val local = LocalFolders.serves(app)
        LaunchedEffect(names, filing, local) {
            years = monthlyYears(names)
            if (local) LocalFolders.fileByYear(app.playlists, years, filing)?.let(app::takeFolders)
        }
    }
}
