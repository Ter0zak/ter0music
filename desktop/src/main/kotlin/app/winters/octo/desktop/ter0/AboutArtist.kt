package app.winters.octo.desktop.ter0

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.design.TextAction
import app.winters.octo.design.Txt
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.Cover
import app.winters.octo.desktop.library.LibraryState
import app.winters.octo.desktop.nav.Page
import app.winters.octo.discovery.cleanBiography
import app.winters.octo.subsonic.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The Info panel's "About the artist", Sonor's way: the artist's picture
// and name (which opens their page), a heart for them, and their biography
// a few lines at first, all of it after Read more.
@Composable
fun AboutArtistCard(app: AppState, song: Song) {
    val id = song.artistId?.takeIf(String::isNotBlank) ?: return
    val client = app.connection?.client ?: return
    val about by produceState<String?>(null, id) {
        value = withContext(Dispatchers.IO) { runCatching { client.artistInfo(id, similar = 0).biography?.let(::cleanBiography) }.getOrNull() }
    }
    val index = (app.library?.state?.collectAsState()?.value as? LibraryState.Ready)?.index
    val artist = index?.artists?.firstOrNull { it.id == id }
    val name = artist?.name ?: song.artist.orEmpty()
    var open by remember(id) { mutableStateOf(false) }
    var clipped by remember(id) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = Space.L)
            .background(OctoColors.SurfaceRaised, RoundedCornerShape(12.dp))
            .padding(Space.L),
        verticalArrangement = Arrangement.spacedBy(Space.M),
    ) {
        Txt("About the artist", DesktopType.meta, OctoColors.TextSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.M)) {
            Cover(artist?.coverArt, Modifier.size(56.dp), shape = ArtistShapes.small, placeholder = OctoIcons.Artist)
            CutTxt(
                name,
                DesktopType.emphasis,
                OctoColors.TextPrimary,
                Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand).clickable(role = Role.Button) { app.navigator.go(Page.Artist(id, name)) },
            )
            val starred = app.isArtistStarred(id, artist?.starred)
            IconAction(
                if (starred) OctoIcons.Liked else OctoIcons.Like,
                if (starred) "Remove $name from favorites" else "Add $name to favorites",
                { app.setArtistStarred(id, !starred) },
                size = ControlHeight.M,
                iconSize = IconSize.Toolbar,
                tint = if (starred) OctoColors.Highlight else OctoColors.TextPrimary,
            )
        }
        about?.takeIf(String::isNotBlank)?.let { text ->
            Column {
                BasicText(
                    text,
                    style = DesktopType.meta.copy(color = OctoColors.TextSecondary),
                    maxLines = if (open) Int.MAX_VALUE else 5,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (!open) clipped = it.hasVisualOverflow },
                )
                if (clipped || open) TextAction(if (open) "Read less" else "Read more", { open = !open }, Modifier.offset(x = -Space.L))
            }
        }
    }
}
