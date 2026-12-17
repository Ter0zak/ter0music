package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.system.FileRequest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class KdeFilesTest {
    @Test
    fun kdialogIsAskedForTheRightWindow() {
        val dir = File("/tmp/b")
        assertEquals(
            listOf("kdialog", "--getopenfilename", dir.path, "Files (*.jpg *.png)", "--title", "Choose"),
            kdialogCommand("kdialog", FileRequest("Choose", folder = dir, extensions = linkedSetOf("jpg", "png"))),
        )
        assertEquals(
            listOf("kdialog", "--getsavefilename", File(dir, "x.json").path, "--title", "Save"),
            kdialogCommand("kdialog", FileRequest("Save", save = true, suggested = "x.json", folder = dir)),
        )
    }
}
