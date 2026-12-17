package sh.cappyt.atrio.design

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.hypot
import sh.cappyt.atrio.R

/**
 * Shows each shared component in each state. String extras: `atrio.gallery` is `components`, `page` or `type`,
 * `atrio.back` is a colour such as `#5A4A8E` that replaces Ink behind the components. Any key changes the screen.
 */
class GalleryActivity : ComponentActivity() {
    private var screen by mutableIntStateOf(0)
    private var back by mutableStateOf(Palette.Ink)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        read(intent)
        setContent {
            Box(Modifier.fillMaxSize().background(back)) {
                when (screen) {
                    0 -> ComponentsSample()
                    1 -> MenuPageSample()
                    else -> TypeSample()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) return super.onKeyDown(keyCode, event)
        screen = (screen + 1) % SCREENS.size
        return true
    }

    private fun read(intent: Intent) {
        screen = SCREENS.indexOf(intent.getStringExtra("atrio.gallery")).coerceAtLeast(0)
        back = intent.getStringExtra("atrio.back")?.let { Color(it.toColorInt()) } ?: Palette.Ink
    }
}

private val SCREENS = listOf("components", "page", "type")

@Composable
private fun painter(glyph: ImageVector): Painter = rememberVectorPainter(glyph)

@Composable
private fun ComponentsSample() {
    val open = stringResource(R.string.design_gallery_open)
    var message by remember { mutableStateOf<String?>(null) }
    val shown = message ?: stringResource(R.string.design_gallery_message)

    Box(Modifier.fillMaxSize()) {
        ReadingsRow(readings(), Modifier.align(Alignment.TopEnd).padding(top = Sizes.ReadingsTop, end = Sizes.ScreenSide))

        var dock by remember { mutableIntStateOf(0) }
        val disc = remember { alphaMaskPainter(discMask(), MASK, MASK) }
        val dockIcons = listOf(painter(Glyphs.Frontend), painter(Glyphs.Stream), disc)
        Row(
            Modifier.offset(Sizes.ScreenSide, 64.dp),
            horizontalArrangement = Arrangement.spacedBy(Sizes.DockGap),
            verticalAlignment = Alignment.Bottom,
        ) {
            dockIcons.forEachIndexed { index, icon ->
                val margin = if (index == dock) {
                    Modifier.padding(start = Sizes.DockFocusMargin, end = Sizes.DockFocusMargin, bottom = Sizes.DockFocusMargin)
                } else {
                    Modifier
                }
                Plate(icon, index == dock, onClick = { dock = index }, modifier = margin, grows = true, onLongClick = { message = "long $index" })
            }
        }

        var cell by remember { mutableIntStateOf(1) }
        Row(Modifier.offset(350.dp, 82.dp)) {
            LabelledPlate(painter(Glyphs.Dual), stringResource(R.string.design_gallery_app_one), cell == 0, { cell = 0 }, Modifier.width(88.dp))
            LabelledPlate(painter(Glyphs.Fold), stringResource(R.string.design_gallery_app_two), cell == 1, { cell = 1 }, Modifier.width(88.dp))
        }

        var panelRow by remember { mutableIntStateOf(0) }
        ListPanel(
            rows = listOf(
                ListPanelRow(stringResource(R.string.design_gallery_panel_resume), painter(Glyphs.Play)),
                ListPanelRow(stringResource(R.string.design_gallery_panel_touch), painter(Glyphs.Touch)),
                ListPanelRow(stringResource(R.string.design_gallery_panel_profile), painter(Glyphs.Profile)),
                ListPanelRow(stringResource(R.string.design_gallery_panel_close), painter(Glyphs.Close)),
            ),
            focused = panelRow,
            onRowClick = { panelRow = it },
            modifier = Modifier.offset(532.dp, 64.dp),
            title = stringResource(R.string.design_gallery_app_panel),
            subtitle = stringResource(R.string.design_gallery_panel_subtitle),
        )

        var row by remember { mutableIntStateOf(0) }
        var sounds by remember { mutableStateOf(true) }
        var haptics by remember { mutableStateOf(false) }
        Column(Modifier.offset(Sizes.ScreenSide, 200.dp).width(264.dp), verticalArrangement = Arrangement.spacedBy(Sizes.ContentGap)) {
            val cpu = stringResource(R.string.design_gallery_value_cpu)
            OptionRow(stringResource(R.string.design_gallery_option_source), row == 0, { row = 0 }, value = cpu)
            OptionRow(stringResource(R.string.design_gallery_option_source), row == 1, { row = 1 }, value = cpu)
            OptionRow(stringResource(R.string.design_gallery_option_sounds), row == 2, { row = 2; sounds = !sounds }) { Switch(sounds) }
            OptionRow(stringResource(R.string.design_gallery_option_haptics), row == 3, { row = 3; haptics = !haptics }) { Switch(haptics) }
        }

        Message(shown, Modifier.offset(320.dp, 350.dp))

        Legend(
            listOf(
                LegendEntry(stringResource(R.string.design_gallery_key_a), open) { message = open },
                LegendEntry(stringResource(R.string.design_gallery_key_x), stringResource(R.string.design_gallery_options)) { message = "X" },
                LegendEntry(stringResource(R.string.design_gallery_key_y), stringResource(R.string.design_gallery_device)) { message = "Y" },
                LegendEntry(stringResource(R.string.design_gallery_key_r1), stringResource(R.string.design_gallery_library)) { message = "R1" },
            ),
            Modifier.align(Alignment.BottomEnd).padding(end = Sizes.ScreenSide, bottom = Sizes.ScreenBottom),
        )
    }
}

@Composable
private fun MenuPageSample() {
    var selected by remember { mutableIntStateOf(1) }
    var row by remember { mutableIntStateOf(1) }
    var charge by remember { mutableStateOf(true) }
    val entries = listOf(
        MenuEntry(stringResource(R.string.design_gallery_menu_performance), painter(Glyphs.Bolt)),
        MenuEntry(stringResource(R.string.design_gallery_menu_fan), painter(Glyphs.Fan)),
        MenuEntry(stringResource(R.string.design_gallery_menu_lights), painter(Glyphs.Led)),
        MenuEntry(stringResource(R.string.design_gallery_menu_battery), painter(Glyphs.Battery)),
        MenuEntry(stringResource(R.string.design_gallery_menu_controller), painter(Glyphs.Pad)),
        MenuEntry(stringResource(R.string.design_gallery_menu_screen), painter(Glyphs.Screen)),
        MenuEntry(stringResource(R.string.design_gallery_menu_profiles), painter(Glyphs.Profile)),
        MenuEntry(stringResource(R.string.design_gallery_menu_commands), painter(Glyphs.Terminal)),
    )
    MenuPage(
        title = stringResource(R.string.design_gallery_device),
        entries = entries,
        selected = selected,
        onSelect = { selected = it },
        heading = entries[selected].label,
        legend = listOf(
            LegendEntry(stringResource(R.string.design_gallery_key_a), stringResource(R.string.design_gallery_edit)) {},
            LegendEntry(stringResource(R.string.design_gallery_key_x), stringResource(R.string.design_gallery_reset_curve)) {},
            LegendEntry(stringResource(R.string.design_gallery_key_b), stringResource(R.string.design_gallery_back)) {},
        ),
        info = stringResource(R.string.design_gallery_fan_info),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Sizes.ContentGap)) {
            OptionRow(stringResource(R.string.design_gallery_option_charge), row == 0, { row = 0; charge = !charge }, Modifier.weight(1f)) {
                Switch(charge)
            }
            OptionRow(
                stringResource(R.string.design_gallery_option_source),
                row == 1,
                { row = 1 },
                Modifier.weight(1f),
                value = stringResource(R.string.design_gallery_value_cpu),
            )
        }
    }
}

