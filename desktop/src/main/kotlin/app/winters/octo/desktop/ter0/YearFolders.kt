package app.winters.octo.desktop.ter0

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.FrameSize
import app.winters.octo.design.Glyph
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoTooltip
import app.winters.octo.design.RowHeight
import app.winters.octo.design.Space
import app.winters.octo.design.TooltipSide
import app.winters.octo.design.hoverLift
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.playlists.SidebarPlaylistRow
import app.winters.octo.desktop.ui.FolderIndent
import app.winters.octo.desktop.ui.FolderTile
import app.winters.octo.subsonic.Playlist
import app.winters.octo.subsonic.PlaylistFolder
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

// Monthly playlists named "YY_MM Name" ("26_04 April Change Up") or a
// year's own "YY Name" ("26 HoF") sit in a folder for their year (2026),
// and show without the prefix: "April Change Up", "HoF", or the month's
// name for one named "26_12" alone. Only in this app: the names on
// Navidrome (and in Symfonium) stay as they are. A year counts once a
// "YY_MM" playlist has it, so a name like "50 Cent" stays put.

private val Dated = Regex("""^(\d{2})(?:_(\d{2}))?(?:\s+(.*))?$""")

data class DatedName(val year: Int, val month: Int?, val rest: String)

fun datedName(name: String): DatedName? {
    val match = Dated.matchEntire(name.trim()) ?: return null
    val year = 2000 + match.groupValues[1].toInt()
    val month = match.groupValues[2].takeIf { it.isNotEmpty() }?.toInt()
    if (month != null && month !in 1..12) return null
    val rest = match.groupValues[3].trim()
    if (month == null && rest.isEmpty()) return null
    return DatedName(year, month, rest)
}

// The years with at least one "YY_MM" playlist, no later than this one.
fun monthlyYears(names: List<String>, thisYear: Int = LocalDate.now().year): Set<Int> =
    names.mapNotNull(::datedName).filter { it.month != null && it.year <= thisYear }.mapTo(HashSet()) { it.year }

// The year folder a playlist goes in, or null.
fun yearOf(name: String, years: Set<Int>): Int? = datedName(name)?.year?.takeIf { it in years }

// The name as the app shows it.
fun shownName(name: String, years: Set<Int>): String {
    val dated = datedName(name)?.takeIf { it.year in years } ?: return name
    return dated.rest.ifEmpty { Month.of(dated.month!!).getDisplayName(TextStyle.FULL, Locale.getDefault()).replaceFirstChar { it.titlecase() } }
}

const val YEAR_FOLDER = "ter0y:"

object YearFolders {
    var years by mutableStateOf<Set<Int>>(emptySet())
        private set

    val on: Boolean get() = Brand.YEAR_FOLDERS && Ter0Settings.yearFolders

    // A playlist's name as the app shows it (the sidebar, its page, its
    // designed cover).
    fun shown(name: String): String = if (on) shownName(name, years) else name

    fun isYear(folder: PlaylistFolder): Boolean = folder.id.startsWith(YEAR_FOLDER)

    @Composable
    fun Follow(app: AppState) {
        if (!Brand.YEAR_FOLDERS) return
        val names = app.playlists.map { it.name }
        LaunchedEffect(names) { years = monthlyYears(names) }
    }
}

// The sidebar's playlist rows with the year folders: pinned ones first, then
// the rest in the order given, a year's folder where its first playlist
// would be, holding the year's playlists (in that order) while open.
fun yearFolderRows(playlists: List<Playlist>, pinned: List<String>, open: Set<String>, rail: Boolean, years: Set<Int>): List<SidebarPlaylistRow> {
    val out = ArrayList<SidebarPlaylistRow>()
    val byId = playlists.associateBy { it.id }
    val pinnedIds = pinned.toSet()
    pinned.distinct().mapNotNull(byId::get).forEach { out += SidebarPlaylistRow.Item(it, 0, pinned = true, first = true) }
    val rest = playlists.filter { it.id !in pinnedIds }
    val members = rest.groupBy { yearOf(it.name, years) }
    val placed = HashSet<Int>()
    for (playlist in rest) {
        val year = yearOf(playlist.name, years)
        if (year == null) {
            out += SidebarPlaylistRow.Item(playlist, 0, pinned = false)
            continue
        }
        if (!placed.add(year)) continue
        val folder = PlaylistFolder("$YEAR_FOLDER$year", year.toString())
        val shown = !rail && folder.id in open
        val inside = members[year].orEmpty()
        out += SidebarPlaylistRow.Folder(folder, 1, shown, inside.size, 0)
        if (shown) inside.forEach { out += SidebarPlaylistRow.Item(it, 1, pinned = false) }
    }
    return out
}

// A year's folder row: Octo's folder look, opening and folding with a
// click; no menu, since the folder is only this app's.
@Composable
fun YearFolderRow(app: AppState, row: SidebarPlaylistRow.Folder, rail: Boolean) {
    val folder = row.folder
    val count = "${row.playlists} playlist${if (row.playlists == 1) "" else "s"}"
    val content: @Composable () -> Unit = {
        Box(
            Modifier
                .fillMaxWidth()
                .height(RowHeight.Nav + Space.Xs)
                .hoverLift(Corner.ControlShape, lifted = false)
                .clickable(role = Role.Button) {
                    if (rail) {
                        app.updateFrame { it.copy(openFolders = it.openFolders + folder.id) }
                    } else {
                        app.updateFrame { it.copy(openFolders = if (row.open) it.openFolders - folder.id else it.openFolders + folder.id) }
                    }
                }
                .semantics {
                    contentDescription = "${folder.name}, folder, $count"
                    if (!rail) stateDescription = if (row.open) "Open" else "Folded"
                },
            contentAlignment = if (rail) Alignment.Center else Alignment.CenterStart,
        ) {
            Row(
                Modifier.padding(start = if (rail) Space.None else Space.M + FolderIndent * (row.depth - 1), end = if (rail) Space.None else Space.M),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.M + Space.Xxs),
            ) {
                FolderTile(Modifier.size(FrameSize.PlaylistCover))
                if (!rail) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
                        CutTxt(folder.name, DesktopType.body, OctoColors.TextSecondary, Modifier.weight(1f, fill = false))
                        Glyph(OctoIcons.Chevron, Modifier.rotate(if (row.open) 90f else 0f), size = IconSize.Inline - Space.Xxs, tint = OctoColors.TextMuted, exact = true)
                    }
                }
            }
        }
    }
    if (rail) OctoTooltip("${folder.name} · $count", side = TooltipSide.Right) { content() } else content()
}
