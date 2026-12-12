package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.winters.octo.design.GlazeCapsule
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.SongColumn
import app.winters.octo.desktop.library.filteredCount
import app.winters.octo.desktop.library.rememberFiltered
import app.winters.octo.desktop.nav.SettingsKey
import app.winters.octo.desktop.nav.Visit
import app.winters.octo.desktop.offline.KeptFile
import app.winters.octo.desktop.pages.NothingHere
import app.winters.octo.desktop.pages.PlayAndShuffle
import app.winters.octo.desktop.pages.WithLibrary
import app.winters.octo.desktop.ui.FilterBar
import app.winters.octo.desktop.ui.NoMatches
import app.winters.octo.desktop.ui.PageHeader
import app.winters.octo.desktop.ui.PageLoadingLine
import app.winters.octo.desktop.ui.SongTable
import app.winters.octo.desktop.ui.rememberListState
import app.winters.octo.desktop.ui.rememberShownFields
import app.winters.octo.query.LibraryQuery
import app.winters.octo.subsonic.Song

// The Downloaded page (sidebar › Your music): everything kept on this
// computer for the server in use, which plays without a connection (on the
// laptop away from home). Keeping is Octo's own: right-click a song, album
// or playlist › Download, or Settings › Streaming and downloads.

// The kept songs, as the library has them, else as the kept file names them.
fun downloadedSongs(files: List<KeptFile>, server: String?, library: Map<String, Song>): List<Song> =
    files.filter { server == null || it.server == server }.map { kept ->
        library[kept.id] ?: Song(kept.id, kept.title.ifBlank { kept.id }, artist = kept.artist.ifBlank { null }, album = kept.album.ifBlank { null })
    }.sortedWith(compareBy({ it.artist.orEmpty().lowercase() }, { it.album.orEmpty().lowercase() }, { it.discNumber ?: 0 }, { it.track ?: 0 }))

// "1.2 GB", "340 MB".
fun sizeText(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    else -> "${bytes / (1L shl 20)} MB"
}

@Composable
fun DownloadedPage(app: AppState, visit: Visit) {
    val list = rememberListState(app.navigator, visit)
    val query = app.navigator.filterOf(visit)
    val filter: (LibraryQuery) -> Unit = { app.navigator.keepFilter(visit, it) }
    val fields = rememberShownFields(app)
    val files = app.offline.files
    val server = app.connection?.server?.id
    WithLibrary(app) { index ->
        val byId = remember(index) { index.songs.associateBy { it.id } }
        val songs = remember(files, server, byId) { downloadedSongs(files, server, byId) }
        val bytes = remember(files, server) { files.filter { server == null || it.server == server }.sumOf { it.size } }
        val filtered = rememberFiltered(songs, query, fields) ?: return@WithLibrary PageLoadingLine()
        SongTable(
            app,
            filtered.songs,
            listOf(SongColumn.Number, SongColumn.Title, SongColumn.Artist, SongColumn.Album, SongColumn.Length),
            list,
            id = "downloaded",
            empty = {
                if (query.filters && songs.isNotEmpty()) NoMatches { filter(query.cleared()) } else Column(verticalArrangement = Arrangement.spacedBy(Space.M)) {
                    NothingHere("Nothing downloaded yet", "Right-click a song, album or playlist › Download, and it plays here without a connection.")
                    GlazeCapsule(OctoIcons.Download, "Downloads settings", { app.openSettings(SettingsKey.Offline) })
                }
            },
        ) {
            item(key = "title") {
                PageHeader(
                    "Downloaded",
                    detail = if (query.filters) filteredCount(filtered.songs.size, songs.size, true) else "${songs.size} songs · ${sizeText(bytes)} on this computer. They play without a connection.",
                    filters = if (songs.isEmpty()) null else ({ FilterBar(app, query, filter, songs, oneLine = true) }),
                    actions = if (songs.isEmpty()) null else ({
                        PlayAndShuffle({ app.play(filtered.songs, source = "Downloaded") }, { app.play(filtered.songs, shuffle = true, source = "Downloaded") }, enabled = filtered.songs.isNotEmpty())
                    }),
                )
            }
        }
    }
}
