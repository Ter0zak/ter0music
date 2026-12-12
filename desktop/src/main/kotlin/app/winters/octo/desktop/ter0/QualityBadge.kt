package app.winters.octo.desktop.ter0

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.winters.octo.design.DesktopType
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoTooltip
import app.winters.octo.design.Txt
import app.winters.octo.desktop.player.PlayFormat
import app.winters.octo.desktop.player.PlayerState
import app.winters.octo.desktop.player.codecName
import app.winters.octo.desktop.player.formatLabel
import app.winters.octo.desktop.player.kilohertz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

// The quality badge in the player bar, after Tidal's: the song's format
// ("FLAC 24/96") and whether the sound card really runs at the song's rate.
// ter0music asks for the song's rate (audio-engine follow_song_rate), but
// PipeWire runs one rate for everything, so a call or a video that started
// first keeps it at theirs. The card's own word, from /proc/asound, says
// which happened.

// How the song reaches the sound card.
enum class RateMatch {
    // The card runs at the song's rate: nothing is converted.
    Native,

    // The card runs at another rate: the song is converted to it.
    Converted,

    // Not known: paused (the card sleeps), a lossy song, or no card to read.
    Unknown,
}

// The rate the sound card plays at now, from the kernel's view of each open
// playback stream ("rate: 96000 (96000/1)" in hw_params). Null when none is
// open, or when open ones disagree (two cards at once).
object SoundCard {
    private val Rate = Regex("""^rate:\s*(\d+)""", RegexOption.MULTILINE)

    fun playbackRate(root: File = File("/proc/asound")): Int? {
        val cards = root.listFiles { f -> f.name.startsWith("card") } ?: return null
        val rates = cards.flatMap { card ->
            card.listFiles { f -> f.name.startsWith("pcm") && f.name.endsWith("p") }.orEmpty().flatMap { pcm ->
                pcm.listFiles { f -> f.name.startsWith("sub") }.orEmpty().mapNotNull { sub -> rateIn(File(sub, "hw_params")) }
            }
        }.distinct()
        return rates.singleOrNull()
    }

    fun rateIn(file: File): Int? = runCatching { Rate.find(file.readText())?.groupValues?.get(1)?.toInt() }.getOrNull()
}

fun rateMatch(format: PlayFormat?, cardRate: Int?): RateMatch {
    val song = format?.song ?: return RateMatch.Unknown
    val songRate = song.sampleRate ?: return RateMatch.Unknown
    if (!song.lossless || cardRate == null) return RateMatch.Unknown
    return if (cardRate == songRate) RateMatch.Native else RateMatch.Converted
}

// The words over the badge.
fun badgeTip(format: PlayFormat?, match: RateMatch, cardRate: Int?): String {
    val song = format?.song ?: return ""
    val rate = song.sampleRate?.let { "${kilohertz(it)} kHz" }
    return when (match) {
        RateMatch.Native -> "Native: the sound card runs at $rate, the song's own rate. Nothing is converted."
        RateMatch.Converted -> "Converted to ${kilohertz(cardRate ?: 0)} kHz: the sound card was already running at that rate for another app. " +
            "It moves to the song's rate once nothing else is playing."
        RateMatch.Unknown -> when {
            !song.lossless -> listOfNotNull(codecName(song.codec), song.bitRate?.let { "$it kbps" }).joinToString(", ")
            else -> listOfNotNull("Lossless ${codecName(song.codec)}", song.bits?.let { "$it-bit" }, rate).joinToString(", ")
        }
    }
}

// Tidal's tiers: Max for more than CD quality (24-bit, or above 48 kHz),
// High for CD quality lossless (16-bit at 44.1 or 48 kHz), and lossy below.
enum class QualityTier { Max, High, Lossy }

fun qualityTier(format: PlayFormat?): QualityTier {
    val song = format?.song ?: return QualityTier.Lossy
    if (!song.lossless) return QualityTier.Lossy
    val hiRes = (song.bits ?: 16) > 16 || (song.sampleRate ?: 0) > 48_000
    return if (hiRes) QualityTier.Max else QualityTier.High
}

// Tidal's colours: gold for Max, teal for High; lossy stays quiet.
private val MaxGold = Color(0xFFFFD432)
private val HighTeal = Color(0xFF33FFEE)

@Composable
private fun tierInk(tier: QualityTier): Color = when (tier) {
    QualityTier.Max -> MaxGold
    QualityTier.High -> HighTeal
    QualityTier.Lossy -> OctoColors.TextMuted
}

@Composable
fun QualityBadge(state: PlayerState) {
    val format = state.format
    val label = formatLabel(format) ?: return
    var cardRate by remember { mutableStateOf<Int?>(null) }
    // Read every two seconds while playing; the card sleeps while paused.
    LaunchedEffect(state.playing, state.current?.key, format?.output?.sampleRate) {
        if (!state.playing) {
            cardRate = null
            return@LaunchedEffect
        }
        while (true) {
            cardRate = withContext(Dispatchers.IO) { SoundCard.playbackRate() }
            delay(2_000)
        }
    }
    val match = rateMatch(format, cardRate)
    val ink = tierInk(qualityTier(format))
    val tip = badgeTip(format, match, cardRate)
    OctoTooltip(tip) {
        Box(
            Modifier
                .border(1.dp, ink.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp)
                .semantics { contentDescription = "$label. $tip" },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Txt(label, DesktopType.meta, ink)
                if (match == RateMatch.Converted) Txt("→ ${kilohertz(cardRate ?: 0)}", DesktopType.meta, OctoColors.TextMuted)
            }
        }
    }
}
