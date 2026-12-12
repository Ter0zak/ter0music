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
import app.winters.octo.catalog.searchKey
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.nav.Page
import app.winters.octo.subsonic.Song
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
data class LfmEntry(val name: String, val artist: String, val plays: Long, val url: String?)

class LastFmException(message: String) : Exception(message)

class LastFm(private val http: OkHttpClient, private val user: String, private val key: String, private val base: String = "https://ws.audioscrobbler.com/2.0/") {
    private val json = Json { ignoreUnknownKeys = true }

    fun call(method: String, params: Map<String, String> = emptyMap()): JsonObject {
        val url = base.toHttpUrl().newBuilder()
            .addQueryParameter("method", method)
            .addQueryParameter("user", user)
            .addQueryParameter("api_key", key)
            .addQueryParameter("format", "json")
            .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
            .build()
        val body = http.newCall(Request.Builder().url(url).header("User-Agent", Brand.NAME).build()).execute().use { it.body.string() }
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: throw LastFmException("Last.fm didn't answer.")
        (root["message"] as? JsonPrimitive)?.contentOrNull?.let { if (root["error"] != null) throw LastFmException("Last.fm: $it") }
        return root
    }

    // A chart's lines, from user.gettop* or user.getweekly*chart.
    fun chart(method: String, list: String, item: String, params: Map<String, String>): Pair<List<LfmEntry>, Long?> {
        val root = call(method, params)[list] as? JsonObject ?: return emptyList<LfmEntry>() to null
        val total = ((root["@attr"] as? JsonObject)?.get("total") as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
        return lfmEntries(root[item]) to total
    }

    // How many scrobbles between two moments (seconds), or in all.
    fun scrobbles(from: Long? = null, to: Long? = null): Long {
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
        LfmEntry(name, text(o["artist"]).orEmpty(), (o["playcount"] as? JsonPrimitive)?.contentOrNull?.toLongOrNull() ?: 0, (o["url"] as? JsonPrimitive)?.contentOrNull)
    }.sortedByDescending { it.plays }
}

private fun lfmArtistUrl(name: String) = "https://www.last.fm/music/" + URLEncoder.encode(name, Charsets.UTF_8)

// Last.fm's charts as the Stats page shows them, matched to the library
// where it has them (opened or played here), else linking to Last.fm.
fun lastFmView(artists: List<LfmEntry>, albums: List<LfmEntry>, tracks: List<LfmEntry>, plays: Long, songCount: Long?, artistCount: Long?, index: LibraryIndex, count: Int = 50): StatsView {
    val artistsByName = index.artists.associateBy { searchKey(it.name) }
    val albumsByName = index.albums.groupBy { searchKey(it.name) }
    val songsByTitle = index.songs.groupBy { searchKey(it.title) }
    fun plays(n: Long) = if (n == 1L) "1 play" else "%,d plays".format(n)
    fun songOf(e: LfmEntry): Song? = songsByTitle[searchKey(e.name)]?.let { list -> list.firstOrNull { searchKey(it.artist.orEmpty()).contains(searchKey(e.artist)) } ?: list.firstOrNull() }
    val averageMs = index.songs.map { it.duration }.filter { it > 0 }.average().takeIf { !it.isNaN() }?.times(1000)?.toLong() ?: 210_000L
    return StatsView(
        plays = plays,
        heardMs = plays * averageMs,
        songs = (songCount ?: tracks.size.toLong()).toInt(),
        artists = (artistCount ?: artists.size.toLong()).toInt(),
        topArtists = artists.take(count).map { e ->
            val here = artistsByName[searchKey(e.name)]
            StatItem(e.name, plays(e.plays), here?.coverArt, e.plays, open = here?.let { Page.Artist(it.id, it.name) }, url = if (here == null) e.url ?: lfmArtistUrl(e.name) else null)
        },
        topAlbums = albums.take(count).map { e ->
            val here = albumsByName[searchKey(e.name)]?.let { list -> list.firstOrNull { searchKey(it.artist).contains(searchKey(e.artist)) } ?: list.firstOrNull() }
            StatItem(e.name, listOf(e.artist, plays(e.plays)).filter(String::isNotBlank).joinToString(" · "), here?.coverArt, e.plays, open = here?.let { Page.Album(it.id) }, url = if (here == null) e.url else null)
        },
        topSongs = tracks.take(count).map { e ->
            val here = songOf(e)
            StatItem(e.name, listOf(e.artist, plays(e.plays)).filter(String::isNotBlank).joinToString(" · "), here?.coverArt, e.plays, song = here, url = if (here == null) e.url else null)
        },
    )
}

// Last.fm's own stretches for the periods.
private fun lfmPeriod(period: StatsPeriod) = when (period) {
    StatsPeriod.Week -> "7day"
    StatsPeriod.Month -> "1month"
    StatsPeriod.Year -> "12month"
    else -> "overall"
}

private fun seconds(date: LocalDate, zone: ZoneId) = date.atStartOfDay(zone).toEpochSecond()

// The Stats page from Last.fm, for a period (Year in review: this calendar year).
fun lastFmStats(lfm: LastFm, period: StatsPeriod, index: LibraryIndex, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): StatsView {
    if (period == StatsPeriod.Review) {
        val from = seconds(today.withDayOfYear(1), zone)
        val to = System.currentTimeMillis() / 1000
        val range = mapOf("from" to "$from", "to" to "$to")
        val (artists) = lfm.chart("user.getweeklyartistchart", "weeklyartistchart", "artist", range)
        val (albums) = lfm.chart("user.getweeklyalbumchart", "weeklyalbumchart", "album", range)
        val (tracks) = lfm.chart("user.getweeklytrackchart", "weeklytrackchart", "track", range)
        val months = (1..today.monthValue).map { m ->
            val start = today.withDayOfYear(1).withMonth(m)
            lfm.scrobbles(seconds(start, zone), seconds(start.plusMonths(1), zone))
        }
        return lastFmView(artists, albums, tracks, months.sum(), tracks.size.toLong(), artists.size.toLong(), index).copy(months = months)
    }
    val p = mapOf("period" to lfmPeriod(period), "limit" to "50")
    val (artists, artistTotal) = lfm.chart("user.gettopartists", "topartists", "artist", p)
    val (albums) = lfm.chart("user.gettopalbums", "topalbums", "album", p)
    val (tracks, trackTotal) = lfm.chart("user.gettoptracks", "toptracks", "track", p)
    val plays = when (period) {
        StatsPeriod.AllTime -> lfm.scrobbles()
        StatsPeriod.Week -> lfm.scrobbles(System.currentTimeMillis() / 1000 - 7 * 86_400)
        StatsPeriod.Month -> lfm.scrobbles(System.currentTimeMillis() / 1000 - 30 * 86_400)
        else -> lfm.scrobbles(System.currentTimeMillis() / 1000 - 365 * 86_400)
    }
    return lastFmView(artists, albums, tracks, plays, trackTotal, artistTotal, index)
}

const val LAST_FM_CARD = "Last.fm (read only)"

// Settings › Plays and sync: the profile and API key the Stats page reads.
@androidx.compose.runtime.Composable
fun LastFmCard() {
    var user by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Ter0Settings.lastFmUser) }
    var key by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Ter0Settings.lastFmKey) }
    SettingsCard(LAST_FM_CARD, OctoIcons.Wave) {
        SettingRow("Username", "Your Last.fm profile, for the Stats page's Last.fm view. Nothing is ever sent or scrobbled to Last.fm from here; Navidrome scrobbles.") {
            Box(Modifier.width(260.dp)) { GlassField(user, { user = it; Ter0Settings.lastFm(user = it) }, Modifier.fillMaxWidth(), placeholder = "username") }
        }
        SettingRow("API key", "A free key from last.fm/api/account/create (only the key; the secret isn't needed). Kept on this computer.") {
            Box(Modifier.width(260.dp)) { GlassField(key, { key = it; Ter0Settings.lastFm(key = it) }, Modifier.fillMaxWidth(), placeholder = "API key", password = true) }
        }
    }
}
