package app.winters.octo.backup

import android.content.Context
import android.net.Uri
import app.winters.octo.catalog.CatalogDao
import app.winters.octo.catalog.FavouritesDao
import app.winters.octo.catalog.PinKind
import app.winters.octo.catalog.PlaylistSummary
import app.winters.octo.catalog.searchKey
import app.winters.octo.favourites.PinKey
import app.winters.octo.favourites.PinStore
import app.winters.octo.playback.PlaylistStore
import app.winters.octo.playlists.PlaylistFolderStore
import app.winters.octo.playlists.PlaylistFolderTree
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val LAYOUT_SCHEMA = "zer0play-layout-v1"

@Serializable
data class LayoutFolder(
    val name: String,
    val playlistNames: List<String> = emptyList(),
    val playlistServerIds: List<String> = emptyList(),
)

@Serializable
data class LayoutPin(
    val kind: String,
    val name: String,
    val serverId: String? = null,
)

@Serializable
data class LayoutExport(
    val schema: String = LAYOUT_SCHEMA,
    val folders: List<LayoutFolder> = emptyList(),
    val pinned: List<LayoutPin> = emptyList(),
)

@Singleton
class LayoutSync @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val folders: PlaylistFolderStore,
    private val playlists: PlaylistStore,
    private val pins: PinStore,
    private val favouritesDao: FavouritesDao,
    private val catalogDao: CatalogDao,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportTo(uri: Uri): String? = withContext(Dispatchers.IO) {
        val tree = folders.tree.first()
        val allPlaylists = playlists.playlists.first()
        val exportFolders = tree.children(null)
            .filterNot { it.id.startsWith("year:") }
            .map { folder ->
                val inside = allPlaylists.filter { tree.folderOf(it.layoutKey()) == folder.id }
                LayoutFolder(
                    name = folder.name,
                    playlistNames = inside.map { it.name },
                    playlistServerIds = inside.mapNotNull { it.serverId },
                )
            }
        val playlistById = allPlaylists.associateBy { it.id }
        val exportPins = favouritesDao.pins().mapNotNull { pin ->
            when (PinKind.of(pin.kind)) {
                PinKind.Album -> catalogDao.album(pin.itemId).first()?.let { LayoutPin("album", it.title) }
                PinKind.Artist -> catalogDao.artist(pin.itemId).first()?.let { LayoutPin("artist", it.name) }
                PinKind.Playlist -> playlistById[pin.itemId]?.let { LayoutPin("playlist", it.name, it.serverId) }
                null -> null
            }
        }
        val payload = json.encodeToString(LayoutExport(LAYOUT_SCHEMA, exportFolders, exportPins))
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
            } ?: return@withContext "Could not open file for writing."
            null
        }.getOrElse { it.message ?: "Export failed." }
    }

    suspend fun importFrom(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: error("Could not read file.")
            val data = json.decodeFromString<LayoutExport>(raw)
            require(data.schema == LAYOUT_SCHEMA) { "Unsupported layout file schema: ${data.schema}" }

            val allPlaylists = playlists.playlists.first()
            val byServerId = allPlaylists.mapNotNull { pl -> pl.serverId?.let { it to pl } }.toMap()
            val byName = allPlaylists.associateBy { it.name.trim().lowercase() }

            var foldersApplied = 0
            for (folder in data.folders) {
                val existing = folders.tree.first().children(null).firstOrNull { it.name.equals(folder.name.trim(), ignoreCase = true) }
                val folderId = existing?.id ?: folders.create(folder.name.trim(), parent = null) ?: continue
                val keys = buildList<String> {
                    for (sid in folder.playlistServerIds) {
                        byServerId[sid]?.let { add(it.layoutKey()) }
                    }
                    for (name in folder.playlistNames) {
                        byName[name.trim().lowercase()]?.let { add(it.layoutKey()) }
                    }
                }.distinct()
                if (keys.isNotEmpty()) folders.place(keys, folderId)
                foldersApplied++
            }

            var pinsApplied = 0
            for (pin in data.pinned) {
                when (PinKind.of(pin.kind.lowercase())) {
                    PinKind.Playlist -> {
                        val match = pin.serverId?.let { byServerId[it] } ?: byName[pin.name.trim().lowercase()]
                        if (match != null && pins.pin(PinKey(PinKind.Playlist, match.id))) pinsApplied++
                    }
                    PinKind.Album -> {
                        val match = catalogDao.albumsWithKeys(listOf(searchKey(pin.name))).firstOrNull()
                        if (match != null && pins.pin(PinKey(PinKind.Album, match.id))) pinsApplied++
                    }
                    PinKind.Artist -> {
                        val match = catalogDao.artistsWithKeys(listOf(searchKey(pin.name))).firstOrNull()
                        if (match != null && pins.pin(PinKey(PinKind.Artist, match.id))) pinsApplied++
                    }
                    null -> {}
                }
            }
            "Imported $foldersApplied folders and $pinsApplied pins."
        }
    }

    private fun PlaylistSummary.layoutKey(): String = serverId ?: PlaylistFolderTree.localKey(id)
}
