package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.unit.dp
import androidx.compose.ui.composed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.FrameSize
import app.winters.octo.design.Glyph
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoTooltip
import app.winters.octo.design.RowHeight
import app.winters.octo.design.Space
import app.winters.octo.design.TooltipSide
import app.winters.octo.design.hoverLift
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.settings.AppPlaces
import app.winters.octo.desktop.playlists.SidebarPlaylistRow
import app.winters.octo.desktop.ui.DropLit
import app.winters.octo.desktop.ui.FolderContents
import app.winters.octo.desktop.ui.FolderIndent
import app.winters.octo.desktop.ui.FolderMenu
import app.winters.octo.desktop.ui.FolderTile
import app.winters.octo.desktop.ui.LocalDrag
import app.winters.octo.desktop.ui.LocalPointer
import app.winters.octo.desktop.ui.isDropOver
import app.winters.octo.design.menuKey
import app.winters.octo.desktop.ui.onRightClick
import app.winters.octo.desktop.ui.playlistDropTarget
import app.winters.octo.playlists.PlaylistFolderTree
import app.winters.octo.subsonic.PLAYLIST_FOLDERS_EXTENSION
import app.winters.octo.subsonic.Playlist
import app.winters.octo.subsonic.PlaylistFolder
import app.winters.octo.subsonic.PlaylistFolders
import app.winters.octo.subsonic.PlaylistPlace
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

// Playlist folders kept by this app (~/.config/ter0music/folders.json), for
// a server that keeps none (Navidrome): Octo's folders (New folder, Move to
// folder, rename, delete, drag playlists in) work as on an Octo server, but
// nothing is written to the server, so Symfonium and Navidrome see the
// playlists as they were. The year folders (YearFolders.kt) are folders
// here too, filled by name: a playlist moved by hand stays where it was put.
// Folders sit among the playlists where their first playlist would, so
// dragging one (in Custom order) moves its playlists together.

@Serializable
data class LocalFolderSave(
    val folders: List<PlaylistFolder> = emptyList(),
    val places: List<PlaylistPlace> = emptyList(),
    // Playlists filed by hand, which the year folders leave alone.
    val byHand: Set<String> = emptySet(),
    // Years whose folder was deleted, so it isn't made again.
    val declinedYears: Set<Int> = emptySet(),
    val pinnedFolders: List<String> = emptyList(),
    val pinOrder: List<String> = emptyList(),
)

object LocalFolders {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val file = ProfileFile(
        File(AppPlaces.forSystem().config, "folders.json").toPath(),
        onLoadFailure = ProfileLoadFailures::report,
    )
    internal val loadFailed: Boolean get() = file.loadFailed
    internal val saveBlocked: Boolean get() = file.saveBlocked

    // Set by the tests, which keep it in memory.
    internal var keep: Boolean = true

    var saved by mutableStateOf(file.load(LocalFolderSave()) { json.decodeFromString<LocalFolderSave>(it) })
        internal set

    private fun write(next: LocalFolderSave) {
        if (keep) file.write(json.encodeToString(LocalFolderSave.serializer(), next))
    }

    // Whether this app keeps the folders: on, signed in, and the server keeps none.
    fun serves(app: AppState): Boolean {
        if (!Brand.LOCAL_FOLDERS) return false
        val connection = app.connection ?: return false
        return !connection.supports(PLAYLIST_FOLDERS_EXTENSION)
    }

    fun answer(): PlaylistFolders = PlaylistFolders(folders = saved.folders, places = saved.places)

    // Everything put back at once, from a backup.
    fun restore(next: LocalFolderSave): PlaylistFolders {
        write(next)
        saved = next
        return answer()
    }

    private fun change(next: LocalFolderSave): PlaylistFolders {
        saved = next
        if (!file.saveBlocked) {
            runCatching { write(next) }
                .onFailure { System.err.println("ter0music: could not save folders.json: $it") }
        }
        return answer()
    }

