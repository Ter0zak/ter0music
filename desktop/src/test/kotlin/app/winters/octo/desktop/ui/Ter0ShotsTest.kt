package app.winters.octo.desktop.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.winters.octo.design.LocalTyping
import app.winters.octo.design.ProvideOctoTheme
import app.winters.octo.design.TypingState
import app.winters.octo.theme.resolvePalette
import app.winters.octo.desktop.SidePanel
import app.winters.octo.desktop.nav.Page
import app.winters.octo.theme.AccentChoice
import app.winters.octo.theme.ThemeChoice
import app.winters.octo.desktop.ter0.followTyping
import javax.swing.SwingUtilities
import org.junit.Assume.assumeTrue
import org.junit.Rule
import app.winters.octo.desktop.ter0.Ter0Settings
import app.winters.octo.desktop.ter0.StatsPeriod
import org.junit.Test
import org.junit.rules.TemporaryFolder

// ter0music's look, drawn to build/shots/polish/ter0 to be looked at: run
// alone (TER0_SHOTS=1, this class only, with XDG_CONFIG_HOME and
// XDG_CACHE_HOME pointed somewhere new), so ter0music's look is the one
// loaded and nothing is written to the real settings.
class Ter0ShotsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun homeWithResume() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        val library = PolishData.library(100)
        PolishShotsTest.Rig(folder, library).use { rig ->
            val song = library.songs.first()
            rig.server.answer("getPlayQueue",
                """"playQueue":{"entry":[${song.json()}],"current":"${song.id}","position":10000,"changed":"2026-12-01T10:00:00Z","changedBy":"Phone"}""")
            rig.signIn()
            val palette = resolvePalette(ThemeChoice.Ter0, AccentChoice.Octo, null, false)
            for (size in listOf(PolishShotsTest.Size.Hd, PolishShotsTest.Size.Min)) {
                val scene = ImageComposeScene(size.width, size.height, Density(size.density)) {
                    ProvideOctoTheme(palette) {
                        CompositionLocalProvider(LocalTyping provides TypingState()) { Shell(rig.app, null) {} }
                    }
                }
                try {
                    rig.shot(scene, "ter0/${size.label}-resume", 2_500)
                    val sync = rig.app.queueSync
                    val offer = checkNotNull(sync.offer)
                    if (size == PolishShotsTest.Size.Min) {
                        SwingUtilities.invokeAndWait { sync.dismiss(offer) }
                        rig.shot(scene, "ter0/${size.label}-dismissed", 1_000)
                        check(sync.offer == null)
                    }
                } finally {
                    scene.close()
                }
            }
        }
    }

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
                    if (size == PolishShotsTest.Size.Hd) {
                        SwingUtilities.invokeAndWait {
                            rig.app.navigator.go(Page.Songs)
                            rig.app.openSearch()
                            rig.app.search?.type("holo")
                            rig.app.followTyping("holo")
                        }
                        rig.shot(scene, "ter0/${size.label}-search-box", 1_500)
                        rig.reset(scene)
                        SwingUtilities.invokeAndWait {
                            rig.app.navigator.go(Page.Search)
                            rig.app.search?.type("ho")
                        }
                        rig.shot(scene, "ter0/${size.label}-search-page", 1_500)
                        rig.reset(scene)
                        SwingUtilities.invokeAndWait {
                            rig.app.openSearch()
                            rig.app.search?.type("radiohead")
                            rig.app.followTyping("radiohead")
                        }
                        rig.shot(scene, "ter0/${size.label}-search-artist", 1_500)
                        rig.reset(scene)
                        SwingUtilities.invokeAndWait { rig.app.openSearch() }
                        rig.shot(scene, "ter0/${size.label}-search-empty", 1_500)
                        rig.reset(scene)
                        val firstAlbum = rig.app.library?.index?.albums?.firstOrNull { it.name.startsWith("OK") }?.id
                        if (firstAlbum != null) {
                            SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Album(firstAlbum)) }
                            rig.shot(scene, "ter0/${size.label}-album", 2_500)
                            rig.reset(scene)
                        }
                        SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Playlist(PolishData.SMALL_PLAYLIST)) }
                        rig.shot(scene, "ter0/${size.label}-playlist", 2_500)
                        rig.reset(scene)
                        SwingUtilities.invokeAndWait { rig.app.showSidePanel(SidePanel.Info) }
                        rig.shot(scene, "ter0/${size.label}-info", 2_500)
                        rig.reset(scene)
                        SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Home) }
                        rig.shot(scene, "ter0/${size.label}-home-new", 2_000)
                        rig.reset(scene)
                        SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Downloaded) }
                        rig.shot(scene, "ter0/${size.label}-downloaded", 1_500)
                        rig.reset(scene)
                        SwingUtilities.invokeAndWait { Ter0Settings.statsPeriod(StatsPeriod.Month); rig.app.navigator.go(Page.Stats) }
                        rig.shot(scene, "ter0/${size.label}-review", 2_000)
                        rig.reset(scene)
                        SwingUtilities.invokeAndWait { Ter0Settings.statsPeriod(StatsPeriod.AllTime) }
                        SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Stats) }
                        rig.shot(scene, "ter0/${size.label}-stats", 2_000)
                        rig.reset(scene)
                        for ((name, page) in listOf("artist" to Page.Artist("ar-sufjan", "Sufjan Stevens"), "artist-1" to Page.Artist("ar-f-0", "Artist 1"))) {
                            SwingUtilities.invokeAndWait { rig.app.navigator.go(page) }
                            rig.shot(scene, "ter0/${size.label}-$name", 2_000)
                            rig.wheel(scene, 12)
                            rig.shot(scene, "ter0/${size.label}-$name-down", 1_500)
                            rig.reset(scene)
                        }
                    }
                }
            }
        }
    }
}
