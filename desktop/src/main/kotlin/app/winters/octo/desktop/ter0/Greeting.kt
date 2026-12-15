package app.winters.octo.desktop.ter0

import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import app.winters.octo.subsonic.Playlist
import app.winters.octo.playback.QueueSource
import app.winters.octo.desktop.ui.PlaylistPicture
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.desktop.queue.ResumeOffer
import app.winters.octo.design.Glyph
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.GlassField
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.design.Txt
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.Cover
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.pages.SettingRow
import app.winters.octo.desktop.pages.SettingsCard
import app.winters.octo.subsonic.Album
import java.time.LocalDateTime
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.TextOverflow

// Home's title, Sonor's way: a greeting by the time of day with the
// listener's name (theirs from Settings, else their Navidrome account),
// with a wink late at night; then eight albums played lately as tiles.

private val LateNight = listOf("Up late, %s?", "Vibing this late, %s?", "Still awake, %s?", "Night owl mode, %s?")

fun greeting(name: String?, now: LocalDateTime = LocalDateTime.now()): String {
    val hour = now.hour
    val who = name?.trim()?.takeIf(String::isNotEmpty)
    fun with(words: String) = if (who != null) "$words, $who" else words
    return when (hour) {
        in 0..4 -> LateNight[now.dayOfYear % LateNight.size].let { if (who != null) it.format(who) else it.replace(", %s", "") }
        in 5..11 -> with("Good morning")
        in 12..17 -> with("Good afternoon")
        else -> with("Good evening")
    }
}

fun greetingName(app: AppState): String? = Ter0Settings.greetingName.ifBlank { app.connection?.client?.username.orEmpty() }.takeIf(String::isNotBlank)

fun displayDeviceName(device: String?): String? = device?.trim()?.takeIf(String::isNotEmpty)?.let {
    if (it.equals("ter0music", ignoreCase = true) || it.equals("Octo", ignoreCase = true)) Brand.SHOWN_NAME else it
}