    fun movePin(pinned: List<String>, source: String, target: String, after: Boolean) {
        val order = orderedPins(pinned, saved.pinnedFolders, saved.pinOrder).toMutableList()
        if (source == target || target !in order || !order.remove(source)) return
        order.add(order.indexOf(target) + if (after) 1 else 0, source)
        change(saved.copy(pinOrder = order))
    }

    fun forgetPin(key: String) {
        if (key in saved.pinOrder) change(saved.copy(pinOrder = saved.pinOrder - key))
    }

    fun togglePin(id: String) {
        if (saved.folders.none { it.id == id }) return
        val pins = saved.pinnedFolders
        change(saved.copy(pinnedFolders = if (id in pins) pins - id else pins + id, pinOrder = saved.pinOrder - "pf:$id"))
    }

    // Makes a folder, or renames or moves one.
    fun save(id: String, name: String, parent: String?): PlaylistFolders {
        val others = saved.folders.filterNot { it.id == id }
        val old = saved.folders.firstOrNull { it.id == id }
        val folder = PlaylistFolder(id, name, parent, old?.created ?: System.currentTimeMillis().toString())
        val at = saved.folders.indexOfFirst { it.id == id }
        val folders = if (at < 0) others + folder else others.toMutableList().apply { add(at, folder) }
        return change(saved.copy(folders = folders))
    }

    // Deletes a folder: its folders and playlists move to its parent. A
    // year's folder deleted stays deleted.
    fun delete(id: String): PlaylistFolders {
        val folder = saved.folders.firstOrNull { it.id == id } ?: return answer()
        val folders = saved.folders.filterNot { it.id == id }.map { if (it.parent == id) it.copy(parent = folder.parent) else it }
        val up = folder.parent
        val places = saved.places.mapNotNull { place ->
            when {
                place.folder != id -> place
                up != null -> place.copy(folder = up)
                else -> null
            }
        }
        val declined = yearOfFolder(id)?.let { saved.declinedYears + it } ?: saved.declinedYears
        return change(saved.copy(folders = folders, places = places, declinedYears = declined, pinnedFolders = saved.pinnedFolders - id, pinOrder = saved.pinOrder - "pf:$id"))
    }

    // Puts playlists in a folder (null: none), by hand. While a folder is
    // dragged (its playlists are what is dropped), the folder moves instead.
    fun place(ids: List<String>, folderId: String?): PlaylistFolders {
        FolderDrag.folder?.let { dragged ->
            if (dragged != folderId && !inside(folderId, dragged)) {
                val folder = saved.folders.firstOrNull { it.id == dragged }
                if (folder != null) return save(folder.id, folder.name, folderId)
            }
            return answer()
        }
        val moving = ids.toSet()
        val places = saved.places.filterNot { it.playlist in moving } + (folderId?.let { f -> ids.map { PlaylistPlace(it, f) } } ?: emptyList())
        return change(saved.copy(places = places, byHand = saved.byHand + ids))
    }

    // Whether folder `id` is `ancestor` or sits somewhere in it.
    private fun inside(id: String?, ancestor: String): Boolean {
        var at = id
        var steps = 0
        while (at != null && steps++ < 64) {
            if (at == ancestor) return true
            at = saved.folders.firstOrNull { it.id == at }?.parent
        }
        return false
    }

    // Files the dated playlists in their year's folder, making it when
    // needed; with the switch off, takes the ones it filed back out and
    // drops their emptied folders. Null when nothing changed.
    fun fileByYear(playlists: List<Playlist>, years: Set<Int>, on: Boolean): PlaylistFolders? {
        var folders = saved.folders
        var places = saved.places
        val placed = places.associateBy { it.playlist }
        if (on) {
            for (playlist in playlists) {
                val year = yearOf(playlist.name, years) ?: continue
                if (playlist.id in saved.byHand || playlist.id in placed || year in saved.declinedYears) continue
                val id = yearFolderId(year)
                if (folders.none { it.id == id }) folders = folders + PlaylistFolder(id, year.toString(), null, System.currentTimeMillis().toString())
                places = places + PlaylistPlace(playlist.id, id)
            }
        } else {
            places = places.filterNot { yearOfFolder(it.folder) != null && it.playlist !in saved.byHand }
            val used = places.mapTo(HashSet()) { it.folder } + folders.mapNotNull { it.parent }
            folders = folders.filterNot { yearOfFolder(it.id) != null && it.id !in used }
        }
        if (folders == saved.folders && places == saved.places) return null
        return change(saved.copy(folders = folders, places = places))
    }
}

