package app.winters.octo.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import app.winters.octo.design.MenuTitle
import app.winters.octo.design.SettingsSize
import app.winters.octo.design.Space
import app.winters.octo.design.TextAction
import app.winters.octo.desktop.pages.MarkdownView
import app.winters.octo.markdown.parseMarkdown
import app.winters.octo.update.PlayerVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun AppState.showWhatsNew(freshInstall: Boolean) {
    val version = System.getProperty("octo.version") ?: return
    val current = PlayerVersion.parse(version) ?: return
    val seen = PlayerVersion.parse(settings.current.lastSeenDesktopVersion)
    if (seen != null && current <= seen) return

    val notes = if (freshInstall && seen == null) emptyList() else withContext(Dispatchers.IO) {
        val changelog = AppState::class.java.getResourceAsStream("/release-notes/CHANGELOG.md")
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        val body = changelog.lineSequence()
            .dropWhile { it.trim() != "## $version" }
            .drop(1)
            .takeWhile { !it.startsWith("## ") }
            .joinToString("\n")
        parseMarkdown(body)
    }

    if (notes.isNotEmpty()) {
        popups.showCentred(width = SettingsSize.Column, maxHeight = SettingsSize.SheetMax, scrim = true) { close ->
            MenuTitle("What's new in $version")
            Column(Modifier.padding(horizontal = Space.Xl, vertical = Space.S)) {
                MarkdownView(notes, openUrl)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextAction("Done", close)
                }
            }
        }
    }
    settings.update { it.copy(lastSeenDesktopVersion = version) }
}
