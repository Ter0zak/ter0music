package app.winters.octo.playlists

import java.time.LocalDate

private val TrailingAutomatic = Regex("""_automatic$""", RegexOption.IGNORE_CASE)
private val HofName = Regex("""^(\d{2})[\s_]+HoF$""", RegexOption.IGNORE_CASE)
private val MonthlyPrefix = Regex("""^(\d{2})_(\d{2})(?:[\s_]+(.*))?$""")
private val Dated = Regex("""^(\d{2})(?:_(\d{2}))?(?:[\s_]+(.*))?$""")
private val Separators = Regex("""\s*_+\s*""")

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

/** Years that have at least one `YY_MM` playlist, no later than [thisYear]. */
fun monthlyYears(names: List<String>, thisYear: Int = LocalDate.now().year): Set<Int> =
    names.mapNotNull(::datedName).filter { it.month != null && it.year <= thisYear }.mapTo(HashSet()) { it.year }

/** The year folder a playlist belongs in, or null. */
fun yearOf(name: String, years: Set<Int>): Int? = datedName(name)?.year?.takeIf { it in years }

/**
 * Cleans up a playlist name for display only without modifying the stored name on Navidrome.
 * Strips trailing `_automatic` (case-insensitive), optionally strips a leading `YY_MM ` / `YY_MM_`
 * prefix when a title follows, and replaces underscores with spaces.
 */
fun displayPlaylistName(raw: String, stripYearPrefix: Boolean = true): String {
    val clean = TrailingAutomatic.replace(raw.trimEnd(), "").trimEnd().ifBlank { raw }
    HofName.matchEntire(clean.trim())?.let { return "HoF 20${it.groupValues[1]}" }
    val match = MonthlyPrefix.matchEntire(clean.trim())
    val label = if (stripYearPrefix && match != null) {
        val month = match.groupValues[2].toIntOrNull()
        val rest = match.groupValues[3].trim()
        if (month != null && month in 1..12 && rest.isNotEmpty()) {
            rest
        } else {
            return clean
        }
    } else {
        if (match != null && match.groupValues[2].toIntOrNull() in 1..12) {
            return clean
        }
        clean
    }
    if ('_' !in label) return label
    return Separators.replace(label, " ").trim().ifEmpty { label }
}
