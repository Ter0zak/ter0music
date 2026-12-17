package app.winters.octo.mixes

import androidx.compose.ui.graphics.Color
import app.winters.octo.catalog.ArtistEntity
import app.winters.octo.catalog.SongIdentity
import app.winters.octo.catalog.TrackEntity
import app.winters.octo.listening.PlayCount
import app.winters.octo.subsonic.SonicMatch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.random.Random

private const val DAY = 86_400_000L
private val InstrumentalGenre = Regex("""(?i)\b(?:instrumentals?|inst\.?)\b""")
private val InstrumentalVersion = Regex("""(?i)(?:^|[\[(（【]|[-–—]\s*|\s)(?:instrumental(?:\s+ver(?:sion)?\.?)?|inst\.?)(?:\s*[]）)】]|\s*$)""")

enum class MixKind { Daily, Discover, Rediscover, Artist }

data class Mix(
    val id: String,
    val title: String,
    val sub: String,
    val kind: MixKind,
    val seeds: List<TrackEntity>,
    val day: LocalDate,
    val coverArt: String? = null,
    val artistId: String? = null,
    val recent: Set<String> = emptySet(),
)

data class MixTrack(val track: TrackEntity, val why: String)

fun TrackEntity.skipMix(): Boolean =
    genre?.let(InstrumentalGenre::containsMatchIn) == true || InstrumentalVersion.containsMatchIn(title)

class TrackDeduplicator {
    private val seenIds = HashSet<String>()
    private val seenMbid = HashSet<String>()
    private val seenIsrc = HashSet<String>()
    private val seenText = HashSet<String>()

    fun add(
        track: TrackEntity,
        mbRecordingId: String? = null,
        isrcs: List<String> = emptyList(),
    ): Boolean {
        if (track.id in seenIds) return false
        val mb = mbRecordingId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (mb != null && mb in seenMbid) return false
        val normIsrcs = isrcs.mapNotNull { SongIdentity.normalizeIsrc(it) }
        if (normIsrcs.any { it in seenIsrc }) return false
        val textKey = track.lookupKey.ifBlank {
            "${track.title.trim().lowercase()}|${track.artist.trim().lowercase()}"
        }
        if (textKey.isNotBlank() && textKey in seenText) return false
        seenIds.add(track.id)
        if (mb != null) seenMbid.add(mb)
        seenIsrc.addAll(normIsrcs)
        if (textKey.isNotBlank()) seenText.add(textKey)
        return true
    }
}

internal fun preference(track: TrackEntity, likedIds: Set<String>): Double {
    val rating = track.rating.takeIf { it in 1..5 } ?: 3
    return 1.0 + (rating - 3) * 0.03 + if (track.id in likedIds) 0.1 else 0.0
}

private fun oldFavourite(play: PlayCount?, now: Long): Boolean =
    (play?.plays ?: 0) > 0 && (play?.lastPlayedAt ?: Long.MAX_VALUE) < now - 30 * DAY

fun mixGradientColors(kind: MixKind): Pair<Color, Color> = when (kind) {
    MixKind.Daily -> Color(0xFF3E6AE1) to Color(0xFF1B2B65)
    MixKind.Discover -> Color(0xFF1F8A70) to Color(0xFF0E3F35)
    MixKind.Rediscover -> Color(0xFFB5548C) to Color(0xFF4A1B39)
    MixKind.Artist -> Color(0xFF2B2B33) to Color(0xFF141418)
}

fun mixesOf(
    tracks: List<TrackEntity>,
    artists: List<ArtistEntity>,
    playCounts: Map<String, PlayCount>,
    likedIds: Set<String>,
    now: Long = System.currentTimeMillis(),
    maxArtists: Int = 36,
    day: LocalDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate(),
    skipTagged: Boolean = true,
): List<Mix> {
    val songs = if (skipTagged) tracks.filterNot { it.skipMix() } else tracks
    fun lately(track: TrackEntity): Long {
        val count = playCounts[track.id] ?: return 0L
        return if (count.lastPlayedAt >= now - 14 * DAY) count.plays.coerceAtLeast(1).toLong() else 0L
    }
    fun totalPlays(track: TrackEntity): Long = (playCounts[track.id]?.plays ?: 0).toLong()

    val played = songs.filter { totalPlays(it) > 0 || lately(it) > 0 }
    if (played.isEmpty()) return emptyList()

    val date = day.toEpochDay().toInt()
    val ranked = played.sortedWith(
        compareByDescending<TrackEntity> { lately(it) * preference(it, likedIds) }
            .thenByDescending { totalPlays(it) * preference(it, likedIds) },
    )
    fun rotate(pool: List<TrackEntity>, count: Int, salt: Int): List<TrackEntity> =
        pool.take(1) + pool.drop(1).take(count * 2).shuffled(Random(date xor salt)).take((count - 1).coerceAtLeast(0))

    val daily = rotate(ranked, 5, 1)
    val known = played.filter { lately(it) > 0 }.mapTo(HashSet()) { it.id }
    val forgotten = played
        .filter { it.id !in known && oldFavourite(playCounts[it.id], now) }
        .sortedByDescending { totalPlays(it) * preference(it, likedIds) }

    val byArtist = played.filter { it.artistId.isNotBlank() }.groupBy { it.artistId }
    val artistMap = artists.associateBy { it.id }
    val totals = byArtist.mapValues { (_, titles) -> titles.sumOf(::totalPlays) }
    val recentTotals = byArtist.mapValues { (_, titles) -> titles.sumOf(::lately) }
    val overall = byArtist.keys.sortedByDescending { totals[it] ?: 0L }
    val recentArtists = overall.filter { (recentTotals[it] ?: 0L) > 0L }.sortedByDescending { recentTotals[it] ?: 0L }

    val top = buildSet {
        for (position in overall.indices) {
            add(overall[position])
            recentArtists.getOrNull(position)?.let(::add)
            if (size >= maxArtists) break
        }
    }.take(maxArtists)

    val others = top.drop(3)
    val offset = date.mod(others.size.coerceAtLeast(1))
    val order = top.take(3) + others.drop(offset) + others.take(offset)

    return buildList {
        add(Mix("daily", "Daily Mix", "Recent favorites", MixKind.Daily, daily, day))
        val discovery = rotate(ranked, 5, 2)
        if (songs.any { song -> totalPlays(song) <= 2 && song.id !in known && discovery.none { it.id == song.id } }) {
            add(Mix("discover", "Discover Mix", "Rarely played", MixKind.Discover, discovery, day, recent = known))
        }
        if (forgotten.isNotEmpty()) {
            add(Mix("rediscover", "Rediscover Mix", "Away for 30+ days", MixKind.Rediscover, rotate(forgotten, 5, 3), day, recent = known))
        }
        for (id in order) {
            val pool = byArtist[id].orEmpty().sortedByDescending { maxOf(totalPlays(it), lately(it)) * preference(it, likedIds) }
            if (pool.isEmpty()) continue
            val artist = artistMap[id]
            val name = artist?.name ?: pool.first().artist
            val seeds = rotate(pool, 3, id.hashCode())
            val covers = pool.mapNotNull { it.artwork }.distinct()
            val fallback = if (covers.isEmpty()) artist?.artwork else covers[(date + id.hashCode()).mod(covers.size)]
            add(Mix("artist:$id", "$name Mix", "With similar artists", MixKind.Artist, seeds, day, coverArt = fallback, artistId = id))
        }
    }
}

