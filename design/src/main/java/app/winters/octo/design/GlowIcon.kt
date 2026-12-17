package app.winters.octo.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp

// An icon that can light up with the same soft glow the progress line has:
// a wide faint halo and a tighter bright one behind the sharp icon. The
// glow fades in and out as `lit` changes. (Phones before Android 12 cannot
// blur, so there the icon simply shows without a glow.) `accent` plays the
// icon's gesture, glow and all, when its action happens.
@Composable
fun GlowIcon(
    painter: Painter,
    tint: Color,
    lit: Boolean,
    modifier: Modifier = Modifier,
    accent: IconAccentState? = null,
    glowStrength: Float = 1f,
) {
    val glow by animateFloatAsState(
        if (lit) glowStrength else 0f,
        octoTween(motionScale(), OctoDuration.Neutral),
        label = "icon glow",
    )
    val filter = ColorFilter.tint(tint)
    Box(modifier.iconAccent(accent)) {
        if (glow > 0f) {
            val outerBlur = (10f * (0.6f + 0.4f * glow)).dp
            val innerBlur = (3f * (0.6f + 0.4f * glow)).dp
            Image(
                painter,
                contentDescription = null,
                colorFilter = filter,
                modifier = Modifier.matchParentSize().blur(outerBlur, BlurredEdgeTreatment.Unbounded).alpha(0.6f * glow),
            )
            Image(
                painter,
                contentDescription = null,
                colorFilter = filter,
                modifier = Modifier.matchParentSize().blur(innerBlur, BlurredEdgeTreatment.Unbounded).alpha(0.7f * glow),
            )
        }
        Image(painter, contentDescription = null, colorFilter = filter, modifier = Modifier.matchParentSize())
    }
}
