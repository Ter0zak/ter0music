package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.settings.DesktopOs
import app.winters.octo.desktop.settings.currentOs
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdaterTest {
    @get:Rule val folder = TemporaryFolder()

    private val hash = "a".repeat(64)
    private val metadata = """
        {"tag_name":"ter0-v1.2.4","assets":[{"name":"notes.txt"},
        {"name":"ter0music-1.2.4-linux-x64.tar.gz","digest":"sha256:$hash"}]}
    """.trimIndent()

    @Test
    fun pinsTheExactLinuxAsset() {
        val release = checkNotNull(Updater.parseRelease(metadata))
        assertEquals(hash, release.sha256)
        assertEquals("https://github.com/Ter0zak/zer0play/releases/download/ter0-v1.2.4/ter0music-1.2.4-linux-x64.tar.gz", release.url)
        assertNull(Updater.parseRelease(metadata.replace("linux-x64", "linux-arm64")))
        assertNull(Updater.parseRelease(metadata.replace("v1.2.4", "v1.2.5")))
        assertNull(Updater.parseRelease(metadata.replace(hash, "bad")))
        assertNull(Updater.parseRelease(metadata.replace("ter0-v", "other-v")))
    }

    @Test
    fun installsAndRestartsWithSpacesInPaths() = handoff(true)

    @Test
    fun failedInstallerReopensThePreviousVersion() = handoff(false)

    @Test
    fun onlyTheExpectedVersionGetsASuccessNotice() {
        assertNull(Updater.resultMessage(null, "1.2.5"))
        assertEquals("Updated to 1.2.5", Updater.resultMessage("1.2.5", "1.2.5"))
        assertTrue(Updater.resultMessage("1.2.5", "1.2.4")!!.contains("failed"))
    }

    private fun handoff(success: Boolean) {
        assumeTrue(currentOs() == DesktopOs.Linux)
        val tmp = folder.newFolder("update files")
        val release = File(tmp, "release").apply { mkdir() }
        val marker = folder.newFile()
        File(release, "install.sh").writeText(if (success) "exit 0" else "exit 1")
        val launcher = folder.newFile("test launcher")
        launcher.writeText("#!/bin/sh\ntest -z \"\$_JPACKAGE_LAUNCHER\" || exit 2\necho \"\$TER0_UPDATE_RESULT\" >> \"\$MARKER\"\n")
        assertTrue(launcher.setExecutable(true))
        val command = ProcessBuilder("sh", "-c", Ter0Restart.script, "test", "99999999", launcher.path,
            folder.newFile().path, tmp.path, release.name, "1.2.5")
        command.environment()["_JPACKAGE_LAUNCHER"] = "old launcher"
        command.environment()["MARKER"] = marker.path
        assertEquals(0, command.start().waitFor())
        assertEquals(listOf(if (success) "1.2.5" else "failed"), marker.readLines())
    }

    @Test
    fun publicDownloadMatchesGitHubDigest() {
        assumeTrue(System.getenv("TER0_PUBLIC_DOWNLOAD") == "1")
        val release = checkNotNull(Updater.latestRelease())
        Updater.download(release, folder.newFile())
    }
}
