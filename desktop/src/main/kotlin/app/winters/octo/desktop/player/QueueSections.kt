package app.winters.octo.desktop.player

import app.winters.octo.desktop.library.totalLengthText
import app.winters.octo.playback.QueueSource
import app.winters.octo.playback.queueSourceTitle
import app.winters.octo.playback.sourceRuns
import app.winters.octo.subsonic.Song
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// How many played songs the queue shows while Played is folded.
const val PLAYED_FOLDED = 3

enum class SectionKind { Played, NowPlaying, Coming }

// One part of the queue as the panel lists it: its heading and its songs.
// `hidden` counts played songs folded away; `source` is where a part of
// what is to come came from.
data class QueueSection(
    val kind: SectionKind,
    val title: String,
    val entries: List<QueueEntry>,
    val hidden: Int = 0,
    val source: QueueSource? = null,
)

// The queue in the panel's parts: Played (the last few unless opened), Now
// playing, then what is to come in runs by where it came from ("Next from
// you", "Next from OK Computer", or a plain "Up next"), in play order.
fun queueSections(state: PlayerState, playedOpen: Boolean = false): List<QueueSection> {
    val current = state.current ?: return emptyList()
    return buildList {
        if (state.played.isNotEmpty()) {
            val shown = if (playedOpen) state.played else state.played.takeLast(PLAYED_FOLDED)
            add(QueueSection(SectionKind.Played, "Played", shown, hidden = state.played.size - shown.size))
        }
        add(QueueSection(SectionKind.NowPlaying, "Now playing", listOf(current)))
        sourceRuns(state.upcoming) { it.source }.forEach { (source, entries) ->
            add(QueueSection(SectionKind.Coming, queueSourceTitle(source), entries, source = source))
        }
    }
}

// The queue's quiet line counts upcoming tracks and estimates listening time
// at the current speed. The total includes the balance of the current track
// when its length is known. An unknown upcoming duration prevents an estimate.
fun queueSummary(
    state: PlayerState,
    leftMs: Long,
    now: LocalDateTime,
    clock: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT),
): String? {
    val current = state.current ?: return null
    val coming = state.upcoming
    val count = when (coming.size) {
        0 -> "Nothing after this song"
        1 -> "1 track"
        else -> "${coming.size} tracks"
    }
    val upcomingMs = coming.sumOf { it.song.duration.coerceAtLeast(0) * 1000L }
    val speed = state.speed.takeIf { it.isFinite() && it > 0f } ?: 1f
    val known = state.durationMs > 0 || current.song.duration > 0
    if (upcomingMs <= 0L && !known) return count
    val currentMs = if (known) leftMs.coerceAtLeast(0) else 0L
    val remainingSeconds = ((upcomingMs + currentMs) / (speed * 1000.0)).toLong()
    val duration = totalLengthText(remainingSeconds.coerceAtMost(Int.MAX_VALUE - 30L).toInt())
    if (!known) return if (coming.isEmpty()) count else "$count · $duration queued"
    val end = now.plusSeconds(remainingSeconds).format(clock)
    return "$count · $duration left · Ends at $end"
}

// The songs of the queue to save as a playlist, in the order they play:
// what played, the song on now and what is to come, without the songs
// Autoplay added, as the phone saves it.
fun songsToSave(state: PlayerState): List<Song> =
    (state.played + listOfNotNull(state.current) + state.upcoming).filter { it.source != QueueSource.Autoplay }.map { it.song }
