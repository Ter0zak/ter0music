package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.winters.octo.catalog.searchKey
import app.winters.octo.design.GlassField
import app.winters.octo.design.OctoIcons
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.pages.SettingRow
import app.winters.octo.desktop.pages.SettingsCard
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

const val LISTEN_BRAINZ_CARD = "ListenBrainz (read only)"

@Composable
fun ListenBrainzCard() {
    SettingsCard(LISTEN_BRAINZ_CARD, OctoIcons.Wave) {
        SettingRow("ListenBrainz username", "Read public charts and listening history. Leave blank to disable. Navidrome handles scrobbling.") {
            Box(Modifier.width(260.dp)) {
                GlassField(Ter0Settings.listenBrainzUser, Ter0Settings::listenBrainz, Modifier.fillMaxWidth(), placeholder = "username")
            }
        }
    }
}

private val listenPace = RequestPace(1050)
private const val PAGE_SIZE = 1000

private fun JsonObject.word(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
private fun JsonObject.list(key: String) = (this[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
private fun JsonObject.ids() = (this["artist_mbids"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull.identifier() }
private fun JsonObject.fields(name: String) = this[name] as? JsonObject ?: JsonObject(emptyMap())

private fun musicLink(kind: String, id: String?) = id?.let { "https://musicbrainz.org/$kind/$it" }
private fun chartRow(row: JsonObject, kind: String): ChartEntry? {
    val name = row.word(if (kind == "recording") "track_name" else "${kind}_name") ?: return null
    val id = row.word("${kind}_mbid").identifier()
    return ChartEntry(name, if (kind == "artist") "" else row.word("artist_name").orEmpty(),
        row.word("listen_count")?.toLongOrNull() ?: 0, musicLink(kind, id), id, row.ids(), row.word("release_mbid"))
}

// Only public GETs. A rolling ListenBrainz "month" is not our calendar
// month. Page actual listens for exact local dates and historical reviews.
internal class ListenBrainz(
    private val http: OkHttpClient, private val username: String,
    private val base: String = "https://api.listenbrainz.org/1/", private val pace: RequestPace = listenPace,
) {
    private suspend fun get(path: String, stats: Boolean = false, params: Map<String, String> = emptyMap()): JsonObject {
        require(username.isNotBlank() && username !in listOf(".", ".."))
        val url = base.toHttpUrl().newBuilder().apply {
            if (stats) addPathSegment("stats")
            addPathSegment("user").addPathSegment(username).addPathSegment(path)
            params.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        val request = Request.Builder().url(url).header("User-Agent", "ter0music/1.3 (https://github.com/Ter0zak/ter0music)").build()
        pace.waitTurn()
        val (response, body) = runInterruptible(Dispatchers.IO) {
            http.newCall(request).execute().use { it to if (it.code == 200) it.body.string() else "" }
        }
        pace.observe(response)
        return when (response.code) {
            204 -> JsonObject(emptyMap())
            404 -> throw IOException("No public ListenBrainz profile found.")
            429 -> throw IOException("ListenBrainz is busy. Try again later.")
            200 -> {
                val root = Json.parseToJsonElement(body) as? JsonObject
                root?.get("payload") as? JsonObject ?: throw IOException("Missing ListenBrainz data.")
            }
            else -> throw IOException("ListenBrainz returned HTTP ${response.code}.")
        }
    }

    suspend fun review(index: LibraryIndex, range: StatsRange?, zone: ZoneId = ZoneId.systemDefault(), limit: Int = 50, history: ReviewHistory = ReviewHistory()): StatsView =
        withContext(Dispatchers.Default) {
            if (range == null) {
                suspend fun top(kind: String) = get(kind, true, mapOf("range" to "all_time", "count" to "50"))
                val plays = get("listen-count").word("count")?.toLongOrNull() ?: error("Missing listen count")
                val artists = top("artists")
                val albums = top("releases")
                val songs = top("recordings")
                chartView(artists.list("artists").mapNotNull { chartRow(it, "artist") },
                    albums.list("releases").mapNotNull { chartRow(it, "release") },
                    songs.list("recordings").mapNotNull { chartRow(it, "recording") }, plays,
                    songs.word("total_recording_count")?.toLongOrNull(), artists.word("total_artist_count")?.toLongOrNull(), index)
                    .copy(chartsPending = plays > 0 && (songs.isEmpty() || artists.isEmpty() || albums.isEmpty()))
            } else {
                val totals = ListenTotals(index, range)
                val days = history.brainz.read(range.start, range.end, LocalDate.now(zone), emptyList()) { start, end ->
                    listens(start, end, zone)
                }
                // Newest first, as in the original paginated response.
                for ((day, listens) in days.entries.reversed()) {
                    for (listen in listens) totals.add(day, listen)
                }
                totals.view(limit)
            }
        }

    private suspend fun listens(start: LocalDate, end: LocalDate, zone: ZoneId): Map<LocalDate, List<ListenCredit>> {
        val from = start.atStartOfDay(zone).toEpochSecond()
        var before = end.atStartOfDay(zone).toEpochSecond()
        val days = mutableMapOf<LocalDate, MutableList<ListenCredit>>()
        while (before > from) {
            val payload = get("listens", params = mapOf("max_ts" to "$before", "count" to "$PAGE_SIZE"))
            if (payload["listens"] !is JsonArray) throw IOException("Missing ListenBrainz history.")
            val page = payload.list("listens")
            var oldest = before
            for (listen in page) {
                val at = listen.word("listened_at")?.toLongOrNull() ?: continue
                oldest = minOf(at, oldest)
                if (at in from until before) {
                    val day = Instant.ofEpochSecond(at).atZone(zone).toLocalDate()
                    days.getOrPut(day) { mutableListOf() }.add(creditOf(listen.fields("track_metadata")))
                }
            }
            if (page.size < PAGE_SIZE || oldest <= from) break
            check(oldest < before) { "ListenBrainz history did not advance." }
            before = oldest
        }
        return days
    }
}

internal class ListenCredit(
    val title: String, val artist: String, val album: String?,
    val recording: String?, val release: String?, val ids: List<String>, val credits: Map<String?, String?>,
)

private fun creditOf(metadata: JsonObject): ListenCredit {
    val mapping = metadata.fields("mbid_mapping")
    val submitted = metadata.fields("additional_info")
    val recording = (mapping.word("recording_mbid") ?: submitted.word("recording_mbid")).identifier()
    val release = (submitted.word("release_mbid") ?: mapping.word("release_mbid")).identifier()
    val artist = metadata.word("artist_name") ?: "Unknown artist"
    val credits = mapping.list("artists").associate { it.word("artist_mbid").identifier() to it.word("artist_credit_name") }
    val ids = mapping.ids().ifEmpty { credits.keys.filterNotNull() }.ifEmpty { submitted.ids() }.distinct()
    return ListenCredit(metadata.word("track_name") ?: "Unknown recording", artist, metadata.word("release_name"),
        recording, release, ids, credits)
}

// Aggregate all listens, including recordings with no local match. Never
// substitute the performer on the album cover for the recording credit.
private class ListenTotals(private val index: LibraryIndex, private val range: StatsRange) {
    private val artists = LinkedHashMap<String, ChartEntry>()
    private val albums = LinkedHashMap<String, ChartEntry>()
    private val recordings = LinkedHashMap<String, ChartEntry>()
    private val names = index.artists.associate { it.musicBrainzId.identifier() to it.name }
    private val bars = LongArray(range.bars.size)
    private var count = 0L

    private fun MutableMap<String, ChartEntry>.increment(kind: String, name: String, id: String?, artist: String = "", ids: List<String> = emptyList(), release: String? = null) {
        val key = id ?: "name:${searchKey(name)}|${ids.joinToString().ifEmpty { searchKey(artist) }}"
        val before = this[key]
        this[key] = before?.copy(plays = before.plays + 1) ?: ChartEntry(name, artist, 1, musicLink(kind, id), id, ids, release)
    }

    fun add(day: LocalDate, listen: ListenCredit) = with(listen) {
        val bar = range.bars.indexOfLast { it.second <= day }
        if (bar >= 0) bars[bar]++
        count++
        if (ids.isEmpty()) artists.increment("artist", artist, null)
        for (id in ids) artists.increment("artist", credits[id] ?: names[id] ?: artist, id)
        album?.let { albums.increment("release", it, release, artist, ids) }
        recordings.increment("recording", title, recording, artist, ids, release)
    }

    fun view(limit: Int): StatsView {
        fun Map<String, ChartEntry>.top() = values.sortedByDescending { it.plays }
        return chartView(artists.top(), albums.top(), recordings.top(), count, null, null, index, limit)
            .copy(bars = range.bars.mapIndexed { i, pair -> pair.first to bars[i] }, barWord = range.barWord)
    }
}
