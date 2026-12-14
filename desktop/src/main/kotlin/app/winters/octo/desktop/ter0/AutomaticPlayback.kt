package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.query.LibraryQuery
import app.winters.octo.query.QueryField
import app.winters.octo.query.QueryMatch
import app.winters.octo.query.QueryOp
import app.winters.octo.query.QueryRule
import app.winters.octo.subsonic.Playlist
import app.winters.octo.subsonic.Song

internal const val AUTO_FILTER = "Skip tagged tracks"
internal const val AUTO_HELP = "Skip Instrumental, Interlude and Nonstop Mix in shuffle, mixes, radio and autoplay. New live lists start with these exclusions."
internal val automaticFilter get() = Brand.AUTOMATIC_FILTER && Ter0Settings.skipTagged

internal fun Playlist.isGeneratedMix() = name.endsWith("_automatic", ignoreCase = true) ||
    octoGroup in setOf("genre", "decade", "year", "country", "artist", "forYou", "station")

private val excludedGenres = listOf("Instrumental", "Interlude", "Nonstop Mix")
private val separators = Regex("[;,|/]")
private fun excludedTag(tag: String): Boolean {
    val value = tag.trim()
    if (excludedGenres.any { value.equals(it, true) }) return true
    return separators.containsMatchIn(tag) && tag.split(separators).any { part ->
        excludedGenres.any { part.trim().equals(it, true) }
    }
}

internal fun Song.skipTag(): Boolean = genres.any(::excludedTag) || genre?.let(::excludedTag) == true

// Keep the older title / version checks specific to generated mixes.
internal fun Song.skipMix(): Boolean = Ter0Settings.skipTagged && (skipTag() || isInstrumental())

internal fun LibraryQuery.withAutomaticDefaults(): LibraryQuery {
    val wantsExcludedGenre = rules.any { rule ->
        rule.field == QueryField.Genre && rule.op == QueryOp.Is && excludedGenres.any { it.equals(rule.text, true) }
    }
    if (match != QueryMatch.All || wantsExcludedGenre) return this
    val defaults = excludedGenres.map { QueryRule(QueryField.Genre, QueryOp.IsNot, text = it) }
    return copy(rules = (rules + defaults).distinct())
}

// Prefer a recording ID over comparing titles. Different live and studio
// recordings can have the same artist, title and even running time.
internal class Recordings {
    private val ids = HashSet<String>()
    private val recordings = HashSet<String>()
    private val codes = HashSet<String>()

    fun add(song: Song): Boolean {
        if (!ids.add(song.id)) return false
        val recording = song.musicBrainzId.identifier()
        if (recording != null && recording in recordings) return false
        val isrc = song.isrc.mapNotNull { it.replace("-", "").identifier() }
        if (isrc.any { it in codes }) return false
        if (recording != null) recordings.add(recording)
        codes.addAll(isrc)
        return true
    }
}

// Similarity replies can have fewer tags than the library or newer ones.
// A veto from either copy applies to every occurrence of that server ID.
internal fun List<Song>.automaticSongs(
    index: LibraryIndex?, before: List<Song> = emptyList(), enabled: Boolean = automaticFilter,
    mix: Boolean = false,
): List<Song> {
    if (!enabled || isEmpty()) return this
    fun blocked(song: Song) = song.skipTag() || (mix && song.isInstrumental())
    val rejected = filterToIds(::blocked)
    val seen = Recordings()
    before.forEach { seen.add(index?.songById(it.id) ?: it) }
    return filter { song ->
        val local = index?.songById(song.id)
        song.id !in rejected && (local == null || local === song || !blocked(local)) &&
            seen.add(if (local != null && (local.musicBrainzId != null || local.isrc.isNotEmpty())) local else song)
    }
}

private inline fun List<Song>.filterToIds(test: (Song) -> Boolean): Set<String> =
    buildSet { for (song in this@filterToIds) if (test(song)) add(song.id) }

internal fun List<Song>.radioExclusions(suggestions: List<Song>, enabled: Boolean = automaticFilter): Set<String> =
    if (enabled) filterToIds { it.skipTag() } + suggestions.filterToIds { it.skipTag() } else emptySet()
