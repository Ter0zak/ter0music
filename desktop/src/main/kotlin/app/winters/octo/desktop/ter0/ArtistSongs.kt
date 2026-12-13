package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.DesktopType
import app.winters.octo.design.FrameSize
import app.winters.octo.design.GlassField
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.design.TitleAndActions
import app.winters.octo.design.Txt
import app.winters.octo.design.WholeTxt
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.ui.rememberShownFields
import app.winters.octo.query.LibraryQuery
import app.winters.octo.query.SongFields
import app.winters.octo.query.select
import app.winters.octo.sort.SongSort
import app.winters.octo.sort.SortOrder
import app.winters.octo.subsonic.Song

internal val artistAlbumOrder = SortOrder(SongSort.FolderOrder, descending = false)

internal fun artistSongOrder(query: LibraryQuery) = query.sort?.order() ?: artistAlbumOrder

// Only transform the existing album tracks. A guest credit still belongs here.
internal fun artistSongRows(original: List<Song>, query: LibraryQuery, fields: SongFields<Song>): List<Song> {
    val order = artistSongOrder(query)
    if (order.by != SongSort.Liked) return query.select(original, 0L, fields)
    // Use the current heart, including changes made after the artist loaded.
    val matches = query.copy(sort = null).select(original, 0L, fields)
    return matches.sortedBy { fields.favourite(it) != order.descending }
}

@Composable
internal fun rememberArtistSongs(app: AppState, original: List<Song>, query: LibraryQuery): List<Song> {
    val fields = rememberShownFields(app)
    return remember(original, query, fields) {
        derivedStateOf { artistSongRows(original, query, fields) }
    }.value
}

@Composable
internal fun ArtistSongHeading(query: LibraryQuery, shown: Int, total: Int, change: (LibraryQuery) -> Unit) {
    val count = if (query.filters) "$shown of $total" else "$total"
    val clear = { change(query.cleared()) }
    TitleAndActions(
        "All songs   $count", DesktopType.section,
        Modifier.fillMaxWidth().padding(top = Space.Page, bottom = Space.S),
        heading = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WholeTxt("All songs", DesktopType.section)
                Txt(count, DesktopType.meta, OctoColors.TextMuted, Modifier.padding(start = Space.M))
            }
        },
    ) {
        GlassField(
            query.text, { change(query.copy(text = it)) },
            Modifier.width(FrameSize.FilterWidth).height(ControlHeight.S),
            placeholder = "Search these songs", icon = OctoIcons.Search, onEscape = clear,
            trailing = if (query.text.isEmpty()) null else ({
                IconAction(OctoIcons.Close, "Clear song search", clear, size = ControlHeight.Xs, iconSize = IconSize.Inline)
            }),
        )
    }
}
