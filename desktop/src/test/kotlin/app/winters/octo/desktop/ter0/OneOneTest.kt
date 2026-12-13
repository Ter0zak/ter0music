package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.listening.LoggedPlay
import app.winters.octo.desktop.listening.LoggedSong
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.offline.KeptFile
import app.winters.octo.query.LibraryQuery
import app.winters.octo.query.QueryField
import app.winters.octo.query.QueryMatch
import app.winters.octo.query.QueryOp
import app.winters.octo.query.QueryRule
import app.winters.octo.query.QuerySort
import app.winters.octo.subsonic.Artist
import app.winters.octo.subsonic.Song
import app.winters.octo.subsonic.smartRulesOf
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import mockwebserver3.MockResponse
import mockwebserver3.Dispatcher
import mockwebserver3.RecordedRequest
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 1.1.0: Last.fm stats, Year in review, smart rules read back, Downloaded.
class OneOneTest {
    private val index = LibraryIndex(
        listOf(Song("s1", "BEBE", artist = "STAYC", artistId = "a1", duration = 180)),
        emptyList(),
        listOf(Artist("a1", "STAYC", coverArt = "ar-a1")),
    )

    @Test
    fun lastFmChartsMatchTheLibrary() {
        val artists = lfmEntries(Json.parseToJsonElement("""[{"name":"STAYC","playcount":"3029","url":"u1"},{"name":"Nobody Here","playcount":"5","url":"u2"}]"""))
        val single = lfmEntries(Json.parseToJsonElement("""{"name":"BEBE","playcount":"386","artist":{"#text":"STAYC"}}"""))
        val view = lastFmView(artists, emptyList(), single, 4000, null, null, index)
        assertEquals(Page.Artist("a1", "STAYC"), view.topArtists[0].open)
        assertEquals("u2", view.topArtists[1].url)
        assertEquals("s1", view.topSongs[0].song?.id)
        assertEquals(4000L * 180_000, view.heardMs)
    }

    @Test
    fun lastFmIsAskedReadOnlyAndItsErrorsAreSaid() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val lfm = LastFm(OkHttpClient(), "ter0zak", "k3y", server.url("/2.0/").toString())
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val body = when (request.url.queryParameter("method")) {
                        "user.gettopartists" -> """{"topartists":{"artist":[{"name":"STAYC","playcount":"10"}],"@attr":{"total":"259"}}}"""
                        "user.gettopalbums" -> """{"topalbums":{"album":[]}}"""
                        "user.gettoptracks" -> """{"toptracks":{"track":[],"@attr":{"total":"3372"}}}"""
                        else -> if (request.url.queryParameter("format") == "json" && request.url.queryParameter("invalid") == null)
                            """{"user":{"playcount":"53500"}}""" else """{"error":10,"message":"Invalid API key"}"""
                    }
                    return MockResponse.Builder().code(if (request.url.queryParameter("invalid") == null) 200 else 403).body(body).build()
                }
            }
            val view = lastFmStats(lfm, null, index)
            assertEquals(53500L, view.plays)
            assertEquals(259, view.artists)
            val reads = List(4) { server.takeRequest() }
            assertTrue(reads.all { it.method == "GET" && it.url.queryParameter("sk") == null })
            val first = reads.single { it.url.queryParameter("method") == "user.gettopartists" }
            assertEquals("overall", first.url.queryParameter("period"))
            val error = runCatching { lfm.call("user.getinfo", mapOf("invalid" to "1")) }.exceptionOrNull()
            assertEquals("Last.fm: Invalid API key", error?.message)
        }
    }

    @Test
    fun smartRulesComeBackAsTheyWent() {
        val query = LibraryQuery(
            rules = listOf(
                QueryRule(QueryField.Favourite, QueryOp.Is, flag = true),
                QueryRule(QueryField.Rating, QueryOp.AtLeast, number = 4),
                QueryRule(QueryField.Year, QueryOp.Between, number = 2015, to = 2019),
                QueryRule(QueryField.Genre, QueryOp.Contains, text = "K-Pop"),
                QueryRule(QueryField.LastPlayed, QueryOp.InTheLast, days = 30),
            ),
            match = QueryMatch.Any,
            sort = QuerySort("MostPlayed", descending = true),
            limit = 100,
        )
        val rules = navidromeRules(query).first!!
        val (back, left) = queryFromNavidrome(rules)
        assertEquals(query, back)
        assertEquals(emptyList<String>(), left)
        val listed = smartRulesOf("""[{"id":"p1","name":"Top","rules":$rules},{"id":"p2","name":"Plain"}]""")
        assertEquals(setOf("p1"), listed.keys)
        val (_, odd) = queryFromNavidrome(Json.parseToJsonElement("""{"all":[{"inPlaylist":{"id":"x"}}]}""") as JsonObject)
        assertEquals(1, odd.size)
    }

    @Test
    fun downloadedListsWhatIsKeptForThisServer() {
        val files = listOf(KeptFile("srv", "s1", "a.flac", 50L shl 20), KeptFile("srv", "gone", "b.flac", 1L shl 20, title = "Old", artist = "Someone"), KeptFile("other", "s9", "c.flac"))
        val songs = downloadedSongs(files, "srv", index.songs.associateBy { it.id })
        assertEquals(listOf("gone", "s1"), songs.map { it.id })
        assertEquals("Old", songs[0].title)
        assertEquals("1.5 GB", sizeText(3L shl 29))
    }

    @Test
    fun everyPeriodHasItsBars() {
        val zone = ZoneId.of("America/New_York")
        val today = LocalDate.of(2026, 3, 10)
        fun at(month: Int, day: Int = 5) = LocalDate.of(2026, month, day).atStartOfDay(zone).toInstant().toEpochMilli()
        val song = LoggedSong("s1", "BEBE")
        val log = listOf(LoggedPlay(at(1), 1, song), LoggedPlay(at(3), 1, song), LoggedPlay(at(3, 9), 1, song), LoggedPlay(LocalDate.of(2025, 12, 1).atStartOfDay(zone).toInstant().toEpochMilli(), 1, song))
        val year = statsRange(StatsPeriod.Year, 0, today, java.util.Locale.US)!!
        assertEquals(listOf(1L, 0L, 2L), localBars(log, year, zone).take(3).map { it.second })
        assertEquals("2026", year.title)
        val lastYear = statsRange(StatsPeriod.Year, 1, today, java.util.Locale.US)!!
        assertEquals(1L, localBars(log, lastYear, zone)[11].second)
        val february = statsRange(StatsPeriod.Month, 1, today, java.util.Locale.US)!!
        assertEquals("February 2026", february.title)
        assertEquals(28, february.bars.size)
        val march = statsRange(StatsPeriod.Month, 0, today, java.util.Locale.US)!!
        assertEquals(1L, localBars(log, march, zone).first { it.first == "9" }.second)
        assertEquals(7, statsRange(StatsPeriod.Week, 0, today)!!.bars.size)
        assertNull(statsRange(StatsPeriod.AllTime))
    }
}
