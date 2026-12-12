package app.winters.octo.desktop.ter0

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import app.winters.octo.covers.dominantColour
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.PlaylistArtStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

// The top of an album's, artist's or playlist's page washed in its own
// cover's main colour, fading down into the page, as Spotify and Sonor do.
object CoverTints {
    // Reads a cover's pixels from the server; set from the title bar.
    private var fetch: ((String) -> IntArray?)? = null
    private val known = object : LinkedHashMap<String, Color?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Color?>?) = size > 96
    }

    @Composable
    fun Follow(app: AppState) {
        val client = app.connection?.client
        SideEffect {
            fetch = client?.let { server ->
                { id ->
                    runCatching {
                        app.http.newCall(Request.Builder().url(server.coverArtUrl(id, 150)).build()).execute().use { response ->
                            if (response.isSuccessful) PlaylistArtStore.coverPixels(response.body.bytes()) else null
                        }
                    }.getOrNull()
                }
            }
        }
    }

    fun cached(id: String): Color? = synchronized(known) { known[id] }

    // The cover's main colour, kept; null when it can't be read, or is too
    // close to black or white to show.
    fun tint(id: String): Color? {
        synchronized(known) { if (id in known) return known[id] }
        val pixels = fetch?.invoke(id) ?: return null
        val colour = Color(dominantColour(pixels)).takeIf { it.luminance() in 0.02f..0.85f }
        synchronized(known) { known[id] = colour }
        return colour
    }
}

@Composable
fun rememberCoverTint(coverId: String?): Color? {
    if (!Brand.HEADER_FADE || coverId.isNullOrBlank()) return null
    val tint by produceState(CoverTints.cached(coverId), coverId) {
        value = withContext(Dispatchers.IO) { CoverTints.tint(coverId) }
    }
    return tint
}

// The wash behind a header: from `tint` at the top, reaching `side` past
// its edges and `above` over it, to nothing at its foot.
fun Modifier.headerFade(tint: Color?, side: Dp, above: Dp): Modifier = if (tint == null) this else drawBehind {
    val s = side.toPx()
    val a = above.toPx()
    drawRect(
        Brush.verticalGradient(listOf(tint.copy(alpha = 0.42f), tint.copy(alpha = 0.12f), Color.Transparent), startY = -a, endY = size.height),
        topLeft = Offset(-s, -a),
        size = Size(size.width + 2 * s, size.height + a),
    )
}
