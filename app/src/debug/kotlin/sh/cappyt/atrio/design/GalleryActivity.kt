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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.delay
import sh.cappyt.atrio.R

/**
 * Shows each shared component in each state. String extras: `atrio.gallery` is `components`, `page`, `type`,
 * `motion`, `controls` or `bar`, `atrio.back` is a colour such as `#5A4A8E` that replaces Ink behind the components. Any key changes the
 * screen. On the motion screen the focus moves once per second, and the D-pad moves it too.
 */
class GalleryActivity : ComponentActivity() {
    private var screen by mutableIntStateOf(0)
    private var back by mutableStateOf(Palette.Ink)
    private var focus by mutableIntStateOf(0)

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
                PageFade(screen) { shown ->
                    when (shown) {
                        0 -> ComponentsSample()
                        1 -> MenuPageSample()
                        2 -> TypeSample()
                        3 -> MotionSample(focus) { focus = it }
                        4 -> ControlsSample()
                        else -> BarSample()
                    }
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
        val step = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP -> -1
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN -> 1
            else -> 0
        }
        if (step != 0 && SCREENS[screen] == "motion") {
            focus = (focus + step).coerceIn(0, MOTION_ITEMS - 1)
        } else {
            screen = (screen + 1) % SCREENS.size
        }
        return true
    }

    private fun read(intent: Intent) {
        screen = SCREENS.indexOf(intent.getStringExtra("atrio.gallery")).coerceAtLeast(0)
        back = intent.getStringExtra("atrio.back")?.let { Color(it.toColorInt()) } ?: Palette.Ink
    }
}

private val SCREENS = listOf("components", "page", "type", "motion", "controls", "bar")

private const val MOTION_PLATES = 8
private const val MOTION_ROWS = 3
private const val MOTION_CELLS = 9
private const val MOTION_ITEMS = MOTION_PLATES + MOTION_ROWS + MOTION_CELLS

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
                Plate(
                    icon,
                    index == dock,
                    onClick = { dock = index },
                    modifier = Modifier.dockFocusMargin(index == dock),
                    grows = true,
                    onLongClick = { message = "long $index" },
                )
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
                LegendEntry("L1", stringResource(R.string.design_gallery_back), LegendCap.BumperLeft) { message = "L1" },
                LegendEntry(stringResource(R.string.design_gallery_key_r1), stringResource(R.string.design_gallery_library), LegendCap.BumperRight) { message = "R1" },
                LegendEntry("Start", stringResource(R.string.design_gallery_edit)) { message = "Start" },
            ),
            Modifier.align(Alignment.BottomEnd).padding(end = Sizes.ScreenSide, bottom = Sizes.ScreenBottom),
        )
    }
}

// The readings bar with six readings, with two hidden, and with the record mark, 12 dp apart as in the mock.
@Composable
private fun BarSample() {
    val all = BarTexts("60 fps", "34%", "3.1 GB", "41°", "6.2 W", "21:47")
    Column(Modifier.padding(Sizes.BarEdge), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReadingsBar(all)
        ReadingsBar(all.copy(frameRate = null, memoryUsed = null))
        ReadingsBar(all, recordTime = "02:00")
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
            Label(stringResource(R.string.design_gallery_date), Type.Date, color = Palette.Paper)
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = Sizes.ScreenSide, bottom = Sizes.FocusNameBottom)) {
            Label(stringResource(R.string.design_gallery_app_frontend), Type.FocusName)
            Spacer(Modifier.height(Sizes.FocusNameToLine))
            Label(stringResource(R.string.design_gallery_opened), Type.Secondary, color = Palette.Paper)
        }
        Column(Modifier.padding(start = 416.dp, top = Sizes.ScreenTop)) {
            Label(stringResource(R.string.design_gallery_library), Type.PageTitle)
            Spacer(Modifier.height(Sizes.TitleToCounts))
            Label(stringResource(R.string.design_gallery_counts), Type.Secondary, color = Palette.Paper.copy(alpha = Sizes.SecondaryAlpha))
        }
    }
}

