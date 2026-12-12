package app.winters.octo.desktop.ter0

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomanizeTest {
    @Test
    fun hangulInTheRevisedRomanization() {
        assertEquals("jeonsomi", romanize("전소미"))
        assertEquals("aiyu", romanize("아이유"))
        assertEquals("teuwaiseu", romanize("트와이스"))
        assertEquals("STAYC seuteissi", romanize("STAYC 스테이씨"))
        assertEquals("seuteissi", romanize("스테이씨"))
    }

    @Test
    fun kanaInHepburn() {
        assertEquals("yorushika", romanize("ヨルシカ"))
        assertEquals("kyari", romanize("きゃり"))
        assertEquals("matta", romanize("まった"))
        assertEquals("pafyumu", romanize("パフューム"))
        assertEquals("ti", romanize("ティ"))
        assertEquals("宇多田hikaru", romanize("宇多田ヒカル"))
    }

    @Test
    fun latinWordsFindNamesInHangulAndKana() {
        assertTrue(romanMatches("jeon somi", "전소미"))
        assertTrue(romanMatches("Jisoo", "지수"))
        assertTrue(romanMatches("lee jieun", "이지은"))
        assertTrue(romanMatches("hikaru", "宇多田ヒカル"))
        assertTrue(romanMatches("yorushika", "ヨルシカ", null))
        assertFalse(romanMatches("radiohead", "전소미"))
        // Hangul typed matches as it is, not this way; Latin names need none.
        assertFalse(romanMatches("전소미", "전소미"))
        assertFalse(romanMatches("somi", "SOMI"))
    }

    // Korean lines get a romanized line; Japanese only without kanji; a
    // line the source already romanized keeps its own.
    @Test
    fun lyricsGetALineInLatinLetters() {
        val lyrics = app.winters.octo.lyrics.Lyrics(
            synced = true,
            lines = listOf(
                app.winters.octo.lyrics.LyricLine(text = "사랑해 너를"),
                app.winters.octo.lyrics.LyricLine(text = "きみがすき"),
                app.winters.octo.lyrics.LyricLine(text = "君が好き"),
                app.winters.octo.lyrics.LyricLine(text = "Hello"),
                app.winters.octo.lyrics.LyricLine(text = "안녕", romanization = "annyeong (given)"),
            ),
            source = app.winters.octo.lyrics.LyricsSource.entries.first(),
        )
        val shown = romanizedLyrics(lyrics, on = true).lines.map { it.romanization }
        assertEquals("saranghae neoreul", shown[0])
        // Japanese through the dictionary: kanji read too, words apart.
        assertTrue(shown[1].orEmpty(), shown[1].orEmpty().replace(" ", "") == "kimigasuki")
        assertTrue(shown[2].orEmpty(), shown[2].orEmpty().replace(" ", "") == "kimigasuki")
        assertEquals(listOf(null, "annyeong (given)"), shown.drop(3))
        assertEquals(lyrics, romanizedLyrics(lyrics, on = false))
    }

    // A song with no kana is Chinese: pinyin with tones.
    @Test
    fun chineseLyricsGetPinyin() {
        assertEquals("nǐ zǒng shì", Readings.chinese("你總是"))
        assertEquals("ài nǐ I know", Readings.chinese("愛你 I know"))
        val lyrics = app.winters.octo.lyrics.Lyrics(true, listOf(app.winters.octo.lyrics.LyricLine(text = "你總是偶爾安靜看天空")), app.winters.octo.lyrics.LyricsSource.entries.first())
        assertTrue(romanizedLyrics(lyrics, on = true).lines.first().romanization.orEmpty().startsWith("nǐ zǒng shì"))
    }

    @Test
    fun japaneseParticlesAreReadAsSaid() {
        val read = Readings.japanese(listOf("私は学校へ行く")).first()
        assertTrue(read, read.contains("wa") && read.contains(" e ") && read.startsWith("watashi"))
    }
}

