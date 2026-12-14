package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.ui.windowRect
import app.winters.octo.design.OctoColors
import app.winters.octo.design.MenuRow
import app.winters.octo.design.IconSize
import app.winters.octo.design.IconAction
import app.winters.octo.design.FrameSize
import app.winters.octo.design.ControlHeight
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.winters.octo.design.OctoIcons
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.pages.ActionRow
import app.winters.octo.desktop.pages.SettingsCard
import app.winters.octo.desktop.settings.AppPlaces
import app.winters.octo.desktop.system.DesktopServices
import app.winters.octo.desktop.system.FileRequest
import app.winters.octo.subsonic.Playlist
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

// A backup of what only this computer keeps: the playlist folders
// (LocalFolders.kt), the custom order and ter0music's own settings, with
// each playlist's name, so a backup finds its playlists by name where
// their ids changed (a new server, a playlist made again).
@Serializable
data class Ter0Backup(
    val app: String = "ter0music",
    val version: Int = 1,
    val made: String = "",
    val folders: LocalFolderSave = LocalFolderSave(),
    val names: Map<String, String> = emptyMap(),
    val settings: JsonElement? = null,
)

const val LAYOUT_SCHEMA = "zer0play-layout-v1"

@Serializable
data class PortableLayoutFolder(
    val name: String,
    val playlistNames: List<String> = emptyList(),
    val playlistServerIds: List<String> = emptyList(),
)

@Serializable
data class PortableLayoutPin(
    val kind: String,
    val name: String,
    val serverId: String? = null,
)

@Serializable
data class PortableLayout(
    val schema: String = LAYOUT_SCHEMA,
    val folders: List<PortableLayoutFolder> = emptyList(),
    val pinned: List<PortableLayoutPin> = emptyList(),
)

object Backups {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    // A copy each day, the last KEEP_DAYS kept, in the settings folder's backups
    // (~/.config/ter0music/backups, or the sandbox's when run through
    // scripts/run-sandboxed.sh).
    val folder: File by lazy { File(AppPlaces.forSystem().config, "backups") }
    private const val KEEP_DAYS = 14

    fun make(playlists: List<Playlist>, today: LocalDate = LocalDate.now()): Ter0Backup = Ter0Backup(
        made = today.toString(),
        folders = LocalFolders.saved,
        names = playlists.associate { it.id to it.name },
        settings = Ter0Settings.backup(),
    )

    fun text(backup: Ter0Backup): String = json.encodeToString(Ter0Backup.serializer(), backup)

    fun read(text: String): Ter0Backup? =
        runCatching { json.decodeFromString(Ter0Backup.serializer(), text) }.getOrNull()?.takeIf { it.app == "ter0music" }

    fun exportLayout(playlists: List<Playlist>, saved: LocalFolderSave, pinnedPlaylistIds: List<String>): PortableLayout {
        val byId = playlists.associateBy { it.id }
        val exportFolders = saved.folders
            .filterNot { it.id.startsWith(YEAR_FOLDER) }
            .map { folder ->
                val inside = saved.places.filter { it.folder == folder.id }.mapNotNull { byId[it.playlist] }
                PortableLayoutFolder(
                    name = folder.name,
                    playlistNames = inside.map { it.name },
                    playlistServerIds = inside.map { it.id },
                )
            }
        val exportPins = pinnedPlaylistIds.distinct().mapNotNull { id ->
            byId[id]?.let { PortableLayoutPin("playlist", it.name, it.id) }
        }
        return PortableLayout(LAYOUT_SCHEMA, exportFolders, exportPins)
    }

    fun layoutText(layout: PortableLayout): String = json.encodeToString(PortableLayout.serializer(), layout)

    fun readLayout(text: String): PortableLayout? =
        runCatching { json.decodeFromString(PortableLayout.serializer(), text) }.getOrNull()?.takeIf { it.schema == LAYOUT_SCHEMA }

