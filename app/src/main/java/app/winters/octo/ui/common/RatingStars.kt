package app.winters.octo.ui.common

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.winters.octo.design.GlowIcon
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons

/**
 * Interactive 5-star rating bar supporting tap (with tap-again-to-clear) and
 * horizontal drag, with subtle 4-star glow and full 5-star glow.
 */
@Composable
fun RatingStars(
    itemId: String,
    rating: Int,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
    starSize: Dp = 15.dp,
    inactiveAlpha: Float = 0.45f,
    tint: Color = OctoColors.TextPrimary,
    fiveStarTint: Color = tint,
) {
    val haptics = LocalHapticFeedback.current
    val quietInk = tint.copy(alpha = inactiveAlpha)
    var dragRating by remember(itemId) { mutableStateOf<Int?>(null) }
    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    val shownRating = dragRating ?: rating

    fun starsAt(x: Float, allowZero: Boolean): Int {
        if (rowWidthPx <= 0f) return 0
        if (allowZero && x <= 0f) return 0
        return (((x / rowWidthPx) * 5f).toInt() + 1).coerceIn(1, 5)
    }

    val label = when (shownRating) {
        0 -> "Rate"
        1 -> "Rated 1 star"
        else -> "Rated $shownRating stars"
    }

    Row(
        modifier = modifier
            .height(40.dp)
            .onSizeChanged { rowWidthPx = it.width.toFloat() }
            .semantics { contentDescription = label }
            .pointerInput(itemId, rating) {
                detectTapGestures { offset ->
                    val tapped = starsAt(offset.x, allowZero = false)
                    val next = if (tapped == rating) 0 else tapped
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onRate(next)
                }
            }
            .pointerInput(itemId) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val next = starsAt(offset.x, allowZero = true)
                        dragRating = next
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val next = starsAt(change.position.x, allowZero = true)
                        if (next != dragRating) {
                            dragRating = next
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                    },
                    onDragEnd = {
                        dragRating?.let(onRate)
                        dragRating = null
                    },
                    onDragCancel = {
                        dragRating = null
                    },
                )
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (i in 1..5) {
            val filled = i <= shownRating
            GlowIcon(
                painter = painterResource(if (filled) OctoIcons.StarFilled else OctoIcons.Star),
                tint = if (filled) (if (shownRating == 5) fiveStarTint else tint) else quietInk,
                lit = shownRating >= 4,
                glowStrength = if (shownRating == 5) 1f else 0.45f,
                modifier = Modifier.size(starSize),
            )
        }
    }
}
