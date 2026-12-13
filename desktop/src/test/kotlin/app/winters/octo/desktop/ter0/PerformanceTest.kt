package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.subsonic.Song
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PerformanceTest {
    private val index = LibraryIndex(listOf(Song("s", "Song")), emptyList(), emptyList())
    private val day = LocalDate.of(2024, 1, 18)
    private val zone = ZoneOffset.UTC

    @Test
    fun homeIsReadyWhileProfileIsBlockedAndReusesOpenedCards() = runBlocking {
        val store = MixStore()
        val first = Mix("daily", "Daily Mix", "", MixKind.Daily, index.songs, day)
        val updated = Mix("daily", "Daily Mix", "", MixKind.Daily, index.songs, day)
        val artist = Mix("a", "Artist Mix", "", MixKind.Artist, index.songs, day)
        val blocked = CompletableDeferred<Unit>()
        val ready = CompletableDeferred<Unit>()
        val screens = mutableListOf<List<Mix>>()
        var calls = 0
        suspend fun visit() = store.load(this, index, listOf(day), true, { listOf(first) }, {
            calls++
            blocked.await()
            listOf(updated, artist)
        }) {
            screens += it
            ready.complete(Unit)
        }
        val opening = launch { visit() }
        withTimeout(2000) { ready.await() }
        assertSame(first, screens.single().single())
        first.visited = true
        opening.cancel()
        blocked.complete(Unit)
        visit()
        assertEquals(listOf(first, artist), screens.last())
        assertEquals(1, calls)
    }

    @Test
    fun profileFailureKeepsTheLocalShelfAndServerOnlyNeverCallsOut() = runBlocking {
        val store = MixStore()
        val first = listOf(Mix("daily", "Daily Mix", "", MixKind.Daily, index.songs, day))
        var calls = 0
        for (enabled in listOf(false, true)) {
            store.load(this, index, listOf(enabled), enabled, { first }, {
                calls++
                error("offline")
            }) { assertEquals(first, it) }
        }
        assertEquals(1, calls)
    }

    @Test
    fun historyFetchesMissingIntervalsOnlyAndExpiresTodayFirst() = runBlocking {
        var time = 0L
        val cache = HistoryDays<Long>(now = { time })
        val gaps = mutableListOf<Pair<LocalDate, LocalDate>>()
        suspend fun load(start: LocalDate, end: LocalDate) =
            cache.read(start, end, day, 0L) { a, b ->
                gaps += a to b
                mapOf(a to 1L)
            }
        load(day.minusDays(3), day.minusDays(1))
        gaps.clear()
        val week = load(day.minusDays(6), day.plusDays(4))
        assertEquals(7, week.size)
        assertEquals(listOf(day.minusDays(6) to day.minusDays(3), day.minusDays(1) to day.plusDays(1)), gaps)
        assertEquals(0L, week[day.minusDays(2)])
        time = 300_001
        gaps.clear()
        load(day.minusDays(6), day.plusDays(1))
        assertEquals(listOf(day to day.plusDays(1)), gaps)
        time += 86_400_000
        assertNull(cache.complete(day.minusDays(1), day))
    }

    @Test
    fun listenBrainzReusesAWholeMonthForAWeekAndIgnoresOtherDates() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val history = ReviewHistory()
            val reader = ListenBrainz(OkHttpClient(), "listener", server.url("/1/").toString(), RequestPace(0))
            val at = day.atStartOfDay(zone).toEpochSecond()
            fun listen(time: Long) = """{"listened_at":$time,"track_metadata":{"artist_name":"Artist","track_name":"Other song"}}"""
            server.enqueue(MockResponse.Builder().body("""{"payload":{"listens":[${listen(at)},${listen(at - 10 * 86400)}]}}""").build())
            server.enqueue(MockResponse.Builder().code(500).build())
            suspend fun read(period: StatsPeriod) = reader.review(index, statsRange(period, today = day), zone, history = history)
            assertEquals(2L, read(StatsPeriod.Month).plays)
            val week = read(StatsPeriod.Week)
            assertEquals(1L, week.plays)
            assertEquals(1L, week.bars.last().second)
            assertNull(week.topSongs.single().song)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun lastFmReusesDailyCountsAcrossWeekMonthAndYear() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val at = day.atStartOfDay(zone).toEpochSecond()
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val result = if (request.url.queryParameter("method") == "user.getrecenttracks")
                        """{"recenttracks":{"track":[{"date":{"uts":"$at"}}],"@attr":{"totalPages":"1"}}}"""
                    else "{}"
                    return MockResponse.Builder().body(result).build()
                }
            }
            val client = LastFm(OkHttpClient(), "test", "test", server.url("/").toString())
            val history = ReviewHistory()
            suspend fun read(period: StatsPeriod) = lastFmStats(client, statsRange(period, today = day), index, zone, day, history)
            assertEquals(1L, read(StatsPeriod.Month).plays)
            assertEquals(1L, read(StatsPeriod.Week).plays)
            assertEquals(1L, read(StatsPeriod.Year).plays)
            val calls = List(server.requestCount) { server.takeRequest() }
            assertTrue(calls.all { it.method == "GET" })
            assertEquals(1, calls.count { it.url.queryParameter("method") == "user.getrecenttracks" })
        }
    }
}
