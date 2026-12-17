package app.winters.octo.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// The standard panel for a card on the page: a crisp solid surface with a
// subtle 1dp border.
@Composable
fun Modifier.glassPanel(shape: Shape): Modifier = this
    .clip(shape)
    .background(OctoColors.BackgroundTertiary)
    .border(1.dp, glassRim(0.08f), shape)

// A panel that holds rows to read and change, as settings do: a solid
// surface a clear step up from the page, with a faint rim, so each group
// stands apart and the lines between its rows show.
@Composable
fun Modifier.raisedPanel(shape: Shape): Modifier = this
    .clip(shape)
    .background(OctoColors.SurfaceRaised)
    .border(1.dp, glassRim(0.06f), shape)

@Composable
internal fun Modifier.elevation1(shape: Shape): Modifier = this

@Composable
fun Modifier.elevation3(shape: Shape): Modifier = this
