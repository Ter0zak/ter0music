package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.player.DeviceFormat
import app.winters.octo.desktop.player.PlayFormat
import app.winters.octo.desktop.player.SongFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class QualityBadgeTest {
    @get:Rule val folder = TemporaryFolder()

    private fun card(root: File, card: String, text: String) {
        File(root, "$card/pcm0p/sub0").apply { mkdirs() }.resolve("hw_params").writeText(text)
    }

    @Test
    fun theCardsRateIsReadFromItsOpenStream() {
        val root = folder.newFolder("asound")
        card(root, "card0", "closed\n")
        card(root, "card4", "access: MMAP_INTERLEAVED\nformat: S32_LE\nsubformat: STD\nchannels: 2\nrate: 96000 (96000/1)\nperiod_size: 1024\n")
        assertEquals(96_000, SoundCard.playbackRate(root))
    }

    @Test
    fun noOpenStreamOrTwoRatesIsNotKnown() {
        val root = folder.newFolder("asound")
        card(root, "card0", "closed\n")
        assertEquals(null, SoundCard.playbackRate(root))
        card(root, "card1", "rate: 48000 (48000/1)\n")
        card(root, "card2", "rate: 44100 (44100/1)\n")
        assertEquals(null, SoundCard.playbackRate(root))
    }

    private val flac96 = PlayFormat(SongFormat("flac", lossless = true, sampleRate = 96_000, bits = 24), DeviceFormat(96_000, 2, 32, false))

    @Test
    fun theBadgeSaysNativeOrConverted() {
        assertEquals(RateMatch.Native, rateMatch(flac96, 96_000))
        assertEquals(RateMatch.Converted, rateMatch(flac96, 48_000))
        assertEquals(RateMatch.Unknown, rateMatch(flac96, null))
        val mp3 = PlayFormat(SongFormat("mp3", lossless = false, sampleRate = 44_100, bitRate = 320), null)
        assertEquals(RateMatch.Unknown, rateMatch(mp3, 44_100))
        assertTrue(badgeTip(flac96, RateMatch.Converted, 48_000).startsWith("Converted to 48 kHz"))
        assertEquals("MP3, 320 kbps", badgeTip(mp3, RateMatch.Unknown, null))
    }

    // Tidal's tiers: 24-bit or above 48 kHz is Max, 16-bit at 44.1 or 48 is High.
    @Test
    fun tiersFollowTidal() {
        fun flac(bits: Int?, rate: Int?) = PlayFormat(SongFormat("flac", lossless = true, sampleRate = rate, bits = bits), null)
        assertEquals(QualityTier.Max, qualityTier(flac(24, 96_000)))
        assertEquals(QualityTier.Max, qualityTier(flac(24, 44_100)))
        assertEquals(QualityTier.Max, qualityTier(flac(16, 88_200)))
        assertEquals(QualityTier.High, qualityTier(flac(16, 44_100)))
        assertEquals(QualityTier.High, qualityTier(flac(16, 48_000)))
        assertEquals(QualityTier.Lossy, qualityTier(PlayFormat(SongFormat("mp3", lossless = false, bitRate = 320), null)))
    }
}
