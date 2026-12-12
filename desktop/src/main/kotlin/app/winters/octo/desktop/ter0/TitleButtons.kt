package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.nav.SettingsKey

// Sound and Settings at the top right, in the title bar beside the window's
// buttons (Octo keeps them at the foot of the sidebar). Each is lit while its
// page shows. `ink`: the full player's, so they read over it too.
@Composable
fun RowScope.TitleSettingsButtons(app: AppState, ink: Color?) {
    if (app.connection == null) return
    val onSound = app.inSettings && app.settingsUi.page == SettingsKey.Sound
    val onSettings = app.inSettings && !onSound
    IconAction(
        OctoIcons.Sound,
        "Sound",
        { if (onSound) app.leaveSettings() else app.openSettings(SettingsKey.Sound) },
        size = ControlHeight.S,
        iconSize = IconSize.Toolbar,
        tint = ink ?: OctoColors.TextPrimary,
        toggled = onSound,
    )
    IconAction(
        OctoIcons.Settings,
        "Settings",
        { if (onSettings) app.leaveSettings() else app.openSettings() },
        size = ControlHeight.S,
        iconSize = IconSize.Toolbar,
        tint = ink ?: OctoColors.TextPrimary,
        toggled = onSettings,
    )
    Spacer(Modifier.width(Space.S))
}
