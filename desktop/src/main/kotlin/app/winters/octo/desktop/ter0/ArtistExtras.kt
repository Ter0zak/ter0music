package app.winters.octo.desktop.ter0

import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import app.winters.octo.subsonic.Artist
import app.winters.octo.design.OctoColors
import app.winters.octo.design.DesktopType
import app.winters.octo.design.Txt
import app.winters.octo.subsonic.artistsLikeEverywhere
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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

// "Fans also like" that aren't in the library, after those that are:
// dimmed, a click opens them on Last.fm (nothing to open here).
@Composable
fun FansOutside(app: AppState, artistId: String, known: Set<String>) {
    val client = app.connection?.client ?: return
    val outside by produceState(emptyList<Artist>(), artistId) {
        value = withContext(Dispatchers.IO) {
            runCatching { client.artistsLikeEverywhere(artistId, 20) }.getOrDefault(emptyList())
                .filter { it.name.isNotBlank() && (it.id.isBlank() || it.id !in known) }
                .distinctBy { it.name.lowercase() }
                .take(10)
        }
    }
    if (outside.isEmpty()) return
    Column(Modifier.padding(bottom = Space.L)) {
        Txt("Not in your library", DesktopType.meta, OctoColors.TextMuted, Modifier.padding(bottom = Space.S))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.S), verticalArrangement = Arrangement.spacedBy(Space.S)) {
            outside.forEach { artist ->
                val q = URLEncoder.encode(artist.name, Charsets.UTF_8)
                Box(
                    Modifier
                        .alpha(0.6f)
                        .background(OctoColors.SurfaceRaised, RoundedCornerShape(50))
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable { app.openUrl("https://www.last.fm/music/$q") }
                        .padding(horizontal = Space.L, vertical = Space.S),
                ) {
                    Txt(artist.name, DesktopType.body, OctoColors.TextSecondary)
                }
            }
        }
    }
}
