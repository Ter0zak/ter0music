package app.winters.octo.desktop.ter0

import androidx.compose.runtime.mutableStateMapOf
import app.winters.octo.subsonic.Song

// Play counts that move as songs are heard here. Octo sends each counted
// play to the server (so Navidrome and other apps see it) but keeps showing
// the count the song had when its page was read. Each counted play raises
// the song's count here; what shows is the larger of this and the server's,
// so a page read again from the server never counts a play twice.
object PlayCounts {
    private val counts = mutableStateMapOf<String, Long>()

    // The count to show for `song`.
    fun of(song: Song): Long? {
        val local = counts[song.id] ?: return song.playCount
        return maxOf(local, song.playCount ?: 0)
    }

    // `song` was heard long enough to count, and goes to the server.
    fun heard(song: Song) {
        counts[song.id] = maxOf(counts[song.id] ?: 0, song.playCount ?: 0) + 1
    }

    internal fun forget() = counts.clear()
}
