package app.winters.octo.desktop.ter0

import app.winters.octo.catalog.ReleaseGroup
import app.winters.octo.catalog.newestFirst
import app.winters.octo.desktop.library.ArtistShelf

// An artist's own releases on one shelf, newest first, rather than Octo's
// Albums, Singles and EPs, Compilations and Live; "Appears on" stays apart.
// The same for the releases found online. Off, Octo's shelves as they are.

const val RELEASES_TITLE = "Releases"

private val Merged = setOf(ReleaseGroup.Albums, ReleaseGroup.SinglesAndEps, ReleaseGroup.Compilations, ReleaseGroup.Live).map { it.name }

private fun groupOf(shelf: ArtistShelf): String = shelf.key.removePrefix("outside-")

fun condenseShelves(shelves: List<ArtistShelf>): List<ArtistShelf> {
    val out = ArrayList<ArtistShelf>()
    for (outside in listOf(false, true)) {
        val family = shelves.filter { it.outside == outside }
        val merging = family.filter { groupOf(it) in Merged }
        if (merging.size < 2) {
            out += family
            continue
        }
        val first = merging.first()
        val albums = newestFirst(merging.flatMap { it.albums }.distinctBy { it.id }, { it.year }, { it.name })
        val title = if (first.title == groupTitle(first)) RELEASES_TITLE else "$RELEASES_TITLE not in your library"
        family.forEach { shelf ->
            when {
                shelf === first -> out += ArtistShelf(if (outside) "outside-Releases" else "Releases", title, albums, outside)
                groupOf(shelf) in Merged -> Unit
                else -> out += shelf
            }
        }
    }
    return out
}

private fun groupTitle(shelf: ArtistShelf): String = ReleaseGroup.entries.firstOrNull { it.name == groupOf(shelf) }?.title ?: shelf.title

// Whether a shelf is the one the Combine / Split by type link sits on: the
// first of the artist's own release shelves.
fun togglesReleases(shelves: List<ArtistShelf>, shelf: ArtistShelf): Boolean =
    shelves.firstOrNull { !it.outside && (groupOf(it) in Merged || it.key == "Releases") } === shelf &&
        (shelf.key == "Releases" || shelves.count { !it.outside && groupOf(it) in Merged } > 1)
