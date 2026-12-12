package app.winters.octo.desktop.ter0

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.winters.octo.desktop.AppState
import app.winters.octo.subsonic.playlistsWithOwnPicture

// Playlists with a cover of their own on the server (uploaded in Navidrome,
// 0.61 and later) show it; the rest keep Octo's designed cover. Navidrome's
// own API says which is which (playlistsWithOwnPicture); the Subsonic one
// doesn't. With covers set to Mosaic in Settings, every playlist shows the
// server's picture, as in Octo.
object OwnCovers {
    var ids by mutableStateOf<Set<String>>(emptySet())
        private set

    fun has(id: String): Boolean = id in ids

    // Bumped to read the list again now (after a picture is changed here).
    private var asked by mutableStateOf(0)

    fun readAgain() {
        asked++
    }

    // Read again whenever a playlist's picture or the list changes, so a
    // cover uploaded in Navidrome shows once the app hears of it.
    @Composable
    fun Follow(app: AppState) {
        if (!Brand.OWN_PLAYLIST_COVERS) return
        val client = app.connection?.client ?: return
        val key = app.playlists.map { Triple(it.id, it.coverArt, it.changed) }
        LaunchedEffect(client, key, asked) {
            client.playlistsWithOwnPicture()?.let { ids = it }
        }
    }
}