fun assembleMix(
    mix: Mix,
    library: Map<String, TrackEntity>,
    serverToLocal: Map<String, String>,
    matches: List<List<SonicMatch>>,
    playCounts: Map<String, PlayCount>,
    likedIds: Set<String>,
    revision: Int = 0,
    now: Long = System.currentTimeMillis(),
    size: Int = 50,
    skipTagged: Boolean = true,
): List<MixTrack> {
    val out = LinkedHashMap<String, MixTrack>()
    val dedup = TrackDeduplicator()
    val metaByTrackId = HashMap<String, Pair<String?, List<String>>>()
    fun add(track: MixTrack) {
        val (mbid, isrcs) = metaByTrackId[track.track.id] ?: (null to emptyList())
        if (dedup.add(track.track, mbid, isrcs)) {
            out[track.track.id] = track
        }
    }
    fun allowed(s: TrackEntity): Boolean = (!skipTagged || !s.skipMix()) && when (mix.kind) {
        MixKind.Discover -> (playCounts[s.id]?.plays ?: 0) <= 2 && s.id !in mix.recent
        MixKind.Rediscover -> oldFavourite(playCounts[s.id], now) && s.id !in mix.recent
        else -> true
    }

    val seedIds = mix.seeds.mapTo(HashSet()) { it.id }
    val random = Random(mix.day.toEpochDay().toInt() xor mix.id.hashCode() xor revision)
    val lists = mix.seeds.mapIndexed { i, seed ->
        val start = library[seed.id]
        if (start == null || (skipTagged && (start.skipMix() || seed.skipMix()))) return@mapIndexed emptyList()
        if (mix.kind != MixKind.Discover && allowed(start)) {
            val reason = when (mix.kind) {
                MixKind.Rediscover -> "You used to play this song and haven’t heard it in over 30 days."
                MixKind.Artist -> "A starting song by ${mix.title.removeSuffix(" Mix")}, chosen from your listening history."
                else -> "A starting song from your recent or all-time favorites."
            }
            add(MixTrack(start, reason))
        }
        matches.getOrNull(i).orEmpty().mapIndexedNotNull { rank, match ->
            val localId = serverToLocal[match.entry.id] ?: match.entry.id
            val song = library[localId] ?: return@mapIndexedNotNull null
            if (song.id in seedIds || !allowed(song)) return@mapIndexedNotNull null
            metaByTrackId.putIfAbsent(song.id, match.entry.musicBrainzId to match.entry.isrc)
            val similarity = match.similarity.takeIf { it.isFinite() && it > 0 }?.coerceAtMost(1.0)
            val close = similarity?.let { " (${(it * 100).roundToInt()}% match)" }.orEmpty()
            val reason = "AudioMuse matched “${seed.title}”$close."
            val variation = if (revision == 0) 0.06 else 0.18
            val score = (similarity ?: 1.0) * preference(song, likedIds) * random.nextDouble(1 - variation, 1 + variation) / (1 + rank * 0.025)
            score to MixTrack(song, reason)
        }.sortedByDescending { it.first }.map { it.second }
    }
    for (row in 0 until (lists.maxOfOrNull { it.size } ?: 0)) {
        for (list in lists) list.getOrNull(row)?.let(::add)
        if (out.size >= size) break
    }
    // Fallback if AudioMuse returned no matches (e.g. offline or unsupported server).
    if (out.size < 12) {
        val extras = library.values
            .filter { it.id !in out && allowed(it) && (mix.kind != MixKind.Artist || it.artistId == mix.artistId) }
            .shuffled(random)
        for (song in extras) {
            val reason = if (mix.kind == MixKind.Artist) "From your library by ${mix.title.removeSuffix(" Mix")}." else "From your library."
            add(MixTrack(song, reason))
            if (out.size >= size) break
        }
    }
    return out.values.toList()
}
