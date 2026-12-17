package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.pages.SettingsCard
import app.winters.octo.desktop.pages.SettingRow
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.GlassField
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import app.winters.octo.desktop.library.LibraryIndex
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

// Last.fm, read only: a public profile's top artists, albums and songs and
// its scrobble counts, with the user's own API key. No secret and no
// sign-in, so nothing can be written there (scrobbling stays with Navidrome).

// One line of a Last.fm chart.
typealias LfmEntry = ChartEntry

private val pace = RequestPace(275)
private val requests = Semaphore(3)

class LastFmException(message: String) : Exception(message)

class LastFm(private val http: OkHttpClient, private val user: String, private val key: String, private val base: String = "https://ws.audioscrobbler.com/2.0/") {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun call(method: String, params: Map<String, String> = emptyMap()): JsonObject {
        val url = base.toHttpUrl().newBuilder()
            .addQueryParameter("method", method)
            .addQueryParameter("user", user)
            .addQueryParameter("api_key", key)
            .addQueryParameter("format", "json")
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
            .build()
        val body = requests.withPermit {
            pace.waitTurn()
            val (response, text) = runInterruptible(Dispatchers.IO) {
                http.newCall(Request.Builder().url(url).header("User-Agent", Brand.NAME).build()).execute().use { it to it.body.string() }
            }
            pace.observe(response)
            text
        }
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: throw LastFmException("Last.fm didn't answer.")
        (root["message"] as? JsonPrimitive)?.contentOrNull?.let { if (root["error"] != null) throw LastFmException("Last.fm: $it") }
        return root
    }

