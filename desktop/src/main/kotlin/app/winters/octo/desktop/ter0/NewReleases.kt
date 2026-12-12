package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.subsonic.Album
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

// Home's New releases: the newest albums of the artists you hearted (or of
// the whole library, while none is), by their full release date. Navidrome
// reads the whole date from the files' DATE tag (and ORIGINALDATE) and
// sends it; Octo showed only the year.

// When an album came out: this edition's date, else the first edition's,
// else its year; month and day 0 where the tags don't say.
fun releasedOn(album: Album): Triple<Int, Int, Int> {
    val date = album.releaseDate?.takeIf { (it.year ?: 0) > 0 } ?: album.originalReleaseDate?.takeIf { (it.year ?: 0) > 0 }
    return if (date != null) Triple(date.year ?: 0, date.month ?: 0, date.day ?: 0) else Triple(album.year ?: 0, 0, 0)
}

// The date in words, as much as is known: "May 27, 2024", "Apr 2021", "2021".
fun releaseText(album: Album, locale: Locale = Locale.US): String? {
    val (year, month, day) = releasedOn(album)
    if (year <= 0) return null
    if (month !in 1..12) return "$year"
    val name = Month.of(month).getDisplayName(TextStyle.SHORT, locale)
    return if (day in 1..31) "$name $day, $year" else "$name $year"
}

// The shelf's title and its albums, newest first; null when nothing has a date.
fun newReleases(index: LibraryIndex, count: Int = 20): Pair<String, List<Album>>? {
    val hearted = index.artists.filter { !it.starred.isNullOrBlank() }.mapTo(HashSet()) { it.id }
    fun byHearted(album: Album) = album.artistId in hearted || album.artists.any { it.id in hearted }
    val dated = index.albums.filter { releasedOn(it).first > 0 }
    val theirs = dated.filter(::byHearted)
    val (title, albums) = if (theirs.isNotEmpty()) "New from artists you love" to theirs else "New releases" to dated
    if (albums.isEmpty()) return null
    val newest = albums.sortedWith(compareByDescending<Album> { releasedOn(it).first }.thenByDescending { releasedOn(it).second }.thenByDescending { releasedOn(it).third })
    return title to newest.take(count)
}

// A play count, small, for Home's Most played: "103 plays".
fun playsText(plays: Long): String? = when {
    plays <= 0 -> null
    plays == 1L -> "1 play"
    else -> "$plays plays"
}

