package app.winters.octo.player

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.winters.octo.design.ArtworkShape
import app.winters.octo.design.GlowIcon
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoType
import app.winters.octo.playback.NowPlaying
import app.winters.octo.ui.common.Artwork
import app.winters.octo.ui.common.asClock
import app.winters.octo.ui.common.isOutsideLibrary
import app.winters.octo.ui.nav.RingStepMs
import kotlin.math.abs
import kotlinx.coroutines.launch

// How tall the small player under the lyrics is, and the room kept below it.
val LyricsBarHeight = 74.dp
val LyricsBarGap = 0.dp

private val ArtSize = 38.dp

/**
 * Edge-to-edge bottom dock in lyrics mode over a smooth vertical gradient scrim,
 * with a slim scrubbable progress bar across the top, rounded-square artwork,
 * swipe-to-skip on the track row, and Play/Pause + Mic + More buttons.
 */
@Composable
fun LyricsBar(
    now: NowPlaying,
    model: PlayerViewModel,
    onChooseLyrics: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = LocalContentColor.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val position = rememberPositionMs(now, model::positionMs, everyMs = RingStepMs)
    val duration by rememberUpdatedState(now.durationMs)
    var scrub by remember { mutableStateOf<Float?>(null) }
    var menuAnchor by remember { mutableStateOf<IntRect?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val lyrics by model.lyrics.collectAsStateWithLifecycle()

    val swipeThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val maxDragPx = with(LocalDensity.current) { 80.dp.toPx() }
    val dragOffset = remember { Animatable(0f) }
    var crossedThreshold by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.58f),
                    ),
                ),
            )
            .padding(bottom = 6.dp),
    ) {
        // Slim scrubbable horizontal progress bar across the top of the dock.
        val progress = (scrub ?: now.fractionAt(position.longValue)).coerceIn(0f, 1f)
        val scrubbing = scrub != null
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .padding(horizontal = 16.dp)
                .pointerInput(Unit) {
                    fun at(x: Float) = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    detectTapGestures { offset ->
                        if (duration > 0) {
                            val target = (at(offset.x) * duration).toLong()
                            position.longValue = target
                            model.seekTo(target)
                        }
                    }
                }
                .pointerInput(Unit) {
                    fun at(x: Float) = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (duration > 0) scrub = at(offset.x)
                        },
                        onDragEnd = {
                            val landed = scrub
                            if (landed != null && duration > 0) {
                                val target = (landed * duration).toLong()
                                position.longValue = target
                                model.seekTo(target)
                            }
                            scrub = null
                        },
                        onDragCancel = { scrub = null },
                        onHorizontalDrag = { change, _ ->
                            if (duration > 0) {
                                scrub = at(change.position.x)
                                change.consume()
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            val accent = OctoColors.Accent
            Canvas(Modifier.fillMaxWidth().height(if (scrubbing) 4.dp else 3.dp)) {
                val radius = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    cornerRadius = radius,
                )
                if (progress > 0f) {
                    drawRoundRect(
                        color = accent,
                        size = Size(size.width * progress, size.height),
                        cornerRadius = radius,
                    )
                }
                if (scrubbing) {
                    drawCircle(
                        color = accent,
                        radius = 6.dp.toPx(),
                        center = Offset(size.width * progress, size.height / 2f),
                    )
                }
            }
        }

        val song = listOfNotNull(now.title?.takeIf(String::isNotBlank), now.artist?.takeIf(String::isNotBlank)).joinToString(", ")
        val played = playedWords((position.longValue / 1000).toInt(), (now.durationMs / 1000).toInt(), live = now.live != null)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { translationX = dragOffset.value }
                    .pointerInput(now.trackId) {
                        detectHorizontalDragGestures(
                            onDragStart = { crossedThreshold = false },
                            onDragEnd = {
                                val offset = dragOffset.value
                                when {
                                    offset <= -swipeThresholdPx -> model.next()
                                    offset >= swipeThresholdPx -> model.previous()
                                }
                                scope.launch { dragOffset.animateTo(0f, spring()) }
                            },
                            onDragCancel = {
                                scope.launch { dragOffset.animateTo(0f, spring()) }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (dragOffset.value + dragAmount).coerceIn(-maxDragPx, maxDragPx)
                                val crossed = abs(next) >= swipeThresholdPx
                                if (crossed && !crossedThreshold) {
                                    crossedThreshold = true
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (!crossed) {
                                    crossedThreshold = false
                                }
                                scope.launch { dragOffset.snapTo(next) }
                            },
                        )
                    }
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Leave lyrics",
                        onClick = model::toggleLyrics,
                    )
                    .closesPlayer(onClose),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.clearAndSetSemantics {
                        if (song.isNotEmpty()) contentDescription = song
                        if (played.isNotEmpty()) stateDescription = played
                    },
                ) {
                    Artwork(now.artwork, ArtSize, shape = ArtworkShape, outside = isOutsideLibrary(now.trackId))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(now.title.orEmpty(), style = OctoType.label, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        now.artist.orEmpty(),
                        style = OctoType.caption.copy(fontSize = 11.sp),
                        color = ink.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            BarButton(if (now.isPlaying) OctoIcons.Pause else OctoIcons.Play, if (now.isPlaying) "Pause" else "Play", 26.dp, model::togglePlayPause)
            Box(
                Modifier
                    .size(40.dp)
                    .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = model::toggleLyrics)
                    .semantics {
                        contentDescription = "Lyrics"
                        stateDescription = "Showing"
                    },
                contentAlignment = Alignment.Center,
            ) {
                GlowIcon(painterResource(OctoIcons.Lyrics), tint = ink, lit = true, modifier = Modifier.size(22.dp))
            }
            Box(
                Modifier
                    .size(40.dp)
                    .onGloballyPositioned { menuAnchor = it.boundsInWindow().roundToIntRect() }
                    .clickable(interactionSource = null, indication = null, role = Role.Button) { menuOpen = true }
                    .semantics { contentDescription = "Lyrics menu" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(OctoIcons.More), contentDescription = null, tint = ink.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
            }
        }
    }

    LyricsMenu(
        visible = menuOpen,
        anchor = menuAnchor,
        state = lyrics,
        trackId = now.trackId,
        onDismiss = { menuOpen = false },
        onChooseOther = onChooseLyrics,
    )
}

// Play or pause: a plain icon that answers a tap.
@Composable
private fun BarButton(@DrawableRes icon: Int, description: String, iconSize: Dp, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = LocalContentColor.current, modifier = Modifier.size(iconSize))
    }
}

// How much of the song has played, as a screen reader says it: "1:05 of
// 3:20 played". Nothing for a station or a song of no known length.
internal fun playedWords(playedSeconds: Int, lengthSeconds: Int, live: Boolean): String =
    if (live || lengthSeconds <= 0) "" else "${playedSeconds.coerceIn(0, lengthSeconds).asClock()} of ${lengthSeconds.asClock()} played"
