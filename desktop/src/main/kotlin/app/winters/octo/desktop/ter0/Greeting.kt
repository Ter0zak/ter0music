package app.winters.octo.desktop.ter0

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
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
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

private val GreetingType = DesktopType.pageTitle.copy(fontSize = 40.sp, fontWeight = FontWeight.Bold)

@Composable
fun GreetingTitle(app: AppState, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = Space.L), verticalAlignment = Alignment.CenterVertically) {
        Txt(greeting(greetingName(app)), GreetingType, OctoColors.TextPrimary, Modifier.weight(1f), maxLines = 1)
        trailing()
    }
}

// Eight albums played lately, four across, each a click from its page.
@Composable
fun QuickTiles(app: AppState, albums: List<Album>) {
    val shown = albums.take(8)
    if (shown.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(bottom = Space.Xl), verticalArrangement = Arrangement.spacedBy(Space.M)) {
        shown.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Space.M)) {
                row.forEach { album -> QuickTile(app, album, Modifier.weight(1f)) }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun QuickTile(app: AppState, album: Album, modifier: Modifier) {
    Row(
        modifier
            .height(56.dp)
            .background(OctoColors.SurfaceRaised.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Button) { app.navigator.go(Page.Album(album.id)) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(album.coverArt, Modifier.size(56.dp), shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp), placeholder = OctoIcons.Album)
        Spacer(Modifier.width(Space.M))
        CutTxt(album.name, DesktopType.emphasis, OctoColors.TextPrimary, Modifier.weight(1f).padding(end = Space.M))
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
