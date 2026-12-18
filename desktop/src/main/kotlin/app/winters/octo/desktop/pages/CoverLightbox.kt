package app.winters.octo.desktop.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

internal fun Modifier.openCoverOnClick(open: () -> Unit): Modifier =
    pointerHoverIcon(PointerIcon.Hand)
        .clickable(onClickLabel = "View cover artwork", role = Role.Button, onClick = open)

@Composable
internal fun CoverLightbox(close: () -> Unit, artwork: @Composable (Modifier) -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) {
            val side = (minOf(maxWidth, maxHeight) - 48.dp).coerceAtLeast(1.dp)
            // The cover takes the pointer inside its bounds. The surrounding
            // scrim is a separate target and closes the viewer.
            Box(
                Modifier.matchParentSize().clickable(onClickLabel = "Close cover viewer", onClick = close),
            )
            artwork(Modifier.size(side).pointerInput(Unit) {
                detectTapGestures(onTap = {})
            })
        }
    }
}
