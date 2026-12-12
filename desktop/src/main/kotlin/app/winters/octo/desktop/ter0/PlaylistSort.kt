package app.winters.octo.desktop.ter0

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.ui.LocalPointer
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.MenuRow
import app.winters.octo.design.MenuSeparator
import app.winters.octo.design.MenuTitle
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.winters.octo.desktop.settings.AppPlaces
import app.winters.octo.subsonic.Playlist
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

// The sidebar's playlist order (Phase 3): a sort button on the Playlists
// header. Octo shows playlists in the server's order and has no sort.

enum class PlaylistOrder(val label: String) {
    Server("Server order"),
    Name("Name"),
    Updated("Recently updated"),
    Created("Recently created"),
    Songs("Most songs"),
}

@Serializable
data class PlaylistSortChoice(val order: PlaylistOrder = PlaylistOrder.Server, val reversed: Boolean = false)

// Names compare as people read them: case and accents aside ("Éte" beside
// "ete"), and runs of digits by their value ("9_" before "10_").
private val collator: Collator = Collator.getInstance(Locale.ROOT).apply { strength = Collator.PRIMARY }
private val Digits = Regex("""\d+""")

private fun nameKey(name: String): String {
    val plain = Normalizer.normalize(name, Normalizer.Form.NFKD).replace(Regex("""\p{M}"""), "")
    return Digits.replace(plain) { it.value.trimStart('0').padStart(12, '0') }
}

// `reversed` turns the order around: Z to A, oldest first, fewest songs.
fun sortPlaylists(lists: List<Playlist>, choice: PlaylistSortChoice): List<Playlist> {
    val sorted = when (choice.order) {
        PlaylistOrder.Server -> lists
        PlaylistOrder.Name -> lists.sortedWith(compareBy(collator) { nameKey(it.name) })
        // ISO dates sort as text; newest first.
        PlaylistOrder.Updated -> lists.sortedByDescending { it.changed.orEmpty() }
        PlaylistOrder.Created -> lists.sortedByDescending { it.created.orEmpty() }
        PlaylistOrder.Songs -> lists.sortedByDescending { it.songCount }
    }
    return if (choice.reversed) sorted.asReversed() else sorted
}

// The words for the direction switch under each order.
fun reverseLabel(order: PlaylistOrder): String = when (order) {
    PlaylistOrder.Server -> "Reverse"
    PlaylistOrder.Name -> "Z to A"
    PlaylistOrder.Updated, PlaylistOrder.Created -> "Oldest first"
    PlaylistOrder.Songs -> "Fewest songs first"
}

// ter0music's own settings, in their own file beside Octo's
// (~/.config/ter0music/ter0.json), so Octo's settings file stays Octo's.
object Ter0Settings {
    @Serializable
    private data class Saved(val playlistSort: PlaylistSortChoice = PlaylistSortChoice())

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val file: File by lazy { File(AppPlaces.forSystem().config, "ter0.json") }

    private var saved: Saved by mutableStateOf(load())

    private fun load(): Saved = runCatching { json.decodeFromString<Saved>(file.readText()) }.getOrDefault(Saved())

    private fun save() {
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "ter0.json.tmp")
            temp.writeText(json.encodeToString(Saved.serializer(), saved))
            temp.renameTo(file) || run { file.delete(); temp.renameTo(file) }
        }.onFailure { System.err.println("ter0music: could not save ter0.json: $it") }
    }

    val playlistSort: PlaylistSortChoice get() = saved.playlistSort

    fun sortPlaylistsBy(choice: PlaylistSortChoice) {
        saved = saved.copy(playlistSort = choice)
        save()
    }
}

// The sort button on the sidebar's Playlists header, beside Octo's "+",
// the same size (`size`) and look.
@Composable
fun PlaylistSortButton(app: AppState, size: Dp) {
    val pointer = LocalPointer.current
    val choice = Ter0Settings.playlistSort
    val tip = if (choice.order == PlaylistOrder.Server) "Sort playlists" else "Sorted by ${choice.order.label.lowercase()}"
    IconAction(
        OctoIcons.Sort,
        tip,
        { showPlaylistSortMenu(app, pointer.point) },
        size = size,
        iconSize = IconSize.Table,
        tint = if (choice.order == PlaylistOrder.Server) OctoColors.TextSecondary else OctoColors.Accent,
    )
}

fun showPlaylistSortMenu(app: AppState, at: IntOffset) {
    app.popups.showAt(at) { close ->
        val current = Ter0Settings.playlistSort
        MenuTitle("Sort playlists")
        PlaylistOrder.entries.forEach { order ->
            MenuRow(order.label, { Ter0Settings.sortPlaylistsBy(current.copy(order = order)); close() }, selected = current.order == order)
        }
        if (current.order != PlaylistOrder.Server) {
            MenuSeparator()
            MenuRow(reverseLabel(current.order), { Ter0Settings.sortPlaylistsBy(current.copy(reversed = !current.reversed)); close() }, checked = current.reversed)
        }
    }
}
