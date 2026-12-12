package app.winters.octo.desktop.ter0

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import app.winters.octo.design.OctoColors
import app.winters.octo.desktop.player.PlayerState
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.Paint as SkPaint

// The moment a song counts as a play (and Navidrome scrobbles it), the
// progress bar's played part turns to the accent, with one soft glow that
// settles to a faint one for the rest of the song. Half the song or four
// minutes, whichever comes first, as Last.fm counts.

// Whether the song playing has counted this time round (a song on repeat
// counts each round).
@Composable
fun rememberCounted(state: PlayerState): Boolean {
    val entry = state.current ?: return false
    val start = PlayCounts.serialAtStart(entry.key, state.rounds)
    return PlayCounts.lastHeardId == entry.song.id && PlayCounts.serial > start
}

// The played part's colour: `before` until the song counts, then the accent.
@Composable
fun scrobbleInk(counted: Boolean, before: Color = OctoColors.TextPrimary): Color {
    val ink by animateColorAsState(if (counted) OctoColors.Accent else before, tween(900, easing = FastOutSlowInEasing), label = "scrobble ink")
    return ink
}

// The glow under the played part: a pulse when the song counts, then a faint
// one. `fraction`: how much of the song has played.
fun Modifier.scrobbleGlow(counted: Boolean, fraction: () -> Float): Modifier = composed {
    val glow = remember { Animatable(if (counted) RestingGlow else 0f) }
    LaunchedEffect(counted) {
        if (!counted) {
            glow.snapTo(0f)
        } else if (glow.value < RestingGlow) {
            glow.animateTo(PeakGlow, tween(450, easing = LinearOutSlowInEasing))
            glow.animateTo(RestingGlow, tween(1600, easing = FastOutSlowInEasing))
        }
    }
    val accent = OctoColors.Accent
    drawBehind {
        val alpha = glow.value
        if (alpha <= 0f) return@drawBehind
        val end = size.width * fraction().coerceIn(0f, 1f)
        if (end <= 0f) return@drawBehind
        val y = size.height / 2f
        drawIntoCanvas { canvas ->
            val paint = SkPaint().apply {
                color = accent.copy(alpha = alpha).toArgb()
                strokeWidth = 6.dp.toPx()
                strokeCap = PaintStrokeCap.ROUND
                maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, 5.dp.toPx())
            }
            canvas.nativeCanvas.drawLine(0f, y, end, y, paint)
            paint.close()
        }
    }
}

private const val PeakGlow = 0.9f
private const val RestingGlow = 0.3f
