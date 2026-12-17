package sh.cappyt.atrio.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** The two colours that follow the Backdrop. The defaults are the values of the mock. */
@Immutable
data class ComponentColors(
    val accent: Color = Palette.MockAccent,
    val plate: Color = Palette.MockPlate,
)

val LocalComponentColors = compositionLocalOf { ComponentColors() }
