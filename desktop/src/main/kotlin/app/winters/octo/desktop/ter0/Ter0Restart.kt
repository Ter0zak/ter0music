package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.AppState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Both the tray and updater must start a fresh jpackage launcher. An inherited
// _JPACKAGE_LAUNCHER makes it skip setup and start Java without a main class.
object Ter0Restart {
    fun launcher(path: String? = System.getProperty("jpackage.app-path")): String? =
        path?.takeIf { File(it).canExecute() }

    private var pending = false

    fun restart(app: AppState, raise: () -> Unit, quit: () -> Unit) {
        if (pending || Updater.busy != null) return
        pending = true
        app.scope.launch {
            val ready = withContext(Dispatchers.IO) {
                runCatching { handoff(checkNotNull(launcher())) }.isSuccess
            }
            if (ready) quit() else {
                pending = false
                raise()
                app.passingNotice("Couldn't start the restart helper. Please quit and reopen ter0music.")
            }
        }
    }

    // Keep shell arguments literal, including paths with spaces. The helper
    // outlives the player and waits for its single-instance lock to be released.
    internal val script = """
        unset _JPACKAGE_LAUNCHER TER0_UPDATE_RESULT
        while kill -0 "$1" 2>/dev/null; do sleep 0.2; done
        if [ -n "$4" ]; then
            if bash "$4/$5/install.sh" >> "$3" 2>&1; then
                export TER0_UPDATE_RESULT="$6"
            else
                export TER0_UPDATE_RESULT=failed
            fi
            rm -rf -- "$4"
        fi
        echo "Starting ter0music" >> "$3"
        export MALLOC_ARENA_MAX=2
        exec "$2"
    """.trimIndent()

    internal fun log(): File {
        val cache = System.getenv("XDG_CACHE_HOME")?.takeIf { it.isNotBlank() }
            ?: File(System.getProperty("user.home"), ".cache").path
        return File(cache, "ter0music-update.log").also { it.parentFile.mkdirs() }
    }

    internal fun handoff(launcher: String, tmp: File? = null, release: Updater.Release? = null) {
        val log = log()
        val args = listOf("/bin/sh", "-c", script, "ter0music-restart", ProcessHandle.current().pid().toString(),
            launcher, log.path, tmp?.path.orEmpty(), release?.folder.orEmpty(), release?.tag?.removePrefix("ter0-v").orEmpty())
        // Start outside Plasma's original unit. Preserve the display and any
        // sandbox directories without forwarding the entire process environment.
        val runner = File("/usr/bin/systemd-run")
        if (runner.canExecute()) {
            val session = listOf("HOME", "DISPLAY", "XAUTHORITY", "WAYLAND_DISPLAY", "XDG_CONFIG_HOME",
                "XDG_DATA_HOME", "XDG_CACHE_HOME", "XDG_STATE_HOME", "OCTO_PROFILE_DIR")
                .filter { System.getenv(it) != null }.map { "--setenv=$it" }
            val command = listOf(runner.path, "--user", "--quiet", "--collect", "--service-type=exec",
                "--unit=app-ter0music@${ProcessHandle.current().pid()}.service", "--description=ter0music",
                "--expand-environment=no") + session + "--" + args
            val process = runCatching {
                ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log).start()
            }.getOrNull()
            if (process != null && process.waitFor() == 0) return
        }
        val setsid = File("/usr/bin/setsid").takeIf { it.canExecute() }?.path
        ProcessBuilder(listOfNotNull(setsid) + args).directory(File("/"))
            .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
    }
}
