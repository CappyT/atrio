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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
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
import sh.cappyt.atrio.design.Legend
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.Type

/**
 * Shows the veil of the Backdrop mode over the Backdrop, with a Paper sample text at each text row of the home screen.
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
            val input by state.veilInput.collectAsStateWithLifecycle(if (landscape) null else Color.White)
            val palette by palettes.collectAsStateWithLifecycle(paletteAt(time ?: LocalTime.now()))
            Log.d("AtrioBackdrop", "accent ${hex(colors.accent)} plate ${hex(colors.plate)} veil input ${input?.let(::hex)}")
            Box(Modifier.fillMaxSize()) {
                if (landscape) Landscape(palette)
                if (full) FullVeil() else HomeVeil(input)
                Column(Modifier.padding(start = Sizes.ScreenSide, top = Sizes.ScreenTop)) {
                    Label("21:47", Type.Clock)
                    Label("Thursday 17 December", Type.Date, Modifier.padding(top = Sizes.ClockToDate).alpha(Sizes.DateAlpha))
                }
                Row(
                    Modifier.align(Alignment.TopEnd).padding(end = Sizes.ScreenSide, top = Sizes.ReadingsTop),
                    horizontalArrangement = Arrangement.spacedBy(Sizes.ReadingGap),
                ) {
                    for (reading in listOf("41\u00B0", "Auto", "Balanced", "84 %")) Label(reading, Type.Label)
                }
                Column(Modifier.align(Alignment.BottomStart).padding(start = Sizes.ScreenSide, bottom = Sizes.FocusNameBottom)) {
                    Label("ES-DE", Type.FocusName)
                    Label("Opened last night", Type.Secondary, Modifier.padding(top = Sizes.FocusNameToLine).alpha(Sizes.SecondaryAlpha))
                }
                Row(
                    Modifier.align(Alignment.BottomStart).padding(start = Sizes.ScreenSide, bottom = Sizes.DockBottom),
                    horizontalArrangement = Arrangement.spacedBy(Sizes.DockGap),
                ) {
                    Box(Modifier.size(Sizes.Plate).background(colors.plate, RoundedCornerShape(Sizes.PlateRadius)), Alignment.Center) {
                        Label("Plate", Type.Small)
                    }
                    Box(Modifier.size(Sizes.Plate).background(colors.accent, RoundedCornerShape(Sizes.PlateRadius)), Alignment.Center) {
                        Label("Accent", Type.Small, color = Palette.Ink)
                    }
                }
                Legend(
                    listOf(LegendEntry("A", "Open") {}, LegendEntry("X", "Options") {}, LegendEntry("Y", "Device") {}),
                    Modifier.align(Alignment.BottomEnd).padding(end = Sizes.ScreenSide, bottom = Sizes.ScreenBottom),
                )
            }
        }
    }

    private fun hex(color: Color) = "#%06X".format(color.toArgb() and 0xFFFFFF)
}
