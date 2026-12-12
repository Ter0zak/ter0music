package app.winters.octo.desktop.ter0

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import app.winters.octo.design.Corner

// Artists' pictures: rounded squares in ter0music, or circles as Octo
// draws them, with a switch in Settings > Appearance > Covers. Octo's tests
// keep the circles.
const val ROUND_ARTISTS = "Round artist pictures"

object ArtistShapes {
    val round: Boolean get() = !Brand.SQUARE_ARTISTS || Ter0Settings.roundArtists

    // On cards in a grid.
    val card: Shape get() = if (round) CircleShape else RoundedCornerShape(12.dp)

    // At the top of an artist's page.
    val header: Shape get() = if (round) CircleShape else RoundedCornerShape(16.dp)

    // Small, as in search results.
    val small: Shape get() = if (round) CircleShape else Corner.ArtSShape
}
