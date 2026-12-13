package app.winters.octo.desktop.ter0

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.winters.octo.design.scrollbar
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.home.pinnedFirst
import app.winters.octo.desktop.home.yourPlaylists
import app.winters.octo.desktop.nav.Visit
import app.winters.octo.desktop.pages.PlaylistCard
import app.winters.octo.desktop.pages.header
import app.winters.octo.desktop.ui.LocalBottomRoom
import app.winters.octo.desktop.ui.PageTitle
import app.winters.octo.desktop.ui.ShelfCardWidth
import app.winters.octo.desktop.ui.pagePadding
import app.winters.octo.desktop.ui.rememberGridState
import app.winters.octo.subsonic.Playlist

@Composable
internal fun homePlaylists(app: AppState): List<Playlist> {
    val settings by app.settings.state.collectAsState()
    val pinned = settings.frame.pinnedPlaylists
    val listener = app.connection?.client?.username.orEmpty()
    val isOcto = app.connection?.isOcto == true
    return remember(app.playlists, pinned, listener, isOcto) {
        pinnedFirst(yourPlaylists(app.playlists, listener, isOcto), pinned)
    }
}

@Composable
internal fun YourPlaylistsPage(app: AppState, visit: Visit) {
    val grid = rememberGridState(app.navigator, visit)
    val playlists = homePlaylists(app)
    LazyVerticalGrid(
        GridCells.Adaptive(ShelfCardWidth), Modifier.scrollbar(grid, LocalBottomRoom.current),
        state = grid, contentPadding = pagePadding(LocalBottomRoom.current),
    ) {
        header { PageTitle("Your playlists", detail = if (playlists.size == 1) "1 playlist" else "${playlists.size} playlists") }
        items(playlists, key = { it.id }) { PlaylistCard(app, it) }
    }
}
