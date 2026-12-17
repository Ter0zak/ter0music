package app.winters.octo.lyrics

import android.icu.text.Transliterator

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
        put(kana + 0x60, pair.substring(1))
    }
}

private fun isSmallY(c: Char) = c in "ゃゅょャュョ"
private fun isSmallVowel(c: Char) = c in "ァィゥェォ"
private fun isSokuon(c: Char) = c == 'っ' || c == 'ッ'
private fun isHangul(c: Char) = c.code in HangulFirst..HangulLast
private fun isKana(c: Char) = c in 'ぁ'..'ヿ'
private fun hasIdeographs(text: String) = text.any { it in '\u4E00'..'\u9FFF' || it in '\u3400'..'\u4DBF' }

private val hanTransliterator: Transliterator? by lazy {
    runCatching { Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull()
}

fun romanizeText(text: String): String {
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
            c in '\u4E00'..'\u9FFF' || c in '\u3400'..'\u4DBF' -> {
                val read = hanTransliterator?.transliterate(c.toString())?.trim()
                if (!read.isNullOrEmpty()) {
                    if (out.isNotEmpty() && out.last().isLetterOrDigit()) out.append(' ')
                    out.append(read)
                } else {
                    out.append(c)
                }
            }
            else -> out.append(c)
        }
        i++
    }
    return out.toString().replace(Regex("\\s+"), " ").trim()
}

/**
 * Populates [LyricLine.romanization] for Hangul, Hiragana, Katakana, and CJK lines
 * when [on] is true and no romanization is already present.
 */
fun romanizedLyrics(lyrics: Lyrics, on: Boolean): Lyrics {
    if (!on) return lyrics
    fun needs(text: String) = text.any { isHangul(it) || isKana(it) } || hasIdeographs(text)
    val targets = lyrics.lines.filter { it.romanization.isNullOrBlank() && needs(it.text) }.map { it.text }.distinct()
    if (targets.isEmpty()) return lyrics
    val readings = targets.associateWith(::romanizeText)
    return lyrics.copy(
        lines = lyrics.lines.map { line ->
            val reading = readings[line.text]?.takeIf { it.isNotBlank() && it != line.text }
            if (reading != null && line.romanization.isNullOrBlank()) line.copy(romanization = reading) else line
        },
    )
}
