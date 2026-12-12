package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.nav.Page
import app.winters.octo.design.Txt
import app.winters.octo.design.OctoTooltip
import app.winters.octo.design.DesktopType
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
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
    if (Brand.UPDATER) TitleUpdateButton(app)
    if (Brand.REFRESH_BUTTON) TitleRefreshButton(app, ink)
    if (Brand.REFRESH_BUTTON) TitleBackupButton(app, ink)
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

// ter0music's mark and name at the far left of the title bar, on every
// page: a click goes Home from anywhere (Settings, the full player, any
// page), as the logo does in Spotify and Sonor. `ink`: the full player's.
@Composable
fun TitleHomeLogo(app: AppState, ink: Color?) {
    if (app.connection == null) return
    val words = ink ?: OctoColors.TextPrimary
    OctoTooltip("Home") {
        Row(
            Modifier
                .height(ControlHeight.S)
                .clip(RoundedCornerShape(6.dp))
                .clickable(role = Role.Button, onClickLabel = "Home") { goHome(app) }
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(horizontal = Space.S),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.S),
        ) {
            Canvas(Modifier.size(18.dp)) {
                drawIntoCanvas { Ter0Icon.drawMark(it.nativeCanvas, size.minDimension, 1f) }
            }
            Txt(Brand.NAME, DesktopType.emphasis.copy(letterSpacing = 0.2.sp), words)
        }
    }
    Spacer(Modifier.width(Space.Xs))
}

// Home, out of Settings and the full player first.
fun goHome(app: AppState) {
    if (app.fullPlayer) app.fullPlayer = false
    if (app.inSettings) app.leaveSettings()
    app.navigator.go(Page.Home)
}

