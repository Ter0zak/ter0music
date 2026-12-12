package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.nav.Page
import app.winters.octo.design.Txt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.CutTxt
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.winters.octo.design.Glyph
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.setRating
import app.winters.octo.subsonic.Song

// A song's stars in a table, set with a click as in Feishin: the pointer
// shows the rating a click would give, a click gives it, and a click on
// the rating it already has takes it away.
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RatingStars(app: AppState, song: Song, rating: Int) {
    var hover by remember { mutableIntStateOf(0) }
    Row(
        Modifier.onPointerEvent(PointerEventType.Exit) { hover = 0 },
        horizontalArrangement = Arrangement.spacedBy(Space.Xxs),
    ) {
        (1..5).forEach { star ->
            val shown = if (hover > 0) hover else rating
            val lit = star <= shown
            Glyph(
                if (lit) OctoIcons.StarFilled else OctoIcons.Star,
                Modifier
                    .pointerHoverIcon(PointerIcon.Hand)
                    .onPointerEvent(PointerEventType.Enter) { hover = star }
                    .clickable(role = Role.Button) { app.setRating(listOf(song), if (star == rating) 0 else star) }
                    .semantics { contentDescription = if (star == rating) "Clear the rating" else "Rate $star" },
                size = IconSize.Inline,
                tint = when {
                    hover > 0 && lit -> OctoColors.Accent
                    lit -> OctoColors.TextSecondary
                    else -> OctoColors.TextMuted.copy(alpha = 0.35f)
                },
            )
        }
    }
}

// A song's artists in a table, each name opening its own page ("Justin
// Bieber • Big Sean"); one artist, or names without ids, as Octo shows them.
@Composable
fun SongArtistLinks(app: AppState, song: Song, single: @Composable () -> Unit) {
    val artists = song.artists.filter { it.id.isNotBlank() && it.name.isNotBlank() }
    if (artists.size < 2) return single()
    Row(Modifier.clipToBounds(), verticalAlignment = Alignment.CenterVertically) {
        artists.forEachIndexed { at, artist ->
            if (at > 0) Txt(" • ", DesktopType.table, OctoColors.TextSecondary)
            CutTxt(
                artist.name,
                DesktopType.table,
                OctoColors.TextSecondary,
                Modifier.weight(1f, fill = false).pointerHoverIcon(PointerIcon.Hand).clickable(role = Role.Button) { app.navigator.go(Page.Artist(artist.id, artist.name)) },
            )
        }
    }
}
