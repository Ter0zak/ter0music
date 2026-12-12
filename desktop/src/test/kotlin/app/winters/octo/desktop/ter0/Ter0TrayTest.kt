package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.system.TrayAction
import app.winters.octo.desktop.system.TrayEntry
import app.winters.octo.desktop.system.trayMenu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class Ter0TrayTest {
    // The menu is Octo's, with Open ter0music, then Restart before Quit.
    @Test
    fun theMenuEndsWithOpenRestartAndQuit() {
        val lines = ter0TrayMenu(trayMenu(null, miniPlayerOpen = false), canRestart = true)
        val labels = lines.map { (it as? TrayLine.Act)?.label ?: (it as? TrayLine.Heading)?.label ?: "-" }
        assertEquals(listOf("Nothing playing", "-", "Play", "Next", "Previous", "-", "Open ter0music", "Mini player", "-", "Restart", "Quit"), labels)
    }

    @Test
    fun theTooltipDropsTheAppName() {
        assertEquals("Song · Artist", trayToolTipText("Octo: Song · Artist"))
        assertEquals("", trayToolTipText("Octo"))
    }

    private fun busctl(vararg args: String): String {
        val p = ProcessBuilder(listOf("busctl", "--user") + args).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        p.waitFor(10, TimeUnit.SECONDS)
        return out
    }

    // On a desktop with a StatusNotifierItem host (Plasma): the item
    // registers, answers the menu and its properties, and a click on a menu
    // line reaches the app.
    @Test(timeout = 60_000)
    fun plasmaSeesTheItemAndItsMenu() {
        val acted = AtomicReference<TrayAction?>(null)
        val done = CountDownLatch(1)
        val tray = Ter0Tray.forLinux({ acted.set(it); done.countDown() }, {}, {}, {})
        assumeTrue("no StatusNotifierItem host", tray != null)
        tray!!
        try {
            tray.show(BufferedImage(22, 22, BufferedImage.TYPE_INT_ARGB), "Octo: Song · Artist", trayMenu(null, false))
            assertTrue(tray.add())
            Thread.sleep(500)
            assertTrue("registered with the watcher", tray.present())
            val service = "org.kde.StatusNotifierItem-${ProcessHandle.current().pid()}-1"
            val layout = busctl("call", service, "/MenuBar", "com.canonical.dbusmenu", "GetLayout", "--", "iias", "0", "-1", "0")
            println("layout: $layout")
            assertTrue(layout, "Open ter0music" in layout && "Restart" in layout && "Quit" in layout)
            val tip = busctl("get-property", service, "/StatusNotifierItem", "org.kde.StatusNotifierItem", "ToolTip")
            println("tooltip: $tip")
            assertTrue(tip, "Song · Artist" in tip || "Song \\302\\267 Artist" in tip)
            println("title: " + busctl("get-property", service, "/StatusNotifierItem", "org.kde.StatusNotifierItem", "Title"))
            // Line 7 is Open ter0music (1 heading, 2 divider, 3 play, 4 next, 5 previous, 6 divider).
            println("event: " + busctl("call", service, "/MenuBar", "com.canonical.dbusmenu", "Event", "isvu", "7", "clicked", "s", "", "0"))
            assertTrue("the click arrived", done.await(5, TimeUnit.SECONDS))
            assertEquals(TrayAction.ShowWindow, acted.get())
        } finally {
            tray.remove()
        }
    }
}
