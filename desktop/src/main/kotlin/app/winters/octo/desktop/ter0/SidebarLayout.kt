package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.ui.ChoiceButton
import app.winters.octo.desktop.pages.SettingRow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.layout.BoxScope
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.nav.Visit
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.winters.octo.design.Corner
import app.winters.octo.design.Glyph
import app.winters.octo.design.IconSize
import app.winters.octo.design.MenuRow
import app.winters.octo.design.MenuSeparator
import app.winters.octo.design.MenuTitle
import app.winters.octo.design.OctoIcons
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.playlistView
import app.winters.octo.desktop.nav.SettingsKey
import app.winters.octo.desktop.pages.ActionRow
import app.winters.octo.desktop.pages.SettingsCard
import app.winters.octo.desktop.pages.SwitchRow
import app.winters.octo.desktop.ui.LocalPointer
import app.winters.octo.desktop.ui.onRightClick
import app.winters.octo.subsonic.Playlist
import app.winters.octo.subsonic.Song

// The sidebar's entries as the listener keeps them: some hidden, and each
// group's in their own order. A right click on an entry moves it up or
// down or hides it; Settings > Appearance > Sidebar shows them again.
object SidebarLayout {
    // Every entry that can be hidden, by group, in Octo's order.
    val Library = listOf("Mixes", "Songs", "Albums", "Artists", "Genres", "Library health")
    val Yours = listOf("Recently played", "Recently added", "Stats", "Downloaded")
    const val FAVOURITES = "Favorites"

    fun shows(name: String): Boolean = name !in Ter0Settings.sidebarHidden

    // `items` without the hidden ones, in the listener's order (those it
    // never placed keep Octo's order, after the placed ones).
    fun <T> arrange(items: List<T>, name: (T) -> String): List<T> {
        val order = Ter0Settings.sidebarOrder
        return items.filter { shows(name(it)) }.sortedBy { order.indexOf(name(it)).let { at -> if (at < 0) Int.MAX_VALUE else at } }
    }

    // `name` one place up (-1) or down (1) among `shown`, its group as shown.
    fun move(name: String, shown: List<String>, by: Int) {
        val at = shown.indexOf(name)
        val to = at + by
        if (at < 0 || to !in shown.indices) return
        val next = shown.toMutableList().apply { add(to, removeAt(at)) }
        Ter0Settings.sidebar(order = Ter0Settings.sidebarOrder.filterNot { it in shown } + next)
    }

    fun hide(name: String, hidden: Boolean) {
        Ter0Settings.sidebar(hidden = if (hidden) Ter0Settings.sidebarHidden + name else Ter0Settings.sidebarHidden - name)
    }
}

const val SIDEBAR_CARD = "Sidebar"

// How roomy the sidebar's playlist, folder and Favorites rows are: Octo's
// own (Compact), a little more (Comfortable), or more again (Large).
@kotlinx.serialization.Serializable
enum class SidebarSize(val label: String, val row: Dp, val cover: Dp) {
    Compact("Compact", 40.dp, 32.dp),
    Comfortable("Comfortable", 46.dp, 38.dp),
    Large("Large", 54.dp, 44.dp),
}

// The size in use: Octo's in Octo's look.
val sidebarRows: SidebarSize get() = if (Brand.SIDEBAR_LAYOUT) Ter0Settings.sidebarSize else SidebarSize.Compact

// A sidebar entry with its right-click menu: move up, move down, hide, and
// the way to Settings to show hidden ones again.
@Composable
fun SidebarEntry(app: AppState, name: String, shown: List<String>, row: @Composable () -> Unit) {
    val pointer = LocalPointer.current
    Box(
        Modifier.onRightClick {
            app.popups.showAt(pointer.point) { close ->
                val at = shown.indexOf(name)
                MenuTitle(name)
                MenuRow("Move up", { SidebarLayout.move(name, shown, -1); close() }, OctoIcons.Ascending, enabled = at > 0)
                MenuRow("Move down", { SidebarLayout.move(name, shown, 1); close() }, OctoIcons.Descending, enabled = at in 0 until shown.lastIndex)
                MenuRow("Hide from the sidebar", { SidebarLayout.hide(name, true); close() }, OctoIcons.Conceal)
                MenuSeparator()
                MenuRow("Sidebar settings", { close(); app.openSettings(SettingsKey.Look, SIDEBAR_CARD) }, OctoIcons.Settings)
            }
        },
    ) { row() }
}

// Settings > Appearance > Sidebar: a switch for each entry, and Octo's order back.
@Composable
fun SidebarCard() {
    SettingsCard(SIDEBAR_CARD, OctoIcons.Library) {
        (listOf(SidebarLayout.FAVOURITES) + SidebarLayout.Library + SidebarLayout.Yours).forEach { name ->
            SwitchRow(name, null, SidebarLayout.shows(name)) { on -> SidebarLayout.hide(name, !on) }
        }
        ActionRow("Original order", "Puts the entries back in the order they came in. A right click on an entry moves it.", "Reset", { Ter0Settings.sidebar(order = emptyList()) }, enabled = Ter0Settings.sidebarOrder.isNotEmpty())
        SettingRow("Playlist size", "How tall the playlists, folders and Favorites are in the sidebar.") {
            ChoiceButton(SidebarSize.entries, Ter0Settings.sidebarSize, { it.label }, { Ter0Settings.sidebarSize(it) }, title = "Playlist size")
        }
    }
}

// A playlist's cover in the sidebar: a click plays the playlist (the name
// still opens it), with a play sign over the cover under the pointer.
@Composable
fun PlayableCover(app: AppState, playlist: Playlist, enabled: Boolean, cover: @Composable () -> Unit) {
    CoverPlayTarget(playlist.name, Corner.ArtSShape, if (enabled) ({ app.openPlaying(Page.Playlist(playlist.id), playlist.name) }) else null) { cover() }
}

// The caption stays a normal link. Only the nested image starts playback.
@Composable
fun CoverPlayTarget(name: String, shape: Shape, play: (() -> Unit)?, content: @Composable BoxScope.() -> Unit) {
    if (play == null || !Brand.HOME_MIXES) return Box(content = content)
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(Modifier.hoverable(hover).clickable(role = Role.Button, onClickLabel = "Play and open $name", onClick = play)
        .semantics { contentDescription = "Play and open $name" }, contentAlignment = Alignment.Center) {
        content()
        if (hovered) {
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.5f), shape))
            Glyph(OctoIcons.Play, size = IconSize.Transport, tint = Color.White)
        }
    }
}

// The destination page owns the request. Consume the intent once, before
// related albums load or another playlist refresh can start playback again.
fun AppState.openPlaying(page: Page, title: String) {
    val alreadyHere = navigator.current.page == page
    navigator.go(page)
    val visit = navigator.current
    coverPlay = visit to title
    if (alreadyHere && page is Page.Playlist) {
        playlistView(page.id)?.let { playCoverResult(visit, it.entry) }
    }
}

internal fun AppState.playCoverResult(visit: Visit, songs: List<Song>) {
    val (target, title) = coverPlay ?: return
    if (target != visit || navigator.current != visit) return
    coverPlay = null
    if (songs.isEmpty()) notice = "Couldn’t play $title." else {
        val page = visit.page
        val generated = page is Page.Playlist && playlists.any { it.id == page.id && it.isGeneratedMix() }
        play(songs, source = title, automatic = generated)
    }
}
