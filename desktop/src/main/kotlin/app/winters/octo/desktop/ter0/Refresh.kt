package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntRect
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.FrameSize
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.MenuRow
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.loadIcon
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.ui.windowRect

// A refresh button in the title bar, as Feishin has: Refresh reads the
// playlists and the library from the server again; Scan for new music asks
// Navidrome to look through its folders (as Settings > Servers > Scan
// does, an admin's right), then reads everything again once it's done.
// Lit while a scan runs.

internal val RefreshIcon: ImageVector by lazy { loadIcon("sym_sync").toImageVector() }

// Reads the playlists and the library again.
fun refreshFromServer(app: AppState) {
    app.refreshPlaylists()
    app.library?.load()
}

@Composable
fun TitleRefreshButton(app: AppState, ink: Color?) {
    if (app.connection == null) return
    val scanning = app.serverFacts.scan?.scanning == true
    var anchor by remember { mutableStateOf(IntRect.Zero) }
    Box(Modifier.onGloballyPositioned { anchor = it.windowRect() }) {
        IconAction(
            RefreshIcon,
            if (scanning) "Refresh (the server is scanning)" else "Refresh",
            {
                app.popups.showUnder(anchor, width = FrameSize.Menu) { close ->
                    MenuRow("Refresh", { refreshFromServer(app); app.notice = "Read the server again"; close() }, RefreshIcon, detail = "Playlists and library")
                    MenuRow(
                        if (scanning) "Scanning for new music…" else "Scan for new music",
                        {
                            app.serverFacts.startScan {
                                refreshFromServer(app)
                                app.notice = "The scan is done"
                            }
                            app.notice = "Navidrome is scanning for new music"
                            close()
                        },
                        OctoIcons.Folder,
                        enabled = !scanning,
                        detail = "New and changed files",
                    )
                }
            },
            size = ControlHeight.S,
            iconSize = IconSize.Toolbar,
            tint = ink ?: OctoColors.TextPrimary,
            active = scanning,
        )
    }
}
