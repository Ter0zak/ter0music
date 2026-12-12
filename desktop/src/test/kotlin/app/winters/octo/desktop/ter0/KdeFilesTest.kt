package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.system.FileRequest
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class KdeFilesTest {
    @Test
    fun kdialogIsAskedForTheRightWindow() {
        assertEquals(
            listOf("kdialog", "--getopenfilename", "/tmp/b", "Files (*.jpg *.png)", "--title", "Choose"),
            kdialogCommand("kdialog", FileRequest("Choose", folder = File("/tmp/b"), extensions = linkedSetOf("jpg", "png"))),
        )
        assertEquals(
            listOf("kdialog", "--getsavefilename", "/tmp/b/x.json", "--title", "Save"),
            kdialogCommand("kdialog", FileRequest("Save", save = true, suggested = "x.json", folder = File("/tmp/b"))),
        )
    }
}
