package app.winters.octo.desktop.ter0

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
        assertEquals("https://github.com/Ter0zak/ter0music/releases/download/ter0-v1.2.4/ter0music-1.2.4-linux-x64.tar.gz", release.url)
        assertNull(Updater.parseRelease(metadata.replace("linux-x64", "linux-arm64")))
        assertNull(Updater.parseRelease(metadata.replace("v1.2.4", "v1.2.5")))
        assertNull(Updater.parseRelease(metadata.replace(hash, "bad")))
        assertNull(Updater.parseRelease(metadata.replace("ter0-v", "other-v")))
    }

    @Test
    fun installsAndRestartsWithSpacesInPaths() {
        val tmp = folder.newFolder("update files")
        val release = File(tmp, "release").apply { mkdir() }
        val marker = folder.newFile()
        File(release, "install.sh").writeText("echo installed > \"\$MARKER\"")
        val launcher = folder.newFile("test launcher")
        launcher.writeText("#!/bin/sh\necho restarted >> \"\$MARKER\"\n")
        assertTrue(launcher.setExecutable(true))
        assertTrue(Updater.script.startsWith("while kill -0"))
        val command = ProcessBuilder("sh", "-c", Updater.script, "test", "99999999", tmp.path, release.name, launcher.path)
        command.environment()["MARKER"] = marker.path
        assertEquals(0, command.start().waitFor())
        assertEquals(listOf("installed", "restarted"), marker.readLines())
    }

    @Test
    fun publicDownloadMatchesGitHubDigest() {
        assumeTrue(System.getenv("TER0_PUBLIC_DOWNLOAD") == "1")
        val release = checkNotNull(Updater.latestRelease())
        Updater.download(release, folder.newFile())
    }
}
