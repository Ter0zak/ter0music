package app.winters.octo.desktop.ter0

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import app.winters.octo.design.AudioMuseOledBlack
import app.winters.octo.design.AudioMuseRimWidth
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.FocusRing
import app.winters.octo.design.Glyph
import app.winters.octo.design.IconSize
import app.winters.octo.design.LocalTabStops
import app.winters.octo.design.MenuRow
import app.winters.octo.design.MenuTitle
import app.winters.octo.design.MenuSeparator
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoInk
import app.winters.octo.design.Space
import app.winters.octo.design.TooltipPopup
import app.winters.octo.design.Txt
import app.winters.octo.design.audioMuseGradientBrush
import app.winters.octo.design.audioMuseGradientTint
import app.winters.octo.design.buttonMotion
import app.winters.octo.design.rememberButtonLook
import app.winters.octo.design.rememberTooltipState
import app.winters.octo.design.tabStop
import app.winters.octo.design.tooltipTarget
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.Cover
import app.winters.octo.subsonic.SONIC_SIMILARITY_EXTENSION
import app.winters.octo.subsonic.Song
import app.winters.octo.subsonic.SonicMatch
import app.winters.octo.subsonic.sonicPath
import app.winters.octo.subsonic.sonicSimilar
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// AudioMuse-AI through Navidrome (OpenSubsonic's sonicSimilarity): songs
// that sound like one, and a path of songs from one to another. Offered
// only when the server says it can.
object Sonic {
    var offered by mutableStateOf(false)
        private set

    // The song a path starts from, picked with "Start a path here".
    var pathStart by mutableStateOf<Song?>(null)

    @Composable
    fun Follow(app: AppState) {
        val connection = app.connection
        LaunchedEffect(connection) {
            offered = Brand.SONIC && connection != null && runCatching { connection.client.supports(SONIC_SIMILARITY_EXTENSION) }.getOrDefault(false)
        }
    }
}

// The song, then the songs that sound most like it.
fun AppState.sonicMix(seed: Song) {
    val client = connection?.client ?: return
    val index = library?.index
    if (listOf(seed).mixSongs(index).isEmpty()) {
        notice = "This song is excluded from mixes by your playback settings."
        return
    }
    scope.launch {
        val matches = try {
            client.sonicSimilar(seed.id, 40)
        } catch (e: Exception) {
            notice = sonicTrouble(e)
            return@launch
        }
        if (matches.isEmpty()) {
            notice = "AudioMuse found nothing that sounds like \"${seed.title}\" (has it analysed this song?)."
            return@launch
        }
        val songs = (listOf(seed) + matches.map { it.entry }).mixSongs(library?.index ?: index).distinctBy { it.id }
        if (songs.isEmpty()) notice = "No eligible songs for this mix."
        else play(songs, source = "Sounds like ${seed.title}")
    }
}

fun AppState.sonicAlbumMix(albumName: String, albumSongs: List<Song>) {
    val client = connection?.client ?: return
    val index = library?.index
    val seeds = albumSongs.mixSongs(index).take(4)
    if (seeds.isEmpty()) {
        notice = "No eligible songs on \"$albumName\" for an AudioMuse mix."
        return
    }
    scope.launch {
        val lists = coroutineScope {
            seeds.map { seed ->
                async {
                    try {
                        client.sonicSimilar(seed.id, 30).map { it.entry }
                    } catch (_: Exception) {
                        emptyList()
                    }
                }
            }.awaitAll()
        }
        val interleaved = buildList {
            addAll(seeds)
            val maxLen = lists.maxOfOrNull { it.size } ?: 0
            for (i in 0 until maxLen) {
                for (list in lists) {
                    list.getOrNull(i)?.let(::add)
                }
            }
        }
        val filtered = interleaved.mixSongs(library?.index ?: index)
        val deduped = ArrayList<Song>()
        val seenIds = HashSet<String>()
        val seenMbids = HashSet<String>()
        val seenIsrcs = HashSet<String>()
        val seenText = HashSet<String>()
        for (song in filtered) {
            if (!seenIds.add(song.id)) continue
            val mbid = song.musicBrainzId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
            if (mbid != null && mbid in seenMbids) continue
            val isrcs = song.isrc.map { it.trim().uppercase() }.filter { it.isNotEmpty() }
            if (isrcs.any { it in seenIsrcs }) continue
            val textKey = "${song.title.trim().lowercase()}|${song.artist.orEmpty().trim().lowercase()}"
            if (textKey in seenText) continue
            if (mbid != null) seenMbids.add(mbid)
            seenIsrcs.addAll(isrcs)
            seenText.add(textKey)
            deduped += song
            if (deduped.size >= 50) break
        }
        if (deduped.isEmpty()) {
            notice = "AudioMuse found nothing that sounds like \"$albumName\"."
        } else {
            play(deduped, source = "Mix from $albumName")
        }
    }
}

// The path from the song picked as its start to `end`.
fun AppState.playSonicPath(end: Song) {
    val client = connection?.client ?: return
    val start = Sonic.pathStart ?: return
    scope.launch {
        val path = try {
            client.sonicPath(start.id, end.id, 25)
        } catch (e: Exception) {
            notice = sonicTrouble(e)
            return@launch
        }
        if (path.isEmpty()) {
            notice = "AudioMuse found no path from \"${start.title}\" to \"${end.title}\"."
            return@launch
        }
        Sonic.pathStart = null
        val endpoints = setOf(start.id, end.id)
        val steps = path.map { it.entry }
        val middle = steps.filterNot { it.id in endpoints }.automaticSongs(library?.index, listOf(start, end))
        val allowed = middle.mapTo(HashSet()) { it.id } + endpoints
        play(steps.filter { it.id in allowed }, source = "${start.title} → ${end.title}")
    }
}

