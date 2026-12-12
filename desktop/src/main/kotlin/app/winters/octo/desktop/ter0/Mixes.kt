package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.listening.LoggedPlay
import app.winters.octo.desktop.ui.MediaCard
import app.winters.octo.desktop.ui.SectionTitle
import app.winters.octo.desktop.ui.ShelfCardWidth
import app.winters.octo.subsonic.Song
import app.winters.octo.subsonic.sonicSimilar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Home's "Your mixes", made with AudioMuse (in place of Octo's server mixes):
// a Daily mix from what you've played most lately, and a mix for each of
// your most played artists, from their top songs and what sounds like them.

class Mix(val title: String, val sub: String, val coverArt: String?, val seeds: List<Song>)

// The mixes to offer: the Daily mix, then up to `artists` artist mixes.
fun mixesOf(index: LibraryIndex, log: List<LoggedPlay>, now: Long = System.currentTimeMillis(), artists: Int = 6): List<Mix> {
    val byId = index.songs.associateBy { it.id }
    val recent = log.filter { it.at >= now - 14L * 86_400_000 }.groupingBy { it.song.id }.eachCount()
    val lately = recent.entries.sortedByDescending { it.value }.mapNotNull { byId[it.key] }
    val most = index.songs.filter { (it.playCount ?: 0) > 0 }.sortedByDescending { it.playCount ?: 0 }
    val daily = (lately.take(5) + most).distinctBy { it.id }.take(5)
    val topArtists = (lately + most).mapNotNull { it.artistId }.distinct().take(artists)
    val pictures = index.artists.associateBy { it.id }
    return buildList {
        if (daily.isNotEmpty()) add(Mix("Daily mix", "What you've played lately, and more like it", daily.first().coverArt, daily))
        topArtists.forEach { id ->
            val seeds = most.filter { it.artistId == id }.take(3)
            val artist = pictures[id]
            if (seeds.isNotEmpty()) add(Mix("${artist?.name ?: seeds.first().artist.orEmpty()} mix", "Their songs and ones that sound like them", artist?.coverArt ?: seeds.first().coverArt, seeds))
        }
    }
}

// Seeds first, then AudioMuse's matches for each seed taken in turn, no repeats.
fun interleave(seeds: List<Song>, matches: List<List<Song>>, size: Int = 50): List<Song> {
    val out = LinkedHashMap<String, Song>()
    seeds.forEach { out[it.id] = it }
    var row = 0
    while (out.size < size && matches.any { row < it.size }) {
        matches.forEach { list -> list.getOrNull(row)?.let { out.putIfAbsent(it.id, it) } }
        row++
    }
    return out.values.take(size)
}

fun AppState.playMix(mix: Mix) {
    val client = connection?.client ?: return
    scope.launch {
        val matches = coroutineScope {
            mix.seeds.map { seed -> async(Dispatchers.IO) { runCatching { client.sonicSimilar(seed.id, 25).map { it.entry } }.getOrDefault(emptyList()) } }.awaitAll()
        }
        if (matches.all { it.isEmpty() }) {
            notice = "AudioMuse had nothing for \"${mix.title}\" right now."
            return@launch
        }
        play(interleave(mix.seeds, matches), source = mix.title)
    }
}

@Composable
fun MixesShelf(app: AppState, index: LibraryIndex) {
    if (!Brand.SONIC || !Sonic.offered) return
    val mixes by produceState(emptyList<Mix>(), index) {
        value = withContext(Dispatchers.IO) { mixesOf(index, app.plays.log()?.read().orEmpty()) }
    }
    if (mixes.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fit = (maxWidth / ShelfCardWidth).toInt().coerceAtLeast(1)
        val width = maxWidth / fit
        Column(Modifier.fillMaxWidth()) {
            SectionTitle("Your mixes")
            Row {
                mixes.take(fit).forEach { mix ->
                    key(mix.title) { Box(Modifier.width(width)) { MediaCard(mix.title, mix.sub, mix.coverArt, onOpen = { app.playMix(mix) }) } }
                }
            }
        }
    }
}
