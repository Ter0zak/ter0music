package app.winters.octo.desktop.ter0

import net.sourceforge.pinyin4j.format.HanyuPinyinVCharType

import net.sourceforge.pinyin4j.format.HanyuPinyinToneType

import net.sourceforge.pinyin4j.format.HanyuPinyinOutputFormat

import net.sourceforge.pinyin4j.format.HanyuPinyinCaseType

import net.sourceforge.pinyin4j.PinyinHelper

import com.atilika.kuromoji.ipadic.Tokenizer

import app.winters.octo.catalog.searchKey
import app.winters.octo.desktop.search.LibraryResults
import app.winters.octo.lyrics.Lyrics

// Search in Latin letters for names in Hangul or kana: "jeon somi" finds
// 전소미, "yorushika" finds ヨルシカ. Hangul in the Revised Romanization,
// kana in Hepburn; kanji and hanzi stay as they are (they need a
// dictionary). Both sides are loosened the way names are often spelt
// ("jisoo" for 지수 "jisu", "lee" for 이 "i"), and the romanized name is
// matched without its spaces, since Hangul names have none.

private val Initials = listOf("g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h")
private val Medials = listOf("a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i")
private val Finals = listOf("", "k", "k", "k", "n", "n", "n", "t", "l", "k", "m", "l", "l", "l", "p", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t")

private const val HangulFirst = 0xAC00
private const val HangulLast = 0xD7A3

private val Kana: Map<Char, String> = buildMap {
    val rows = listOf(
        "あa いi うu えe おo かka きki くku けke こko さsa しshi すsu せse そso たta ちchi つtsu てte とto",
        "なna にni ぬnu ねne のno はha ひhi ふfu へhe ほho まma みmi むmu めme もmo やya ゆyu よyo",
        "らra りri るru れre ろro わwa ゐi ゑe をo んn がga ぎgi ぐgu げge ごgo ざza じji ずzu ぜze ぞzo",
        "だda ぢji づzu でde どdo ばba びbi ぶbu べbe ぼbo ぱpa ぴpi ぷpu ぺpe ぽpo ぁa ぃi ぅu ぇe ぉo ゔvu ゃya ゅyu ょyo",
    )
    rows.flatMap { it.split(' ') }.forEach { pair ->
        val kana = pair[0]
        put(kana, pair.substring(1))
        // Katakana sit 0x60 above their hiragana.
        put(kana + 0x60, pair.substring(1))
    }
}

private fun isSmallY(c: Char) = c in "ゃゅょャュョ"
private fun isSmallVowel(c: Char) = c in "ァィゥェォ"
private fun isSokuon(c: Char) = c == 'っ' || c == 'ッ'

private fun isHangul(c: Char) = c.code in HangulFirst..HangulLast
private fun isKana(c: Char) = c in 'ぁ'..'ヿ'

// Whether `text` has anything this romanizes.
fun romanizable(text: String): Boolean = text.any { isHangul(it) || isKana(it) }

// `text` with its Hangul and kana in Latin letters; the rest as it is.
fun romanize(text: String): String {
    val out = StringBuilder()
    var double = false
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            isHangul(c) -> {
                val code = c.code - HangulFirst
                out.append(Initials[code / 588]).append(Medials[(code % 588) / 28]).append(Finals[code % 28])
            }
            isSokuon(c) -> double = true
            // A long vowel is written once, as names in Latin letters usually are.
            c == 'ー' -> Unit
            isKana(c) && c in Kana -> {
                var sound = Kana.getValue(c)
                val next = text.getOrNull(i + 1)
                if (next != null && isSmallY(next)) {
                    val y = Kana.getValue(if (next in "ャュョ") next - 0x60 else next).drop(1)
                    sound = when (sound) {
                        "shi" -> "sh$y"
                        "chi" -> "ch$y"
                        "ji" -> "j$y"
                        else -> sound.dropLast(1) + "y" + y
                    }
                    i++
                } else if (next != null && isSmallVowel(next)) {
                    sound = sound.dropLast(1) + Kana.getValue(next)
                    i++
                }
                if (double) {
                    out.append(if (sound.startsWith("ch")) "t" else sound.first())
                    double = false
                }
                out.append(sound)
            }
            else -> out.append(c)
        }
        i++
    }
    return out.toString()
}

// Spellings names often take, folded together on both sides.
private fun loose(text: String): String = text
    .replace("lee", "i")
    .replace("oo", "u")
    .replace("ee", "i")
    .replace("eo", "o")
    .replace("yi", "i")

// Whether the words typed (in Latin letters) are all in the romanized
// `texts`. Nothing typed in Hangul or kana is matched this way: those
// match as they are.
fun romanMatches(query: String, vararg texts: String?): Boolean {
    if (romanizable(query)) return false
    val written = texts.filterNotNull().filter(::romanizable)
    if (written.isEmpty()) return false
    val words = searchKey(query).split(' ').filter(String::isNotEmpty).map(::loose)
    if (words.isEmpty()) return false
    val roman = loose(searchKey(romanize(written.joinToString(" "))).replace(" ", ""))
    return words.all(roman::contains)
}

