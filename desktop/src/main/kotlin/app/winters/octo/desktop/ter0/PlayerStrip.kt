package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.height
import app.winters.octo.design.Txt
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.Corner
import app.winters.octo.design.Focus
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.LineSlider
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoTooltip
import app.winters.octo.design.Space
import app.winters.octo.design.chromeFilm
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.SidePanel
import app.winters.octo.desktop.clearUpcoming
import app.winters.octo.desktop.removePlayed
import app.winters.octo.desktop.setAutoplay
import app.winters.octo.desktop.library.Cover
import app.winters.octo.desktop.ui.DropLit
import app.winters.octo.desktop.ui.LiveCover
import app.winters.octo.desktop.ui.LiveLine
import app.winters.octo.desktop.ui.LiveSongZone
import app.winters.octo.desktop.ui.LiveTransport
import app.winters.octo.desktop.ui.MoreButton
import app.winters.octo.desktop.ui.PlayTarget
import app.winters.octo.desktop.ui.ProgressLine
import app.winters.octo.desktop.ui.SongZone
import app.winters.octo.desktop.ui.Transport
import app.winters.octo.desktop.ui.VolumeButton
import app.winters.octo.desktop.ui.dropTarget
import app.winters.octo.desktop.ui.isDropOver
import app.winters.octo.desktop.player.PlayerState
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

// The strip's height: the cover and three lines (title, artist, album).
val StripHeight: Dp = 88.dp
private val StripCover = 64.dp
// The middle (the transport over the progress line): this share of the
// strip, within these bounds, so it stays centred whatever the song.
private const val MiddleShare = 0.40f
private val MiddleMin = 340.dp
private val MiddleMax = 680.dp
private val VolumeLength = 104.dp
// Narrower than this, the panel buttons go into More and the volume
// becomes Octo's button.
private val StripCompact = 1000.dp
private const val StripDrop = "player"

// How long a queue edit's notice (with Undo) stays.
const val QUEUE_NOTICE_MS = 4_000L

// The player as Sonor's strip along the window's foot: the cover and the
// song (title, artist, album, heart) on the left; shuffle, back, play,
// next and repeat over the progress line in the middle; the quality, the
// panels (lyrics, queue, info), the volume line and More on the right.
// Songs dragged onto it go to the end of the queue.
@Composable
fun PlayerStrip(app: AppState, backdrop: HazeState?, modifier: Modifier = Modifier) {
    val state by app.player.state.collectAsState()
    val song = state.current?.song
    val live = state.live
    val over = isDropOver(StripDrop)
    BoxWithConstraints(modifier.chromeFilm(backdrop).dropTarget(StripDrop, "Add to the queue", layer = 1) { app.addToQueue(it) }) {
        val compact = maxWidth < StripCompact
        val middle = (maxWidth * MiddleShare).coerceIn(MiddleMin, MiddleMax)
        if (over) Box(Modifier.matchParentSize().background(DropLit))
        Row(Modifier.fillMaxSize().padding(horizontal = Space.L), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.M)) {
                OctoTooltip(if (song != null) "Open the player" else "") {
                    val thumb = Modifier
                        .size(StripCover)
                        .clickable(enabled = song != null, role = Role.Button) { app.fullPlayer = true }
                        .semantics { contentDescription = "Open the player" }
                    if (live != null) {
                        LiveCover(app, live, thumb, Corner.ArtMShape, small = true)
                    } else {
                        Cover(song?.coverArt, thumb, shape = Corner.ArtMShape, placeholder = OctoIcons.Songs, retry = true)
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (live != null && song != null) LiveSongZone(app, song, live) else SongZone(app, song, stacked = true)
                }
            }
            Column(Modifier.width(middle).padding(horizontal = Space.M), horizontalAlignment = Alignment.CenterHorizontally) {
                if (live != null) {
                    LiveTransport(app, state, live, playSize = PlayTarget, stepSize = ControlHeight.L, stepIcon = IconSize.Transport, tint = OctoColors.TextPrimary)
                    LiveLine(app, OctoColors.TextPrimary, OctoColors.TextMuted, Modifier.fillMaxWidth().heightIn(min = Focus.MinTarget))
                } else {
                    Transport(app, state)
                    ProgressLine(app, state)
                }
            }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xxs, Alignment.End)) {
                StripRight(app, state, compact)
            }
        }
    }
}

