package app.winters.octo.desktop.ter0

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.listening.LoggedPlay
import app.winters.octo.desktop.ratingOf
import app.winters.octo.server.serverTime
import app.winters.octo.subsonic.Song
import app.winters.octo.subsonic.SonicMatch
import app.winters.octo.subsonic.sonicSimilar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

private const val DAY = 86_400_000L
private val InstrumentalGenre = Regex("""(?i)\b(?:instrumentals?|inst\.?)\b""")
private val InstrumentalVersion = Regex("""(?i)(?:^|[\[(（【]|[-–—]\s*|\s)(?:instrumental(?:\s+ver(?:sion)?\.?)?|inst\.?)(?:\s*[]）)】]|\s*$)""")

fun Song.isInstrumental() = genres.any(InstrumentalGenre::containsMatchIn) ||
    genre?.let(InstrumentalGenre::containsMatchIn) == true || InstrumentalVersion.containsMatchIn(title)

// Check both representations. A similarity response can omit the secondary
// genres that the library copy includes, or carry a newer tag than the copy.
internal fun List<Song>.withoutInstrumentals(index: LibraryIndex?): List<Song> {
    val ids = mapTo(HashSet()) { it.id }
    val excluded = filter { it.isInstrumental() }.mapTo(HashSet()) { it.id }
    index?.songs?.forEach { if (it.id in ids && it.isInstrumental()) excluded.add(it.id) }
    return filterNot { it.id in excluded }
}

@Serializable
enum class MixHistory(val label: String) { Auto("Automatic"), Server("Navidrome"), LastFm("Last.fm"), ListenBrainz("ListenBrainz") }

enum class MixKind { Daily, Discover, Rediscover, Artist }

class Mix(
    val id: String, val title: String, val sub: String, val kind: MixKind, val seeds: List<Song>,
    val day: LocalDate, val coverArt: String? = null, val artistMbid: String? = null,
    val recent: Set<String> = emptySet(),
) {
    var tracks by mutableStateOf<List<MixTrack>>(emptyList())
    var revision = 0
    var playOnOpen = false
    var visited = false
}

data class MixTrack(val song: Song, val why: String)
internal data class MixListens(val songs: Map<String, Long> = emptyMap(), val artists: Map<String, Long> = emptyMap())

// Hearts can add 10%, ratings move a score by at most 6% either way.
// No rating is neutral. Listen counts and sonic rank still do most of the work.
internal fun preference(song: Song): Double {
    val rating = song.userRating?.takeIf { it in 1..5 } ?: 3
    return 1.0 + (rating - 3) * .03 + if (song.starred.isNullOrBlank()) 0.0 else .1
}

private fun Song.oldFavourite(now: Long) = (playCount ?: 0) > 0 && (serverTime(played) ?: Long.MAX_VALUE) < now - 30 * DAY