    // A backup's playlist id as this server's: the same id where it's here,
    // else the one playlist here with its name; null when neither.
    fun idsHere(backup: Ter0Backup, playlists: List<Playlist>): (String) -> String? {
        val here = playlists.map { it.id }.toSet()
        val byName = playlists.groupBy { it.name }.filterValues { it.size == 1 }.mapValues { it.value.single().id }
        return { id -> if (id in here) id else backup.names[id]?.let(byName::get) }
    }

    fun foldersHere(save: LocalFolderSave, id: (String) -> String?): LocalFolderSave = save.copy(
        places = save.places.mapNotNull { place -> id(place.playlist)?.let { place.copy(playlist = it) } },
        byHand = save.byHand.mapNotNull(id).toSet(),
        pinOrder = save.pinOrder.mapNotNull { key ->
            if (key.startsWith("pin:")) id(key.removePrefix("pin:"))?.let { "pin:$it" } else key
        },
    )

    // Today's copy (made again with each change today), and the oldest let go.
    private fun daily(playlists: List<Playlist>) {
        if (!LocalFolders.keep) return
        runCatching {
            folder.mkdirs()
            File(folder, "ter0-${LocalDate.now()}.json").writeText(text(make(playlists)))
            folder.listFiles { f -> f.name.startsWith("ter0-") && f.name.endsWith(".json") }
                ?.sortedByDescending { it.name }
                ?.drop(KEEP_DAYS)
                ?.forEach { it.delete() }
        }.onFailure { System.err.println("ter0music: today's backup not written: $it") }
    }

    // Writes today's copy a little after the folders or playlists change.
    @Composable
    fun Follow(app: AppState) {
        if (!LocalFolders.serves(app)) return
        val tree = app.folderTree
        val lists = app.playlists
        LaunchedEffect(tree, lists) {
            if (lists.isEmpty()) return@LaunchedEffect
            delay(5_000)
            withContext(Dispatchers.IO) { daily(lists) }
        }
    }
}

// Puts a backup back: folders, order and settings. How many of its
// playlists were found here.
fun AppState.restoreBackup(backup: Ter0Backup): Int {
    val id = Backups.idsHere(backup, playlists)
    takeFolders(LocalFolders.restore(Backups.foldersHere(backup.folders, id)))
    backup.settings?.let { Ter0Settings.restore(it, id) }
    return backup.names.keys.count { id(it) != null }
}

const val BACKUP_CARD = "Folders and order"

// Saves a backup where the listener picks.
fun AppState.exportBackup() {
    scope.launch {
        val file = DesktopServices.files.choose(FileRequest("Save the backup", save = true, suggested = "ter0music backup ${LocalDate.now()}.json")) ?: return@launch
        val done = withContext(Dispatchers.IO) { runCatching { file.writeText(Backups.text(Backups.make(playlists))) }.isSuccess }
        notice = if (done) "Backed up to ${file.name}" else "The backup couldn't be saved there."
    }
}

// Puts back a backup the listener picks (the daily copies' folder first).
fun AppState.importBackup() {
    scope.launch {
        val file = DesktopServices.files.choose(FileRequest("Choose a backup", folder = Backups.folder.takeIf { it.isDirectory }, extensions = setOf("json"))) ?: return@launch
        val backup = withContext(Dispatchers.IO) { runCatching { file.readText() }.getOrNull() }?.let(Backups::read)
        if (backup == null) {
            notice = "That isn't a ter0music backup."
            return@launch
        }
        val found = restoreBackup(backup)
        notice = "Restored from ${backup.made.ifEmpty { file.name }}: $found of ${backup.names.size} playlists found."
    }
}

fun AppState.exportPortableLayout() {
    scope.launch {
        val file = DesktopServices.files.choose(FileRequest("Export folders & pins", save = true, suggested = "zer0play-layout-${LocalDate.now()}.json")) ?: return@launch
        val layout = Backups.exportLayout(playlists, LocalFolders.saved, settings.current.frame.pinnedPlaylists)
        val done = withContext(Dispatchers.IO) { runCatching { file.writeText(Backups.layoutText(layout)) }.isSuccess }
        notice = if (done) "Exported folders & pins to ${file.name}" else "Couldn't export layout there."
    }
}

