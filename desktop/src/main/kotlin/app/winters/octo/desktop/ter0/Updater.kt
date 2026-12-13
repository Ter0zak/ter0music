package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntRect
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.FrameSize
import app.winters.octo.design.GlazeCapsule
import app.winters.octo.design.MenuRow
import app.winters.octo.design.MenuTitle
import app.winters.octo.design.OctoIcons
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.ui.windowRect
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// Updates from the app itself: it asks GitHub (through the `gh` app, signed
// in, as the repo is private) for the newest release now and every few
// hours; when there's a newer one, an Update button shows in the title bar.
// Clicking it quits ter0music, and a small script then downloads the
// release, runs its install.sh, and starts the new version. Only for the
// installed copy (~/.local/opt/ter0music), never a development build.
object Updater {
    const val REPO = "Ter0zak/ter0music"

    // Quits the app the way the tray's Quit does; set where the window is made.
    var quit: () -> Unit = {}

    var newest by mutableStateOf<String?>(null)
        private set

    private val gh: String? by lazy {
        System.getenv("PATH").orEmpty().split(File.pathSeparator).map { File(it, "gh") }.firstOrNull { it.canExecute() }?.path
    }

    // The running app's own launcher when it's the installed copy.
    private fun installed(): String? = Ter0Restart.launcher()?.takeIf { it.contains("/.local/opt/ter0music/") }

    val offered: Boolean get() = gh != null && installed() != null

    // "ter0-v1.2.0" → [1, 2, 0].
    fun versionOf(tag: String): List<Int>? = tag.removePrefix("ter0-v").removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }.takeIf { it.isNotEmpty() }

    fun isNewer(tag: String, current: String): Boolean {
        val a = versionOf(tag) ?: return false
        val b = versionOf(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun latestTag(): String? = runCatching {
        val p = ProcessBuilder(gh!!, "release", "view", "--repo", REPO, "--json", "tagName", "-q", ".tagName").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText().trim()
        if (p.waitFor(30, TimeUnit.SECONDS) && p.exitValue() == 0) out.lines().lastOrNull()?.trim() else null
    }.getOrNull()

    @Composable
    fun Follow() {
        if (!Brand.UPDATER || !offered) return
        LaunchedEffect(Unit) {
            val current = System.getProperty("octo.version").orEmpty()
            while (true) {
                val tag = withContext(Dispatchers.IO) { latestTag() }
                newest = tag?.takeIf { isNewer(it, current) }
                delay(6 * 60 * 60 * 1000L)
            }
        }
    }

    // The script that runs once the app has quit.
    fun script(pid: Long, gh: String, launcher: String, log: String): String = """
        while kill -0 $pid 2>/dev/null; do sleep 0.3; done
        {
          tmp=${'$'}(mktemp -d) &&
          "$gh" release download --repo $REPO --pattern 'ter0music-*-linux-x64.tar.gz' --dir "${'$'}tmp" &&
          tar -C "${'$'}tmp" -xzf "${'$'}tmp"/ter0music-*-linux-x64.tar.gz &&
          sh "${'$'}tmp"/ter0music-*-linux-x64/install.sh
          rm -rf "${'$'}tmp"
        } > "$log" 2>&1
        MALLOC_ARENA_MAX=2 exec "$launcher"
    """.trimIndent()

    // Starts the update and quits; false when it can't.
    fun updateNow(): Boolean = runCatching {
        val launcher = installed() ?: return false
        val log = File(System.getProperty("user.home"), ".cache/ter0music-update.log").path
        val setsid = File("/usr/bin/setsid").takeIf { it.canExecute() }?.path
        ProcessBuilder(listOfNotNull(setsid, "sh", "-c", script(ProcessHandle.current().pid(), gh!!, launcher, log))).start()
        quit()
        true
    }.getOrElse {
        System.err.println("ter0music: could not start the update: $it")
        false
    }
}

// The title bar's Update button, while a newer version is out.
@Composable
fun TitleUpdateButton(app: AppState) {
    val tag = Updater.newest ?: return
    var anchor by remember { mutableStateOf(IntRect.Zero) }
    val version = tag.removePrefix("ter0-v")
    Box(Modifier.onGloballyPositioned { anchor = it.windowRect() }) {
        GlazeCapsule(OctoIcons.Download, "Update", {
            app.popups.showUnder(anchor, width = FrameSize.Menu) { close ->
                MenuTitle("ter0music $version is out")
                MenuRow("Update and restart", { close(); if (!Updater.updateNow()) app.notice = "The update couldn't start." }, OctoIcons.Download, detail = "About a minute")
                MenuRow("What's new", { close(); app.openUrl("https://github.com/${Updater.REPO}/releases/tag/$tag") }, OctoIcons.Info)
                MenuRow("Later", { close() }, OctoIcons.Close)
            }
        }, height = ControlHeight.M)
    }
}
