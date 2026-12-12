package app.winters.octo.desktop.ui

import app.winters.octo.desktop.SidePanel
import javax.swing.SwingUtilities
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

// ter0music's look, drawn to build/shots/polish/ter0 to be looked at: run
// alone (TER0_SHOTS=1, this class only, with XDG_CONFIG_HOME and
// XDG_CACHE_HOME pointed somewhere new), so ter0music's look is the one
// loaded and nothing is written to the real settings.
class Ter0ShotsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun drawTheWindow() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        PolishShotsTest.Rig(folder, PolishData.library(100)).use { rig ->
            rig.signIn()
            rig.playLong()
            for (size in listOf(PolishShotsTest.Size.Hd, PolishShotsTest.Size.Qhd, PolishShotsTest.Size.Min)) {
                rig.scene(size) { scene ->
                    rig.shot(scene, "ter0/${size.label}-home", 2_500)
                    SwingUtilities.invokeAndWait { rig.app.showSidePanel(SidePanel.Queue) }
                    rig.shot(scene, "ter0/${size.label}-queue", 1_500)
                    rig.reset(scene)
                }
            }
        }
    }
}
