package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.system.AwtFilePicker
import app.winters.octo.desktop.system.FilePicker
import app.winters.octo.desktop.system.FileRequest
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Plasma's own file window (Qt, with its places and previews) through
// kdialog, in place of Java's GTK-looking one. Where kdialog isn't there,
// or fails, Java's as before.
object KdeFilePicker : FilePicker {
    private val kdialog: String? by lazy {
        System.getenv("PATH").orEmpty().split(File.pathSeparator).map { File(it, "kdialog") }.firstOrNull { it.canExecute() }?.path
    }

    fun offered(): Boolean = kdialog != null

    override suspend fun choose(request: FileRequest): File? {
        val tool = kdialog ?: return AwtFilePicker.choose(request)
        val answer = withContext(Dispatchers.IO) {
            runCatching {
                // With the listener's own settings folders (the run script points
                // ter0music's elsewhere), so the window wears their Plasma theme.
                val process = ProcessBuilder(kdialogCommand(tool, request)).apply {
                    environment().keys.removeAll(setOf("XDG_CONFIG_HOME", "XDG_DATA_HOME", "XDG_CACHE_HOME", "XDG_STATE_HOME"))
                }.start()
                val path = process.inputStream.bufferedReader().readText().trim()
                process.waitFor(30, TimeUnit.MINUTES)
                when (process.exitValue()) {
                    0 -> Answer(path.takeIf(String::isNotEmpty)?.let(::File))
                    // Cancelled.
                    1 -> Answer(null)
                    else -> null
                }
            }.getOrNull()
        }
        // kdialog didn't run: Java's window instead.
        return if (answer == null) AwtFilePicker.choose(request) else answer.file
    }

    private class Answer(val file: File?)
}

// kdialog's words for a request: open or save, where to start, which
// files, and the window's title.
fun kdialogCommand(tool: String, request: FileRequest): List<String> {
    val start = when {
        request.suggested != null -> File(request.folder ?: File(System.getProperty("user.home")), request.suggested).path
        request.folder != null -> request.folder.path
        else -> System.getProperty("user.home")
    }
    val filter = request.extensions.takeIf { it.isNotEmpty() }?.joinToString(" ", postfix = ")", prefix = "Files (") { "*.$it" }
    return buildList {
        add(tool)
        when {
            request.directory -> { add("--getexistingdirectory"); add(start) }
            request.save -> { add("--getsavefilename"); add(start); filter?.let(::add) }
            else -> { add("--getopenfilename"); add(start); filter?.let(::add) }
        }
        add("--title")
        add(request.title)
    }
}
