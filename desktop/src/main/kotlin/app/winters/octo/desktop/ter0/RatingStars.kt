package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.nav.Page
import app.winters.octo.design.Txt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.CutTxt
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import app.winters.octo.design.GlowIcon
import app.winters.octo.design.Glyph
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.design.crispPainter
import app.winters.octo.subsonic.AlbumWithSongs
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.setRating
import app.winters.octo.subsonic.Song

// A song's stars in a table, set with a click as in Feishin: the pointer
// shows the rating a click would give, a click gives it, and a click on
// the rating it already has takes it away.
@Composable
fun RatingStars(
    app: AppState,
    song: Song,
    rating: Int,
    litTint: Color = OctoColors.TextPrimary,
    unlitTint: Color = OctoColors.TextMuted.copy(alpha = 0.35f),
    hitSize: Dp = IconSize.Inline,
    iconSize: Dp = IconSize.Inline,
) {
    RatingStars(
        rating = rating,
        onRate = { stars -> app.setRating(listOf(song), stars) },
        litTint = litTint,
        unlitTint = unlitTint,
        hitSize = hitSize,
        iconSize = iconSize,
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RatingStars(
    rating: Int,
    onRate: (Int) -> Unit,
    litTint: Color = OctoColors.TextPrimary,
    unlitTint: Color = OctoColors.TextMuted.copy(alpha = 0.35f),
    hitSize: Dp = IconSize.Inline,
    iconSize: Dp = IconSize.Inline,
) {
    var hover by remember { mutableIntStateOf(0) }
    // A hit box wider than the icon leads with the icon, so the row's
    // first star lines up with the words it sits under and each box's
    // slack becomes the gap to the next star; at the table's own size the
    // box is the icon and the row keeps its own gap.
    val gap = if (hitSize == iconSize) Space.Xxs else Space.None
    val shown = if (hover > 0) hover else rating
    val glow = when (shown) {
        3 -> 0.3f
        4 -> 0.65f
        5 -> 1f
        else -> 0f
    }
    Row(
        Modifier.onPointerEvent(PointerEventType.Exit) { hover = 0 },
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        (1..5).forEach { star ->
            val lit = star <= shown
            val starTint = when {
                shown == 5 && lit -> OctoColors.Accent
                hover > 0 && lit -> OctoColors.Accent
                lit -> litTint
                else -> unlitTint
            }
            Box(
                Modifier
                    .size(hitSize)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .onPointerEvent(PointerEventType.Enter) { hover = star }
                    .clickable(role = Role.Button) { onRate(if (star == rating) 0 else star) }
                    .semantics { contentDescription = if (star == rating) "Clear the rating" else "Rate $star" },
                contentAlignment = Alignment.CenterStart,
            ) {
                GlowIcon(
                    crispPainter(if (lit) OctoIcons.StarFilled else OctoIcons.Star),
                    tint = starTint,
                    lit = lit && glow > 0f,
                    glowStrength = glow,
                    modifier = Modifier.size(iconSize),
                )
            }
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

@Composable
fun AlbumArtistLinks(
    app: AppState,
    album: AlbumWithSongs,
    link: @Composable (name: String, id: String?) -> Unit,
    single: @Composable () -> Unit,
) {
    val index = app.library?.index
    val structured = index?.albums?.firstOrNull { it.id == album.id }?.artists.orEmpty()
        .filter { it.id.isNotBlank() && it.name.isNotBlank() }
    val resolved = if (structured.size >= 2) {
        structured.map { it.name to it.id }
    } else {
        val raw = (album.displayArtist ?: album.artist).trim()
        val parts = raw.split(Regex("""\s*(?:,|·|•|/|&|\bfeat\.|\bft\.)\s*""", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.size < 2) emptyList()
        else {
            val byName = index?.artists.orEmpty().associateBy { it.name.lowercase() }
            val songByName = album.song.flatMap { it.artists }.filter { it.id.isNotBlank() && it.name.isNotBlank() }.associateBy { it.name.lowercase() }
            parts.map { part ->
                val key = part.lowercase()
                val id = byName[key]?.id ?: songByName[key]?.id ?: album.artistId?.takeIf { part.equals(album.artist, ignoreCase = true) }
                part to id
            }
        }
    }
    if (resolved.size < 2) return single()
    Row(verticalAlignment = Alignment.CenterVertically) {
        resolved.forEachIndexed { at, (artistName, artistId) ->
            if (at > 0) Txt(" · ", DesktopType.body, OctoColors.TextSecondary)
            link(artistName, artistId)
        }
    }
}