// The server's answer with what only a romanized match found in the
// library (the server matches names as written, so it can't find 전소미
// for "jeon somi"), after its own.
fun withRomanized(server: LibraryResults, local: LibraryResults?, query: String): LibraryResults {
    if (!Brand.ROMANIZED_SEARCH || local == null || romanizable(query)) return server
    fun <T> more(theirs: List<T>, ours: List<T>, id: (T) -> String, roman: (T) -> Boolean): List<T> {
        val have = theirs.mapTo(HashSet(), id)
        return theirs + ours.filter { id(it) !in have && roman(it) }
    }
    return server.copy(
        artists = more(server.artists, local.artists, { it.id }) { romanMatches(query, it.name) },
        albums = more(server.albums, local.albums, { it.id }) { romanMatches(query, it.name, it.artist) },
        songs = more(server.songs, local.songs, { it.id }) { romanMatches(query, it.title, it.artist, it.album) },
    )
}

const val ROMANIZE_LYRICS = "Romanize Korean and Japanese lyrics"

// Kanji and hanzi, which need a dictionary to be read aloud.
private fun hasIdeographs(text: String) = text.any { it in '\u4E00'..'\u9FFF' || it in '\u3400'..'\u4DBF' }

// Lyrics with a romanized line under each line that needs one, where the
// source gave none: Korean by its rules; Japanese (a song with any kana)
// read through a dictionary, kanji included; Chinese (hanzi, no kana) in
// pinyin with its tones. Heavy for Japanese the first time (the dictionary
// loads), so it runs off the window's thread.
fun romanizedLyrics(lyrics: Lyrics, on: Boolean = Brand.ROMANIZED_SEARCH && Ter0Settings.romanizeLyrics): Lyrics {
    if (!on) return lyrics
    fun needs(text: String) = romanizable(text) || hasIdeographs(text)
    val targets = lyrics.lines.filter { it.romanization.isNullOrBlank() && needs(it.text) }.map { it.text }.distinct()
    if (targets.isEmpty()) return lyrics
    val japanese = lyrics.lines.any { line -> line.text.any(::isKana) }
    val (korean, rest) = targets.partition { line -> line.any(::isHangul) }
    val readings = korean.associateWith(::romanize) + when {
        rest.isEmpty() -> emptyMap()
        japanese -> rest.zip(Readings.japanese(rest)).toMap()
        else -> rest.associateWith { if (hasIdeographs(it)) Readings.chinese(it) else romanize(it) }
    }
    return lyrics.copy(
        lines = lyrics.lines.map { line ->
            val reading = readings[line.text]?.trim()?.takeIf { it.isNotEmpty() && it != line.text }
            if (line.romanization.isNullOrBlank() && reading != null) line.copy(romanization = reading) else line
        },
    )
}

// Readings from dictionaries: Japanese through Kuromoji (IPADIC), loaded
// for one song's lyrics and dropped after; Chinese through pinyin4j.
object Readings {
    // Words that end on the one before: auxiliaries, suffixes.
    private val Joined = setOf("助動詞")

    @Synchronized
    fun japanese(lines: List<String>): List<String> {
        val tokenizer = runCatching { Tokenizer() }.getOrNull() ?: return lines.map(::romanize)
        return lines.map { line ->
            val out = StringBuilder()
            tokenizer.tokenize(line).forEach { token ->
                val surface = token.surface
                val reading = token.reading?.takeIf { it != "*" && it.isNotBlank() }
                val particle = token.partOfSpeechLevel1 == "助詞"
                val sound = when {
                    particle && surface == "は" -> "wa"
                    particle && surface == "へ" -> "e"
                    reading != null -> romanize(reading)
                    else -> romanize(surface)
                }
                val glued = token.partOfSpeechLevel1 in Joined || token.partOfSpeechLevel2 == "接尾" || sound.isBlank() || !sound.first().isLetterOrDigit()
                if (out.isNotEmpty() && !glued && !out.last().isWhitespace()) out.append(' ')
                out.append(if (surface.isBlank()) " " else sound)
            }
            out.toString().replace(Regex("\\s+"), " ").trim()
        }
    }

    private val ThirdTone = mapOf('ă' to 'ǎ', 'ĕ' to 'ě', 'ĭ' to 'ǐ', 'ŏ' to 'ǒ', 'ŭ' to 'ǔ')

    private val format = HanyuPinyinOutputFormat().apply {
        caseType = HanyuPinyinCaseType.LOWERCASE
        toneType = HanyuPinyinToneType.WITH_TONE_MARK
        vCharType = HanyuPinyinVCharType.WITH_U_UNICODE
    }

    fun chinese(text: String): String {
        val out = StringBuilder()
        var lastWasHan = false
        text.forEach { c ->
            val pinyin = if (c in '\u4E00'..'\u9FFF' || c in '\u3400'..'\u4DBF') {
                // pinyin4j marks the third tone with a breve (ĭ); pinyin uses a caron (ǐ).
                runCatching { PinyinHelper.toHanyuPinyinStringArray(c, format)?.firstOrNull() }.getOrNull()
                    ?.map { ch -> ThirdTone[ch] ?: ch }?.joinToString("")
            } else {
                null
            }
            if (pinyin != null) {
                if (out.isNotEmpty() && !out.last().isWhitespace()) out.append(' ')
                out.append(pinyin)
                lastWasHan = true
            } else {
                if (lastWasHan && c.isLetterOrDigit()) out.append(' ')
                out.append(c)
                lastWasHan = false
            }
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }
}