// Navidrome's similarity and path endpoints both need a recording ID.
internal fun artistSonicSeed(popular: List<Song>, albumTracks: List<Song>): Song? {
    val candidates = popular + albumTracks
    val excluded = candidates.filter { it.skipMix() }.mapTo(HashSet()) { it.id }
    return candidates.firstOrNull { it.id.isNotBlank() && !it.isExternal && it.id !in excluded }
}

@Composable
internal fun ColumnScope.ArtistSonicRows(app: AppState, popular: List<Song>, albumTracks: List<Song>, close: () -> Unit) {
    if (!Sonic.offered) return
    val seed = remember(popular, albumTracks, Ter0Settings.skipTagged) { artistSonicSeed(popular, albumTracks) } ?: return
    MenuSeparator()
    MenuTitle("AudioMuse · ${seed.title}")
    SonicRows(app, seed, close)
}

// AudioMuse star-soundwave vector rendered with the fixed 3-stop pastel gradient.
@Composable
fun AudioMuseIcon(size: Dp = IconSize.Table, modifier: Modifier = Modifier) {
    Glyph(OctoIcons.AudioMuse, modifier = modifier.audioMuseGradientTint(), size = size)
}

// Circular AudioMuse mix toolbar button matching the adjacent Shuffle button's
// size and motion: pure OLED black interior, 1.5dp 3-stop gradient rim, and
// gradient star-soundwave glyph.
@Composable
fun AudioMuseMixButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = ControlHeight.L,
) {
    val interaction = remember { MutableInteractionSource() }
    val look = rememberButtonLook(interaction)
    val tip = rememberTooltipState()
    Box(
        modifier
            .size(size)
            .buttonMotion(look, CircleShape, OctoColors.FocusRing)
            .alpha(if (enabled) 1f else OctoInk.DisabledAlpha)
            .clip(CircleShape)
            .background(AudioMuseOledBlack)
            .border(AudioMuseRimWidth, audioMuseGradientBrush(), CircleShape)
            .hoverable(interaction)
            .pointerHoverIcon(PointerIcon.Hand)
            .tabStop(LocalTabStops.current)
            .tooltipTarget(tip)
            .clickable(interactionSource = interaction, indication = FocusRing(CircleShape), enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AudioMuseIcon(size = IconSize.Toolbar)
        TooltipPopup(tip, description)
    }
}

// The song menu's AudioMuse rows, for one song.
@Composable
fun ColumnScope.SonicRows(app: AppState, song: Song?, close: () -> Unit) {
    if (!Sonic.offered || song == null) return
    MenuRow("Sonic Mix", { close(); app.sonicMix(song) }, leading = { AudioMuseIcon(size = IconSize.Table) })
    val start = Sonic.pathStart
    if (start != null && start.id != song.id) {
        MenuRow("Path to here", { close(); app.playSonicPath(song) }, OctoIcons.LeftRight)
    } else {
        MenuRow("Start a path here", {
            close()
            Sonic.pathStart = song
            app.notice = "Path starts at \"${song.title}\". Choose Path to here on another song or artist."
        }, OctoIcons.LeftRight)
    }
}

// The Info panel's "Sounds like": the closest five, how close, a click plays.
@Composable
fun SoundsLike(app: AppState, song: Song) {
    if (!Sonic.offered) return
    val client = app.connection?.client ?: return
    val matches by produceState(emptyList<SonicMatch>(), song.id, Ter0Settings.skipTagged, app.library?.index) {
        val found = withContext(Dispatchers.IO) { runCatching { client.sonicSimilar(song.id, 12) }.getOrDefault(emptyList()) }
        val safe = found.map { it.entry }.automaticSongs(app.library?.index, listOf(song), mix = true).mapTo(HashSet()) { it.id }
        value = found.filter { it.entry.id != song.id && it.entry.id in safe }.distinctBy { it.entry.id }.take(5)
    }
    if (matches.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = Space.L), verticalArrangement = Arrangement.spacedBy(Space.Xs)) {
        Txt("Sounds like (AudioMuse)", DesktopType.meta, OctoColors.TextSecondary)
        matches.forEachIndexed { at, match ->
            Row(
                Modifier.fillMaxWidth().pointerHoverIcon(PointerIcon.Hand)
                    .clickable(role = Role.Button) { app.play(listOf(song) + matches.drop(at).map { it.entry }, start = 1, source = "Sounds like ${song.title}") }
                    .padding(vertical = Space.Xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.M),
            ) {
                Cover(match.entry.coverArt, Modifier.size(36.dp), shape = Corner.ArtSShape, placeholder = OctoIcons.Songs)
                Column(Modifier.weight(1f)) {
                    CutTxt(match.entry.title, DesktopType.body, OctoColors.TextPrimary, Modifier)
                    CutTxt(match.entry.displayArtist ?: match.entry.artist.orEmpty(), DesktopType.meta, OctoColors.TextSecondary, Modifier)
                }
                Txt("${(match.similarity * 100).roundToInt()}%", DesktopType.meta, OctoColors.TextMuted)
            }
        }
    }
}

// Navidrome couldn't get an answer from AudioMuse: say so, and where to look.
private fun sonicTrouble(e: Exception): String =
    "Navidrome couldn't ask AudioMuse (${e.message ?: e.javaClass.simpleName}). Check the AudioMuse plugin's address and API token in Navidrome."