internal fun mixesOf(
    index: LibraryIndex, log: List<LoggedPlay>, now: Long = System.currentTimeMillis(), artists: Int = 36,
    history: MixListens = MixListens(), day: LocalDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate(),
    current: (Song) -> Song = { it },
): List<Mix> {
    val recent = history.songs.ifEmpty {
        log.filter { it.at in (now - 14 * DAY)..now }.groupingBy { it.song.id }.eachCount().mapValues { it.value.toLong() }
    }
    val songs = index.songs.filterNot { it.isInstrumental() }.map(current)
    fun lately(song: Song) = recent[song.id] ?: if ((serverTime(song.played) ?: 0) >= now - 14 * DAY) 1L else 0L
    val played = songs.filter { (it.playCount ?: 0) > 0 || lately(it) > 0 }
    if (played.isEmpty()) return emptyList()
    val date = day.toEpochDay().toInt()
    val ranked = played.sortedWith(compareByDescending<Song> { lately(it) * preference(it) }
        .thenByDescending { (it.playCount ?: 0) * preference(it) })
    fun rotate(pool: List<Song>, count: Int, salt: Int): List<Song> =
        pool.take(1) + pool.drop(1).take(count * 2).shuffled(Random(date xor salt)).take(count - 1)
    val daily = rotate(ranked, 5, 1)
    val known = played.filter { lately(it) > 0 }.mapTo(HashSet()) { it.id }
    val forgotten = played.filter { it.id !in known && it.oldFavourite(now) }.sortedByDescending { (it.playCount ?: 0) * preference(it) }
    val byArtist = played.flatMap { song -> song.recordingArtists().filter { it.id.isNotBlank() }.map { it.id to song } }
        .groupBy({ it.first }, { it.second }).toMutableMap()
    // A profile favourite may only have been heard on another service.
    val missing = history.artists.keys - byArtist.keys
    if (missing.isNotEmpty()) {
        byArtist += songs.flatMap { song -> song.recordingArtists().filter { it.id in missing }.map { it.id to song } }
            .groupBy({ it.first }, { it.second })
    }
    val pictures = index.artists.associateBy { it.id }
    // Sum the recording credits. Never inflate a play by adding the same
    // scrobble from the computer, Navidrome and a remote profile together.
    val totals = byArtist.mapValues { (_, titles) -> titles.sumOf { it.playCount ?: 0L } }
    val recentTotals = byArtist.mapValues { (_, titles) -> titles.sumOf(::lately) }
    val overall = byArtist.keys.sortedByDescending { totals[it] }
    val recentArtists = overall.filter { recentTotals.getValue(it) > 0 }.sortedByDescending { recentTotals[it] }
    val profile = overall.filter { it in history.artists }.sortedByDescending { history.artists[it] }
    // First place always goes to Navidrome's most-played recording artist.
    // Alternate the charts without adding overlapping listen counts.
    val top = buildSet {
        for (position in overall.indices) {
            add(overall[position])
            recentArtists.getOrNull(position)?.let(::add)
            profile.getOrNull(position)?.let(::add)
            if (size >= artists) break
        }
    }.take(artists)
    // Keep the leading three. Cycle through the rest once per day.
    val others = top.drop(3)
    val offset = date.mod(others.size.coerceAtLeast(1))
    val order = top.take(3) + others.drop(offset) + others.take(offset)
    return buildList {
        add(Mix("daily", "Daily Mix", "Recent favorites", MixKind.Daily, daily, day))
        val discovery = rotate(ranked, 5, 2)
        if (songs.any { song -> (song.playCount ?: 0) <= 2 && song.id !in known && discovery.none { it.id == song.id } }) {
            add(Mix("discover", "Discover Mix", "Rarely played", MixKind.Discover, discovery, day, recent = known))
        }
        if (forgotten.isNotEmpty()) {
            add(Mix("rediscover", "Rediscover Mix", "Away for 30+ days", MixKind.Rediscover, rotate(forgotten, 5, 3), day, recent = known))
        }
        for (id in order) {
            val pool = byArtist.getValue(id).sortedByDescending { maxOf(it.playCount ?: 0, lately(it)) * preference(it) }
            val artist = pictures[id]
            val name = artist?.name ?: pool.first().recordingArtists().first { it.id == id }.name
            val seeds = rotate(pool, 3, id.hashCode())
            val covers = pool.mapNotNull { it.coverArt }.distinct()
            val fallback = if (covers.isEmpty()) artist?.coverArt else covers[(date + id.hashCode()).mod(covers.size)]
            add(Mix("artist:$id", "$name Mix", "With similar artists", MixKind.Artist, seeds, day, fallback, artist?.musicBrainzId))
        }
    }
}