fun yearFolderId(year: Int): String = "$YEAR_FOLDER$year"

fun yearOfFolder(id: String): Int? = id.removePrefix(YEAR_FOLDER).takeIf { id.startsWith(YEAR_FOLDER) }?.toIntOrNull()

// The folder being dragged in the sidebar, while it is.
object FolderDrag {
    var folder by mutableStateOf<String?>(null)
}

// Old saves have two independent pin lists. Start with their existing order.
internal fun orderedPins(pinned: List<String>, folders: List<String>, saved: List<String>): List<String> {
    val keys = (pinned.map { "pin:$it" } + folders.map { "pf:$it" }).toSet()
    return (saved.filter { it in keys } + keys).distinct()
}

// Pins first within each parent, then each folder where
// its first playlist would be (an empty one first), holding its folders and
// playlists in the same way while open.
fun localFolderRows(
    playlists: List<Playlist>, pinned: List<String>, tree: PlaylistFolderTree, open: Set<String>,
    rail: Boolean, pinnedFolders: List<String> = emptyList(), mixedOrder: List<String> = emptyList(),
): List<SidebarPlaylistRow> {
    val pinOrder = orderedPins(pinned, pinnedFolders, mixedOrder).withIndex().associate { it.value to it.index }
    fun rank(key: String) = pinOrder[key]?.let { it - pinOrder.size - 1 }
    val out = ArrayList<SidebarPlaylistRow>()
    val byId = playlists.associateBy { it.id }
    val pinnedIds = pinned.toSet()
    val top = pinned.distinct().mapNotNull(byId::get)
    val position = playlists.withIndex().associate { (i, p) -> p.id to i }
    val inFolder = playlists.filter { PlaylistFolderTree.fileable(it.id) }.groupBy { tree.folderOf(it.id) }
    // The first place any playlist in a folder, or its folders, takes.
    fun firstOf(folder: String): Int {
        val own = inFolder[folder].orEmpty().minOfOrNull { position.getValue(it.id) } ?: Int.MAX_VALUE
        val kids = tree.children(folder).minOfOrNull { firstOf(it.id) } ?: Int.MAX_VALUE
        return minOf(own, kids)
    }
    fun walk(parent: String?, depth: Int) {
        val loose = if (parent == null) {
            playlists.filter { (!PlaylistFolderTree.fileable(it.id) || tree.folderOf(it.id) == null) && it.id !in pinnedIds }
        } else {
            inFolder[parent].orEmpty()
        }
        val entries = tree.children(parent).map { folder ->
            // Reserve -1 for empty unpinned folders, as before.
            val positionInParent = rank("pf:${folder.id}")
                ?: firstOf(folder.id).let { if (it == Int.MAX_VALUE) -1 else it }
            positionInParent to folder
        } +
            loose.map { position.getValue(it.id) to it } +
            if (parent == null) top.map { checkNotNull(rank("pin:${it.id}")) to it } else emptyList()
        for ((_, entry) in entries.sortedBy { it.first }) {
            when (entry) {
                is PlaylistFolder -> {
                    val shown = !rail && entry.id in open
                    out += SidebarPlaylistRow.Folder(entry, depth + 1, shown, inFolder[entry.id].orEmpty().size, tree.children(entry.id).size)
                    if (shown) walk(entry.id, depth + 1)
                }
                is Playlist -> out += SidebarPlaylistRow.Item(entry, depth, pinned = entry.id in pinnedIds, first = parent == null && entry.id in pinnedIds)
            }
        }
    }
    walk(null, 0)
    return out
}