private val GreetingType by lazy {
    val bytes = Brand::class.java.getResourceAsStream("/octo-fonts/outfit.ttf")!!.use { it.readBytes() }
    DesktopType.pageTitle.copy(fontFamily = FontFamily(Font("Outfit Bold", bytes, FontWeight.Bold)),
        fontSize = 42.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
}

@Composable
fun GreetingTitle(app: AppState, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = Space.Xl), verticalAlignment = Alignment.CenterVertically) {
        val name = greetingName(app)?.trim().orEmpty()
        val message = greeting(name)
        val accent = OctoColors.Accent
        val title = buildAnnotatedString {
            append(message)
            val at = message.lastIndexOf(name)
            if (name.isNotEmpty() && at >= 0) addStyle(SpanStyle(color = accent), at, at + name.length)
        }
        BasicText(title, Modifier.weight(1f).semantics { heading() }, style = GreetingType.copy(color = OctoColors.TextPrimary),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

// Notes the playlist playing (the queue names where its songs came from),
// for the tiles; Navidrome keeps no "last played" for playlists.
@Composable
fun FollowPlayedPlaylists(app: AppState) {
    val source by remember(app.player) { app.player.state.map { it.current?.source }.distinctUntilChanged() }.collectAsState(null)
    LaunchedEffect(source, app.playlists) {
        val name = (source as? QueueSource.Played)?.name ?: return@LaunchedEffect
        app.playlists.firstOrNull { it.name == name || YearFolders.shown(it.name) == name }?.let { Ter0Settings.playedPlaylist(it.id) }
    }
}

// The playlists for the tiles: played lately, then the latest changed.
fun tilePlaylists(playlists: List<Playlist>, played: List<String>, count: Int = 4): List<Playlist> {
    val byId = playlists.associateBy { it.id }
    val recent = played.mapNotNull(byId::get)
    return (recent + playlists.sortedByDescending { it.changed.orEmpty() }).distinctBy { it.id }.take(count)
}

// Four albums played lately on the first row, four playlists on the second.
@Composable
fun QuickTiles(app: AppState, albums: List<Album>) {
    val lists = tilePlaylists(app.playlists, Ter0Settings.playedPlaylists)
    val rows = listOf(albums.take(4).map { a -> Tile(a.name, Page.Album(a.id), { m, sh -> Cover(a.coverArt, m, shape = sh, placeholder = OctoIcons.Album) }) { app.navigator.go(Page.Album(a.id)) } },
        lists.map { p -> Tile(YearFolders.shown(p.name), Page.Playlist(p.id), { m, sh -> PlaylistPicture(app, p, m, sh) }) { app.navigator.go(Page.Playlist(p.id)) } })
        .filter { it.isNotEmpty() }
    if (rows.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(bottom = Space.Xl), verticalArrangement = Arrangement.spacedBy(Space.M)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.M)) {
                row.forEach { tile -> QuickTile(app, tile, Modifier.weight(1f)) }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private val TileArt = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)

@Composable
private fun Modifier.homeTile() = background(OctoColors.SurfaceRaised.copy(alpha = 0.7f), RoundedCornerShape(6.dp))

@Composable
fun ResumeRow(app: AppState, offer: ResumeOffer) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = Space.Xl).homeTile().padding(end = Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.M),
    ) {
        Cover(offer.remote.current?.coverArt, Modifier.size(56.dp), shape = TileArt, placeholder = OctoIcons.Songs)
        Column(Modifier.weight(1f)) {
            val caption = displayDeviceName(offer.device)?.let { "Pick up where you left off on $it" } ?: "Pick up where you left off"
            CutTxt(caption, DesktopType.meta, OctoColors.TextMuted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                CutTxt(offer.title, DesktopType.emphasis, modifier = Modifier.weight(1f, fill = false))
                offer.artist?.let { CutTxt(" · $it", DesktopType.body, OctoColors.TextSecondary, Modifier.weight(1f, fill = false)) }
            }
        }
        Row(
            Modifier.background(OctoColors.Accent.copy(alpha = 0.13f), RoundedCornerShape(6.dp))
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(role = Role.Button) { app.queueSync.take(offer) }
                .padding(horizontal = Space.L, vertical = Space.M),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.Xs),
        ) {
            Glyph(OctoIcons.Play, size = IconSize.Table, tint = OctoColors.Accent)
            Txt("Resume", DesktopType.emphasis, OctoColors.Accent)
        }
        IconAction(OctoIcons.Close, "Dismiss resume suggestion", { app.queueSync.dismiss(offer) },
            iconSize = IconSize.Table, tint = OctoColors.TextSecondary)
    }
}

private class Tile(val title: String, val page: Page, val picture: @Composable (Modifier, Shape) -> Unit, val open: () -> Unit)

@Composable
private fun QuickTile(app: AppState, tile: Tile, modifier: Modifier) {
    Row(
        modifier
            .height(56.dp)
            .homeTile()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Button, onClick = tile.open),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardCover(tile.title, TileArt, { app.openPlaying(tile.page, tile.title) }, small = true) { tile.picture(Modifier.size(56.dp), TileArt) }
        Spacer(Modifier.width(Space.M))
        CutTxt(tile.title, DesktopType.emphasis, OctoColors.TextPrimary, Modifier.weight(1f).padding(end = Space.M))
    }
}

// Settings > Home: the name the greeting uses.
@Composable
fun GreetingCard(app: AppState) {
    var name by remember { mutableStateOf(Ter0Settings.greetingName) }
    SettingsCard("Greeting", OctoIcons.Home) {
        SettingRow("Your name", "For Home's greeting. Empty: your Navidrome name (${app.connection?.client?.username.orEmpty()}).") {
            Box(Modifier.width(220.dp)) {
                GlassField(name, { name = it; Ter0Settings.greetingName(it) }, Modifier.fillMaxWidth(), placeholder = app.connection?.client?.username.orEmpty())
            }
        }
    }
}
