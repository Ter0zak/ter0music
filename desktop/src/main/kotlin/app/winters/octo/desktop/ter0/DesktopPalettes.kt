package app.winters.octo.desktop.ter0

import app.winters.octo.player.immersive.contrastRatio
import app.winters.octo.theme.AccentChoice
import app.winters.octo.theme.ResolvedPalette
import app.winters.octo.theme.ThemeBase
import app.winters.octo.theme.ThemeChoice
import app.winters.octo.theme.accentFromArt
import app.winters.octo.theme.mixArgb
import app.winters.octo.theme.onLightForm
import app.winters.octo.theme.resolvePalette

private const val Black = 0xFF000000.toInt()
private const val White = 0xFFFFFFFF.toInt()

// Preserve the serialized slots, including each slot's day/night classification.
internal class DesktopPalette(
    val name: String, val page: Int, val surface: Int, val primary: Int, val accent: Int, val text: Int,
)

private val palettes = mapOf(
    ThemeChoice.Octo to DesktopPalette("Cherry", 0xFF170B0F.toInt(), 0xFF27141B.toInt(), 0xFFFF3355.toInt(), 0xFFFFB3BF.toInt(), 0xFFFFF0F3.toInt()),
    ThemeChoice.Moss to DesktopPalette("Abyss", 0xFF06111B.toInt(), 0xFF0E1D2B.toInt(), 0xFF22C7EE.toInt(), 0xFFFF8A78.toInt(), 0xFFE7F7FB.toInt()),
    ThemeChoice.Dusk to DesktopPalette("Ember", 0xFF140E0B.toInt(), 0xFF221813.toInt(), 0xFFFF6A1A.toInt(), 0xFFFFC46B.toInt(), 0xFFFBF1E8.toInt()),
    ThemeChoice.Daylight to DesktopPalette("Saffron", 0xFFFFF8E5.toInt(), 0xFFFFFDF7.toInt(), 0xFFECA400.toInt(), 0xFF2B3990.toInt(), 0xFF221B0E.toInt()),
    ThemeChoice.Paper to DesktopPalette("Bloom", 0xFFFFF1F6.toInt(), 0xFFFFFFFF.toInt(), 0xFFD92A75.toInt(), 0xFFFF9B42.toInt(), 0xFF2B0F1E.toInt()),
)

internal val ThemeChoice.desktopColors: DesktopPalette?
    get() = if (Brand.DEFAULT_THEME == ThemeChoice.Ter0) palettes[this] else null

private fun DesktopPalette.base(light: Boolean): ThemeBase {
    val raised = mixArgb(surface, text, if (light) 45 else 100)
    // Accent colors also serve as small text and participate in the wash contrast check.
    fun readable(color: Int) = readableColor(color, text, page, raised)
    val third = mixArgb(primary, accent, 500)
    return ThemeBase(
        page = page, card = surface, raised = raised, sheet = surface, sheetAlpha = 970,
        edge = mixArgb(surface, text, 190), text = text, secondary = mixArgb(surface, text, 800),
        muted = mixArgb(surface, text, if (light) 690 else 630),
        accent = readable(accent), complement = readable(primary), third = readable(third),
        glow = listOf(primary, accent, third).map { mixArgb(page, it, if (light) 320 else 420) },
        ink = text, inkSecondary = if (light) 650 else 560, inkTertiary = 250,
        offTrack = if (light) 480 else 380, shadow = if (light) 250 else 1000,
    )
}

private fun readableColor(color: Int, text: Int, page: Int, raised: Int): Int {
    for (amount in 0..1000 step 20) {
        val candidate = mixArgb(color, text, amount)
        if (contrastRatio(candidate, page) >= 5.0 && contrastRatio(candidate, raised) >= 4.5) return candidate
    }
    return text
}

internal fun desktopPalette(theme: ThemeChoice, choice: AccentChoice, art: Int? = null, oled: Boolean = false): ResolvedPalette {
    val colors = theme.desktopColors
    val palette = if (colors == null) {
        resolvePalette(theme, choice, art, false)
    } else {
        val base = colors.base(theme.light)
        val picked = when (choice) {
            AccentChoice.Octo -> null
            AccentChoice.FromArt -> art?.let { accentFromArt(it) }
            else -> choice.argb
        }
        val accent = when {
            picked == null -> readableColor(colors.accent, colors.text, colors.page, requireNotNull(base.raised))
            theme.light -> onLightForm(picked, base)
            else -> picked
        }
        val resolved = resolvePalette(theme, base, accent, false)
        if (picked != null) resolved else {
            val ink = if (contrastRatio(colors.accent, Black) >= 4.5) Black else White
            resolved.copy(accents = resolved.accents.copy(fill = colors.accent, onFill = ink))
        }
    }
    if (!oled || theme.light || Brand.DEFAULT_THEME != ThemeChoice.Ter0) return palette

    // Darken surface RGB only. Cover washes, glow colors and translucent ink stay intact.
    return palette.copy(
        page = Black,
        card = mixArgb(Black, palette.card, 580),
        raised = mixArgb(Black, palette.raised, 720),
        sheet = (mixArgb(Black, palette.sheet, 680) and 0xFFFFFF) or (palette.sheet and 0xFF000000.toInt()),
    )
}
