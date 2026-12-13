package app.winters.octo.desktop.ter0

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import app.winters.octo.design.Glyph
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.TextAction
import app.winters.octo.design.scrollbar
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.home.octoLists
import app.winters.octo.desktop.home.pinnedFirst
import app.winters.octo.desktop.home.yourPlaylists
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.nav.Visit
import app.winters.octo.desktop.pages.PlaylistCard
import app.winters.octo.desktop.pages.header
import app.winters.octo.desktop.playlists.SidebarPlaylistRow
import app.winters.octo.desktop.playlists.sidebarPlaylistRows
import app.winters.octo.desktop.ui.FolderMenu
import app.winters.octo.desktop.ui.LiveListPicture
import app.winters.octo.desktop.ui.LiveMark
import app.winters.octo.desktop.ui.LocalBottomRoom
import app.winters.octo.desktop.ui.LocalPointer
import app.winters.octo.desktop.ui.MediaCard
import app.winters.octo.desktop.ui.PageTitle
import app.winters.octo.desktop.ui.ShelfCardWidth
import app.winters.octo.desktop.ui.pagePadding
import app.winters.octo.desktop.ui.rememberGridState
import app.winters.octo.livelists.LiveList
import app.winters.octo.subsonic.Playlist

internal fun playlistRows(app: AppState, mine: List<Playlist>, pins: List<String>, open: Set<String>, rail: Boolean): List<SidebarPlaylistRow> {
    val tree = app.folderTree.takeIf { app.playlistFoldersOffered }
    if (tree == null || !LocalFolders.serves(app)) return sidebarPlaylistRows(mine, pins, tree, open, rail)
    val save = LocalFolders.saved
    return localFolderRows(mine, pins, tree, open, rail, save.pinnedFolders, save.pinOrder)
}

// Place live lists after the last top-level pin, including its expanded contents.
internal fun liveListIndex(app: AppState, rows: List<SidebarPlaylistRow>): Int {
    if (!Brand.PLAYLIST_GRID) return 0
    val folders = if (LocalFolders.serves(app)) LocalFolders.saved.pinnedFolders else emptyList()
    return rows.indexOfFirst { row ->
        when (row) {
            is SidebarPlaylistRow.Item -> row.depth == 0 && !row.first
            is SidebarPlaylistRow.Folder -> row.depth == 1 && row.folder.id !in folders
        }
    }.let { if (it == -1) rows.size else it }
}

internal sealed class PlaylistTile(val key: String) {
    data object Favorites : PlaylistTile("favorites")
    class Live(val list: LiveList) : PlaylistTile("ll:${list.id}")
    class Entry(val row: SidebarPlaylistRow) : PlaylistTile(row.key)
}

// Open only the path to the requested level. Sidebar expansion stays independent.
@Composable
internal fun homePlaylists(app: AppState, parent: String? = null): List<PlaylistTile> {
    val settings by app.settings.state.collectAsState()
    val pins = settings.frame.pinnedPlaylists
    val listener = app.connection?.client?.username.orEmpty()
    val isOcto = app.connection?.isOcto == true
    if (!Brand.PLAYLIST_GRID) return pinnedFirst(yourPlaylists(app.playlists, listener, isOcto), pins).map {
        PlaylistTile.Entry(SidebarPlaylistRow.Item(it, 0, it.id in pins))
    }
    val live by app.liveLists.lists.collectAsState()
    val other = octoLists(app.playlists, listener, isOcto).flatMap { it.second }.toSet()
    val mine = sortPlaylists(app.playlists.filterNot { it.octoUpkeep || it in other }, Ter0Settings.playlistSort, Ter0Settings.playlistOrder)
    val path = parent?.let { app.folderTree.path(it) }.orEmpty().map { it.id }.toSet()
    return buildList {
        val rows = playlistRows(app, mine, pins, path, false)
        if (parent == null) add(PlaylistTile.Favorites)
        rows.forEach { row ->
            val depth = when (row) {
                is SidebarPlaylistRow.Item -> row.depth
                is SidebarPlaylistRow.Folder -> row.depth - 1
            }
            if (depth == path.size) add(PlaylistTile.Entry(row))
        }
        if (parent == null) {
            val lists = live.filterNot { isNavidromeCopy(app, it) }.map { PlaylistTile.Live(it) }
            addAll(1 + liveListIndex(app, rows), lists)
        }
    }
}