// Every playlist in a folder and the folders in it, in the order given.
fun playlistsIn(folder: String, playlists: List<Playlist>, tree: PlaylistFolderTree): List<Playlist> {
    val within = HashSet<String>()
    fun gather(id: String) {
        within += id
        tree.children(id).forEach { gather(it.id) }
    }
    gather(folder)
    return playlists.filter { tree.folderOf(it.id) in within }
}

// A folder's row: Octo's folder row (its menu, playlists dropped in), and
// it can be dragged: onto a folder to go in it, onto the Playlists title to
// go to the top, or (in Custom order) between playlists to move there with
// everything in it. `all`: the playlists in the order the sidebar has them.
@Composable
fun LocalFolderRow(app: AppState, row: SidebarPlaylistRow.Folder, rail: Boolean, all: List<Playlist>) {
    val pointer = LocalPointer.current
    val drag = LocalDrag.current
    val folder = row.folder
    val dropId = "pf:${folder.id}"
    val aboveId = "pfa:${folder.id}"
    val pinned = folder.id in LocalFolders.saved.pinnedFolders
    val takes = drag.movingPlaylists && FolderDrag.folder != folder.id
    val lit = takes && isDropOver(dropId)
    var placed by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val count = listOfNotNull(
        "${row.playlists} playlist${if (row.playlists == 1) "" else "s"}",
        row.folders.takeIf { it > 0 }?.let { "$it folder${if (it == 1) "" else "s"}" },
    ).joinToString(", ")
    val content: @Composable () -> Unit = {
        Box(
            Modifier
                .fillMaxWidth()
                .height(sidebarRows.row)
                .onGloballyPositioned { placed = it }
                .then(
                    if (rail) {
                        Modifier
                    } else {
                        Modifier.pointerInput(folder.id, pinned, all) {
                            detectDragGestures(
                                onDragStart = { local ->
                                    val inside = playlistsIn(folder.id, all, app.folderTree)
                                    if (inside.isNotEmpty() || pinned) {
                                        FolderDrag.folder = folder.id
                                        placed?.let { drag.startPlaylists(inside, it.localToWindow(local), row.key.takeIf { pinned }, folder.name) }
                                    }
                                },
                                onDragEnd = { drag.drop(); FolderDrag.folder = null },
                                onDragCancel = { drag.cancel(); FolderDrag.folder = null },
                            ) { change, _ ->
                                change.consume()
                                placed?.let { drag.move(it.localToWindow(change.position)) }
                            }
                        }
                    },
                )
                .hoverLift(Corner.ControlShape, lifted = false)
                .onRightClick { app.popups.showAt(pointer.point) { close -> FolderMenu(app, folder.id, close) } }
                .menuKey { at -> app.popups.showUnder(at) { close -> FolderMenu(app, folder.id, close) } }
                .clickable(role = Role.Button) {
                    if (rail) {
                        app.popups.showAt(pointer.point) { close -> FolderContents(app, folder.id, close) }
                    } else {
                        app.updateFrame { it.copy(openFolders = if (row.open) it.openFolders - folder.id else it.openFolders + folder.id) }
                    }
                }
                .semantics {
                    contentDescription = "${folder.name}, folder, $count"
                    if (!rail) stateDescription = if (row.open) "Open" else "Folded"
                },
            contentAlignment = if (rail) Alignment.Center else Alignment.CenterStart,
        ) {
            if (lit) Box(Modifier.matchParentSize().background(DropLit, Corner.ControlShape))
            // Over its top part, a drop goes just above the folder, beside it;
            // over the rest, into it.
            if (pinned && !rail && drag.pinKey != null && samePinLevel(app, row.key)) {
                PinDrop(app, row.key)
            } else if (takes && !rail) {
                val first = playlistsIn(folder.id, all, app.folderTree).firstOrNull()?.id
                val above = besideLabel(app, folder.parent, drag.playlists.map { it.id })
                Column(Modifier.matchParentSize()) {
                    Box(
                        Modifier.fillMaxWidth().weight(0.4f).then(
                            if (above != null) Modifier.playlistDropTarget(aboveId, above) { dropped -> app.dropBeside(dropped.map { it.id }, first, folder.parent, before = true) } else Modifier,
                        ),
                    )
                    Box(Modifier.fillMaxWidth().weight(0.6f).playlistDropTarget(dropId, "Move to ${folder.name}") { dropped -> app.placeLocally(dropped.map { it.id }, folder.id) })
                }
                if (isDropOver(aboveId)) {
                    if (Ter0Settings.arranging) {
                        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp).background(OctoColors.Accent, RoundedCornerShape(1.dp)))
                    } else {
                        Box(Modifier.matchParentSize().background(DropLit, Corner.ControlShape))
                    }
                }
            }
            Row(
                Modifier.padding(start = if (rail) Space.None else Space.M + FolderIndent * (row.depth - 1), end = if (rail) Space.None else Space.M),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.M + Space.Xxs),
            ) {
                FolderTile(Modifier.size(sidebarRows.cover), open = row.open)
                if (!rail) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
                        CutTxt(folder.name, DesktopType.body, OctoColors.TextSecondary, Modifier.weight(1f, fill = false))
                        if (folder.id in LocalFolders.saved.pinnedFolders) {
                            Glyph(OctoIcons.Pinned, size = IconSize.Inline - Space.Xxs, tint = OctoColors.TextMuted, exact = true)
                        }
                        Glyph(OctoIcons.Chevron, Modifier.rotate(if (row.open) 90f else 0f), size = IconSize.Inline - Space.Xxs, tint = OctoColors.TextMuted, exact = true)
                    }
                }
            }
        }
    }
    if (rail) OctoTooltip("${folder.name} · $count", side = TooltipSide.Right) { content() } else content()
}