@Composable
private fun StripRight(app: AppState, state: PlayerState, compact: Boolean) {
    if (!compact && state.live == null && Brand.QUALITY_BADGE) QualityBadge(state)
    if (!compact) {
        // In the panel's order: Queue, Lyrics, Info.
        if (state.live == null || state.queue.size > 1) PanelButton(app, SidePanel.Queue, OctoIcons.Queue, if (state.live != null) "Stations" else "Queue")
        if (state.live == null) PanelButton(app, SidePanel.Lyrics, OctoIcons.Lyrics, "Lyrics")
        if (app.connection != null && state.live == null) PanelButton(app, SidePanel.Info, OctoIcons.Info, "Info")
    }
    if (compact) VolumeButton(app, state.volume) else VolumeLine(app, state.volume)
    MoreButton(app, state, compact)
}

@Composable
private fun PanelButton(app: AppState, panel: SidePanel, icon: androidx.compose.ui.graphics.vector.ImageVector, name: String) {
    IconAction(
        icon, name, { app.toggleSidePanel(panel) },
        size = ControlHeight.M,
        iconSize = IconSize.Toolbar,
        toggled = app.shownPanel == panel,
        filledWhenOn = true,
    )
}

@Composable
internal fun volumeColor(volume: Float): Color =
    if (Brand.PLAYER_STRIP) lerp(OctoColors.TextPrimary, OctoColors.Accent, volume.coerceIn(0f, 1f))
    else OctoColors.TextPrimary

// The speaker (a click mutes, and unmutes to where it was) and the volume
// line beside it, always there; the wheel over either turns it.
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun VolumeLine(app: AppState, volume: Float) {
    val before = remember { mutableFloatStateOf(0.8f) }
    val muted = volume <= 0.001f
    Row(
        Modifier.onPointerEvent(PointerEventType.Scroll) { event ->
            val dy = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
            if (dy != 0f) app.setVolume(app.player.state.value.volume - dy * 0.05f)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(
            if (muted) OctoIcons.VolumeDown else OctoIcons.VolumeUp,
            if (muted) "Unmute" else "Mute",
            {
                if (muted) {
                    app.setVolume(before.floatValue.takeIf { it > 0.01f } ?: 0.8f)
                } else {
                    before.floatValue = volume
                    app.setVolume(0f)
                }
            },
            size = ControlHeight.M,
            iconSize = IconSize.Toolbar,
            tooltip = if (muted) "Unmute" else "Mute (${(volume * 100).roundToInt()}%)",
        )
        LineSlider(
            fraction = { app.player.state.value.volume },
            onSeek = app::setVolume,
            modifier = Modifier.width(VolumeLength),
            live = true,
            color = volumeColor(volume),
            hoverLabel = { "${(it * 100).roundToInt()}%" },
            label = "Volume",
            reading = { "${(it * 100).roundToInt()}%" },
        )
    }
}

// The queue's everyday edits as buttons on its summary line: Autoplay (lit
// while on), clear the songs to come, and take out the songs played. The
// menu keeps them too, with Undo (Ctrl+Z).
@Composable
fun QueueButtons(app: AppState, state: PlayerState) {
    val settings by app.settings.state.collectAsState()
    val autoplay = settings.playback.autoplay
    IconAction(
        OctoIcons.Radio, if (autoplay) "Autoplay is on" else "Autoplay is off", { app.setAutoplay(!autoplay) },
        size = ControlHeight.M,
        iconSize = IconSize.Toolbar,
        tint = OctoColors.TextSecondary,
        toggled = autoplay,
        filledWhenOn = true,
        tooltip = if (autoplay) "Autoplay: similar songs when the queue ends (on)" else "Autoplay: similar songs when the queue ends (off)",
    )
    IconAction(
        OctoIcons.Delete, "Clear upcoming", { app.clearUpcoming() },
        size = ControlHeight.M,
        iconSize = IconSize.Toolbar,
        tint = OctoColors.TextSecondary,
        enabled = state.upcoming.isNotEmpty(),
        tooltip = "Clear upcoming (Ctrl+Z brings them back)",
    )
    IconAction(
        OctoIcons.History, "Remove played", { app.removePlayed() },
        size = ControlHeight.M,
        iconSize = IconSize.Toolbar,
        tint = OctoColors.TextSecondary,
        enabled = state.played.isNotEmpty(),
        tooltip = "Remove played (Ctrl+Z brings them back)",
    )
}

// The queue's header in two lines: how much is still to come, then the
// edits on the left and the way to the song playing and the menu on the
// right.
@Composable
fun QueueHeaderLines(summary: String, edits: @Composable () -> Unit, rest: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = Space.L + Space.Xs, end = Space.S, top = Space.S)) {
        Txt(summary, app.winters.octo.design.OctoType.caption, OctoColors.TextMuted, maxLines = 2)
        Spacer(Modifier.height(Space.S))
        Row(Modifier.fillMaxWidth().offset(x = -Space.S), verticalAlignment = Alignment.CenterVertically) {
            edits()
            Spacer(Modifier.weight(1f))
            rest()
        }
    }
}

