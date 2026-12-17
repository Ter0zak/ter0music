package app.winters.octo.desktop.ter0

import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import kotlin.test.assertFailsWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SafePersistenceTest {
    @get:Rule
    val temp = TemporaryFolder()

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
        profile.write("42")
        profile.write("43")
        assertEquals(43, profile.load(0, String::toInt))
    }

    @Test
    fun corruptFileUsesDefaultsAndBlocksSaving() {
        val target = temp.newFile("corrupt.json").toPath()
        Files.writeString(target, "broken")
        val profile = ProfileFile(target)
        assertEquals(0, profile.load(0, String::toInt))
        assertTrue(profile.loadFailed)
        assertFailsWith<IOException> { profile.write("42") }
        assertEquals("broken", Files.readString(target))
    }

    @Test
    fun anUnreadablePathIsNotTreatedAsMissing() {
        val target = temp.newFolder("settings.json").toPath()
        val profile = ProfileFile(target)
        assertEquals(0, profile.load(0, String::toInt))
        assertTrue(profile.loadFailed)
        assertFailsWith<IOException> { profile.write("42") }
        assertTrue(Files.isDirectory(target))
    }
}
