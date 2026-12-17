package app.winters.octo.desktop.ter0

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.winters.octo.design.Glyph
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoIcons

// The card owns navigation. Only the clipped centre button consumes a play click.
@Composable
internal fun CardCover(
    title: String, shape: Shape, play: (() -> Unit)?, liked: Boolean = false, rating: Int? = null,
    playWholeCover: Boolean = false, small: Boolean = false, content: @Composable BoxScope.() -> Unit,
) {
    if (playWholeCover || !Brand.COVER_PLAY_BUTTON) return CoverPlayTarget(title, shape, play, content)
    if (play == null) return Box(content = content)
    val cover = remember { MutableInteractionSource() }
    val button = remember { MutableInteractionSource() }
    val hovered by cover.collectIsHoveredAsState()
    val overButton by button.collectIsHoveredAsState()
    val focused by button.collectIsFocusedAsState()
    val visible = hovered || overButton || focused
    Box(Modifier.hoverable(cover), contentAlignment = Alignment.Center) {
        content()
        if (visible) {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.38f), shape))
            if (liked) {
                Glyph(OctoIcons.Liked, Modifier.align(Alignment.TopStart).padding(9.dp)
                    .semantics { contentDescription = "Liked" }, size = IconSize.Table, tint = Color(0xFFFFC4E6))
            }
            if (rating != null && rating in 1..5) {
                Row(Modifier.align(Alignment.TopEnd).padding(9.dp)
                    .semantics { contentDescription = "Rated $rating out of 5" }) {
                    repeat(rating) { Glyph(OctoIcons.StarFilled, size = IconSize.Mark, tint = Color(0xFFFFE8B0)) }
                }
            }
        }
        Box(
            Modifier.size(if (small) 34.dp else 50.dp).clip(CircleShape)
                .hoverable(button)
                .clickable(interactionSource = button, indication = null, role = Role.Button, onClick = play)
                .semantics { contentDescription = "Play and open $title" },
            contentAlignment = Alignment.Center,
        ) {
            if (visible) {
                Box(Modifier.matchParentSize().background(if (overButton || focused) Color(0xFFFFC4E6) else Color.White))
                Glyph(OctoIcons.Play, size = if (small) 17.dp else 24.dp, tint = Color.Black, exact = true)
            }
        }
    }
}