@Composable
internal fun BrowserCard(app: AppState, tile: PlaylistTile) {
    when (tile) {
        PlaylistTile.Favorites -> MediaCard(
            FAVOURITES_NAME, "Your likes", null, { app.navigator.go(Page.Favourites) },
            picture = { m, shape -> FavouritesCover(m, shape) },
            onPlayCover = { app.openPlaying(Page.Favourites, FAVOURITES_NAME) },
        )
        is PlaylistTile.Live -> MediaCard(
            tile.list.name, "Live list", null, { app.navigator.go(Page.LiveList(tile.list.id)) },
            picture = { m, shape -> LiveListPicture(app, tile.list, m, shape) { BoxWithConstraints(m) { LiveMark(maxWidth) } } },
        )
        is PlaylistTile.Entry -> when (val row = tile.row) {
            is SidebarPlaylistRow.Item -> PlaylistCard(app, row.playlist)
            is SidebarPlaylistRow.Folder -> {
                val pointer = LocalPointer.current
                val count = row.playlists + row.folders
                val pinned = LocalFolders.serves(app) && row.folder.id in LocalFolders.saved.pinnedFolders
                val info = if (count == 1) "1 item" else "$count items"
                MediaCard(
                    row.folder.name, if (pinned) "Pinned · $info" else "Folder · $info", null,
                    { app.navigator.go(Page.PlaylistFolder(row.folder.id)) },
                    onMenu = { app.popups.showAt(pointer.point) { close -> FolderMenu(app, row.folder.id, close) } },
                    picture = { m, shape ->
                        BoxWithConstraints(m.clip(shape).background(OctoColors.SurfaceRaised), contentAlignment = Alignment.Center) {
                            Glyph(OctoIcons.PlaylistFolder, size = maxWidth * 0.46f, tint = OctoColors.Accent, exact = true)
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun YourPlaylistsPage(app: AppState, visit: Visit) {
    val grid = rememberGridState(app.navigator, visit)
    val folder = (visit.page as? Page.PlaylistFolder)?.let { app.folderTree.folder(it.id) }
    val tiles = homePlaylists(app, folder?.id)
    val playlists = tiles.count { it !is PlaylistTile.Entry || it.row is SidebarPlaylistRow.Item }
    val folders = tiles.size - playlists
    val counts = listOfNotNull(
        if (playlists == 1) "1 playlist" else "$playlists playlists",
        if (folders == 0) null else if (folders == 1) "1 folder" else "$folders folders",
    ).joinToString(" · ")
    LazyVerticalGrid(
        GridCells.Adaptive(ShelfCardWidth), Modifier.scrollbar(grid, LocalBottomRoom.current),
        state = grid, contentPadding = pagePadding(LocalBottomRoom.current),
    ) {
        header {
            PageTitle(folder?.name ?: "Your playlists", detail = counts) {
                if (folder != null) TextAction("All playlists", { app.navigator.go(Page.YourPlaylists) })
            }
        }
        items(tiles, key = { it.key }) { tile ->
            val row = (tile as? PlaylistTile.Entry)?.row
            val pinned = LocalFolders.serves(app) && when (row) {
                is SidebarPlaylistRow.Item -> row.first
                is SidebarPlaylistRow.Folder -> row.folder.id in LocalFolders.saved.pinnedFolders
                null -> false
            }
            if (pinned && row != null) PinnedCard(app, row) { BrowserCard(app, tile) }
            else BrowserCard(app, tile)
        }
    }
}
