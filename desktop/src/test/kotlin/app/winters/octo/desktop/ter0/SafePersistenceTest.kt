package app.winters.octo.desktop.ter0

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import app.winters.octo.design.ArrowKeys
import app.winters.octo.design.FocusVisibility
import app.winters.octo.design.ProvideOctoTheme
import app.winters.octo.design.ProvideWindowLook
import app.winters.octo.desktop.settings.AppSettings
import app.winters.octo.desktop.ui.paletteFor
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import javax.swing.SwingUtilities
import kotlin.test.assertFailsWith
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SafePersistenceTest {
    @get:Rule
    val temp = TemporaryFolder()

    @After
    fun clearFailures() {
        ProfileLoadFailures.clear()
    }

    @Test
    fun failedReplacementKeepsOriginalAndCleansTemp() {
        val target = temp.newFile("existing.json").toPath()
        Files.writeString(target, "existing")

        assertFailsWith<IOException> {
            writeSafely(target, "replacement") { from, to, options ->
                assertEquals(target.parent, from.parent)
                assertEquals("existing", Files.readString(to))
                assertEquals("replacement", Files.readString(from))
                if (ATOMIC_MOVE in options) throw AtomicMoveNotSupportedException(from.toString(), to.toString(), "test")
                assertEquals(listOf(REPLACE_EXISTING), options.toList())
                throw IOException("replacement failed")
            }
        }
        assertEquals("existing", Files.readString(target))
        assertEquals(listOf("existing.json"), temp.root.list()!!.toList())
    }

    @Test
    fun missingFileUsesDefaultsAndCanBeSaved() {
        val target = temp.root.toPath().resolve("new.json")
        val profile = ProfileFile(target)
        assertEquals(0, profile.load(0, String::toInt))
        assertFalse(profile.loadFailed)
        assertFalse(profile.saveBlocked)
        assertNull(profile.corruptBackup)
        profile.write("42")
        profile.write("43")
        assertEquals(43, profile.load(0, String::toInt))
    }

    @Test
    fun corruptFileIsBackedUpWithTimestampAndAllowsFreshSave() {
        val target = temp.newFile("corrupt.json").toPath()
        Files.writeString(target, "broken")
        val reported = mutableListOf<ProfileLoadFailure>()
        val profile = ProfileFile(
            path = target,
            timestamp = { "20261217-043000" },
            onLoadFailure = reported::add,
        )

        assertEquals(0, profile.load(0, String::toInt))
        assertTrue(profile.loadFailed)
        assertFalse(profile.saveBlocked)
        assertTrue(Files.notExists(target))

        val backup = profile.corruptBackup
        assertNotNull(backup)
        assertEquals("corrupt.json.corrupt-20261217-043000", backup!!.fileName.toString())
        assertEquals("broken", Files.readString(backup))
        assertEquals(
            listOf(ProfileLoadFailure("corrupt.json", "corrupt.json.corrupt-20261217-043000")),
            reported,
        )

        // New changes can now be saved cleanly without failing on future launches.
        profile.write("42")
        assertEquals("42", Files.readString(target))
        assertEquals("broken", Files.readString(backup))

        val nextLaunch = ProfileFile(target)
        assertEquals(42, nextLaunch.load(0, String::toInt))
        assertFalse(nextLaunch.loadFailed)
    }

    @Test
    fun corruptBackupDoesNotOverwriteExistingBackup() {
        val target = temp.newFile("corrupt.json").toPath()
        Files.writeString(target, "broken-second")
        val existingBackup = temp.newFile("corrupt.json.corrupt-20261217-043000").toPath()
        Files.writeString(existingBackup, "broken-first")

        val profile = ProfileFile(target, timestamp = { "20261217-043000" })
        assertEquals(0, profile.load(0, String::toInt))
        assertTrue(profile.loadFailed)
        val backup = profile.corruptBackup
        assertNotNull(backup)
        assertEquals("corrupt.json.corrupt-20261217-043000-1", backup!!.fileName.toString())
        assertEquals("broken-second", Files.readString(backup))
        assertEquals("broken-first", Files.readString(existingBackup))
    }

    @Test
    fun anUnreadablePathIsNotTreatedAsMissing() {
        val target = temp.newFolder("settings.json").toPath()
        val reported = mutableListOf<ProfileLoadFailure>()
        val profile = ProfileFile(target, onLoadFailure = reported::add)
        assertEquals(0, profile.load(0, String::toInt))
        assertTrue(profile.loadFailed)
        assertTrue(profile.saveBlocked)
        assertNull(profile.corruptBackup)
        assertEquals(listOf(ProfileLoadFailure("settings.json", null)), reported)
        assertFailsWith<IOException> { profile.write("42") }
        assertTrue(Files.isDirectory(target))
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun profileLoadBannerShowsBackupNoticeAndDismisses() {
        val target = temp.newFile("ter0.json").toPath()
        Files.writeString(target, "{ invalid")
        val profile = ProfileFile(
            path = target,
            timestamp = { "20261217-043000" },
            onLoadFailure = ProfileLoadFailures::report,
        )
        assertEquals(0, profile.load(0, String::toInt))

        lateinit var scene: ImageComposeScene
        SwingUtilities.invokeAndWait {
            scene = ImageComposeScene(width = 760, height = 120, density = Density(1f)) {
                ProvideOctoTheme(paletteFor(AppSettings(), deviceDark = false)) {
                    ProvideWindowLook(reduceMotion = true, focus = FocusVisibility(), arrows = ArrowKeys()) {
                        ProfileLoadBanners()
                    }
                }
            }
        }
        try {
            SwingUtilities.invokeAndWait { scene.render() }
            val expected = ProfileLoadFailure("ter0.json", "ter0.json.corrupt-20261217-043000").message
            fun collectNodes(node: SemanticsNode): List<SemanticsNode> =
                listOf(node) + node.children.flatMap(::collectNodes)
            fun allNodes(): List<SemanticsNode> {
                var nodes: List<SemanticsNode> = emptyList()
                SwingUtilities.invokeAndWait {
                    nodes = scene.semanticsOwners.flatMap { collectNodes(it.rootSemanticsNode) }
                }
                return nodes
            }
            fun allText(): List<String> = allNodes().flatMap { node ->
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
            }

            assertTrue("Banner text should explain the backup: ${allText()}", expected in allText())
            val dismiss = allNodes().first {
                it.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("Dismiss") == true
            }
            SwingUtilities.invokeAndWait {
                dismiss.config[SemanticsActions.OnClick].action?.invoke()
                scene.render()
            }
            assertTrue("Banner should dismiss on click", ProfileLoadFailures.active.isEmpty())
            assertTrue("No banner text after dismiss: ${allText()}", allText().isEmpty())
        } finally {
            SwingUtilities.invokeAndWait { scene.close() }
        }
    }
}
