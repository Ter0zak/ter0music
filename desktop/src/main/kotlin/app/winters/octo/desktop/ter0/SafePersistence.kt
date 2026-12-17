package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.desktop.ui.BannerBar
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val CorruptStampFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC)

internal fun corruptTimestamp(now: Instant = Instant.now()): String = CorruptStampFormatter.format(now)

internal data class ProfileLoadFailure(
    val fileName: String,
    val backupFileName: String?,
) {
    val message: String
        get() = if (backupFileName != null) {
            "${Brand.NAME} couldn't load $fileName, so it started with defaults. The unreadable file was backed up as $backupFileName."
        } else {
            "${Brand.NAME} couldn't load $fileName, so it started with defaults. The file couldn't be backed up, so saving is disabled for it."
        }
}

internal object ProfileLoadFailures {
    private var failures by mutableStateOf<List<ProfileLoadFailure>>(emptyList())

    val active: List<ProfileLoadFailure>
        get() = failures

    fun report(failure: ProfileLoadFailure) {
        failures = failures.filterNot { it.fileName == failure.fileName } + failure
    }

    fun dismiss(fileName: String) {
        failures = failures.filterNot { it.fileName == fileName }
    }

    internal fun clear() {
        failures = emptyList()
    }
}

@Composable
internal fun ProfileLoadBanners(modifier: Modifier = Modifier, side: Dp = Space.Xl) {
    val failures = ProfileLoadFailures.active
    if (failures.isEmpty()) return
    Column(modifier.fillMaxWidth()) {
        failures.forEach { failure ->
            BannerBar(
                words = failure.message,
                icon = OctoIcons.Info,
                side = side,
                onClose = { ProfileLoadFailures.dismiss(failure.fileName) },
            )
        }
    }
}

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

internal class ProfileFile(
    private val path: Path,
    private val timestamp: () -> String = ::corruptTimestamp,
    private val onLoadFailure: ((ProfileLoadFailure) -> Unit)? = null,
) {
    var loadFailed = false
        private set

    var corruptBackup: Path? = null
        private set

    // Only block saving if the unreadable original could not be moved aside safely.
    val saveBlocked: Boolean
        get() = loadFailed && corruptBackup == null

    fun <T> load(default: T, decode: (String) -> T): T {
        return try {
            decode(Files.readString(path))
        } catch (failure: Exception) {
            if (failure is NoSuchFileException && Files.notExists(path, NOFOLLOW_LINKS)) return default
            loadFailed = true
            corruptBackup = backupCorruptFile()
            val backupName = corruptBackup?.fileName?.toString()
            // Decoder errors can contain the settings text, including the API key.
            if (backupName != null) {
                System.err.println("ter0music: could not load ${path.fileName} (${failure.javaClass.simpleName}). Backed up to $backupName and started with defaults.")
            } else {
                System.err.println("ter0music: could not load ${path.fileName} (${failure.javaClass.simpleName}) and could not back it up. Saving is disabled for this file until restart.")
            }
            onLoadFailure?.invoke(ProfileLoadFailure(path.fileName.toString(), backupName))
            default
        }
    }

    fun write(text: String) {
        if (saveBlocked) throw IOException("Saving ${path.fileName} is disabled after a load failure")
        writeSafely(path, text)
    }

    private fun backupCorruptFile(): Path? {
        if (!Files.isRegularFile(path, NOFOLLOW_LINKS)) return null
        val stamp = timestamp()
        val base = "${path.fileName}.corrupt-$stamp"
        for (attempt in 0..99) {
            val candidateName = if (attempt == 0) base else "$base-$attempt"
            val candidate = path.resolveSibling(candidateName)
            if (Files.exists(candidate, NOFOLLOW_LINKS)) continue
            return try {
                Files.move(path, candidate)
                candidate
            } catch (_: FileAlreadyExistsException) {
                continue
            } catch (_: Exception) {
                null
            }
        }
        return null
    }
}