// One focus goes through a dock that scrolls, three rows and a grid that scrolls, and back.
@Composable
private fun MotionSample(focus: Int, onFocus: (Int) -> Unit) {
    val firstRow = MOTION_PLATES
    val firstCell = MOTION_PLATES + MOTION_ROWS
    var step by remember { mutableIntStateOf(1) }
    var hidden by remember { mutableStateOf(false) }
    var sounds by remember { mutableStateOf(true) }
    LaunchedEffect(focus) {
        if (focus == firstRow) hidden = !hidden
        if (focus == firstRow + 2) sounds = !sounds
        delay(1000)
        if (focus + step !in 0 until MOTION_ITEMS) step = -step
        onFocus(focus + step)
    }

    Box(Modifier.fillMaxSize()) {
        ReadingsRow(
            listOf(
                Reading(painter(Glyphs.Temp), stringResource(R.string.design_gallery_reading_temp)),
                Reading(painter(Glyphs.Battery), stringResource(R.string.design_gallery_reading_battery)),
                Reading(painter(Glyphs.BatteryCharging), stringResource(R.string.design_gallery_reading_battery)),
            ),
            Modifier.align(Alignment.TopEnd).padding(top = Sizes.ReadingsTop, end = Sizes.ScreenSide),
        )

        val dock = rememberLazyListState()
        if (focus < firstRow) KeepInView(dock, focus)
        val dockIcons = listOf(
            Glyphs.Frontend, Glyphs.Stream, Glyphs.Stick, Glyphs.Disc, Glyphs.Handheld, Glyphs.Grid, Glyphs.Chip, Glyphs.Swirl,
        ).map { painter(it) }
        // The padding keeps the ring and the shadow inside the clip of the row.
        LazyRow(
            Modifier.offset(0.dp, 52.dp).size(496.dp, 140.dp),
            state = dock,
            contentPadding = PaddingValues(start = Sizes.ScreenSide, top = 12.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(Sizes.DockGap),
            verticalAlignment = Alignment.Bottom,
        ) {
            itemsIndexed(dockIcons) { index, icon ->
                Plate(icon, index == focus, { onFocus(index) }, Modifier.dockFocusMargin(index == focus), grows = true)
            }
        }

        Column(Modifier.offset(Sizes.ScreenSide, 220.dp).width(264.dp), verticalArrangement = Arrangement.spacedBy(Sizes.ContentGap)) {
            OptionRow(
                stringResource(R.string.design_gallery_app_two),
                focus == firstRow,
                { if (focus == firstRow) hidden = !hidden else onFocus(firstRow) },
                icon = painter(Glyphs.Fold),
            ) { Switch(hidden) }
            OptionRow(
                stringResource(R.string.design_gallery_option_source),
                focus == firstRow + 1,
                { onFocus(firstRow + 1) },
                value = stringResource(R.string.design_gallery_value_cpu),
            )
            OptionRow(
                stringResource(R.string.design_gallery_option_sounds),
                focus == firstRow + 2,
                { if (focus == firstRow + 2) sounds = !sounds else onFocus(firstRow + 2) },
            ) { Switch(sounds) }
        }

        val grid = rememberLazyGridState()
        if (focus >= firstCell) KeepInView(grid, focus - firstCell)
        val cellIcons = listOf(
            Glyphs.Dual, Glyphs.Fold, Glyphs.Gear, Glyphs.Folder, Glyphs.Shield, Glyphs.Image, Glyphs.Sync, Glyphs.Box, Glyphs.Pad,
        ).map { painter(it) }
        val names = listOf(
            stringResource(R.string.design_gallery_app_one),
            stringResource(R.string.design_gallery_app_two),
            stringResource(R.string.design_gallery_app_frontend),
            stringResource(R.string.design_gallery_app_panel),
        )
        LazyVerticalGrid(
            GridCells.Fixed(3),
            Modifier.offset(532.dp, 200.dp).size(264.dp, 242.dp),
            state = grid,
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(Sizes.GridRowGap),
        ) {
            items(MOTION_CELLS) { index ->
                LabelledPlate(cellIcons[index], names[index % names.size], focus == firstCell + index, { onFocus(firstCell + index) })
            }
        }
    }
}

// The controls of the Device Panel at the left, in a column as wide as the content of the panel.
// The controls of the Device Page at the right. A tap changes a control and gives it the focus.
@Composable
private fun ControlsSample() {
    var focus by remember { mutableIntStateOf(0) }
    Row(
        Modifier.fillMaxSize().padding(horizontal = Sizes.ScreenSide, vertical = Sizes.ScreenTop),
        horizontalArrangement = Arrangement.spacedBy(Sizes.ScreenSide),
    ) {
        Column(
            Modifier.width(Sizes.PanelWidth - Sizes.PanelPaddingSide * 2),
            verticalArrangement = Arrangement.spacedBy(Sizes.PanelGap),
        ) {
            val modes = listOf(
                stringResource(R.string.design_gallery_mode_standard),
                stringResource(R.string.design_gallery_reading_mode),
                stringResource(R.string.design_gallery_mode_high),
            )
            var mode by remember { mutableIntStateOf(1) }
            var glyph by remember { mutableIntStateOf(7) }
            var brightness by remember { mutableIntStateOf(12) }
            var hue by remember { mutableIntStateOf(32) }
            val volume = 5
            ValueRow(
                stringResource(R.string.design_gallery_menu_performance),
                modes[mode],
                focus == 0,
                onPrevious = { focus = 0; mode = (mode - 1).coerceAtLeast(0) },
                onNext = { focus = 0; mode = (mode + 1).coerceAtMost(modes.lastIndex) },
            )
            ValueRow(
                stringResource(R.string.design_gallery_glyph),
                GLYPH_NAMES[glyph],
                focus == 1,
                onPrevious = { focus = 1; glyph = (glyph - 1).coerceAtLeast(0) },
                onNext = { focus = 1; glyph = (glyph + 1).coerceAtMost(GLYPH_NAMES.lastIndex) },
                icon = commandGlyph(GLYPH_NAMES[glyph]),
            )
            // The brightness follows each move, as a device that takes the write.
            // The volume keeps its place, as a device that refuses the write: the slider returns after the hold.
            val brightnessHold = rememberSliderHold(brightness)
            val volumeHold = rememberSliderHold(volume)
            SliderRow(
                stringResource(R.string.design_gallery_brightness),
                stringResource(R.string.design_gallery_percent, (brightnessHold.shown ?: 0) * 5),
                brightnessHold.shown,
                last = 20,
                focused = focus == 2,
                onPlace = { focus = 2; brightnessHold.move(it); brightness = it },
            )
            SliderRow(
                stringResource(R.string.design_gallery_volume),
                stringResource(R.string.design_gallery_percent, (volumeHold.shown ?: 0) * 100 / 15),
                volumeHold.shown,
                last = 15,
                focused = focus == 3,
                onPlace = { focus = 3; volumeHold.move(it) },
            )
            SliderRow(
                stringResource(R.string.devicepage_led_hue),
                (hue * 10).toString(),
                hue,
                last = 35,
                focused = focus == 17,
                onPlace = { focus = 17; hue = it },
                track = HUE_TRACK,
            )
            // In each row: no focus, focus, active, active in focus. The tiles of the second row run.
            val tiles = listOf(
                Triple(Glyphs.Network, R.string.design_gallery_tile_network, false),
                Triple(Glyphs.Power, R.string.design_gallery_tile_power, false),
                Triple(Glyphs.Hz, R.string.design_gallery_tile_rate, true),
                Triple(Glyphs.Battery, R.string.design_gallery_tile_charge, true),
                Triple(Glyphs.Rocket, R.string.design_gallery_tile_long, false),
                Triple(Glyphs.Shield, R.string.design_gallery_tile_vpn, false),
                Triple(Glyphs.Sync, R.string.design_gallery_tile_sync, false),
                Triple(Glyphs.Terminal, R.string.design_gallery_tile_rocket, true),
                Triple(Glyphs.Led, R.string.design_gallery_tile_led, true),
                Triple(Glyphs.Led, R.string.design_gallery_tile_led, false),
            )
            var switched by remember { mutableStateOf(emptySet<Int>()) }
            var tileFocus by remember { mutableStateOf(setOf(1, 3, 6, 8)) }
            Column(verticalArrangement = Arrangement.spacedBy(Sizes.TileGap)) {
                for (row in tiles.indices.chunked(Sizes.TileColumns)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Sizes.TileGap)) {
                        for (index in row) {
                            val (glyph, label, active) = tiles[index]
                            Tile(
                                stringResource(label),
                                painter(glyph),
                                focused = index in tileFocus,
                                onClick = { tileFocus = setOf(index); switched = if (index in switched) switched - index else switched + index },
                                modifier = Modifier.weight(1f),
                                active = active != (index in switched),
                                running = index in 5..8,
                            )
                        }
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Sizes.ContentGap)) {
            var fan by remember { mutableIntStateOf(2) }
            var mode by remember { mutableIntStateOf(0) }
            var source by remember { mutableIntStateOf(0) }
            var color by remember { mutableIntStateOf(2) }
            var other by remember { mutableIntStateOf(-1) }
            val sources = listOf(stringResource(R.string.design_gallery_value_cpu), stringResource(R.string.design_gallery_value_gpu))
            SegmentedControl(fanModes(), fan, focus == 10, { focus = 10; fan = it })
            SegmentedControl(
                listOf(
                    stringResource(R.string.design_gallery_trigger_analog),
                    stringResource(R.string.design_gallery_trigger_digital),
                    stringResource(R.string.design_gallery_trigger_both),
                ),
                mode,
                focus == 0 || focus == 11,
                { focus = 11; mode = it },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Sizes.ContentGap)) {
                SegmentedControl(sources, source, focus == 0 || focus == 12, { focus = 12; source = it }, small = true)
                SegmentedControl(sources, -1, false, {}, small = true)
            }
            OptionRow(stringResource(R.string.design_gallery_option_source), focus == 13, { focus = 13 }) {
                SegmentedControl(sources, source, false, { focus = 13; source = it }, small = true)
            }
            ColorRow(stringResource(R.string.design_gallery_color), LED_COLORS, color, focus == 0 || focus == 14, { focus = 14; color = it })
            ColorRow(stringResource(R.string.design_gallery_color), LED_COLORS, other, focus == 15, { focus = 15; other = it })
            Row(horizontalArrangement = Arrangement.spacedBy(Sizes.ContentGap)) {
                Card(Modifier.weight(1f), label = stringResource(R.string.design_gallery_card_label)) {
                    Label(stringResource(R.string.design_gallery_card_text), Type.Label)
                }
                // A device whose value the Hub cannot read: the text "-" and no thumb.
                SliderRow(
                    stringResource(R.string.design_gallery_brightness),
                    "-",
                    null,
                    last = 20,
                    focused = focus == 16,
                    onPlace = { focus = 16 },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun fanModes() = listOf(
    stringResource(R.string.design_gallery_fan_off),
    stringResource(R.string.design_gallery_fan_quiet),
    stringResource(R.string.design_gallery_reading_fan),
    stringResource(R.string.design_gallery_fan_sport),
    stringResource(R.string.design_gallery_fan_custom),
)

private val GLYPH_NAMES = listOf("terminal", "shield", "sync", "power", "network", "speaker", "screen", "rocket")

// The hues from 0 to 350 degrees in seven even stops, as the hue track of the Device Page.
private val HUE_TRACK = listOf(0xFFFF0000, 0xFFFFF800, 0xFF0EFF00, 0xFF00FFEA, 0xFF001CFF, 0xFFDC00FF, 0xFFFF002B).map { Color(it) }

private val LED_COLORS = listOf(0xFFFFFFFF, 0xFFFFFF00, 0xFFFF6700, 0xFFFF008C, 0xFFFF0000, 0xFF0000FF, 0xFF00FF00).map { Color(it) }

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
