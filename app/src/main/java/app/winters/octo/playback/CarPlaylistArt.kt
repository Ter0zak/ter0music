package app.winters.octo.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import app.winters.octo.covers.CoverGlyph
import app.winters.octo.covers.CoverSpec
import app.winters.octo.covers.PlaylistCoverStyle
import app.winters.octo.covers.coverPaletteKey
import app.winters.octo.covers.coverSide
import app.winters.octo.mixes.MixKind
import app.winters.octo.mixes.mixGradientColors
import app.winters.octo.playlists.PlaylistArtEntry
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.math.abs

const val PLAYLIST_ART_PREFIX = "playlist-art:"

// A playlist's picture as the phone draws it, as one artwork reference:
//
//   playlist-art:<style>|<id>|<name>|<line>|<footer>|<glyph>|<cover>|<cover>...
//
// Each part is url-encoded, so none holds a "|".
data class PlaylistArtRef(
    val style: PlaylistCoverStyle,
    val id: String,
    val name: String,
    val line: String?,
    val footer: String?,
    val glyph: CoverGlyph?,
    val covers: List<String>,
) {
    fun encode(): String =
        PLAYLIST_ART_PREFIX + (listOf(style.name, id, name, line.orEmpty(), footer.orEmpty(), glyph?.name.orEmpty()) + covers).joinToString("|") { encode(it) }
}

fun playlistArtOf(ref: String?): PlaylistArtRef? {
    if (ref == null || !ref.startsWith(PLAYLIST_ART_PREFIX)) return null
    val parts = ref.removePrefix(PLAYLIST_ART_PREFIX).split('|').map(::decode)
    if (parts.size < 6) return null
    val style = PlaylistCoverStyle.entries.firstOrNull { it.name == parts[0] } ?: return null
    return PlaylistArtRef(
        style, parts[1], parts[2], parts[3].ifEmpty { null }, parts[4].ifEmpty { null },
        CoverGlyph.entries.firstOrNull { it.name == parts[5] }, parts.drop(6).filter(String::isNotEmpty),
    )
}

private val DefaultCarGradients: List<Pair<Int, Int>> = listOf(
    Color.rgb(54, 42, 74) to Color.rgb(18, 16, 26),     // Mauve -> Crust
    Color.rgb(68, 42, 62) to Color.rgb(22, 16, 24),     // Mocha Pink -> Crust
    Color.rgb(36, 56, 86) to Color.rgb(14, 20, 34),     // Sapphire -> Crust
    Color.rgb(32, 66, 62) to Color.rgb(14, 24, 24),     // Teal -> Crust
    Color.rgb(74, 48, 44) to Color.rgb(24, 16, 18),     // Maroon -> Crust
    Color.rgb(48, 46, 82) to Color.rgb(18, 18, 32),     // Lavender -> Crust
    Color.rgb(66, 54, 38) to Color.rgb(22, 18, 14),     // Peach -> Crust
    Color.rgb(42, 62, 74) to Color.rgb(16, 22, 26),     // Sky -> Crust
)

/**
 * Fast, thread-safe pure-Android Canvas renderer for car playlist and mix covers.
 * Never blocks on Compose UI or network palette fetching.
 */
