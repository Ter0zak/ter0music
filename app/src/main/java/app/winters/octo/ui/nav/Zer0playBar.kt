package app.winters.octo.ui.nav

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoType
import app.winters.octo.playback.NowPlaying
import app.winters.octo.ui.common.Artwork
import kotlin.math.abs

internal val libraryTabs = listOf(
    Triple(0, "Home", OctoIcons.Home),
    Triple(8, "Mixes", OctoIcons.AudioMuse),
    Triple(7, "Playlists", OctoIcons.Playlists),
    Triple(2, "Library", OctoIcons.Library),
)

@Composable
internal fun Zer0playBar(selected: Int, now: NowPlaying, actions: BarActions) {
    Column(Modifier.fillMaxWidth().background(OctoColors.Background).navigationBarsPadding()) {
        if (now.trackId != null) {
            val haptics = LocalHapticFeedback.current
            val density = LocalDensity.current
            val thresholdPx = with(density) { 56.dp.toPx() }
            val maxDragPx = with(density) { 72.dp.toPx() }
            val currentActions by rememberUpdatedState(actions)
            var dragOffset by remember { mutableFloatStateOf(0f) }
            var dragging by remember { mutableStateOf(false) }
            var armed by remember { mutableStateOf(false) }
            val shownOffset by animateFloatAsState(if (dragging) dragOffset else 0f, label = "mini-player swipe")
            Row(
                Modifier.fillMaxWidth().height(62.dp).background(OctoColors.Background)
                    .border(width = 1.dp, color = OctoColors.TextPrimary.copy(alpha = 0.08f))
                    .clipToBounds()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragging = true
                                dragOffset = 0f
                                armed = false
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val nextOffset = (dragOffset + dragAmount).coerceIn(-maxDragPx, maxDragPx)
                                dragOffset = nextOffset
                                val past = abs(nextOffset) >= thresholdPx
                                if (past != armed) {
                                    armed = past
                                    if (past) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                }
                            },
                            onDragEnd = {
                                when {
                                    dragOffset <= -thresholdPx -> currentActions.onNext()
                                    dragOffset >= thresholdPx -> currentActions.onPrevious()
                                }
                                dragging = false
                                dragOffset = 0f
                                armed = false
                            },
                            onDragCancel = {
                                dragging = false
                                dragOffset = 0f
                                armed = false
                            },
                        )
                    }
                    .clickable(role = Role.Button, onClickLabel = "Open Now Playing", onClick = actions.onOpenPlayer)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.weight(1f).graphicsLayer { translationX = shownOffset },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Artwork(now.artwork, 42.dp, shape = RoundedCornerShape(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(now.title.orEmpty(), color = OctoColors.TextPrimary, style = OctoType.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(now.artist.orEmpty(), color = OctoColors.TextSecondary, style = OctoType.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(onClick = actions.onPlayPause) {
                    Icon(painterResource(if (now.isPlaying) OctoIcons.Pause else OctoIcons.Play), if (now.isPlaying) "Pause" else "Play", tint = OctoColors.TextPrimary)
                }
                IconButton(onClick = actions.onNext) {
                    Icon(painterResource(OctoIcons.Next), "Next", tint = OctoColors.TextPrimary)
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            for ((index, label, icon) in libraryTabs) {
                val active = selected == index
                val ink = if (active) OctoColors.Accent else OctoColors.TextSecondary
                Column(
                    Modifier.weight(1f).fillMaxHeight().selectable(active, role = Role.Tab) { actions.onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Icon(painterResource(icon), null, Modifier.size(21.dp), tint = ink)
                    Text(label, style = OctoType.caption, color = ink, maxLines = 1)
                }
            }
        }
    }
}