// Puts playlists in a folder here, opening it so they show where they went.
fun AppState.placeLocally(ids: List<String>, folderId: String?) {
    val moving = FolderDrag.folder
    takeFolders(LocalFolders.place(ids, folderId))
    if (folderId != null) updateFrame { it.copy(openFolders = it.openFolders + folderId) }
    if (moving != null) FolderDrag.folder = null
}

// Playlists (or the folder being dragged) dropped beside a row: they go to
// that row's level (`level`: its folder, null for none) and, in Custom
// order, next to it (`target`; `before`: just before it, else on the side
// they came from).
fun AppState.dropBeside(ids: List<String>, target: String?, level: String?, before: Boolean = false, after: Boolean = false) {
    val dragged = FolderDrag.folder
    val moving = ids.filter(PlaylistFolderTree::fileable)
    if (dragged != null || moving.any { folderTree.folderOf(it) != level }) {
        takeFolders(LocalFolders.place(moving, level))
    }
    if (target != null && Ter0Settings.arranging) {
        val all = Ter0Settings.allShown
        when {
            before -> Ter0Settings.dropBefore(ids, target, all)
            after -> Ter0Settings.dropAfter(ids, target, all)
            else -> Ter0Settings.dropPlaylists(ids, target, all)
        }
    }
    FolderDrag.folder = null
}

// What a drop beside a row at `level` does, said over it; null when it
// would do nothing (not arranging, and they are at that level already).
fun besideLabel(app: AppState, level: String?, moved: List<String>): String? {
    val tree = app.folderTree
    val dragged = FolderDrag.folder
    val moves = if (dragged != null) tree.parentOf(dragged) != level else moved.any { tree.folderOf(it) != level }
    return when {
        Ter0Settings.arranging -> "Move here"
        !moves -> null
        level == null -> "Move out of the folder"
        else -> "Move to ${tree.folder(level)?.name ?: "the folder"}"
    }
}

// A playlist row as a drop target: with this app's folders, dropped
// playlists (or a folder) join the row's level, and in Custom order sit
// next to it; otherwise Octo's reorder, in Custom order only.
fun Modifier.playlistDropBeside(app: AppState, playlist: Playlist, shown: List<String>, enabled: Boolean): Modifier = composed {
    if (!enabled) return@composed this
    if (!LocalFolders.serves(app)) return@composed playlistReorderTarget(playlist, shown, true)
    // With this app's folders the row's two halves take the drop (PlaylistDropHalves).
    this
}

