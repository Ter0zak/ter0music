package app.winters.octo.desktop.ter0

import androidx.compose.runtime.Composable
import app.winters.octo.desktop.pages.SettingRow
import app.winters.octo.desktop.ui.ChoiceButton
import kotlinx.serialization.Serializable

// How big the cards on Home's shelves, search and artist pages are.
@Serializable
enum class CoverSize(val label: String, val scale: Float) { Small("Small", 0.85f), Medium("Medium", 1f), Large("Large", 1.2f) }

const val COVER_SIZE = "Cover size"

// The scale in use: Octo's own in Octo's look.
val coverScale: Float get() = if (Brand.SQUARE_ARTISTS) Ter0Settings.coverSize.scale else 1f

@Composable
fun CoverSizeRow() {
    SettingRow(COVER_SIZE, "The album and artist cards on Home, Search and artist pages.") {
        ChoiceButton(CoverSize.entries, Ter0Settings.coverSize, { it.label }, { Ter0Settings.coverSize(it) }, title = COVER_SIZE)
    }
}
