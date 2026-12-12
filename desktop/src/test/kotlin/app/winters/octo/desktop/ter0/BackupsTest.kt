package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.PlaylistFolder
import app.winters.octo.subsonic.PlaylistPlace
import app.winters.octo.subsonic.Playlist
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class BackupsTest {
    private var before = LocalFolderSave()

    @Before
    fun inMemory() {
        LocalFolders.keep = false
        Ter0Settings.keep = false
        before = LocalFolders.saved
    }

    @After
    fun back() {
        LocalFolders.saved = before
        LocalFolders.keep = true
        Ter0Settings.keep = true
    }

    // A backup made on one server, read where the playlists have new ids:
    // they are found by name, and one with no match is left out.
    @Test
    fun aBackupFindsItsPlaylistsByName() {
        LocalFolders.saved = LocalFolderSave(
            folders = listOf(PlaylistFolder("f", "K-pop", null, "1")),
            places = listOf(PlaylistPlace("old1", "f"), PlaylistPlace("old2", "f"), PlaylistPlace("same", "f")),
            byHand = setOf("old1"),
        )
        val then = listOf(Playlist("old1", "Gym"), Playlist("old2", "Gone"), Playlist("same", "Chill"))
        val text = Backups.text(Backups.make(then, LocalDate.of(2026, 12, 12)))

        val backup = Backups.read(text)!!
        assertEquals("2026-12-12", backup.made)
        val now = listOf(Playlist("new1", "Gym"), Playlist("same", "Chill"))
        val id = Backups.idsHere(backup, now)
        assertEquals("new1", id("old1"))
        assertEquals("same", id("same"))
        assertNull(id("old2"))
        val here = Backups.foldersHere(backup.folders, id)
        assertEquals(listOf(PlaylistPlace("new1", "f"), PlaylistPlace("same", "f")), here.places)
        assertEquals(setOf("new1"), here.byHand)
        assertEquals(listOf(PlaylistFolder("f", "K-pop", null, "1")), here.folders)
    }

    @Test
    fun somethingElseIsNoBackup() {
        assertNull(Backups.read("""{"app":"feishin","folders":{}}"""))
        assertNull(Backups.read("not json"))
    }
}