fun playlistArtBitmap(context: Context, art: PlaylistArtRef, px: Int): Bitmap? {
    if (art.style == PlaylistCoverStyle.Mosaic && art.covers.isNotEmpty()) {
        mosaicBitmap(art.covers, px) { cover, side -> artworkBitmap(context, cover, side) }?.let { return it }
    }
    if (art.style == PlaylistCoverStyle.Designed) {
        designedArtBitmap(context, art, px)?.let { return it }
    }
    val (topColor, bottomColor) = gradientFor(context, art)
    val bitmap = createBitmap(px, px)
    val canvas = Canvas(bitmap)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            px.toFloat(),
            px.toFloat(),
            topColor,
            bottomColor,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, px.toFloat(), px.toFloat(), bgPaint)

    val pad = px * 0.1f
    val contentWidth = (px - pad * 2).toInt().coerceAtLeast(1)

    art.line?.takeIf { it.isNotBlank() }?.let { kicker ->
        val kickerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 255, 255, 255)
            textSize = px * 0.055f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText(kicker.uppercase(), pad, pad + kickerPaint.textSize, kickerPaint)
    }

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = px * 0.115f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val titleLayout = StaticLayout.Builder
        .obtain(art.name, 0, art.name.length, titlePaint, contentWidth)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setMaxLines(3)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setLineSpacing(0f, 1.08f)
        .build()

    val titleY = (px - titleLayout.height) / 2f
    canvas.save()
    canvas.translate(pad, titleY)
    titleLayout.draw(canvas)
    canvas.restore()

    art.footer?.takeIf { it.isNotBlank() }?.let { footer ->
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(165, 255, 255, 255)
            textSize = px * 0.058f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText(footer, pad, px - pad, footerPaint)
    }

    return bitmap
}

private fun designedArtBitmap(context: Context, art: PlaylistArtRef, px: Int): Bitmap? = runCatching {
    val playlistArt = EntryPointAccessors.fromApplication(context.applicationContext, PlaylistArtEntry::class.java).playlistArt()
    val paletteKey = coverPaletteKey(if (art.covers.isEmpty()) art.id else "phone", art.covers)
    val palette = playlistArt.knownPalette(paletteKey) ?: runBlocking { playlistArt.palette(art.id, art.covers, paletteKey) }
    val spec = CoverSpec(art.id, art.name, art.line, art.footer, palette, glyph = art.glyph)
    runBlocking { playlistArt.art(spec, coverSide(px)) }.asAndroidBitmap()
}.getOrNull()

private fun gradientFor(context: Context, art: PlaylistArtRef): Pair<Int, Int> {
    when (art.id) {
        "daily" -> return mixGradientColors(MixKind.Daily).let { it.first.toArgb() to it.second.toArgb() }
        "discover" -> return mixGradientColors(MixKind.Discover).let { it.first.toArgb() to it.second.toArgb() }
        "rediscover" -> return mixGradientColors(MixKind.Rediscover).let { it.first.toArgb() to it.second.toArgb() }
    }
    if (art.covers.isNotEmpty()) {
        val cached = runCatching {
            val playlistArt = EntryPointAccessors.fromApplication(context.applicationContext, PlaylistArtEntry::class.java).playlistArt()
            playlistArt.knownPalette(coverPaletteKey("phone", art.covers))
        }.getOrNull()
        if (cached != null) {
            val h = ((cached.hue % 360) + 360) % 360
            val s = cached.chroma.toFloat().coerceIn(0.28f, 0.72f)
            val top = Color.HSVToColor(floatArrayOf(h.toFloat(), s, 0.36f))
            val bottom = Color.HSVToColor(floatArrayOf(h.toFloat(), (s * 0.85f).coerceIn(0.2f, 0.65f), 0.14f))
            return top to bottom
        }
    }
    val index = abs(art.id.hashCode()) % DefaultCarGradients.size
    return DefaultCarGradients[index]
}

// The covers in a square `px` across (the first alone when there are fewer
// than four), or null when any of them cannot be had.
internal fun mosaicBitmap(covers: List<String>, px: Int, load: (String, Int) -> Bitmap?): Bitmap? {
    if (covers.size < 4) return load(covers.first(), px)
    val half = px / 2
    val pictures = covers.take(4).map { load(it, half) ?: return null }
    val square = createBitmap(px, px)
    val canvas = Canvas(square)
    pictures.forEachIndexed { i, picture ->
        val left = (i % 2) * half
        val top = (i / 2) * half
        canvas.drawBitmap(picture, null, Rect(left, top, left + half, top + half), null)
    }
    return square
}

private fun encode(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name())

private fun decode(text: String): String = runCatching { URLDecoder.decode(text, Charsets.UTF_8.name()) }.getOrDefault("")
