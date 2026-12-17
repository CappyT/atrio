package sh.cappyt.atrio.backdrop

import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.flow.flowOf
import sh.cappyt.atrio.design.ComponentColors
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Type

/**
 * Shows the veil over the Backdrop, with a Paper sample text in each text band and outside them.
 * String extras: `atrio.veil` is `home` or `full`. `atrio.backdrop` is `wallpaper` or `landscape`, and `atrio.time`
 * (`HH:mm`) sets the time of the landscape. The tag `AtrioBackdrop` logs the colours in use.
 */
class BackdropActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val landscape = intent.getStringExtra("atrio.backdrop") == BACKDROP_LANDSCAPE
        if (!landscape) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        val time = intent.getStringExtra("atrio.time")?.let(LocalTime::parse)
        val palettes = landscapePalettes { LocalDateTime.of(LocalDate.now(), time ?: LocalTime.now()) }
        val mode = if (landscape) BACKDROP_LANDSCAPE else BACKDROP_WALLPAPER
        val state = BackdropState(flowOf(mode), wallpaperColors(this), landscapeColors(palettes))
        val full = intent.getStringExtra("atrio.veil") == "full"
        setContent {
            val colors by state.colors.collectAsStateWithLifecycle(ComponentColors())
            val input by state.veilInput.collectAsStateWithLifecycle(Color.White)
            val palette by palettes.collectAsStateWithLifecycle(paletteAt(time ?: LocalTime.now()))
            Log.d("AtrioBackdrop", "accent ${hex(colors.accent)} plate ${hex(colors.plate)} veil input ${hex(input)} alpha ${veilAlphaFor(input)}")
            Box(Modifier.fillMaxSize()) {
                if (landscape) Landscape(palette)
                if (full) FullVeil() else HomeVeil(input)
                Column(Modifier.padding(start = Sizes.ScreenSide, top = Sizes.ScreenTop)) {
                    Label("21:47", Type.Clock)
                    Label("Top band, to 96 dp", Type.Date, Modifier.padding(top = Sizes.ClockToDate))
                }
                Label("Outside the bands", Type.Date, Modifier.padding(start = Sizes.ScreenSide, top = 150.dp))
                Label("Bottom band, from 210 dp", Type.FocusName, Modifier.padding(start = Sizes.ScreenSide, top = 216.dp))
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = Sizes.ScreenSide, bottom = Sizes.ScreenBottom),
                    horizontalArrangement = Arrangement.spacedBy(Sizes.DockGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(Sizes.Plate).background(colors.plate, RoundedCornerShape(Sizes.PlateRadius)), Alignment.Center) {
                        Label("Plate", Type.Small)
                    }
                    Box(Modifier.size(Sizes.Plate).background(colors.accent, RoundedCornerShape(Sizes.PlateRadius)), Alignment.Center) {
                        Label("Accent", Type.Small, color = Palette.Ink)
                    }
                    Label("Legend line at the bottom", Type.Label)
                }
            }
        }
    }

    private fun hex(color: Color) = "#%06X".format(color.toArgb() and 0xFFFFFF)
}
