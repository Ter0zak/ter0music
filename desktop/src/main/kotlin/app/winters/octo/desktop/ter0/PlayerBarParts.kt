package app.winters.octo.desktop.ter0

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.winters.octo.design.Corner
import app.winters.octo.design.hoverLift
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.LocalTabStops
import app.winters.octo.design.OctoColors
import app.winters.octo.design.Space
import app.winters.octo.design.Txt
import app.winters.octo.design.tabStop
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.nav.Page
import app.winters.octo.subsonic.Song

// The player bar's second line: the artist and the album, each a link of its
// own ("QWER · 4th Mini Album 'CEREMONY'"). Octo showed the artist only, with
// the album reached through the title. Both shorten to fit, the album first.
@Composable
fun ArtistAlbumLine(app: AppState, song: Song, stacked: Boolean = false, menuModifier: Modifier = Modifier) {
    val artist = song.displayArtist ?: song.artist.orEmpty()
    val album = song.album?.takeIf(String::isNotBlank)
    // In the strip, the album has a line of its own, under the artist.
    if (stacked) {
        Link(artist, song.artistId, menuModifier, "open the artist") { app.navigator.go(Page.Artist(it, song.artist.orEmpty())) }
        if (album != null) Link(album, song.albumId, menuModifier, "open the album") { app.navigator.go(Page.Album(it)) }
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
        Link(artist, song.artistId, menuModifier.weight(1f, fill = false), "open the artist") { app.navigator.go(Page.Artist(it, song.artist.orEmpty())) }
        if (album != null) {
            Txt("·", DesktopType.table, OctoColors.TextMuted)
            Link(album, song.albumId, menuModifier.weight(1f, fill = false), "open the album") { app.navigator.go(Page.Album(it)) }
        }
    }
}

@Composable
private fun Link(text: String, id: String?, modifier: Modifier, what: String, open: (String) -> Unit) {
    if (id.isNullOrBlank()) {
        CutTxt(text, DesktopType.table, OctoColors.TextSecondary, modifier)
    } else {
        CutTxt(
            text,
            DesktopType.table,
            OctoColors.TextSecondary,
            modifier
                .hoverLift(Corner.ControlShape)
                .tabStop(LocalTabStops.current)
                .clickable(role = Role.Button) { open(id) }
                .semantics { contentDescription = "$text, $what" },
        )
    }
}
