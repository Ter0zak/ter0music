package app.winters.octo.desktop.ter0

import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.booleanOrNull
import java.time.LocalDate
import app.winters.octo.subsonic.smartPlaylistRules
import app.winters.octo.subsonic.Playlist
import app.winters.octo.query.QuerySort
import app.winters.octo.desktop.nav.Page
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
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
internal val SortFields = mapOf(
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
        val (id, outcome) = client.saveSmartPlaylist(before, list.name, playlists.firstOrNull { it.id == before }?.comment ?: "Made in ter0music from a live list.", rules)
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

// Navidrome's field names back to Octo's.
private val FieldsBack: Map<String, QueryField> = QueryField.entries.mapNotNull { f -> navidromeFieldName(f)?.let { it to f } }.toMap()

private fun navidromeFieldName(field: QueryField): String? = navidromeRule(sampleRule(field))?.values?.firstOrNull()?.let { (it as? JsonObject)?.keys?.firstOrNull() }

// A rule that is complete for `field`, only to learn its Navidrome name.
private fun sampleRule(field: QueryField): QueryRule = when (field.kind) {
    FieldKind.Text -> QueryRule(field, QueryOp.Contains, text = "x")
    FieldKind.Number -> QueryRule(field, QueryOp.Is, number = 1)
    FieldKind.Date -> QueryRule(field, QueryOp.InTheLast, days = 1)
    FieldKind.Flag -> QueryRule(field, QueryOp.Is, flag = true)
}

private fun dayMillis(text: String): Long? = runCatching { LocalDate.parse(text.take(10)).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()

// One of Navidrome's rules as Octo's, or null when it can't be said here.
fun ruleFromNavidrome(rule: JsonObject): QueryRule? {
    val (op, body) = rule.entries.singleOrNull() ?: return null
    val (name, value) = (body as? JsonObject)?.entries?.singleOrNull() ?: return null
    val field = FieldsBack[name.lowercase()] ?: return null
    val p = value as? JsonPrimitive
    val number = p?.longOrNull ?: p?.doubleOrNull?.toLong()
    return when (op.lowercase()) {
        "is" -> when (field.kind) {
            FieldKind.Flag -> p?.booleanOrNull?.let { QueryRule(field, QueryOp.Is, flag = it) }
            FieldKind.Number -> number?.let { QueryRule(field, QueryOp.Is, number = it) }
            FieldKind.Text -> p?.contentOrNull?.let { QueryRule(field, QueryOp.Is, text = it) }
            FieldKind.Date -> null
        }
        "isnot" -> if (field.kind == FieldKind.Number) number?.let { QueryRule(field, QueryOp.IsNot, number = it) } else p?.contentOrNull?.let { QueryRule(field, QueryOp.IsNot, text = it) }
        "contains" -> p?.contentOrNull?.let { QueryRule(field, QueryOp.Contains, text = it) }
        "notcontains" -> p?.contentOrNull?.let { QueryRule(field, QueryOp.DoesNotContain, text = it) }
        "startswith" -> p?.contentOrNull?.let { QueryRule(field, QueryOp.StartsWith, text = it) }
        "gt" -> number?.let { QueryRule(field, QueryOp.AtLeast, number = it + 1) }
        "lt" -> number?.let { QueryRule(field, QueryOp.AtMost, number = it - 1) }
        "intherange" -> (value as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.longOrNull }?.takeIf { it.size == 2 }?.let { QueryRule(field, QueryOp.Between, number = it[0], to = it[1]) }
        "inthelast" -> number?.let { QueryRule(field, QueryOp.InTheLast, days = it.toInt()) }
        "notinthelast" -> number?.let { QueryRule(field, QueryOp.NotInTheLast, days = it.toInt()) }
        "before" -> p?.contentOrNull?.let(::dayMillis)?.let { QueryRule(field, QueryOp.Before, at = it) }
        "after" -> p?.contentOrNull?.let(::dayMillis)?.let { QueryRule(field, QueryOp.After, at = it) }
        else -> null
    }?.takeIf { it.complete }
}

// Navidrome's rules as Octo's query, and what couldn't be brought over.
fun queryFromNavidrome(rules: JsonObject): Pair<LibraryQuery, List<String>> {
    val any = rules["any"] is JsonArray
    val list = (rules["any"] ?: rules["all"]) as? JsonArray ?: JsonArray(emptyList())
    val left = mutableListOf<String>()
    val parsed = list.mapNotNull { element ->
        (element as? JsonObject)?.let(::ruleFromNavidrome).also { if (it == null) left += element.toString().take(60) }
    }
    val sortName = (rules["sort"] as? JsonPrimitive)?.contentOrNull?.lowercase()
    val sort = sortName?.let { s -> SortFields.entries.firstOrNull { it.value == s }?.key }
    if (sortName != null && sort == null) left += "the order ($sortName)"
    val descending = (rules["order"] as? JsonPrimitive)?.contentOrNull?.lowercase() == "desc"
    val limit = (rules["limit"] as? JsonPrimitive)?.intOrNull
    return LibraryQuery(parsed, if (any) QueryMatch.Any else QueryMatch.All, sort = sort?.let { QuerySort(it, descending) }, limit = limit) to left
}

// Smart playlists' rules, read once signed in and when the playlists change.
object SmartRules {
    var rules by mutableStateOf<Map<String, JsonObject>>(emptyMap())
        private set

    @Composable
    fun Follow(app: AppState) {
        if (!Brand.SMART_PLAYLISTS) return
        val client = app.connection?.client ?: return
        LaunchedEffect(client, app.playlists) { client.smartPlaylistRules()?.let { rules = it } }
    }
}

// Opens a smart playlist's rules in the live-list editor, linked to it, so
// "Update on Navidrome" changes it in place.
fun AppState.editSmartRules(playlist: Playlist) {
    val rules = SmartRules.rules[playlist.id] ?: return
    val (query, left) = queryFromNavidrome(rules)
    val linked = Ter0Settings.smartPlaylists.entries.firstOrNull { it.value == playlist.id }?.key?.let { id -> liveLists.lists.value.firstOrNull { it.id == id } }
    val list = if (linked != null) liveLists.save(linked.copy(query = query)) else liveLists.save(LiveList.new(playlist.name, query, System.currentTimeMillis()))
    Ter0Settings.smartPlaylist(list.id, playlist.id)
    navigator.go(Page.LiveList(list.id, editing = true))
    notice = if (left.isEmpty()) "Editing \"${playlist.name}\". Right-click it › Update on Navidrome to save." else "Editing \"${playlist.name}\". Not brought over: ${left.joinToString(", ")}."
}

// Whether a live list is only the editing copy of a smart playlist on
// Navidrome (made or updated there from it); the sidebar lists the playlist.
fun isNavidromeCopy(app: AppState, list: LiveList): Boolean =
    Brand.SMART_PLAYLISTS && Ter0Settings.smartPlaylists[list.id]?.let { id -> app.playlists.any { it.id == id } } == true