// The texts of the home screen and of the Library, at their places in the mock.
@Composable
private fun TypeSample() {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = Sizes.ScreenSide, top = Sizes.ScreenTop)) {
            Label(stringResource(R.string.design_gallery_clock), Type.Clock)
            Spacer(Modifier.height(Sizes.ClockToDate))
            Label(stringResource(R.string.design_gallery_date), Type.Date, color = Palette.Paper.copy(alpha = Sizes.DateAlpha))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = Sizes.ScreenSide, bottom = Sizes.FocusNameBottom)) {
            Label(stringResource(R.string.design_gallery_app_frontend), Type.FocusName)
            Spacer(Modifier.height(Sizes.FocusNameToLine))
            Label(stringResource(R.string.design_gallery_opened), Type.Secondary, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
        }
        Column(Modifier.padding(start = 416.dp, top = Sizes.ScreenTop)) {
            Label(stringResource(R.string.design_gallery_library), Type.PageTitle)
            Spacer(Modifier.height(Sizes.TitleToCounts))
            Label(stringResource(R.string.design_gallery_counts), Type.Secondary, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
        }
    }
}

@Composable
private fun readings() = listOf(
    Reading(painter(Glyphs.Temp), stringResource(R.string.design_gallery_reading_temp)),
    Reading(painter(Glyphs.Fan), stringResource(R.string.design_gallery_reading_fan)),
    Reading(painter(Glyphs.Bolt), stringResource(R.string.design_gallery_reading_mode)),
    Reading(painter(Glyphs.Battery), stringResource(R.string.design_gallery_reading_battery)),
)

private const val MASK = 128

// A ring, to show that a plate colours an alpha mask as it colours a painter.
private fun discMask() = ByteArray(MASK * MASK) { i ->
    val d = hypot(i % MASK - 63.5, i / MASK - 63.5)
    if (d in 30.0..52.0) -1 else 0
}
