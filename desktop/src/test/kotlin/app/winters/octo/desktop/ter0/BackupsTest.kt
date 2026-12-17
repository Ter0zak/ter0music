package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.PlaylistFolder
import app.winters.octo.subsonic.PlaylistPlace
import app.winters.octo.subsonic.Playlist
import java.time.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class BackupsTest {
    private var before = LocalFolderSave()
    private lateinit var settingsBefore: JsonObject

    @Before
    fun inMemory() {
        LocalFolders.keep = false
        Ter0Settings.keep = false
        before = LocalFolders.saved
        settingsBefore = Ter0Settings.exportForBackup(includeLastFmKey = true)
    }

    @After
    fun back() {
        LocalFolders.saved = before
        Ter0Settings.restore(settingsBefore) { it }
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

    @Test
    fun requiresAppVersionAndPayload() {
        val folders = """"folders":{"folders":[],"places":[]}"""
        for (invalid in listOf(
            "{}",
            """{"version":1,$folders,"names":{}}""",
            """{"app":"ter0music",$folders,"names":{}}""",
            """{"app":"ter0music","version":2,$folders,"names":{}}""",
            """{"app":"ter0music","version":"1",$folders,"names":{}}""",
            """{"app":"another-app","version":1,$folders,"names":{}}""",
            """{"app":"ter0music","version":1,"names":{}}""",
            """{"app":"ter0music","version":1,"folders":{},"names":{}}""",
            """{"app":"ter0music","version":1,$folders}""",
            """{"app":"ter0music","version":1,$folders,"names":{},"settings":{}}""",
        )) {
            assertNull(invalid, Backups.read(invalid))
        }
    }

    @Test
    fun malformedSettingsLeaveFoldersAndSettingsUntouched() {
        val original = LocalFolderSave(folders = listOf(PlaylistFolder("local", "Keep me")))
        LocalFolders.saved = original
        val invalid = """{
            "app":"ter0music","version":1,
            "folders":{"folders":[],"places":[]},"names":{},
            "settings":{"lastFmKey":"fake-replacement","playlistSort":{},"playlistOrder":{}}
        }"""
        assertNull(Backups.restore(invalid, emptyList()) { error("Folders were applied") })
        assertEquals(original, LocalFolders.saved)
        assertEquals(settingsBefore, Ter0Settings.exportForBackup(includeLastFmKey = true))
    }

    @Test
    fun exportOmitsKeyByDefaultAndIncludesItOnlyOnOptIn() {
        Ter0Settings.lastFm(user = "fake-user", key = "fake-key")
        val default = Backups.text(Backups.make(emptyList()))
        assertFalse(default.contains("lastFmKey"))
        assertFalse(default.contains("fake-key"))
        assertEquals(JsonPrimitive("fake-user"), Ter0Settings.exportForBackup()["lastFmUser"])

        val optedIn = Backups.make(emptyList(), includeLastFmKey = true)
        assertEquals(JsonPrimitive("fake-key"), Ter0Settings.exportForBackup(includeLastFmKey = true)["lastFmKey"])
        assertEquals(optedIn, Backups.read(Backups.text(optedIn)))
    }

    @Test
    fun restoringRedactedSettingsKeepsDestinationKey() {
        Ter0Settings.lastFm(user = "fake-source", key = "fake-source-key")
        val redacted = Backups.text(Backups.make(emptyList()))
        val optedIn = Backups.text(Backups.make(emptyList(), includeLastFmKey = true))
        Ter0Settings.lastFm(user = "fake-destination", key = "fake-destination-key")
        assertNotNull(Backups.restore(redacted, emptyList()) {})
        assertEquals("fake-source", Ter0Settings.lastFmUser)
        assertEquals("fake-destination-key", Ter0Settings.lastFmKey)
        assertNotNull(Backups.restore(optedIn, emptyList()) {})
        assertEquals("fake-source-key", Ter0Settings.lastFmKey)
    }
}