// A playlist row's two halves while playlists (or a folder) are dragged:
// over the top half they go just above the row, over the bottom half just
// below it, at its level (out of a folder, or into one), whichever way they
// are moving. A line shows where in Custom order; else the row lights.
@Composable
fun BoxScope.PlaylistDropHalves(app: AppState, playlist: Playlist, enabled: Boolean) {
    if (!enabled) return
    val drag = LocalDrag.current
    val moved = drag.playlists.map { it.id }
    if (playlist.id in moved && FolderDrag.folder == null) return
    val level = app.folderTree.folderOf(playlist.id)
    val label = besideLabel(app, level, moved) ?: return
    val above = "order-above:${playlist.id}"
    val below = "order:${playlist.id}"
    Column(Modifier.matchParentSize()) {
        Box(Modifier.fillMaxWidth().weight(1f).playlistDropTarget(above, label) { dropped -> app.dropBeside(dropped.map { it.id }, playlist.id, level, before = true) })
        Box(Modifier.fillMaxWidth().weight(1f).playlistDropTarget(below, label) { dropped -> app.dropBeside(dropped.map { it.id }, playlist.id, level, after = true) })
    }
    val overAbove = isDropOver(above)
    if (overAbove || isDropOver(below)) {
        if (Ter0Settings.arranging) {
            Box(Modifier.align(if (overAbove) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth().height(2.dp).background(OctoColors.Accent, RoundedCornerShape(1.dp)))
        } else {
            Box(Modifier.matchParentSize().background(DropLit, Corner.ControlShape))
        }
    }
}

@Composable
private fun samePinLevel(app: AppState, target: String): Boolean {
    val source = LocalDrag.current.pinKey ?: return false
    fun parent(key: String) = if (key.startsWith("pf:")) app.folderTree.parentOf(key.removePrefix("pf:")) else null
    return parent(source) == parent(target)
}

@Composable
internal fun BoxScope.PinDrop(app: AppState, target: String, grid: Boolean = false) {
    val source = LocalDrag.current.pinKey ?: return
    if (source == target || !samePinLevel(app, target)) return
    val prefix = "pin-drop:$grid:$target"
    fun Modifier.half(after: Boolean) = playlistDropTarget("$prefix:$after", if (after) "Pin after" else "Pin before") {
        LocalFolders.movePin(app.settings.current.frame.pinnedPlaylists, source, target, after)
    }
    if (grid) {
        Row(Modifier.matchParentSize()) {
            Box(Modifier.fillMaxHeight().weight(1f).half(false))
            Box(Modifier.fillMaxHeight().weight(1f).half(true))
        }
    } else {
        Column(Modifier.matchParentSize()) {
            Box(Modifier.fillMaxWidth().weight(1f).half(false))
            Box(Modifier.fillMaxWidth().weight(1f).half(true))
        }
    }
    val before = isDropOver("$prefix:false")
    if (before || isDropOver("$prefix:true")) {
        val mark = if (grid) {
            Modifier.align(if (before) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight().width(2.dp)
        } else {
            Modifier.align(if (before) Alignment.TopCenter else Alignment.BottomCenter).fillMaxWidth().height(2.dp)
        }
        Box(mark.background(OctoColors.Accent))
    }
}

@Composable
internal fun PinnedCard(app: AppState, row: SidebarPlaylistRow, card: @Composable () -> Unit) {
    val drag = LocalDrag.current
    var placed by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val name = when (row) {
        is SidebarPlaylistRow.Item -> YearFolders.shown(row.playlist.name)
        is SidebarPlaylistRow.Folder -> row.folder.name
    }
    Box(Modifier.onGloballyPositioned { placed = it }.pointerInput(row.key, name) {
        detectDragGestures(
            onDragStart = { at -> placed?.let { drag.startPlaylists(emptyList(), it.localToWindow(at), row.key, name) } },
            onDragEnd = { drag.drop() },
            onDragCancel = { drag.cancel() },
        ) { change, _ ->
            change.consume()
            placed?.let { drag.move(it.localToWindow(change.position)) }
        }
    }) {
        card()
        PinDrop(app, row.key, grid = true)
    }
}