fun AppState.importPortableLayout() {
    scope.launch {
        val file = DesktopServices.files.choose(FileRequest("Import folders & pins", extensions = setOf("json"))) ?: return@launch
        val layout = withContext(Dispatchers.IO) { runCatching { file.readText() }.getOrNull() }?.let(Backups::readLayout)
        if (layout == null) {
            notice = "That isn't a zer0play-layout-v1 file."
            return@launch
        }
        val byServerId = playlists.associateBy { it.id }
        val byName = playlists.associateBy { it.name.trim().lowercase() }
        var foldersApplied = 0
        for (folder in layout.folders) {
            val cleanName = folder.name.trim()
            if (cleanName.isEmpty()) continue
            val existing = LocalFolders.saved.folders.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
            val folderId = existing?.id ?: "loc:${java.util.UUID.randomUUID()}"
            if (existing == null) takeFolders(LocalFolders.save(folderId, cleanName, null))
            val matchedIds = buildList {
                for (sid in folder.playlistServerIds) byServerId[sid]?.let { add(it.id) }
                for (name in folder.playlistNames) byName[name.trim().lowercase()]?.let { add(it.id) }
            }.distinct()
            if (matchedIds.isNotEmpty()) takeFolders(LocalFolders.place(matchedIds, folderId))
            foldersApplied++
        }
        var pinsApplied = 0
        for (pin in layout.pinned) {
            if (pin.kind.equals("playlist", ignoreCase = true)) {
                val match = pin.serverId?.let(byServerId::get) ?: byName[pin.name.trim().lowercase()]
                if (match != null) {
                    setPinned(match.id, true)
                    pinsApplied++
                }
            }
        }
        notice = "Imported $foldersApplied folders and $pinsApplied pins."
    }
}

// Settings > Across your devices: save a backup, or put one back.
@Composable
fun BackupCard(app: AppState) {
    if (!LocalFolders.serves(app)) return
    SettingsCard(BACKUP_CARD, OctoIcons.PlaylistFolder) {
        ActionRow(
            "Back up",
            "Your playlist folders, custom order and ter0music's settings, to a file. A copy is kept each day too (the last 14), in ${shownPath(Backups.folder)}.",
            "Export",
            { app.exportBackup() },
        )
        ActionRow(
            "Restore",
            "Puts back the folders, order and settings from a backup, in place of these. Playlists are found by name where their ids changed.",
            "Import",
            { app.importBackup() },
        )
        ActionRow(
            "Export folders & pins",
            "Portable JSON (zer0play-layout-v1) matching playlists by server ID or name for Android & Desktop.",
            "Export JSON",
            { app.exportPortableLayout() },
        )
        ActionRow(
            "Import folders & pins",
            "Loads folders and pinned playlists from a zer0play-layout-v1 JSON file.",
            "Import JSON",
            { app.importPortableLayout() },
        )
    }
}

// The same two in the title bar, beside Refresh.
@Composable
fun TitleBackupButton(app: AppState, ink: Color?) {
    if (!LocalFolders.serves(app)) return
    var anchor by remember { mutableStateOf(IntRect.Zero) }
    Box(Modifier.onGloballyPositioned { anchor = it.windowRect() }) {
        IconAction(
            OctoIcons.PlaylistFolder,
            "Back up or restore folders and order",
            {
                app.popups.showUnder(anchor, width = FrameSize.Menu) { close ->
                    MenuRow("Export a backup", { close(); app.exportBackup() }, OctoIcons.Download, detail = "Folders, order, settings")
                    MenuRow("Import a backup", { close(); app.importBackup() }, OctoIcons.AddToLibrary)
                }
            },
            size = ControlHeight.S,
            iconSize = IconSize.Toolbar,
            tint = ink ?: OctoColors.TextPrimary,
        )
    }
}

// A folder as the listener reads it: the home folder as ~.
private fun shownPath(folder: File): String {
    val home = System.getProperty("user.home").orEmpty()
    return if (home.isNotEmpty() && folder.path.startsWith(home)) "~" + folder.path.removePrefix(home) else folder.path
}
