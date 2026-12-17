package app.winters.octo.home

import app.winters.octo.catalog.AlbumEntity
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/**
 * Parses `"2026-12-08"`, `"2021-04"`, or `"2021"` (with `-`, `.`, or `/`) into `(year, month, day)`,
 * using `0` for any missing component.
 */
fun parseReleaseDate(text: String): Triple<Int, Int, Int>? {
    val parts = text.trim().split('-', '.', '/').map { it.trim().toIntOrNull() ?: return null }
    if (parts.isEmpty() || parts[0] <= 0) return null
    return Triple(parts[0], parts.getOrElse(1) { 0 }, parts.getOrElse(2) { 0 })
}

/**
 * Returns `(year, month, day)` for [album] using Navidrome's `albumDates` map when available,
 * falling back to [AlbumEntity.year].
 */
fun releasedOn(album: AlbumEntity, dates: Map<String, String>): Triple<Int, Int, Int> {
    val fromMap = (dates[album.nativeId] ?: dates[album.id])?.let(::parseReleaseDate)?.takeIf { it.first > 0 }
    if (fromMap != null) return fromMap
    return Triple(album.year ?: 0, 0, 0)
}

/**
 * Formats an album's release date as `"Dec 8, 2026"`, `"Apr 2021"`, or `"2021"`,
 * or null if no year is known.
 */
fun releaseText(album: AlbumEntity, dates: Map<String, String>, locale: Locale = Locale.US): String? {
    val (year, month, day) = releasedOn(album, dates)
    if (year <= 0) return null
    if (month !in 1..12) return "$year"
    val name = Month.of(month).getDisplayName(TextStyle.SHORT, locale)
    return if (day in 1..31) "$name $day, $year" else "$name $year"
}

/**
 * Computes Home's top "New from artists you love" shelf (or "New releases" if no artists are
 * hearted), sorted newest-first by full release date.
 */
fun newReleases(
    albums: List<AlbumEntity>,
    heartedArtistIds: Set<String>,
    dates: Map<String, String>,
    count: Int = 20,
): Pair<String, List<AlbumEntity>>? {
    val dated = albums.filter { releasedOn(it, dates).first > 0 }
    val theirs = dated.filter { it.artistId in heartedArtistIds }
    val (title, chosen) = if (theirs.isNotEmpty()) "New from artists you love" to theirs else "New releases" to dated
    if (chosen.isEmpty()) return null
    val newest = chosen.sortedWith(
        compareByDescending<AlbumEntity> { releasedOn(it, dates).first }
            .thenByDescending { releasedOn(it, dates).second }
            .thenByDescending { releasedOn(it, dates).third }
    )
    return title to newest.take(count)
}
