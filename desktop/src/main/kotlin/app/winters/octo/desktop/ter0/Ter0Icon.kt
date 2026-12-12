package app.winters.octo.desktop.ter0

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Data
import org.jetbrains.skia.svg.SVGDOM

// ter0music's own icon, drawn in place of Octo's octopus.
// OctopusArt calls into this first; when it returns true, the octopus is not drawn.
// Both SVGs use a 512 x 512 box (desktop/icons/ter0music.svg is the source).
object Ter0Icon {
    private const val Box = 512f

    // Off in tests (ter0.upstreamLook=true, set in desktop/build.gradle.kts):
    // Octo's tests measure Octo's own octopus.
    private val drawing = System.getProperty("ter0.upstreamLook") != "true"

    // How far the mark's ink reaches inside its box: the ring's outer edge,
    // radius 150 plus half the 44-wide stroke, on both sides.
    private const val MarkInk = (150f + 22f) * 2f

    private val tile: SVGDOM by lazy { load("/ter0music-icon.svg") }
    private val mark: SVGDOM by lazy { load("/ter0music-mark.svg") }

    private fun load(resource: String): SVGDOM {
        val bytes = Ter0Icon::class.java.getResourceAsStream(resource)!!.use { it.readBytes() }
        return SVGDOM(Data.makeFromBytes(bytes)).apply { setContainerSize(Box, Box) }
    }

    // The full icon (dark tile and mark), filling the square from (0, 0) to `side`.
    fun drawTile(canvas: Canvas, side: Float): Boolean {
        if (!drawing) return false
        canvas.save()
        canvas.scale(side / Box, side / Box)
        synchronized(tile) { tile.render(canvas) }
        canvas.restore()
        return true
    }

    // The mark alone, centred in the square from (0, 0) to `side`, its ink
    // reaching `share` of the side (as Octo's octopus did).
    fun drawMark(canvas: Canvas, side: Float, share: Float): Boolean {
        if (!drawing) return false
        val scale = side * share / MarkInk
        val offset = side / 2f - Box / 2f * scale
        canvas.save()
        canvas.translate(offset, offset)
        canvas.scale(scale, scale)
        synchronized(mark) { mark.render(canvas) }
        canvas.restore()
        return true
    }
}
