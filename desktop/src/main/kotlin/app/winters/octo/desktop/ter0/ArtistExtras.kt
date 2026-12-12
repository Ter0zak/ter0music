package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.winters.octo.design.GlazeSegments
import app.winters.octo.design.Space
import app.winters.octo.design.TextAction
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.pages.GroupTitle
import app.winters.octo.subsonic.Song
import java.net.URLEncoder
import kotlinx.serialization.Serializable

// How an artist's Popular songs are picked: Last.fm's ranking (what
// Navidrome's top songs give), the listener's own plays, or both together.
@Serializable
enum class PopularMix(val label: String) { Mixed("Mixed"), Personal("Yours"), Community("Last.fm") }

// Up to `count` songs: Community keeps Last.fm's order; Personal ranks the
// artist's songs by plays here; Mixed gives each song half its place in
// Last.fm's ranking and half its plays against the most played, so a song
// both love comes first.
fun popularSongs(mix: PopularMix, community: List<Song>, own: List<Song>, count: Int = 10): List<Song> {
    val played = own.filter { (it.playCount ?: 0L) > 0L }.sortedByDescending { it.playCount ?: 0L }
    return when (mix) {
        PopularMix.Community -> community.take(count)
        PopularMix.Personal -> played.take(count)
        PopularMix.Mixed -> {
            if (community.isEmpty()) return played.take(count)
            val most = (own.maxOfOrNull { it.playCount ?: 0L } ?: 0L).coerceAtLeast(1L).toDouble()
            val byId = LinkedHashMap<String, Song>()
            own.forEach { byId[it.id] = it }
            community.forEach { byId.putIfAbsent(it.id, it) }
            val rank = community.withIndex().associate { (at, song) -> song.id to (community.size - at).toDouble() / community.size }
            byId.values
                .map { song -> song to (rank[song.id] ?: 0.0) * 0.5 + ((song.playCount ?: 0L) / most) * 0.5 }
                .filter { it.second > 0.0 }
                .sortedByDescending { it.second }
                .take(count)
                .map { it.first }
        }
    }
}

// Popular's title, with the way it picks beside it.
@Composable
fun PopularTitle(action: String?, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.L)) {
        Box(Modifier.weight(1f)) { GroupTitle("Popular", action = action, onAction = onAction) }
        GlazeSegments(PopularMix.entries, Ter0Settings.popularMix, { it.label }, { Ter0Settings.popularMix(it) })
    }
}

// Where to read more of an artist, each opened in the browser.
fun artistLinks(name: String, lastFm: String?, musicBrainz: String?): List<Pair<String, String>> {
    val q = URLEncoder.encode(name, Charsets.UTF_8)
    return buildList {
        add("Last.fm" to (lastFm?.takeIf(String::isNotBlank) ?: "https://www.last.fm/music/$q"))
        musicBrainz?.takeIf(String::isNotBlank)?.let { add("MusicBrainz" to "https://musicbrainz.org/artist/$it") }
        add("Spotify" to "https://open.spotify.com/search/${q.replace("+", "%20")}/artists")
    }
}

@Composable
fun ArtistLinks(app: AppState, links: List<Pair<String, String>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
        links.forEach { (label, url) -> TextAction(label, { app.openUrl(url) }) }
    }
}
