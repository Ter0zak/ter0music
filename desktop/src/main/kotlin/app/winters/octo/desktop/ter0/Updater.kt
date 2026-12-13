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
import java.nio.file.Files
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.HexFormat
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

// Only the installed copy checks GitHub. Download and verify before quitting.
object Updater {
    const val REPO = "Ter0zak/ter0music"

    // Quits the app the way the tray's Quit does; set where the window is made.
    var quit: () -> Unit = {}

    internal data class Release(val tag: String, val sha256: String) {
        val folder = "ter0music-${tag.removePrefix("ter0-v")}-linux-x64"
        val url = "https://github.com/$REPO/releases/download/$tag/$folder.tar.gz"
    }

    internal var newest by mutableStateOf<Release?>(null)
        private set
    var downloading by mutableStateOf(false)
        private set

    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
            .followSslRedirects(false).build()
    }

    // The running app's own launcher when it's the installed copy.
    private fun installed(): String? = Ter0Restart.launcher()?.takeIf { it.contains("/.local/opt/ter0music/") }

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

    internal fun parseRelease(body: String): Release? {
        val release = Json.parseToJsonElement(body).jsonObject
        val tag = release["tag_name"]?.jsonPrimitive?.content ?: return null
        if (!tag.matches(Regex("""ter0-v[0-9]+[.][0-9]+[.][0-9]+"""))) return null
        val name = "ter0music-${tag.removePrefix("ter0-v")}-linux-x64.tar.gz"
        val asset = release["assets"]?.jsonArray?.singleOrNull { it.jsonObject["name"]?.jsonPrimitive?.content == name }
        val digest = asset?.jsonObject?.get("digest")?.jsonPrimitive?.content ?: return null
        if (!digest.matches(Regex("sha256:[0-9a-f]{64}"))) return null
        return Release(tag, digest.substringAfter(':'))
    }

    private fun request(url: String) = http.newCall(
        Request.Builder().url(url).header("User-Agent", "ter0music").build(),
    ).execute()

    internal fun latestRelease(): Release? = runCatching {
        request("https://api.github.com/repos/$REPO/releases/latest").use {
            if (it.isSuccessful) parseRelease(it.body.string()) else null
        }
    }.getOrNull()

    @Composable
    fun Follow() {
        if (!Brand.UPDATER || installed() == null) return
        LaunchedEffect(Unit) {
            val current = System.getProperty("octo.version").orEmpty()
            while (true) {
                val release = withContext(Dispatchers.IO) { latestRelease() }
                newest = release?.takeIf { isNewer(it.tag, current) }
                delay(6 * 60 * 60 * 1000L)
            }
        }
    }

    internal fun download(release: Release, archive: File) {
        val digest = MessageDigest.getInstance("SHA-256")
        request(release.url).use { response ->
            check(response.isSuccessful)
            DigestInputStream(response.body.byteStream(), digest).use { input ->
                archive.outputStream().use { input.copyTo(it) }
            }
        }
        check(HexFormat.of().formatHex(digest.digest()) == release.sha256)
    }

    // Pass paths as arguments so spaces and shell characters stay literal.
    internal val script = """
        while kill -0 "$1" 2>/dev/null; do sleep 0.3; done
        bash "$2/$3/install.sh"
        rm -rf -- "$2"
        MALLOC_ARENA_MAX=2 exec "$4"
    """.trimIndent()

    private fun prepare(release: Release, launcher: String) {
        val tmp = Files.createTempDirectory("ter0music-update-").toFile()
        try {
            val archive = File(tmp, "update.tar.gz")
            download(release, archive)
            val log = File(System.getProperty("user.home"), ".cache/ter0music-update.log")
            log.parentFile.mkdirs()
            val unpack = ProcessBuilder("tar", "-xzf", archive.path, "-C", tmp.path)
                .redirectErrorStream(true).redirectOutput(log).start()
            check(unpack.waitFor() == 0 && File(tmp, "${release.folder}/install.sh").isFile)
            val setsid = File("/usr/bin/setsid").takeIf { it.canExecute() }?.path
            ProcessBuilder(listOfNotNull(setsid, "sh", "-c", script, "ter0music-update",
                ProcessHandle.current().pid().toString(), tmp.path, release.folder, launcher))
                .redirectErrorStream(true).redirectOutput(log).start()
        } catch (e: Exception) {
            tmp.deleteRecursively()
            throw e
        }
    }

    internal fun updateNow(app: AppState, release: Release) {
        val launcher = installed() ?: return
        if (downloading) return
        downloading = true
        app.scope.launch {
            val ready = withContext(Dispatchers.IO) { runCatching { prepare(release, launcher) }.isSuccess }
            if (ready) quit() else {
                downloading = false
                app.notice = "Couldn't download or verify the update. Try again later."
            }
        }
    }
}

// The title bar's Update button, while a newer version is out.
@Composable
fun TitleUpdateButton(app: AppState) {
    val release = Updater.newest ?: return
    val tag = release.tag
    var anchor by remember { mutableStateOf(IntRect.Zero) }
    val version = tag.removePrefix("ter0-v")
    Box(Modifier.onGloballyPositioned { anchor = it.windowRect() }) {
        GlazeCapsule(OctoIcons.Download, if (Updater.downloading) "Downloading…" else "Update", {
            app.popups.showUnder(anchor, width = FrameSize.Menu) { close ->
                MenuTitle("ter0music $version is out")
                MenuRow("Update and restart", { close(); Updater.updateNow(app, release) }, OctoIcons.Download, detail = "About a minute")
                MenuRow("What's new", { close(); app.openUrl("https://github.com/${Updater.REPO}/releases/tag/$tag") }, OctoIcons.Info)
                MenuRow("Later", { close() }, OctoIcons.Close)
            }
        }, enabled = !Updater.downloading, height = ControlHeight.M)
    }
}
