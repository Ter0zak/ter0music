package app.winters.octo.design

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

// Fixed AudioMuse mix styling shared across Android and Desktop, kept
// consistent across light and dark themes.
val AudioMusePink = Color(0xFFF5C2E7)
val AudioMusePeriwinkle = Color(0xFF89B4FA)
val AudioMuseMint = Color(0xFF94E2D5)
val AudioMuseOledBlack = Color(0xFF000000)
val AudioMuseRimWidth = 1.5.dp

val AudioMuseGradientColors = listOf(AudioMusePink, AudioMusePeriwinkle, AudioMuseMint)

fun audioMuseGradientBrush(): Brush = Brush.linearGradient(colors = AudioMuseGradientColors)

// Tints an icon or vector drawn inside this modifier with the fixed 3-stop
// AudioMuse pastel gradient while preserving its alpha silhouette.
fun Modifier.audioMuseGradientTint(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(brush = audioMuseGradientBrush(), blendMode = BlendMode.SrcIn)
    }
