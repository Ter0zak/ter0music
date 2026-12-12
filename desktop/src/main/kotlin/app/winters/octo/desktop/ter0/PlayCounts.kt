package app.winters.octo.desktop.ter0

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import app.winters.octo.subsonic.Song

// Play counts that move as songs are heard here. Octo sends each counted
// play to the server (so Navidrome and other apps see it) but keeps showing
// the count the song had when its page was read. Each counted play raises
// the song's count here; what shows is the larger of this and the server's,
// so a page read again from the server never counts a play twice.
object PlayCounts {
    private val counts = mutableStateMapOf<String, Long>()

    // The last song counted, and a number that goes up with each counted
    // play, for the progress bar to light up once the song playing counts.
    var lastHeardId by mutableStateOf<String?>(null)
        private set
    var serial by mutableStateOf(0L)
        private set

    // The serial when the song playing (its queue key and round) began, kept
    // here rather than in the bar, so it outlives the bar being redrawn.
    private var started: Triple<Long, Int, Long>? = null

    fun serialAtStart(key: Long, round: Int): Long {
        val now = started
        if (now != null && now.first == key && now.second == round) return now.third
        // Read without subscribing: only `serial` changing later matters.
        val serialNow = Snapshot.withoutReadObservation { serial }
        started = Triple(key, round, serialNow)
        return serialNow
    }

    // The count to show for `song`.
    fun of(song: Song): Long? {
        val local = counts[song.id] ?: return song.playCount
        return maxOf(local, song.playCount ?: 0)
    }

    // `song` was heard long enough to count, and goes to the server.
    fun heard(song: Song) {
        counts[song.id] = maxOf(counts[song.id] ?: 0, song.playCount ?: 0) + 1
        lastHeardId = song.id
        serial++
    }

    internal fun forget() = counts.clear()
}
