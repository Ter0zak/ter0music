package app.winters.octo.desktop.ter0

import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal fun writeSafely(
    target: Path,
    text: String,
    move: (Path, Path, Array<StandardCopyOption>) -> Unit = { from, to, options -> Files.move(from, to, *options) },
) {
    val destination = target.toAbsolutePath()
    Files.createDirectories(destination.parent)
    val temp = Files.createTempFile(destination.parent, ".ter0-", ".tmp")
    try {
        Files.writeString(temp, text)
        try {
            move(temp, destination, arrayOf(ATOMIC_MOVE, REPLACE_EXISTING))
        } catch (_: AtomicMoveNotSupportedException) {
            move(temp, destination, arrayOf(REPLACE_EXISTING))
        }
    } catch (failure: Exception) {
        try {
            Files.deleteIfExists(temp)
        } catch (cleanup: Exception) {
            failure.addSuppressed(cleanup)
        }
        throw failure
    }
}

internal class ProfileFile(private val path: Path) {
    var loadFailed = false
        private set

    fun <T> load(default: T, decode: (String) -> T): T {
        return try {
            decode(Files.readString(path))
        } catch (failure: Exception) {
            if (failure is NoSuchFileException && Files.notExists(path, NOFOLLOW_LINKS)) return default
            loadFailed = true
            // Decoder errors can contain the settings text, including the API key.
            System.err.println("ter0music: could not load ${path.fileName} (${failure.javaClass.simpleName}). Saving is disabled for this file until restart.")
            default
        }
    }

    fun write(text: String) {
        if (loadFailed) throw IOException("Saving ${path.fileName} is disabled after a load failure")
        writeSafely(path, text)
    }
}
