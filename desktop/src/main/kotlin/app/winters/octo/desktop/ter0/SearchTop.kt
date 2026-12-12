package app.winters.octo.desktop.ter0

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.design.Txt
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.artistSongs
import app.winters.octo.desktop.library.Cover
import app.winters.octo.desktop.library.LibraryState
import app.winters.octo.desktop.library.lengthText
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.pages.AlbumCard
import app.winters.octo.desktop.pages.ArtistCard
import app.winters.octo.desktop.pages.PlayAndShuffle
import app.winters.octo.desktop.ui.SectionTitle
import app.winters.octo.desktop.ui.ShelfCardWidth
import app.winters.octo.subsonic.Album
import app.winters.octo.subsonic.Artist
import app.winters.octo.subsonic.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Search the way Spotify lays it out when what's typed names an artist:
// the artist as the Top result beside their four most played songs, then
// the artist and the artists like them (in the library), then their albums,
// newest first. Other searches keep Octo's page.

// The artist this search names, on the All page; null for Octo's page.
fun spotifyTop(text: String, all: Boolean, artists: List<Artist>): Artist? =
    if (Brand.SEARCH_IN_TITLE_BAR && all) topArtist(text, artists) else null

// Their most played songs in the library, `count` of them.
fun mostPlayedOf(songs: List<Song>, artistId: String, count: Int = 4): List<Song> =
    songs.filter { it.artistId == artistId }.sortedByDescending { it.playCount ?: 0L }.take(count)

// Their albums in the library, newest first by release date.
fun albumsOf(albums: List<Album>, artistId: String): List<Album> =
    albums.filter { it.artistId == artistId || it.artists.any { a -> a.id == artistId } }
        .sortedWith(compareByDescending<Album> { releasedOn(it).first }.thenByDescending { releasedOn(it).second }.thenByDescending { releasedOn(it).third })

@Composable
fun TopResultRow(app: AppState, artist: Artist) {
    val index = (app.library?.state?.collectAsState()?.value as? LibraryState.Ready)?.index
    val songs = remember(index, artist.id) { index?.let { mostPlayedOf(it.songs, artist.id) }.orEmpty() }
    Row(Modifier.fillMaxWidth().padding(bottom = Space.L), horizontalArrangement = Arrangement.spacedBy(Space.Xl)) {
        Column(Modifier.weight(0.42f)) {
            SectionTitle("Top result")
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(OctoColors.SurfaceRaised, RoundedCornerShape(12.dp))
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(role = Role.Button) { app.navigator.go(Page.Artist(artist.id, artist.name)) }
                    .padding(Space.L),
                verticalArrangement = Arrangement.spacedBy(Space.M),
            ) {
                Cover(artist.coverArt, Modifier.size(104.dp), shape = ArtistShapes.card, placeholder = OctoIcons.Artist)
                Txt(artist.name, DesktopType.pageTitle, OctoColors.TextPrimary, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(if (artist.albumCount > 0) "Artist · ${artist.albumCount} albums" else "Artist", DesktopType.meta, OctoColors.TextSecondary, Modifier.weight(1f))
                    PlayAndShuffle({ playArtist(app, artist, false) }, { playArtist(app, artist, true) })
                }
            }
        }
        if (songs.isNotEmpty()) {
            Column(Modifier.weight(0.58f)) {
                SectionTitle("Songs")
                songs.forEachIndexed { at, song -> SongLine(song) { app.play(songs, start = at, source = artist.name) } }
            }
        }
    }
}

private fun playArtist(app: AppState, artist: Artist, shuffle: Boolean) {
    app.scope.launch {
        val songs = runCatching { app.artistSongs(artist.id) }.getOrDefault(emptyList())
        if (songs.isNotEmpty()) app.play(songs, shuffle = shuffle, source = artist.name)
    }
}

@Composable
private fun SongLine(song: Song, onPlay: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Button, onClick = onPlay)
            .padding(horizontal = Space.S),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.M),
    ) {
        Cover(song.coverArt, Modifier.size(40.dp), shape = Corner.ArtSShape, placeholder = OctoIcons.Songs)
        Column(Modifier.weight(1f)) {
            CutTxt(song.title, DesktopType.body, OctoColors.TextPrimary, Modifier)
            CutTxt(song.displayArtist ?: song.artist.orEmpty(), DesktopType.meta, OctoColors.TextSecondary, Modifier)
        }
        Txt(lengthText(song.duration), DesktopType.meta, OctoColors.TextMuted)
    }
}

// The artist and the artists like them that are in the library, as Spotify
// lists them under the top result.
@Composable
fun ArtistsLikeShelf(app: AppState, artist: Artist, found: List<Artist>) {
    val client = app.connection?.client
    val index = (app.library?.state?.collectAsState()?.value as? LibraryState.Ready)?.index
    val like by produceState(emptyList<Artist>(), artist.id, index) {
        value = withContext(Dispatchers.IO) {
            val known = index?.artists?.associateBy { it.id }.orEmpty()
            runCatching { client?.artistInfo(artist.id, similar = 12)?.similarArtist.orEmpty() }.getOrDefault(emptyList())
                .mapNotNull { known[it.id] }
        }
    }
    val shown = (listOf(artist) + like + found).distinctBy { it.id }
    CardShelf("Artists", shown, { it.id }) { ArtistCard(app, it) }
}

@Composable
fun TheirAlbumsShelf(app: AppState, artist: Artist, found: List<Album>) {
    val index = (app.library?.state?.collectAsState()?.value as? LibraryState.Ready)?.index
    val theirs = remember(index, artist.id) { index?.let { albumsOf(it.albums, artist.id) }.orEmpty() }
    val shown = (theirs + found).distinctBy { it.id }
    CardShelf("Albums", shown, { it.id }) { AlbumCard(app, it, detail = releaseText(it)) }
}

// One row of cards, as many as fit.
@Composable
private fun <T> CardShelf(title: String, items: List<T>, id: (T) -> Any, card: @Composable (T) -> Unit) {
    if (items.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth().padding(bottom = Space.L)) {
        val fit = (maxWidth / ShelfCardWidth).toInt().coerceAtLeast(1)
        val width = maxWidth / fit
        Column {
            SectionTitle(title)
            Row { items.take(fit).forEach { item -> key(id(item)) { Box(Modifier.width(width)) { card(item) } } } }
        }
    }
}
