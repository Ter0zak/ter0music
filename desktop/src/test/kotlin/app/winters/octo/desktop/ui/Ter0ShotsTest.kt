package app.winters.octo.desktop.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import app.winters.octo.desktop.nav.KeyPress
import app.winters.octo.desktop.nav.Shortcut
import app.winters.octo.desktop.nav.shortcutFor
import app.winters.octo.desktop.nav.shortcutList
import app.winters.octo.sort.SongSort
import androidx.compose.ui.unit.dp
import app.winters.octo.desktop.pages.AlbumCard
import app.winters.octo.subsonic.Album
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import app.winters.octo.design.LocalTyping
import app.winters.octo.design.ProvideOctoTheme
import app.winters.octo.design.TypingState
import app.winters.octo.theme.resolvePalette
import app.winters.octo.desktop.SidePanel
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.player.PlayQueue
import app.winters.octo.desktop.player.RepeatMode
import app.winters.octo.desktop.queue.mixAutoplaySongs
import app.winters.octo.desktop.radioSongs
import app.winters.octo.desktop.startRadio
import app.winters.octo.desktop.queue.queueFileOf
import app.winters.octo.desktop.ter0.AUTO_FILTER
import app.winters.octo.playback.QueueSource
import app.winters.octo.radio.RadioTuning
import app.winters.octo.subsonic.Song
import app.winters.octo.desktop.library.LocalCovers
import app.winters.octo.desktop.system.MiniActions
import app.winters.octo.desktop.system.MiniPanel
import app.winters.octo.desktop.system.MiniPlayerView
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.nav.SettingsKey
import app.winters.octo.desktop.pages.PlaylistShelf
import app.winters.octo.desktop.ter0.Brand
import app.winters.octo.desktop.ter0.LocalFolders
import app.winters.octo.desktop.ter0.homePlaylists
import app.winters.octo.desktop.pages.SettingsHere
import app.winters.octo.desktop.pages.searchDesktopSettings
import app.winters.octo.desktop.settings.DesktopOs
import app.winters.octo.theme.AccentChoice
import app.winters.octo.theme.ThemeChoice
import app.winters.octo.desktop.ter0.followTyping
import javax.swing.SwingUtilities
import org.junit.Assume.assumeTrue
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Rule
import app.winters.octo.desktop.ter0.Ter0Settings
import app.winters.octo.desktop.ter0.Sonic
import app.winters.octo.desktop.ter0.PopularMix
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
    fun automaticPlayback() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        Ter0Settings.keep = false
        Ter0Settings.skipTagged(true)
        val seed = Song("seed", "Song", artist = "A", genres = listOf("Pop"))
        val excluded = listOf("Instrumental", "Interlude", "Nonstop Mix").map {
            seed.copy(id = it, title = it, genres = listOf("Pop", it))
        }
        val good = seed.copy(id = "good", title = "Another song", artist = "B")
        val tracks = listOf(seed) + excluded + good
        val index = LibraryIndex(tracks, emptyList(), emptyList())
        val sparse = excluded.map { it.copy(genres = emptyList()) } + good
        for (percent in listOf(0, 50, 100)) {
            val tuning = RadioTuning(discoveryPercent = percent)
            val radio = radioSongs(seed, listOf(seed), sparse, index, emptySet(), { 0 }, tuning)
            val auto = mixAutoplaySongs(seed, setOf(seed.id), sparse, index, tuning = tuning)
            check((radio + auto).all { it.id == good.id })
            if (percent == 0) check(radio.isNotEmpty() && auto.isNotEmpty())
        }
        val queue = PlayQueue()
        queue.replace(tracks, 0, false)
        queue.setShuffle(true)
        check(queue.upcoming.map { it.song } == listOf(good))
        check(queue.playOrder == listOf(0, 4))
        check(queue.nextPosition(RepeatMode.Off) == 4)
        queue.moveTo(4)
        check(queue.previousPosition(RepeatMode.Off) == 0)
        check(queue.nextPosition(RepeatMode.All) == 0)
        queue.playNext(excluded)
        check(queue.upcoming.map { it.song } == excluded)
        queue.setShuffle(false)
        check(queue.songs.take(5).map { it.song } == tracks)
        queue.replace(excluded, 0, true, QueueSource.Played("Genre", explicit = true))
        check(queue.upcoming.size == 2)
        check(searchDesktopSettings("nonstop mix", SettingsHere(DesktopOs.Linux)).any { it.entry.title == AUTO_FILTER })
        PolishShotsTest.Rig(folder, PolishData.library(100)).use { rig ->
            rig.signIn()
            val app = rig.app
            SwingUtilities.invokeAndWait {
                app.play(tracks, shuffle = true)
                check(app.player.state.value.queue.map { it.song.id } == listOf("seed", "good"))
                app.play(excluded, shuffle = true)
                check(app.player.state.value.queue.size == 2)
                app.play(tracks, start = 2)
                check(app.player.state.value.current?.song?.id == "Interlude")
                check(app.player.state.value.queue.size == 5)
                app.player.setShuffle(true)
                val saved = checkNotNull(queueFileOf(app.player.state.value))
                check(saved.order.sorted() == tracks.indices.toList())
                queue.restore(saved.songs, saved.order, saved.index, saved.shuffle)
                check(queue.currentEntry?.song?.id == "Interlude")
                check(queue.upcoming.map { it.song.id }.toSet() == setOf("seed", "good"))
                queue.setShuffle(false)
                check(queue.upcoming.map { it.song.id } == listOf("Nonstop Mix", "good"))
                Ter0Settings.skipTagged(false)
                app.play(tracks, shuffle = true)
                check(app.player.state.value.upcoming.size == 4)
                Ter0Settings.skipTagged(true)
                app.openSettings(SettingsKey.Playback)
            }
            rig.server.answer("getSimilarSongs2", """"similarSongs2":{"song":[{"id":"skip","title":"Mix","genres":[{"name":"Pop"},{"name":"Nonstop Mix"}]},{"id":"ok","title":"Choice"}]}""")
            SwingUtilities.invokeAndWait { app.startRadio(excluded.first()) }
            val until = System.currentTimeMillis() + 8000
            while (app.radioStarting && System.currentTimeMillis() < until) Thread.sleep(25)
            check(!app.radioStarting)
            check(app.player.state.value.queue.none { it.song.id == "skip" || it.song.id in tracks.map(Song::id) })
            check(app.player.state.value.current != null)
            rig.scene(PolishShotsTest.Size.Hd) { scene ->
                rig.shot(scene, "ter0/automatic-settings", 900)
                SwingUtilities.invokeAndWait { app.leaveSettings(); newLiveList(app) }
                rig.shot(scene, "ter0/automatic-rules", 900)
            }
        }
    }

    @Test
    fun miniControls() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        PolishShotsTest.Rig(folder, PolishData.library(100)).use { rig ->
            rig.signIn()
            rig.playLong()
            fun draw(width: Int, height: Int, panel: MiniPanel? = null) {
                var returns = 0
                val actions = MiniActions({}, { _, _ -> }, {}, { returns++ })
                val scene = ImageComposeScene(width, height, Density(1f)) {
                    OverArtWindow(rig.app) {
                        CompositionLocalProvider(LocalCovers provides rig.app.connection?.client) {
                            MiniPlayerView(rig.app, panel, pinned = panel != null, actions = actions) {}
                        }
                    }
                }
                try {
                    for (theme in listOf(ThemeChoice.Ter0, ThemeChoice.Daylight)) {
                        SwingUtilities.invokeAndWait { rig.app.settings.pickTheme(theme) }
                        rig.shot(scene, "ter0/mini-$height-${theme.name}", 700)
                        val before = returns
                        rig.clickText(scene, "Back to main player")
                        check(returns == before + 1)
                    }
                    if (height == 488) {
                        SwingUtilities.invokeAndWait {
                            rig.app.settings.update { it.copy(appearance = it.appearance.copy(accent = AccentChoice.Mint)) }
                        }
                        rig.shot(scene, "ter0/mini-mint", 700)
                        SwingUtilities.invokeAndWait {
                            rig.app.settings.update { it.copy(appearance = it.appearance.copy(accent = AccentChoice.Octo)) }
                        }
                    }
                } finally {
                    scene.close()
                }
            }
            draw(320, 488)
            draw(380, 124)
            draw(360, 560, MiniPanel.Queue)
            draw(300, 220)
        }
    }

    @Test
    fun volumeAccent() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        check(Brand.DEFAULT_THEME == ThemeChoice.Ter0)
        check(Brand.themeLabel(ThemeChoice.Ter0) == "0ledpuccin")
        check(Brand.themeLabel(ThemeChoice.Octo) == "Midnight")
        for (name in listOf("0ledpuccin", "midnight")) {
            check(searchDesktopSettings(name, SettingsHere(DesktopOs.Linux)).any { it.entry.title == "Theme" })
        }
        PolishShotsTest.Rig(folder, PolishData.library(100)).use { rig ->
            rig.signIn()
            val scene = ImageComposeScene(1440, 900, Density(1f)) {
                ProvideOctoTheme(rig.app.theme.palette.collectAsState().value) {
                    CompositionLocalProvider(LocalTyping provides TypingState()) { Shell(rig.app, null) {} }
                }
            }
            try {
                for (theme in listOf(ThemeChoice.Ter0, ThemeChoice.Daylight)) {
                    SwingUtilities.invokeAndWait { rig.app.settings.pickTheme(theme) }
                    for (percent in listOf(20, 60, 100)) {
                        SwingUtilities.invokeAndWait { rig.app.setVolume(percent / 100f) }
                        rig.shot(scene, "ter0/volume-${theme.label}-$percent", 800)
                    }
                }
                SwingUtilities.invokeAndWait {
                    rig.app.settings.update { it.copy(appearance = it.appearance.copy(accent = AccentChoice.Mint)) }
                }
                rig.shot(scene, "ter0/volume-mint", 800)
                SwingUtilities.invokeAndWait {
                    rig.app.settings.pickTheme(ThemeChoice.Ter0)
                    rig.app.openSettings(SettingsKey.Look)
                }
                rig.shot(scene, "ter0/theme-names", 1200)
                SwingUtilities.invokeAndWait { rig.app.settings.pickTheme(ThemeChoice.Octo) }
                rig.shot(scene, "ter0/theme-midnight", 800)
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun artistPopularAndAudioMuse() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        val library = PolishData.library(900)
        PolishShotsTest.Rig(folder, library).use { rig ->
            rig.server.answer("getOpenSubsonicExtensions", """"openSubsonicExtensions":[{"name":"sonicSimilarity","versions":[1]}]""")
            fun match(id: String) = """{"entry":${checkNotNull(library.song(id)).json()},"similarity":0.86}"""
            rig.server.answer("getSonicSimilarTracks", """"sonicMatch":[${match("plain-2")}]""")
            rig.server.answer("findSonicPath", """"sonicMatch":[${match("plain-12")},${match("long-1")}]""")
            rig.signIn()
            val nav = rig.app.navigator
            val saved = Ter0Settings.popularMix
            SwingUtilities.invokeAndWait {
                Ter0Settings.popularMix(PopularMix.Personal)
                nav.go(Page.Artist("ar-radiohead", "Radiohead"))
            }
            val palette = resolvePalette(ThemeChoice.Ter0, AccentChoice.Octo, null, false)
            val scene = ImageComposeScene(1440, 1080, Density(1f)) {
                ProvideOctoTheme(palette) {
                    CompositionLocalProvider(LocalTyping provides TypingState()) { Shell(rig.app, null) {} }
                }
            }
            try {
                fun queue() = rig.app.player.state.value.queue.map { it.song.id }
                fun menu(name: String) {
                    rig.clickText(scene, "More for this artist")
                    rig.shot(scene, "ter0/$name", 500)
                }
                rig.shot(scene, null, 2200)
                rig.clickText(scene, "Play")
                rig.shot(scene, null, 500)
                check(queue() == (12 downTo 3).map { "plain-$it" }) { queue() }
                menu("artist-sonic")
                rig.clickText(scene, "Sonic Mix")
                rig.shot(scene, null, 700)
                check(queue() == listOf("plain-12", "plain-2")) { queue() }
                menu("artist-path-start")
                rig.clickText(scene, "Start a path here")
                rig.shot(scene, null, 400)
                check(Sonic.pathStart?.id == "plain-12")
                SwingUtilities.invokeAndWait { nav.go(Page.Artist("ar-sufjan", "Sufjan Stevens")) }
                rig.shot(scene, null, 1700)
                menu("artist-path-end")
                rig.clickText(scene, "Path to here")
                rig.shot(scene, null, 700)
                check(Sonic.pathStart == null)
                check(queue() == listOf("plain-12", "long-1"))
                check(rig.server.calls.any { it.url.queryParameter("startSongId") == "plain-12" && it.url.queryParameter("endSongId") == "long-1" })
            } finally {
                SwingUtilities.invokeAndWait {
                    Ter0Settings.popularMix(saved)
                    Sonic.pathStart = null
                }
                scene.close()
            }
        }
    }

    @Test
    fun artistSongSearch() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        check(shortcutFor(KeyPress(Key.F, ctrl = true), mac = false, typing = true) == Shortcut.Search)
        check(shortcutFor(KeyPress(Key.K, ctrl = true), mac = false, typing = false) == null)
        check(shortcutList(false).single { it.second == "Ctrl+F" }.first == "Search")
        PolishShotsTest.Rig(folder, PolishData.library(900)).use { rig ->
            rig.signIn()
            val nav = rig.app.navigator
            SwingUtilities.invokeAndWait { nav.go(Page.Artist("ar-radiohead", "Radiohead")) }
            val visit = nav.current
            val palette = resolvePalette(ThemeChoice.Ter0, AccentChoice.Octo, null, false)
            val scene = ImageComposeScene(1440, 1080, Density(1f)) {
                ProvideOctoTheme(palette) {
                    CompositionLocalProvider(LocalTyping provides TypingState()) { Shell(rig.app, null) {} }
                }
            }
            try {
                rig.shot(scene, null, 2000)
                rig.clickText(scene, "All songs")
                rig.shot(scene, "ter0/artist-songs", 1800)
                rig.clickText(scene, "Sort by Plays")
                rig.shot(scene, null, 400)
                check(nav.filterOf(visit).sort?.order()?.by == SongSort.MostPlayed)
                rig.clickText(scene, "Sort by Plays")
                rig.shot(scene, null, 400)
                check(nav.filterOf(visit).sort?.descending == false)
                SwingUtilities.invokeAndWait { nav.keepFilter(visit, nav.filterOf(visit).copy(text = "karma")) }
                rig.shot(scene, "ter0/artist-filter", 700)
                rig.clickText(scene, "Clear song search")
                rig.shot(scene, null, 400)
                check(!nav.filterOf(visit).filters)
                rig.clickText(scene, "Restore album order")
                rig.shot(scene, null, 400)
                check(nav.filterOf(visit).sort?.order()?.by == SongSort.FolderOrder)
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun albumCoverButton() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        val sample = PolishData.library(900)
        PolishShotsTest.Rig(folder, sample).use { rig ->
            rig.signIn()
            val palette = resolvePalette(ThemeChoice.Ter0, AccentChoice.Octo, null, false)
            val record = sample.albums.first()
            val album = Album(record.id, record.name, coverArt = record.cover, starred = "yes", userRating = 5)
            val scene = ImageComposeScene(200, 250, Density(1f)) {
                ProvideOctoTheme(palette) {
                    CompositionLocalProvider(LocalTyping provides TypingState()) {
                        AlbumCard(rig.app, album, Modifier.width(200.dp))
                    }
                }
            }
            try {
                rig.shot(scene, null, 800)
                val play = "Play and open ${record.name}"
                rig.hoverText(scene, play, Offset(-50f, 0f))
                rig.shot(scene, "ter0/album-hover", 500)
                rig.hoverText(scene, play)
                rig.shot(scene, "ter0/album-play", 300)
                rig.clickText(scene, play, offset = Offset(21f, 21f))
                check(rig.app.navigator.current.page == Page.Album(record.id))
                check(rig.app.coverPlay == null)
                check(rig.app.player.state.value.current == null)
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun playlistShelfOpensGrid() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        val sample = PolishData.library(900)
        val lists = (1..12).map { FakePlaylist("list-$it", "Set_$it", listOf(sample.songs.first().id)) }
        PolishShotsTest.Rig(folder, FakeLibrary(sample.songs, lists)).use { rig ->
            rig.signIn()
            val palette = resolvePalette(ThemeChoice.Ter0, AccentChoice.Octo, null, false)
            val scene = ImageComposeScene(1440, 1080, Density(1f)) {
                ProvideOctoTheme(palette) {
                    CompositionLocalProvider(LocalTyping provides TypingState()) {
                        if (rig.app.navigator.current.page == Page.Home) PlaylistShelf(rig.app, homePlaylists(rig.app))
                        else Shell(rig.app, null) {}
                    }
                }
            }
            try {
                rig.shot(scene, "ter0/playlist-shelf", 1800)
                rig.clickText(scene, "See all")
                rig.shot(scene, "ter0/playlist-grid", 1800)
                check(rig.app.navigator.current.page == Page.YourPlaylists)
                val saved = LocalFolders.saved
                val keep = LocalFolders.keep
                LocalFolders.keep = false
                try {
                    SwingUtilities.invokeAndWait {
                        rig.app.takeFolders(LocalFolders.save("folder-test", "Road trips", null))
                        rig.app.takeFolders(LocalFolders.place(listOf("list-3"), "folder-test"))
                    }
                    rig.shot(scene, null, 500)
                    rig.clickText(scene, "Road trips", secondary = true)
                    rig.shot(scene, null, 400)
                    rig.clickText(scene, "Pin to the top")
                    rig.shot(scene, "ter0/pinned-folder", 600)
                    check("folder-test" in LocalFolders.saved.pinnedFolders)
                    SwingUtilities.invokeAndWait { rig.app.setPinned("list-1", true) }
                    rig.clickText(scene, "Collapse playlists")
                    rig.shot(scene, null, 500)
                    rig.dragText(scene, "Road trips", "Set 1", Offset(-20f, 0f))
                    rig.shot(scene, "ter0/grid-reordered", 500)
                    check(LocalFolders.saved.pinOrder == listOf("pf:folder-test", "pin:list-1")) { LocalFolders.saved.pinOrder }
                    rig.clickText(scene, "Road trips")
                    rig.shot(scene, "ter0/grid-folder", 500)
                    check(rig.app.navigator.current.page == Page.PlaylistFolder("folder-test"))
                    rig.clickText(scene, "Set 3")
                    rig.shot(scene, null, 500)
                    check(rig.app.navigator.current.page == Page.Playlist("list-3"))
                    SwingUtilities.invokeAndWait { check(rig.app.navigator.back() && rig.app.navigator.back()) }
                    rig.shot(scene, null, 500)
                    rig.clickText(scene, "Favorites")
                    rig.shot(scene, null, 500)
                    check(rig.app.navigator.current.page == Page.Favourites)
                    SwingUtilities.invokeAndWait {
                        check(rig.app.navigator.back())
                    }
                    rig.shot(scene, null, 500)
                    rig.clickText(scene, "Expand playlists")
                    rig.shot(scene, null, 500)
                    rig.dragText(scene, "Set_1, playlist, pinned", "Road trips, folder, 1 playlist", Offset(0f, -12f))
                    rig.shot(scene, "ter0/sidebar-reordered", 500)
                    check(LocalFolders.saved.pinOrder == listOf("pin:list-1", "pf:folder-test")) { LocalFolders.saved.pinOrder }
                    check(rig.app.folderTree.folderOf("list-1") == null)
                    check(rig.app.folderTree.folderOf("list-3") == "folder-test")
                    SwingUtilities.invokeAndWait { rig.app.setPinned("list-1", false) }
                    rig.shot(scene, null, 500)
                    rig.clickText(scene, "Road trips", secondary = true)
                    rig.shot(scene, null, 400)
                    rig.clickText(scene, "Unpin")
                    rig.shot(scene, null, 400)
                    check("folder-test" !in LocalFolders.saved.pinnedFolders)
                } finally {
                    SwingUtilities.invokeAndWait { rig.app.takeFolders(LocalFolders.restore(saved)) }
                    LocalFolders.keep = keep
                }
                rig.clickText(scene, "Collapse playlists")
                rig.shot(scene, null, 400)
                check("playlists" in rig.app.settings.current.frame.foldedGroups)
                check(rig.app.navigator.current.page == Page.YourPlaylists)
                rig.hoverText(scene, "Play and open Set 12", Offset(46f, 0f))
                rig.shot(scene, "ter0/playlist-hover", 400)
                rig.clickText(scene, "Play and open Set 12", offset = Offset(21f, 21f))
                rig.shot(scene, null, 600)
                check(rig.app.navigator.current.page == Page.Playlist("list-12"))
                check(rig.app.player.state.value.current == null)
                SwingUtilities.invokeAndWait {
                    check(rig.app.navigator.back() && rig.app.navigator.current.page == Page.YourPlaylists)
                }
                rig.shot(scene, null, 500)
                rig.clickText(scene, "Set 12")
                rig.shot(scene, null, 500)
                check(rig.app.navigator.current.page == Page.Playlist("list-12"))
                rig.clickText(scene, "Playlists")
                rig.shot(scene, null, 500)
                check(rig.app.navigator.current.page == Page.YourPlaylists)
                check("playlists" in rig.app.settings.current.frame.foldedGroups)
                rig.clickText(scene, "Expand playlists")
                rig.shot(scene, null, 400)
                check("playlists" !in rig.app.settings.current.frame.foldedGroups)
                SwingUtilities.invokeAndWait {
                    check(rig.app.navigator.back() && rig.app.navigator.current.page == Page.Playlist("list-12"))
                    check(rig.app.navigator.back() && rig.app.navigator.current.page == Page.YourPlaylists)
                    check(rig.app.navigator.back() && rig.app.navigator.current.page == Page.Home)
                }
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun mixCardsAndPlayback() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        for (query in listOf("name", "display name", "username", "nickname", "greeting", "welcome")) {
            val hits = searchDesktopSettings(query, SettingsHere(DesktopOs.Linux))
            check(hits.any { it.entry.page == SettingsKey.Home && it.entry.row == "greeting.your-name" }) { query }
        }
        for ((query, row) in mapOf(
            "lastfm username" to "last-fm-read-only.username",
            "lastfm api key" to "last-fm-read-only.api-key",
            "restore" to "folders-and-order.restore",
            "playlist size" to "sidebar.playlist-size",
            "hide albums" to "sidebar.albums",
        )) {
            check(searchDesktopSettings(query, SettingsHere(DesktopOs.Linux)).any { it.entry.row == row }) { query }
        }
        val library = PolishData.library(900)
        PolishShotsTest.Rig(folder, library).use { rig ->
            rig.server.answer("getOpenSubsonicExtensions", """"openSubsonicExtensions":[{"name":"sonicSimilarity","versions":[1]}]""")
            val matches = library.songs.take(30).joinToString(",") { """{"entry":${it.json()},"similarity":0.86}""" }
            rig.server.answer("getSonicSimilarTracks", """"sonicMatch":[$matches]""")
            rig.signIn()
            val palette = resolvePalette(ThemeChoice.Ter0, AccentChoice.Octo, null, false)
            for (size in listOf(PolishShotsTest.Size.Hd, PolishShotsTest.Size.Qhd)) {
                val scene = ImageComposeScene(size.width, size.height, Density(size.density)) {
                    ProvideOctoTheme(palette) {
                        CompositionLocalProvider(LocalTyping provides TypingState()) { Shell(rig.app, null) {} }
                    }
                }
                try {
                    rig.shot(scene, "ter0/${size.label}-mixes", 2_500)
                    fun home() {
                        SwingUtilities.invokeAndWait { check(rig.app.navigator.back()) }
                        rig.shot(scene, null, 900)
                    }
                    if (size == PolishShotsTest.Size.Hd) {
                        for ((title, page) in listOf("Deadbeat" to Page.Album(PolishData.EXPLICIT_ALBUM),
                            "Late night" to Page.Playlist(PolishData.SMALL_PLAYLIST))) {
                            rig.clickText(scene, title)
                            rig.shot(scene, null, 800)
                            check(rig.app.navigator.current.page == page)
                            check(rig.app.player.state.value.current == null)
                            home()
                        }
                        continue
                    }
                    rig.clickText(scene, "Play and open Daily Mix", offset = Offset(44f, 0f))
                    rig.shot(scene, "ter0/mix-detail", 1_600)
                    val opened = rig.app.navigator.current.page as Page.MixDetail
                    check(opened.mix.tracks.isNotEmpty())
                    val track = opened.mix.tracks[5]
                    rig.clickText(scene, track.song.title, secondary = true)
                    rig.shot(scene, null, 500)
                    check(rig.app.popups.open)
                    rig.hoverText(scene, "Why this song?")
                    rig.shot(scene, "ter0/mix-why", 1_100)
                    rig.clickText(scene, "Why this song?")
                    rig.shot(scene, null, 400)
                    check(!rig.app.popups.open)
                    check(rig.app.player.state.value.current == null)
                    home()
                    rig.hoverText(scene, "Play and open Daily Mix")
                    rig.shot(scene, "ter0/mix-hover", 400)
                    rig.clickText(scene, "Play and open Daily Mix")
                    rig.shot(scene, "ter0/mix-playing", 1_200)
                    check(rig.app.navigator.current.page == opened)
                    SwingUtilities.invokeAndWait { rig.app.showSidePanel(SidePanel.Info) }
                    rig.shot(scene, "ter0/mix-info", 1_100)
                    SwingUtilities.invokeAndWait { rig.app.showSidePanel(null) }
                    check(rig.app.player.state.value.current?.song?.id == opened.mix.tracks.first().song.id)
                    home()
                    fun requests(endpoint: String, id: String) = rig.server.calls.count {
                        it.url.pathSegments.last() == endpoint && it.url.queryParameter("id") == id
                    }
                    val albums = requests("getAlbum", PolishData.EXPLICIT_ALBUM)
                    rig.clickText(scene, "Play and open Deadbeat")
                    rig.shot(scene, null, 1_200)
                    check(rig.app.navigator.current.page == Page.Album(PolishData.EXPLICIT_ALBUM))
                    check(rig.app.player.state.value.current?.song?.id == PolishData.EXPLICIT_SONG)
                    home()
                    check(requests("getAlbum", PolishData.EXPLICIT_ALBUM) == albums + 1)
                    val playlists = requests("getPlaylist", PolishData.SMALL_PLAYLIST)
                    rig.clickText(scene, "Play and open Late night")
                    rig.shot(scene, null, 1_200)
                    check(rig.app.navigator.current.page == Page.Playlist(PolishData.SMALL_PLAYLIST))
                    check(rig.app.player.state.value.current?.song?.id == library.songs.first().id)
                    check(requests("getPlaylist", PolishData.SMALL_PLAYLIST) == playlists + 1)
                } finally {
                    scene.close()
                }
            }
        }
    }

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

    @Test
    fun readmeGallery() {
        assumeTrue(System.getenv("TER0_SHOTS") == "1")
        System.setProperty("ter0.upstreamLook", "false")
        Ter0Settings.keep = false
        val prevGreeting = Ter0Settings.greetingName
        val prevStats = Ter0Settings.statsPeriod
        Ter0Settings.greetingName("Ter0")
        Ter0Settings.statsPeriod(StatsPeriod.AllTime)
        val library = PolishData.library(900)
        PolishShotsTest.Rig(folder, library).use { rig ->
            rig.server.answer("getOpenSubsonicExtensions", """"openSubsonicExtensions":[{"name":"sonicSimilarity","versions":[1]}]""")
            val matches = library.songs.take(30).joinToString(",") { """{"entry":${it.json()},"similarity":0.86}""" }
            rig.server.answer("getSonicSimilarTracks", """"sonicMatch":[$matches]""")
            rig.signIn()
            rig.playLong()
            SwingUtilities.invokeAndWait { rig.app.settings.pickTheme(ThemeChoice.Ter0) }
            val palette = resolvePalette(ThemeChoice.Ter0, AccentChoice.Octo, null, false)
            val scene = ImageComposeScene(1440, 810, Density(1f)) {
                ProvideOctoTheme(palette) {
                    CompositionLocalProvider(LocalTyping provides TypingState()) { Shell(rig.app, null) {} }
                }
            }
            val outDir = File("build/shots/polish/ter0/readme").apply { mkdirs() }
            fun saveJpg(name: String, settleMs: Long) {
                val begin = System.currentTimeMillis()
                var t = 0L
                while (System.currentTimeMillis() < begin + settleMs) {
                    SwingUtilities.invokeAndWait { scene.render(t).close() }
                    Thread.sleep(30)
                    t = (System.currentTimeMillis() - begin) * 1_000_000
                }
                val image = scene.render(t)
                File(outDir, "$name.jpg").writeBytes(image.encodeToData(EncodedImageFormat.JPEG, 92)!!.bytes)
                image.close()
            }
            try {
                // 1. Home
                saveJpg("home", 2_500)
                // 2. Mixes page
                SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Mixes) }
                saveJpg("mixes", 2_000)
                // 3. Artist page
                SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Artist("ar-radiohead", "Radiohead")) }
                saveJpg("artist", 2_000)
                // 4. Search page
                SwingUtilities.invokeAndWait {
                    rig.app.navigator.go(Page.Search)
                    rig.app.search?.type("ra")
                }
                saveJpg("search", 1_500)
                // 5. Stats page
                SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Stats) }
                saveJpg("stats", 2_000)
                // 6. Album page
                val albumId = rig.app.library?.index?.albums?.firstOrNull { it.name.startsWith("OK") }?.id ?: PolishData.EXPLICIT_ALBUM
                SwingUtilities.invokeAndWait { rig.app.navigator.go(Page.Album(albumId)) }
                saveJpg("album", 2_000)
                // 7. Queue panel (over Album)
                SwingUtilities.invokeAndWait { rig.app.showSidePanel(SidePanel.Queue) }
                saveJpg("queue", 1_200)
                // 8. Info panel (over Album)
                SwingUtilities.invokeAndWait { rig.app.showSidePanel(SidePanel.Info) }
                saveJpg("info", 1_500)
                SwingUtilities.invokeAndWait { rig.app.showSidePanel(null) }
            } finally {
                scene.close()
                Ter0Settings.greetingName(prevGreeting)
                Ter0Settings.statsPeriod(prevStats)
            }
        }
    }
}
