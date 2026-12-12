package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.PageSize
import app.winters.octo.design.Space

// The top of an album, artist or playlist page as Spotify, Sonor and Feishin
// lay it out: a bigger picture, and beside it the name, its line, then Play,
// Shuffle and the rest right under them, with the filters (or an artist's
// links) on a line of their own below.

// The picture's size on a page `width` wide.
fun ter0HeaderArt(width: Dp): Dp = if (width < PageSize.HeaderNarrow) 160.dp else 232.dp

@Composable
fun ActionsThenControl(control: @Composable (() -> Unit)?, actions: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(top = Space.L).heightIn(min = ControlHeight.L),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.S),
            content = actions,
        )
        if (control != null) Box(Modifier.fillMaxWidth().padding(top = Space.M)) { control() }
    }
}
