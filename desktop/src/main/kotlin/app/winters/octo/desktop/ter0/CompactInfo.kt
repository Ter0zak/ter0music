package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.SongFact
import app.winters.octo.desktop.player.SongFormat
import app.winters.octo.desktop.system.isOpenedFile

// Keep details that the playback summary can't supply, including when
// inspecting a different track. Local files still say where they came from.
internal fun compactInfo(facts: List<SongFact>, opened: SongFormat?, songId: String): List<SongFact> =
    facts.filterNot { fact ->
        when (fact.label) {
            "Format" -> opened != null
            "File type" -> true
            "Sample rate" -> opened?.sampleRate != null
            "Bit depth" -> opened?.bits != null
            "Source" -> !isOpenedFile(songId)
            else -> false
        }
    }
