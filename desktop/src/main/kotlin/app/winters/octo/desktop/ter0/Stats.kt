package app.winters.octo.desktop.ter0

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.GlazeSegments
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.design.Txt
import app.winters.octo.design.scrollbar
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.Cover
import app.winters.octo.desktop.listening.LoggedPlay
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.nav.Visit
import app.winters.octo.desktop.pages.NothingHere
import app.winters.octo.desktop.pages.PlayAndShuffle
import app.winters.octo.desktop.pages.WithLibrary
import app.winters.octo.desktop.ui.PageHeader
import app.winters.octo.desktop.ui.PageSide
import app.winters.octo.desktop.ui.SectionTitle
import app.winters.octo.desktop.ui.rememberListState
import app.winters.octo.subsonic.Song
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

// The Stats page: what was played most, all time (Navidrome's play counts,
// every device, Symfonium too) or in a recent stretch (the plays logged on
// this computer, which start when ter0music first played).

@Serializable
enum class StatsPeriod(val label: String) { AllTime("All time"), Year("This year"), Month("This month"), Week("Last 7 days") }

// Where a stretch begins, in milliseconds; null for all time.
fun StatsPeriod.from(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Long? = when (this) {
    StatsPeriod.AllTime -> null
    StatsPeriod.Year -> today.withDayOfYear(1).atStartOfDay(zone).toInstant().toEpochMilli()
    StatsPeriod.Month -> today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()
    StatsPeriod.Week -> today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
}

// One line of a top list: what it is, under it, its picture, how many
// plays, and the page it opens (an artist, an album) or the song it plays.
class StatItem(val title: String, val sub: String?, val coverArt: String?, val plays: Long, val open: Page? = null, val song: Song? = null)

class StatsView(
    val plays: Long,
    val heardMs: Long,
    val songs: Int,
    val artists: Int,
    val topSongs: List<StatItem>,
    val topArtists: List<StatItem>,
    val topAlbums: List<StatItem>,
)

private fun plays(n: Long) = if (n == 1L) "1 play" else "$n plays"

// The top `count` of each, from songs and how many times each was played.
private fun statsOf(counted: List<Pair<Song, Long>>, heardMs: Long, artistName: (String) -> String?, count: Int, artistPicture: (String) -> String? = { null }): StatsView {
    val played = counted.filter { it.second > 0 }
    val byArtist = played.groupBy { (song, _) -> song.artistId ?: song.artist.orEmpty() }
    val byAlbum = played.filter { !it.first.albumId.isNullOrBlank() }.groupBy { it.first.albumId!! }
    return StatsView(
        plays = played.sumOf { it.second },
        heardMs = heardMs,
        songs = played.size,
        artists = byArtist.size,
        topSongs = played.sortedByDescending { it.second }.take(count).map { (song, n) ->
            StatItem(song.title, listOfNotNull(song.displayArtist ?: song.artist, plays(n)).joinToString(" · "), song.coverArt, n, song = song)
        },
        topArtists = byArtist.map { (key, list) -> key to list }.sortedByDescending { (_, list) -> list.sumOf { it.second } }.take(count).map { (key, list) ->
            val first = list.first().first
            val n = list.sumOf { it.second }
            val name = first.artistId?.let(artistName) ?: first.artist.orEmpty()
            StatItem(name, plays(n), first.artistId?.let(artistPicture) ?: list.maxByOrNull { it.second }?.first?.coverArt, n, open = first.artistId?.let { Page.Artist(it, name) })
        },
        topAlbums = byAlbum.entries.sortedByDescending { (_, list) -> list.sumOf { it.second } }.take(count).map { (id, list) ->
            val first = list.first().first
            val n = list.sumOf { it.second }
            StatItem(first.album.orEmpty(), listOfNotNull(first.artist, plays(n)).joinToString(" · "), first.coverArt, n, open = Page.Album(id))
        },
    )
}

// All time, from Navidrome's play counts on the library's songs.
fun allTimeStats(songs: List<Song>, artistName: (String) -> String? = { null }, count: Int = 10, artistPicture: (String) -> String? = { null }): StatsView {
    val counted = songs.map { it to (it.playCount ?: 0L) }
    val heard = counted.sumOf { (song, n) -> n * song.duration * 1000L }
    return statsOf(counted, heard, artistName, count, artistPicture)
}

// A stretch, from the plays logged on this computer since `from`; each
// song as the library has it now, or as the log kept it.
fun periodStats(log: List<LoggedPlay>, from: Long, library: Map<String, Song>, artistName: (String) -> String? = { null }, count: Int = 10, artistPicture: (String) -> String? = { null }): StatsView {
    val inside = log.filter { it.at >= from }
    val counted = inside.groupBy { it.song.id }.map { (id, list) ->
        val kept = list.last().song
        val song = library[id] ?: Song(id, kept.title, artist = kept.artist, artistId = kept.artistId, album = kept.album, albumId = kept.albumId, coverArt = kept.coverArt, duration = kept.duration)
        song to list.size.toLong()
    }
    return statsOf(counted, inside.sumOf { it.heardMs }, artistName, count, artistPicture)
}

// Hours and minutes in words: "86 h 12 min", "45 min".
fun listenedText(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
}

@Composable
fun StatsPage(app: AppState, visit: Visit) {
    val list = rememberListState(app.navigator, visit)
    val period = Ter0Settings.statsPeriod
    // The lists shown whole (their top 50), by a click on their title.
    var open by remember { mutableStateOf(emptySet<String>()) }
    fun toggle(key: String) { open = if (key in open) open - key else open + key }
    WithLibrary(app) { index ->
        // Read again when the song changes, as a play counts then.
        val playing by remember(app.player) { app.player.state.map { it.current?.song?.id }.distinctUntilChanged() }
            .collectAsState(app.player.state.value.current?.song?.id)
        val view by produceState<StatsView?>(null, index, period, playing) {
            value = withContext(Dispatchers.IO) {
                val names = index.artists.associate { it.id to it.name }
                val pictures = index.artists.filter { !it.coverArt.isNullOrBlank() }.associate { it.id to it.coverArt }
                val from = period.from()
                if (from == null) {
                    allTimeStats(index.songs, names::get, count = 50, artistPicture = pictures::get)
                } else {
                    periodStats(app.plays.log()?.read().orEmpty(), from, index.songs.associateBy { it.id }, names::get, count = 50, artistPicture = pictures::get)
                }
            }
        }
        val shown = view
        LazyColumn(Modifier.fillMaxSize().scrollbar(list), list, contentPadding = PaddingValues(start = PageSide, end = PageSide, top = Space.L, bottom = Space.Xl)) {
            item(key = "head") {
                PageHeader(
                    "Your stats",
                    detail = if (period == StatsPeriod.AllTime) "Every device, from Navidrome's play counts." else "Played on this computer (counted since ter0music first played).",
                    control = { GlazeSegments(StatsPeriod.entries, period, { it.label }, { Ter0Settings.statsPeriod(it) }) },
                    actions = if (shown == null || shown.topSongs.isEmpty()) null else ({
                        val songs = shown.topSongs.mapNotNull { it.song }
                        PlayAndShuffle({ app.play(songs, source = "Your top songs") }, { app.play(songs, shuffle = true, source = "Your top songs") })
                    }),
                )
            }
            if (shown == null) return@LazyColumn
            if (shown.plays == 0L) {
                item(key = "none") { NothingHere("Nothing played yet", if (period == StatsPeriod.AllTime) "Play something and it counts here." else "Nothing played on this computer in this stretch.") }
                return@LazyColumn
            }
            item(key = "facts") {
                Row(Modifier.fillMaxWidth().padding(bottom = Space.Xl), horizontalArrangement = Arrangement.spacedBy(Space.Xl * 2)) {
                    Fact("%,d".format(shown.plays), "plays")
                    Fact(listenedText(shown.heardMs), "listened")
                    Fact("%,d".format(shown.songs), "songs")
                    Fact("%,d".format(shown.artists), "artists")
                }
            }
            section("artists", "Top artists", shown.topArtists, ArtistShapes.small, "artists" in open, { toggle("artists") }) { item -> item.open?.let(app.navigator::go) }
            section("albums", "Top albums", shown.topAlbums, Corner.ArtSShape, "albums" in open, { toggle("albums") }) { item -> item.open?.let(app.navigator::go) }
            section("songs", "Top songs", shown.topSongs, Corner.ArtSShape, "songs" in open, { toggle("songs") }) { item ->
                val songs = shown.topSongs.mapNotNull { it.song }
                item.song?.let { song -> app.play(songs, start = songs.indexOf(song).coerceAtLeast(0), source = "Your top songs") }
            }
        }
    }
}

@Composable
private fun Fact(value: String, label: String) {
    Column {
        Txt(value, DesktopType.pageTitle, OctoColors.TextPrimary)
        Txt(label, DesktopType.meta, OctoColors.TextSecondary)
    }
}

// A top list in two columns, read down: its rank, picture, name and plays.
private fun androidx.compose.foundation.lazy.LazyListScope.section(key: String, title: String, all: List<StatItem>, shape: Shape, whole: Boolean, onWhole: () -> Unit, onClick: (StatItem) -> Unit) {
    if (all.isEmpty()) return
    val items = if (whole) all else all.take(10)
    item(key = "$key-title") {
        SectionTitle(title, action = when {
            all.size <= 10 -> null
            whole -> "Show top 10"
            else -> "Show top ${all.size}"
        }, onAction = onWhole)
    }
    // Down the left column, then the right: 1 to 5, then 6 to 10.
    val rows = (items.size + 1) / 2
    for (row in 0 until rows) {
        val pair = listOfNotNull(IndexedValue(row, items[row]), items.getOrNull(row + rows)?.let { IndexedValue(row + rows, it) })
        item(key = "$key-$row") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.L)) {
                pair.forEach { (at, item) -> StatRow(at + 1, item, shape, Modifier.weight(1f)) { onClick(item) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    item(key = "$key-gap") { Spacer(Modifier.height(Space.L)) }
}

@Composable
private fun StatRow(rank: Int, item: StatItem, shape: Shape, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.M),
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterEnd) { Txt("$rank", DesktopType.body, OctoColors.TextMuted, align = TextAlign.End) }
        Cover(item.coverArt, Modifier.size(48.dp), shape = shape, placeholder = if (item.song != null) OctoIcons.Songs else if (item.open is Page.Artist) OctoIcons.Artist else OctoIcons.Album)
        Column(Modifier.weight(1f)) {
            CutTxt(item.title, DesktopType.body, OctoColors.TextPrimary, Modifier)
            item.sub?.let { CutTxt(it, DesktopType.meta, OctoColors.TextSecondary, Modifier) }
        }
    }
}
