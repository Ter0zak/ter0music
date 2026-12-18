package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.SongFact
import app.winters.octo.desktop.player.SongFormat
import app.winters.octo.desktop.system.isOpenedFile

// Keep details that the playback summary can't supply, including when
// inspecting a different track. Local files still say where they came from.
internal fun compactInfo(facts: List<SongFact>, opened: SongFormat?, songId: String, outside: Boolean = false): List<SongFact> =
    facts.filterNot { fact ->
        if (fact.label in hiddenTechnicalFields) return@filterNot true
        if (outside) return@filterNot false
        when (fact.label) {
            "Format" -> opened != null
            "File type" -> true
            "Sample rate" -> opened?.sampleRate != null
            "Bit depth" -> opened?.bits != null
            "Source" -> !isOpenedFile(songId)
            else -> false
        }
    }

private val hiddenTechnicalFields = setOf(
    "Title", "Artist", "Album", "Album artist", "Composer", "Track", "Disc", "Added",
    "Track gain", "Track peak", "Album gain", "Album peak", "ISRC", "ISRCs", "Recording MBID",
)
