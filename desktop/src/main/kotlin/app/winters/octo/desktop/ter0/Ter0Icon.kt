package app.winters.octo.desktop.ter0

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode

// ter0music's own icon, drawn in place of Octo's octopus.
// OctopusArt calls into this first; when it returns true, the octopus is not drawn.
// Both PNGs use a 512 x 512 box (desktop/icons/ter0music.png is the source).
object Ter0Icon {
    private const val Box = 512f

    // Off in tests (ter0.upstreamLook=true, set in desktop/build.gradle.kts):
    // Octo's tests measure Octo's own octopus.
    private val drawing = System.getProperty("ter0.upstreamLook") != "true"

    // Mark spans 376 px inside the 512 px canvas.
    private const val MarkInk = 376f

    private val tile: Image by lazy { load("/ter0music-icon.png") }
    private val mark: Image by lazy { load("/ter0music-mark.png") }

    private fun load(resource: String): Image {
        val bytes = Ter0Icon::class.java.getResourceAsStream(resource)!!.use { it.readBytes() }
        return Image.makeFromEncoded(bytes)
    }

    // The full icon (dark tile and mark), filling the square from (0, 0) to `side`.
    fun drawTile(canvas: Canvas, side: Float): Boolean {
        if (!drawing) return false
        val dst = Rect.makeWH(side, side)
        val src = Rect.makeWH(tile.width.toFloat(), tile.height.toFloat())
        canvas.drawImageRect(tile, src, dst, SamplingMode.MITCHELL, null, true)
        return true
    }

    // The mark alone, centred in the square from (0, 0) to `side`, its ink
    // reaching `share` of the side (as Octo's octopus did).
    fun drawMark(canvas: Canvas, side: Float, share: Float): Boolean {
        if (!drawing) return false
        val scale = side * share / MarkInk
        val drawSize = Box * scale
        val offset = (side - drawSize) / 2f
        val dst = Rect.makeXYWH(offset, offset, drawSize, drawSize)
        val src = Rect.makeWH(mark.width.toFloat(), mark.height.toFloat())
        canvas.drawImageRect(mark, src, dst, SamplingMode.MITCHELL, null, true)
        return true
    }
}
