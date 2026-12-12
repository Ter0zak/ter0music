package app.winters.octo.desktop.ter0

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.FrameSize
import app.winters.octo.design.GlazeSelected
import app.winters.octo.design.Glyph
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoTooltip
import app.winters.octo.design.RowHeight
import app.winters.octo.design.Space
import app.winters.octo.design.TooltipSide
import app.winters.octo.design.Txt
import app.winters.octo.design.hoverLift
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.pages.EntityHeader

// Favorites shown as a playlist, as Spotify and Sonor show liked songs: its
// own cover at the top of the sidebar's playlists, and the same cover and a
// playlist's header on its page. The page is Octo's (FavouritesPage), with
// its Songs, Albums and Artists.

const val FAVOURITES_NAME = "Favorites"

// The cover: Catppuccin's Pink into Mauve and a deep violet, a white heart
// in the middle, drawn at any size.
@Composable
fun FavouritesCover(modifier: Modifier, shape: Shape) {
    BoxWithConstraints(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    0f to Color(0xFFF5C2E7),
                    0.55f to Color(0xFFCBA6F7),
                    1f to Color(0xFF6C3FB8),
                    start = Offset.Zero,
                    end = Offset.Infinite,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(OctoIcons.Liked, size = minOf(maxWidth, maxHeight) * 0.46f, tint = Color.White, exact = true)
    }
}

// Its row at the top of the sidebar's playlists, laid out as a playlist's.
@Composable
fun FavouritesRow(app: AppState, selected: Boolean, rail: Boolean) {
    val row: @Composable () -> Unit = {
        Box(
            Modifier
                .fillMaxWidth()
                .height(RowHeight.Nav + Space.Xs)
                .hoverLift(Corner.ControlShape, lifted = false)
                .clickable(role = Role.Tab) { app.navigator.go(Page.Favourites) }
                .semantics {
                    contentDescription = "$FAVOURITES_NAME, playlist"
                    this.selected = selected
                },
            contentAlignment = if (rail) Alignment.Center else Alignment.CenterStart,
        ) {
            if (selected) GlazeSelected(Modifier.matchParentSize(), Corner.ControlShape)
            Row(
                Modifier.padding(start = if (rail) Space.None else Space.M, end = if (rail) Space.None else Space.M),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.M + Space.Xxs),
            ) {
                FavouritesCover(Modifier.size(FrameSize.PlaylistCover), Corner.ArtSShape)
                if (!rail) CutTxt(FAVOURITES_NAME, DesktopType.body, if (selected) OctoColors.TextPrimary else OctoColors.TextSecondary, Modifier.weight(1f))
            }
        }
    }
    if (rail) OctoTooltip(FAVOURITES_NAME, side = TooltipSide.Right) { row() } else row()
}

// The page's header, as a playlist's: the cover, the name, how many there
// are, then the Songs, Albums and Artists choice and the filters, with Play
// and Shuffle at the end.
@Composable
fun FavouritesHeader(
    detail: String?,
    kinds: @Composable () -> Unit,
    filters: (@Composable () -> Unit)?,
    actions: (@Composable RowScope.() -> Unit)?,
) {
    EntityHeader(
        FAVOURITES_NAME,
        picture = { FavouritesCover(it, Corner.ArtLShape) },
        subtitle = detail?.let { { Txt(it, DesktopType.meta, OctoColors.TextSecondary) } },
        control = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.L)) {
                kinds()
                filters?.let { Box(Modifier.weight(1f)) { it() } }
            }
        },
        actions = { actions?.invoke(this) },
    )
}