    // A chart's lines, from user.gettop* or user.getweekly*chart.
    suspend fun chart(method: String, list: String, item: String, params: Map<String, String>): Pair<List<LfmEntry>, Long?> {
        val root = call(method, params)[list] as? JsonObject ?: return emptyList<LfmEntry>() to null
        val total = ((root["@attr"] as? JsonObject)?.get("total") as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
        return lfmEntries(root[item]) to total
    }

    // How many scrobbles between two moments (seconds), or in all.
    suspend fun scrobbles(from: Long? = null, to: Long? = null): Long {
        if (from == null) return ((call("user.getinfo")["user"] as? JsonObject)?.get("playcount") as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0
        val recent = call("user.getrecenttracks", buildMap { put("from", "$from"); to?.let { put("to", "$it") }; put("limit", "1") })["recenttracks"] as? JsonObject
        return ((recent?.get("@attr") as? JsonObject)?.get("total") as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0
    }
}

private fun text(e: JsonElement?): String? = when (e) {
    is JsonPrimitive -> e.contentOrNull
    is JsonObject -> (e["name"] ?: e["#text"])?.let { (it as? JsonPrimitive)?.contentOrNull }
    else -> null
}

// A chart's items, whether Last.fm sent a list or a single one.
fun lfmEntries(items: JsonElement?): List<LfmEntry> {
    val list = when (items) {
        is JsonArray -> items.mapNotNull { it as? JsonObject }
        is JsonObject -> listOf(items)
        else -> emptyList()
    }
    return list.mapNotNull { o ->
        val name = text(o["name"]) ?: return@mapNotNull null
        LfmEntry(name, text(o["artist"]).orEmpty(), (o["playcount"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0,
            text(o["url"]), text(o["mbid"]).identifier(), listOfNotNull(text((o["artist"] as? JsonObject)?.get("mbid")).identifier()))
    }.sortedByDescending { it.plays }
}

private fun lfmArtistUrl(name: String) = "https://www.last.fm/music/" + URLEncoder.encode(name, Charsets.UTF_8)

// Last.fm's charts as the Stats page shows them, matched to the library
// where it has them (opened or played here), else linking to Last.fm.
fun lastFmView(artists: List<LfmEntry>, albums: List<LfmEntry>, tracks: List<LfmEntry>, plays: Long, songCount: Long?, artistCount: Long?, index: LibraryIndex, count: Int = 50): StatsView {
    val linked = artists.map { it.copy(url = it.url ?: lfmArtistUrl(it.name)) }
    return chartView(linked, albums, tracks, plays, songCount, artistCount, index, count, lastFm = true)
}

private fun seconds(date: LocalDate, zone: ZoneId) = date.atStartOfDay(zone).toEpochSecond()

// Scrobbles per day between two moments (seconds), from the recent-tracks
// pages of 200. Only cache a complete response.
suspend fun LastFm.scrobblesByDay(from: Long, to: Long, zone: ZoneId, pages: Int = Int.MAX_VALUE): Map<LocalDate, Long> {
    val days = HashMap<LocalDate, Long>()
    var page = 1
    while (page <= pages) {
        val recent = call("user.getrecenttracks", mapOf("from" to "$from", "to" to "$to", "limit" to "200", "page" to "$page"))["recenttracks"] as? JsonObject ?: throw LastFmException("Missing listening history")
        val tracks = recent["track"].let { it as? JsonArray ?: (it as? JsonObject)?.let { one -> JsonArray(listOf(one)) } ?: JsonArray(emptyList()) }
        tracks.mapNotNull { it as? JsonObject }.forEach { track ->
            val uts = ((track["date"] as? JsonObject)?.get("uts") as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: return@forEach
            if (uts !in from until to) return@forEach
            val day = Instant.ofEpochSecond(uts).atZone(zone).toLocalDate()
            days[day] = (days[day] ?: 0) + 1
        }
        val totalPages = ((recent["@attr"] as? JsonObject)?.get("totalPages") as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 1
        if (page >= totalPages) break
        if (page == pages) throw LastFmException("Incomplete listening history")
        page++
    }
    return days
}

// The Stats page from Last.fm: all time from its overall charts; a stretch
// from its charts for those dates, with a bar per day or month.
internal suspend fun lastFmStats(lfm: LastFm, range: StatsRange?, index: LibraryIndex, zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone), history: ReviewHistory = ReviewHistory()): StatsView = coroutineScope {
    if (range == null) {
        val p = mapOf("period" to "overall", "limit" to "50")
        val artists = async { lfm.chart("user.gettopartists", "topartists", "artist", p) }
        val albums = async { lfm.chart("user.gettopalbums", "topalbums", "album", p) }
        val tracks = async { lfm.chart("user.gettoptracks", "toptracks", "track", p) }
        val plays = async { lfm.scrobbles() }
        return@coroutineScope lastFmView(artists.await().first, albums.await().first, tracks.await().first, plays.await(),
            tracks.await().second, artists.await().second, index)
    }
    val from = seconds(range.start, zone)
    val to = minOf(seconds(range.end, zone), System.currentTimeMillis() / 1000)
    val dates = mapOf("from" to "$from", "to" to "$to")
    val artists = async { lfm.chart("user.getweeklyartistchart", "weeklyartistchart", "artist", dates).first }
    val albums = async { lfm.chart("user.getweeklyalbumchart", "weeklyalbumchart", "album", dates).first }
    val tracks = async { lfm.chart("user.getweeklytrackchart", "weeklytrackchart", "track", dates).first }
    val bars = if (range.barWord == "month") {
        range.bars.map { (label, start) ->
            async {
                val end = minOf(start.plusMonths(1), today.plusDays(1))
                val plays = if (start > today) 0L else history.lastFm.complete(start, end)?.sum()
                    ?: lfm.scrobbles(seconds(start, zone), minOf(seconds(end, zone), to))
                label to plays
            }
        }.awaitAll()
    } else {
        val days = history.lastFm.read(range.start, range.end, today, 0L) { start, end ->
            lfm.scrobblesByDay(seconds(start, zone), minOf(seconds(end, zone), to), zone)
        }
        range.bars.map { (label, day) -> label to (days[day] ?: 0L) }
    }
    lastFmView(artists.await(), albums.await(), tracks.await(), bars.sumOf { it.second }, null, null, index)
        .copy(bars = bars, barWord = range.barWord)
}

const val LAST_FM_CARD = "Last.fm (read only)"

// Settings › Plays and sync: the profile and API key the Stats page reads.
@Composable
fun LastFmCard() {
    var user by remember { mutableStateOf(Ter0Settings.lastFmUser) }
    var key by remember { mutableStateOf(Ter0Settings.lastFmKey) }
    SettingsCard(LAST_FM_CARD, OctoIcons.Wave) {
        SettingRow("Username", "Your public Last.fm profile for Stats and mix history. Navidrome handles scrobbling.") {
            Box(Modifier.width(260.dp)) { GlassField(user, { user = it; Ter0Settings.lastFm(user = it) }, Modifier.fillMaxWidth(), placeholder = "username") }
        }
        SettingRow("API key", "A free key from last.fm/api/account/create (only the key; the secret isn't needed, and Last.fm Pro isn't either). Backups omit the key by default. You can include it when exporting a backup manually. Older listening history can be slow to load the first time.") {
            Box(Modifier.width(260.dp)) { GlassField(key, { key = it; Ter0Settings.lastFm(key = it) }, Modifier.fillMaxWidth(), placeholder = "API key", password = true) }
        }
    }
}
