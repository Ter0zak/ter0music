package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.settings.SettingsStore
import app.winters.octo.theme.AccentChoice
import app.winters.octo.theme.ThemeChoice

// ter0music's look, put in place once on a settings file that has Octo's:
// the ter0music theme with its own accent (Catppuccin pink). After that the
// listener's picks in Settings > Appearance win.
object Ter0Look {
    // Raised when a later version brings a new look to put in place.
    const val VERSION = 1

    fun applyOnce(settings: SettingsStore) {
        if (System.getProperty("ter0.upstreamLook") == "true" || Ter0Settings.look >= VERSION) return
        settings.pickTheme(ThemeChoice.Ter0)
        settings.update { it.copy(appearance = it.appearance.copy(accent = AccentChoice.Octo)) }
        Ter0Settings.lookApplied(VERSION)
    }
}
