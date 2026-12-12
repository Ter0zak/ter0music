package app.winters.octo.desktop.ter0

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
