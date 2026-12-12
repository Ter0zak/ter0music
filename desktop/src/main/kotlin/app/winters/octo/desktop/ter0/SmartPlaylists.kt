package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.AppState
import app.winters.octo.livelists.LiveList
import app.winters.octo.query.FieldKind
import app.winters.octo.query.LibraryQuery
import app.winters.octo.query.QueryField
import app.winters.octo.query.QueryMatch
import app.winters.octo.query.QueryOp
import app.winters.octo.query.QueryRule
import app.winters.octo.subsonic.PictureChange
import app.winters.octo.subsonic.saveSmartPlaylist
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// A live list (Octo's rules, kept on this computer) as a Navidrome smart
// playlist, so every app sees it (Symfonium too) and Navidrome keeps it
// filled. Octo's rules are close to Navidrome's own: a field, a test and a
// value, all or any of them, a sort and a limit.

// Navidrome's name for each field; null where it has none (composers are
// never carried, and "lossless" has no field of its own).
private fun navidromeField(field: QueryField): String? = when (field) {
    QueryField.Title -> "title"
    QueryField.Artist -> "artist"
    QueryField.Album -> "album"
    QueryField.AlbumArtist -> "albumartist"
    QueryField.Genre -> "genre"
    QueryField.Format -> "filetype"
    QueryField.Year -> "year"
    QueryField.Plays -> "playcount"
    QueryField.Rating -> "rating"
    QueryField.Duration -> "duration"
    QueryField.BitRate -> "bitrate"
    QueryField.Bpm -> "bpm"
    QueryField.Added -> "dateadded"
    QueryField.LastPlayed -> "lastplayed"
    QueryField.Favourite -> "loved"
    QueryField.Composer, QueryField.Lossless -> null
}

// Navidrome's field for each of Octo's song orders.
private val SortFields = mapOf(
    "Title" to "title", "Artist" to "artist", "Album" to "album", "RecentlyAdded" to "dateadded",
    "Year" to "year", "Length" to "duration", "MostPlayed" to "playcount", "RecentlyPlayed" to "lastplayed",
    "Rating" to "rating", "Liked" to "loved", "DateLiked" to "dateloved",
)

private fun day(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString()

// One rule in Navidrome's form ({"test": {"field": value}}), or null when
// it can't be said there.
fun navidromeRule(rule: QueryRule): JsonObject? {
    if (!rule.complete) return null
    val field = navidromeField(rule.field) ?: return null
    fun test(op: String, value: JsonElement) = buildJsonObject { put(op, buildJsonObject { put(field, value) }) }
    fun number(n: Long) = JsonPrimitive(n)
    return when (rule.op) {
        QueryOp.Is -> when (rule.field.kind) {
            FieldKind.Flag -> test("is", JsonPrimitive(rule.flag!!))
            FieldKind.Number -> test("is", number(rule.number!!))
            else -> test("is", JsonPrimitive(rule.text!!))
        }
        QueryOp.IsNot -> if (rule.field.kind == FieldKind.Number) test("isNot", number(rule.number!!)) else test("isNot", JsonPrimitive(rule.text!!))
        QueryOp.Contains -> test("contains", JsonPrimitive(rule.text!!))
        QueryOp.DoesNotContain -> test("notContains", JsonPrimitive(rule.text!!))
        QueryOp.StartsWith -> test("startsWith", JsonPrimitive(rule.text!!))
        // Navidrome has "greater than" and "less than", on whole numbers.
        QueryOp.AtLeast -> test("gt", number(rule.number!! - 1))
        QueryOp.AtMost -> test("lt", number(rule.number!! + 1))
        QueryOp.Between -> test("inTheRange", JsonArray(listOf(number(rule.number!!), number(rule.to!!))))
        QueryOp.InTheLast -> test("inTheLast", number(rule.days!!.toLong()))
        QueryOp.NotInTheLast -> test("notInTheLast", number(rule.days!!.toLong()))
        QueryOp.Before -> test("before", JsonPrimitive(day(rule.at!!)))
        QueryOp.After -> test("after", JsonPrimitive(day(rule.at!!)))
        QueryOp.Never -> null
    }
}

// A query as Navidrome's rules, and what of it couldn't be carried over
// (in words, for the listener); null rules when nothing could.
fun navidromeRules(query: LibraryQuery): Pair<JsonObject?, List<String>> {
    val left = mutableListOf<String>()
    val rules = query.rules.mapNotNull { rule ->
        navidromeRule(rule).also { if (it == null) left += "${rule.field.name} ${rule.op.name}".lowercase() }
    }
    if (query.text.isNotBlank()) left += "the words typed (\"${query.text.trim()}\")"
    if (rules.isEmpty()) return null to left
    val order = query.sort
    val sort = order?.let { SortFields[it.by] }
    if (order != null && sort == null) left += "its order"
    return buildJsonObject {
        put(if (query.match == QueryMatch.Any) "any" else "all", JsonArray(rules))
        if (sort != null) {
            put("sort", sort)
            put("order", if (order?.descending == true) "desc" else "asc")
        }
        query.limit?.let { put("limit", it) }
    } to left
}

// Saves `list` on Navidrome as a smart playlist: the one made from it
// before when it's still there, else a new one.
fun AppState.saveAsSmartPlaylist(list: LiveList) {
    val client = connection?.client ?: return
    val (rules, left) = navidromeRules(list.query)
    if (rules == null) {
        notice = "\"${list.name}\" has no rules Navidrome understands."
        return
    }
    val before = Ter0Settings.smartPlaylists[list.id]?.takeIf { id -> playlists.any { it.id == id } }
    scope.launch {
        val (id, outcome) = client.saveSmartPlaylist(before, list.name, "Made in ter0music from a live list.", rules)
        when (outcome) {
            PictureChange.Done -> {
                id?.let { Ter0Settings.smartPlaylist(list.id, it) }
                refreshPlaylists()
                notice = buildString {
                    append(if (before != null) "Updated \"${list.name}\" on Navidrome." else "\"${list.name}\" is now a smart playlist on Navidrome.")
                    if (left.isNotEmpty()) append(" Not carried over: ${left.joinToString(", ")}.")
                }
            }
            PictureChange.Refused -> notice = "Navidrome didn't allow it."
            PictureChange.Failed -> notice = "The smart playlist couldn't be saved on Navidrome."
        }
    }
}