// Keep the first match for a song, with the explanation attached.
// Interleave the lists so each starting track gets a turn.
internal fun assembleMix(
    mix: Mix, library: Map<String, Song>, matches: List<List<SonicMatch>>,
    revision: Int = 0, now: Long = System.currentTimeMillis(), size: Int = 50,
): List<MixTrack> {
    val out = LinkedHashMap<String, MixTrack>()
    fun allowed(s: Song) = !s.isInstrumental() && when (mix.kind) {
        MixKind.Discover -> (s.playCount ?: 0) <= 2 && s.id !in mix.recent
        MixKind.Rediscover -> s.oldFavourite(now) && s.id !in mix.recent
        else -> true
    }
    val seedIds = mix.seeds.mapTo(HashSet()) { it.id }
    val excluded = matches.flatten().filter { it.entry.isInstrumental() }.mapTo(HashSet()) { it.entry.id }
    val random = Random(mix.day.toEpochDay().toInt() xor mix.id.hashCode() xor revision)
    val lists = mix.seeds.mapIndexed { i, seed ->
        val start = library[seed.id]
        if (start == null || start.id in excluded || start.isInstrumental() || seed.isInstrumental()) return@mapIndexed emptyList()
        if (mix.kind != MixKind.Discover && allowed(start)) {
            val reason = when (mix.kind) {
                MixKind.Rediscover -> "You used to play this song and haven’t heard it in over 30 days."
                MixKind.Artist -> "A starting song by ${mix.title.removeSuffix(" Mix")}, chosen from your listening history."
                else -> "A starting song from your recent or all-time favorites."
            }
            out[start.id] = MixTrack(start, reason)
        }
        matches.getOrNull(i).orEmpty().mapIndexedNotNull { rank, match ->
            val song = library[match.entry.id] ?: return@mapIndexedNotNull null
            if (song.id in seedIds || song.id in excluded || !allowed(song)) return@mapIndexedNotNull null
            val similarity = match.similarity.takeIf { it.isFinite() && it > 0 }?.coerceAtMost(1.0)
            val close = similarity?.let { " (${(it * 100).roundToInt()}% match)" }.orEmpty()
            val reason = "AudioMuse matched “${seed.title}”$close."
            val variation = if (revision == 0) .06 else .18
            val score = (similarity ?: 1.0) * preference(song) * random.nextDouble(1 - variation, 1 + variation) / (1 + rank * .025)
            score to MixTrack(song, reason)
        }.sortedByDescending { it.first }.map { it.second }
    }
    for (row in 0 until (lists.maxOfOrNull { it.size } ?: 0)) {
        for (list in lists) list.getOrNull(row)?.let { out.putIfAbsent(it.song.id, it) }
        if (out.size >= size) break
    }
    return out.values.take(size)
}

internal fun AppState.currentSong(song: Song): Song = song.copy(
    userRating = ratingOf(song), starred = if (isStarred(song)) "liked" else null, playCount = PlayCounts.of(song),
)

internal suspend fun AppState.generate(mix: Mix, index: LibraryIndex, revision: Int): List<MixTrack> = coroutineScope {
    val client = connection?.client ?: return@coroutineScope emptyList()
    val library = withContext(Dispatchers.Default) { index.songs.associateBy { it.id } }
    val matches = mix.seeds.map { seed ->
        async(Dispatchers.IO) {
            if (library[seed.id]?.isInstrumental() != false || seed.isInstrumental()) return@async emptyList()
            try {
                client.sonicSimilar(seed.id, if (mix.kind == MixKind.Discover || mix.kind == MixKind.Rediscover) 100 else 30)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }.awaitAll()
    if (matches.all { it == null } && mix.kind != MixKind.Rediscover) return@coroutineScope emptyList()
    val available = matches.map { it.orEmpty() }
    val ids = (mix.seeds + available.flatten().map { it.entry }).mapTo(HashSet()) { it.id }
    val current = ids.mapNotNull { library[it]?.let(::currentSong) }.associateBy { it.id }
    withContext(Dispatchers.Default) { assembleMix(mix, current, available, revision) }
}
