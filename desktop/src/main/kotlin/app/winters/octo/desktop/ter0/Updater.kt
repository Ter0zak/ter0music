package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import app.winters.octo.design.DesktopType
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.Space
import app.winters.octo.design.Spinner
import app.winters.octo.design.Txt
import app.winters.octo.desktop.pages.ActionRow
import app.winters.octo.desktop.pages.SettingsCard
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
    const val REPO = "Ter0zak/zer0play"

    // Quits the app the way the tray's Quit does; set where the window is made.
    var quit: () -> Unit = {}

    internal data class Release(val tag: String, val sha256: String, val folder: String) {
        val version = tagVersion(tag)
        val url = "https://github.com/$REPO/releases/download/$tag/$folder.tar.gz"
    }

    internal var newest by mutableStateOf<Release?>(null)
        private set
    private var checking by mutableStateOf(false)
    private var status by mutableStateOf("Check GitHub for a newer release.")
    internal var busy by mutableStateOf<String?>(null)
        private set

    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
            .followSslRedirects(false).build()
    }

    // The running app's own launcher when it's the installed copy.
    private fun installed(): String? = Ter0Restart.launcher()?.takeIf { it.contains("/.local/opt/ter0music/") }

    private val releaseTag = Regex("""(?:zer0play-v|ter0-v|v)([0-9]+[.][0-9]+[.][0-9]+)""")
    private val digestPattern = Regex("sha256:[0-9a-f]{64}")

    private fun tagVersion(tag: String): String = when {
        tag.startsWith("zer0play-v") -> tag.removePrefix("zer0play-v")
        tag.startsWith("ter0-v") -> tag.removePrefix("ter0-v")
        else -> tag.removePrefix("v")
    }

    fun versionOf(tag: String): List<Int>? =
        tagVersion(tag).split('.').map { it.toIntOrNull() ?: return null }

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
        val version = releaseTag.matchEntire(tag)?.groupValues?.get(1) ?: return null
        val assets = release["assets"]?.jsonArray ?: return null
        for (prefix in listOf("zer0play", "ter0music")) {
            val folder = "$prefix-$version-linux-x64"
            val asset = assets.singleOrNull { it.jsonObject["name"]?.jsonPrimitive?.content == "$folder.tar.gz" }
            val digest = asset?.jsonObject?.get("digest")?.jsonPrimitive?.content ?: continue
            if (digest.matches(digestPattern)) return Release(tag, digest.substringAfter(':'), folder)
        }
        return null
    }

    private fun request(url: String) = http.newCall(
        Request.Builder().url(url).header("User-Agent", "ter0music").build(),
    ).execute()

    internal fun latestRelease(): Release? = runCatching {
        request("https://api.github.com/repos/$REPO/releases/latest").use {
            if (it.isSuccessful) parseRelease(it.body.string()) else null
        }
    }.getOrNull()

    private suspend fun checkNow() {
        if (checking || busy != null) return
        checking = true
        try {
            val release = withContext(Dispatchers.IO) { latestRelease() }
            if (release == null) {
                status = "Couldn't check GitHub. Try again later."
                return
            }
            newest = release.takeIf { isNewer(it.tag, System.getProperty("octo.version").orEmpty()) }
            status = if (newest == null) "You're up to date." else "Version ${release.version} is available."
        } finally {
            checking = false
        }
    }

    @Composable
    fun About(app: AppState) {
        val available = newest
        val installed = installed() != null
        SettingsCard("Updates", OctoIcons.Upgrade) {
            ActionRow("New versions", if (installed) status else "Start the installed copy to check for updates.",
                if (checking) "Checking…" else "Check now", { app.scope.launch { checkNow() } },
                enabled = installed && !checking && busy == null)
            if (available != null) {
                ActionRow("Update ready", null, busy ?: "Update and restart",
                    { updateNow(app, available) }, enabled = busy == null && !checking, stable = "Update ready")
            }
        }
    }

    private var notified = false

    internal fun resultMessage(result: String?, current: String): String? = when {
        result.isNullOrBlank() -> null
        result == current -> "Updated to $current"
        else -> "Update failed. Still running $current."
    }

    @Composable
    fun Follow(app: AppState) {
        if (!Brand.UPDATER || installed() == null) return
        LaunchedEffect(Unit) {
            if (!notified) {
                notified = true
                resultMessage(System.getenv("TER0_UPDATE_RESULT"), System.getProperty("octo.version").orEmpty())
                    ?.let { app.passingNotice(it) }
            }
            while (true) {
                checkNow()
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

    private suspend fun prepare(release: Release, launcher: String) {
        val tmp = Files.createTempDirectory("ter0music-update-").toFile()
        try {
            val archive = File(tmp, "update.tar.gz")
            download(release, archive)
            withContext(Dispatchers.Main) { busy = "Installing…" }
            val log = Ter0Restart.log()
            val unpack = ProcessBuilder("tar", "-xzf", archive.path, "-C", tmp.path)
                .redirectErrorStream(true).redirectOutput(log).start()
            check(unpack.waitFor() == 0 && File(tmp, "${release.folder}/install.sh").isFile)
            Ter0Restart.handoff(launcher, tmp, release)
        } catch (e: Exception) {
            tmp.deleteRecursively()
            throw e
        }
    }

    internal fun updateNow(app: AppState, release: Release) {
        val launcher = installed() ?: return
        if (busy != null) return
        busy = "Downloading…"
        app.scope.launch {
            val ready = withContext(Dispatchers.IO) { runCatching { prepare(release, launcher) }.isSuccess }
            if (ready) quit() else {
                busy = null
                app.passingNotice("Couldn't prepare the update. Try again later.")
            }
        }
    }
}

// The title bar's Update button, while a newer version is out.
@Composable
fun TitleUpdateButton(app: AppState) {
    Updater.busy?.let { label ->
        Row(Modifier.padding(horizontal = Space.L), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.M)) {
            Spinner(size = IconSize.Table, color = OctoColors.Accent)
            Txt(label, DesktopType.emphasis, OctoColors.TextSecondary)
        }
        return
    }
    val release = Updater.newest ?: return
    val tag = release.tag
    var anchor by remember { mutableStateOf(IntRect.Zero) }
    Box(Modifier.onGloballyPositioned { anchor = it.windowRect() }) {
        GlazeCapsule(OctoIcons.Download, "Update", {
            app.popups.showUnder(anchor, width = FrameSize.Menu) { close ->
                MenuTitle("${Brand.NAME} ${release.version} is out")
                MenuRow("Update and restart", { close(); Updater.updateNow(app, release) }, OctoIcons.Download, detail = "About a minute")
                MenuRow("What's new", { close(); app.openUrl("https://github.com/${Updater.REPO}/releases/tag/$tag") }, OctoIcons.Info)
                MenuRow("Later", { close() }, OctoIcons.Close)
            }
        }, height = ControlHeight.M)
    }
}
