package app.winters.octo.desktop.ter0

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.winters.octo.catalog.searchKey
import app.winters.octo.design.Corner
import app.winters.octo.design.DesktopType
import app.winters.octo.design.IconAction
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.design.Txt
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.artistSongs
import app.winters.octo.desktop.library.Cover
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.ui.OmniField
import app.winters.octo.desktop.ui.SectionTitle
import app.winters.octo.subsonic.Artist
import kotlinx.coroutines.launch

private val TitleSearchWidth = 520.dp

// The search field in the middle of the title bar.
@Composable
fun TitleSearch(app: AppState, modifier: Modifier = Modifier) {
    OmniField(app, modifier.widthIn(max = TitleSearchWidth).fillMaxWidth(0.62f))
}

// Whether the list under the field shows: always in Octo's way; here only
// for the recent searches (nothing typed) and the > commands.
fun searchListShown(text: String?, on: Boolean = Brand.SEARCH_IN_TITLE_BAR): Boolean =
    !on || text.isNullOrBlank() || text.trimStart().startsWith(">")

// What is typed goes to the Search page, which shows it as it comes.
fun AppState.followTyping(text: String) {
    if (!Brand.SEARCH_IN_TITLE_BAR || searchListShown(text)) return
    if (navigator.current.page != Page.Search) navigator.go(Page.Search)
}

// The artist named just as typed (accents and case aside), for the top of
// the Search page, as Spotify puts the artist first for an artist's name.
fun topArtist(text: String, artists: List<Artist>): Artist? {
    val key = searchKey(text)
    if (key.length < 2) return null
    return artists.firstOrNull { searchKey(it.name) == key }
}

// The top result: the artist's picture, name and "Artist", with Play; a
// click opens the artist.
@Composable
fun TopResult(app: AppState, artist: Artist) {
    Column(Modifier.padding(bottom = Space.L)) {
        SectionTitle("Top result")
        Row(
            Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(role = Role.Button) { app.navigator.go(Page.Artist(artist.id, artist.name)) }
                .padding(Space.M),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.L),
        ) {
            Cover(artist.coverArt, Modifier.size(96.dp), shape = ArtistShapes.card, placeholder = OctoIcons.Artist)
            Column(Modifier.weight(1f)) {
                Txt(artist.name, DesktopType.pageTitle, OctoColors.TextPrimary, maxLines = 1)
                Txt(if (artist.albumCount > 0) "Artist · ${artist.albumCount} albums" else "Artist", DesktopType.meta, OctoColors.TextSecondary)
            }
            IconAction(OctoIcons.Play, "Play ${artist.name}", {
                app.scope.launch {
                    val songs = runCatching { app.artistSongs(artist.id) }.getOrDefault(emptyList())
                    if (songs.isNotEmpty()) app.play(songs, source = artist.name)
                }
            })
        }
    }
}

// Whether an artist sings or plays on something here, not only wrote it:
// composers, lyricists, producers and the like (Navidrome lists them as
// artists too) are left out of search. No roles given: kept.
private val Performs = setOf("artist", "albumartist", "maincredit", "performer")

fun performs(artist: Artist): Boolean = artist.roles.isEmpty() || artist.roles.any { it.lowercase() in Performs }

