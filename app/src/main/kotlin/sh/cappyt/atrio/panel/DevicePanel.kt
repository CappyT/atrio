package sh.cappyt.atrio.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.Glyphs
import sh.cappyt.atrio.design.KeepInView
import sh.cappyt.atrio.design.Label
import sh.cappyt.atrio.design.Legend
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.design.SliderRow
import sh.cappyt.atrio.design.Tile
import sh.cappyt.atrio.design.Type
import sh.cappyt.atrio.design.ValueRow
import sh.cappyt.atrio.design.commandGlyph
import sh.cappyt.atrio.design.hardShadow
import sh.cappyt.atrio.design.listFade
import sh.cappyt.atrio.design.rememberSliderHold
import sh.cappyt.atrio.design.scrollThumb
import sh.cappyt.atrio.design.sliderPercent
import sh.cappyt.atrio.device.DeviceState
import sh.cappyt.atrio.device.ModeNames
import sh.cappyt.atrio.device.VendorModes
import sh.cappyt.atrio.device.powerText
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

// The ring of a row draws outside the row: the list is larger than its place by this much, so it does not clip the ring.
private val RingBleed = Sizes.RowRingGap + Sizes.RowRingWidth

private const val NoValue = "-"

private class TileView(
    val label: String,
    val icon: ImageVector,
    val active: Boolean = false,
    val running: Boolean = false,
    val enabled: Boolean = true,
)

/**
 * The Device Panel. The layer of the host gives it a box that is as high as the screen and as wide as the panel
 * with its edge, at the right side. The layer slides the box and takes each tap in it.
 *
 * With [inFocus] false the panel shows no focus. A new [focusKey] puts the focus on the first row.
 */
@Composable
fun DevicePanel(
    host: PanelHost,
    inFocus: Boolean = true,
    focusKey: Int = 0,
) {
    val functions = host.functions
    val columns = Sizes.TileColumns
    val performance by functions.performanceMode.state.collectAsState()
    val fan by functions.fanMode.state.collectAsState()
    val brightness by functions.screenBrightness.state.collectAsState()
    val leds by functions.ledsOn.state.collectAsState()
    val rate by functions.refreshRate.state.collectAsState()
    val charge by functions.chargeLimit.state.collectAsState()
    val volumeLast = remember(host) { host.volume.max }
    val volume by host.volumeLevel.collectAsState()
    val commands by host.tiles.collectAsState()
    val running by host.runningTile.collectAsState()
    val readings by host.readings.collectAsState()
    val bar by host.performanceBar.collectAsState()
    val mouse by functions.mouse.state.collectAsState()
    val mouseUsable by host.mouseUsable.collectAsState()

    val brightnessLast = functions.screenBrightness.function.values.lastIndex
    val brightnessHold = rememberSliderHold(brightness?.let(functions.screenBrightness.function::indexOf))
    val volumeHold = rememberSliderHold(volume)

    var held by remember { mutableStateOf(KeyedFocus(focusKey, StartFocus)) }
    val focus = held.at(focusKey)
    fun focusOn(at: PanelFocus) {
        held = KeyedFocus(focusKey, at)
    }

    // The handler reads each place when the action comes: a value that waits is not in a state flow.
    fun input() = PanelInput(
        rows = mapOf(
            PanelRow.Performance to functions.performanceMode.place(),
            PanelRow.Fan to functions.fanMode.place(),
            PanelRow.Brightness to functions.screenBrightness.place(),
            PanelRow.Volume to Place(host.volume.read(), volumeLast),
        ),
        tiles = mapOf(
            FunctionTile.Leds to functions.ledsOn.place(),
            FunctionTile.RefreshRate to functions.refreshRate.place(),
            FunctionTile.ChargeLimit to functions.chargeLimit.place(),
            FunctionTile.PerformanceBar to barPlace(host.performanceBar.value),
            FunctionTile.Mouse to mousePlace((functions.mouse.pending ?: functions.mouse.state.value) == true, host.mouseUsable.value),
        ),
        commands = host.tiles.value.map { it.id },
    )

    fun setRow(row: PanelRow, place: Int) {
        when (row) {
            PanelRow.Performance -> functions.performanceMode.setPlace(place)
            PanelRow.Fan -> functions.fanMode.setPlace(place)
            PanelRow.Brightness -> {
                functions.screenBrightness.setPlace(place)
                brightnessHold.move(place)
            }
            PanelRow.Volume -> {
                host.volume.set(place)
                volumeHold.move(place)
            }
        }
    }

    fun run(handled: PanelHandled): Outcome {
        focusOn(handled.focus)
        return when (val effect = handled.effect) {
            null -> handled.outcome
            is PanelEffect.SetRow -> {
                setRow(effect.row, effect.place)
                handled.outcome
            }
            is PanelEffect.SetTile -> {
                when (effect.tile) {
                    FunctionTile.Leds -> functions.ledsOn.setPlace(effect.place)
                    FunctionTile.RefreshRate -> functions.refreshRate.setPlace(effect.place)
                    FunctionTile.ChargeLimit -> functions.chargeLimit.setPlace(effect.place)
                    FunctionTile.PerformanceBar -> host.setPerformanceBar(effect.place == 1)
                    FunctionTile.Mouse -> functions.mouse.set(effect.place == 1)
                }
                handled.outcome
            }
            is PanelEffect.Run -> runOutcome(host.runTile(effect.id))
        }
    }

    fun touch(action: Action, at: PanelFocus) = host.report(run(handle(action, at, input(), columns)))

    fun drag(row: PanelRow, place: Int) {
        focusOn(PanelFocus.OnRow(row))
        setRow(row, place)
        host.report(Outcome.Moved)
    }

    host.PanelActionHandler { run(handle(it, held.at(focusKey), input(), columns)) }

    val tiles = listOf(
        TileView(stringResource(R.string.panel_tile_leds), Glyphs.Led, active = leds == true),
        TileView(
            rate?.let { stringResource(R.string.panel_tile_rate, it) } ?: stringResource(R.string.panel_tile_rate_unknown),
            Glyphs.Hz,
            active = rate != null && rate == functions.refreshRate.function.values.lastOrNull() && rate != 60,
        ),
        TileView(stringResource(R.string.panel_tile_charge), Glyphs.Battery, active = charge == true),
        TileView(stringResource(R.string.panel_tile_bar), Glyphs.Bars, active = bar),
        TileView(stringResource(R.string.parity_tile_mouse), Glyphs.Pointer, active = mouse == true, enabled = mouseUsable || mouse == true),
    ) + commands.map { TileView(it.name, commandGlyph(it.glyph), running = it.id == running) }

    val list = rememberLazyListState()
    KeepInView(list, listIndex(focus, columns), Sizes.ListFade)

    Column(
        Modifier.fillMaxSize()
            .padding(top = Sizes.PanelEdge, end = Sizes.PanelEdge, bottom = Sizes.PanelEdge)
            .hardShadow(Sizes.PanelShadowDown, Sizes.PanelShadowAlpha, Sizes.PanelRadius, -Sizes.PanelShadowLeft)
            .background(Palette.Ink.copy(alpha = Sizes.PanelAlpha), RoundedCornerShape(Sizes.PanelRadius))
            .padding(horizontal = Sizes.PanelPaddingSide, vertical = Sizes.PanelPaddingVertical),
    ) {
        Row(Modifier.fillMaxWidth().height(Sizes.PanelHeaderHeight)) {
            Label(stringResource(R.string.hub_device_title), Type.PanelTitle, Modifier.weight(1f).alignByBaseline())
            Label(
                readingsText(readings),
                Type.Small,
                Modifier.alignByBaseline(),
                Palette.Paper.copy(alpha = Sizes.PanelReadingsAlpha),
            )
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().bleed(RingBleed).scrollThumb(list).listFade(list),
            state = list,
            contentPadding = PaddingValues(RingBleed),
        ) {
            val row = Modifier.fillMaxWidth().padding(top = Sizes.PanelGap)
            item(key = PanelRow.Performance) {
                val at = PanelFocus.OnRow(PanelRow.Performance)
                ValueRow(
                    label = stringResource(R.string.panel_performance),
                    value = modeText(performance, VendorModes.Performance),
                    focused = inFocus && focus == at,
                    onPrevious = { touch(Action.MoveLeft, at) },
                    onNext = { touch(Action.MoveRight, at) },
                    modifier = row,
                )
            }
            item(key = PanelRow.Fan) {
                val at = PanelFocus.OnRow(PanelRow.Fan)
                ValueRow(
                    label = stringResource(R.string.panel_fan),
                    value = modeText(fan, VendorModes.Fan),
                    focused = inFocus && focus == at,
                    onPrevious = { touch(Action.MoveLeft, at) },
                    onNext = { touch(Action.MoveRight, at) },
                    modifier = row,
                )
            }
            item(key = PanelRow.Brightness) {
                SliderRow(
                    label = stringResource(R.string.panel_brightness),
                    value = percent(brightnessHold.shown, brightnessLast),
                    place = brightnessHold.shown,
                    last = brightnessLast,
                    focused = inFocus && focus == PanelFocus.OnRow(PanelRow.Brightness),
                    onPlace = { drag(PanelRow.Brightness, it) },
                    modifier = row,
                )
            }
            item(key = PanelRow.Volume) {
                SliderRow(
                    label = stringResource(R.string.panel_volume),
                    value = percent(volumeHold.shown, volumeLast),
                    place = volumeHold.shown,
                    last = volumeLast,
                    focused = inFocus && focus == PanelFocus.OnRow(PanelRow.Volume),
                    onPlace = { drag(PanelRow.Volume, it) },
                    modifier = row,
                )
            }
            val rows = tileRows(tiles.size, columns)
            items(rows.size, key = { it }) { line ->
                Row(
                    Modifier.fillMaxWidth().padding(top = if (line == 0) Sizes.PanelGap else Sizes.TileGap),
                    horizontalArrangement = Arrangement.spacedBy(Sizes.TileGap),
                ) {
                    val range = rows[line]
                    repeat(columns) { column ->
                        val index = range.first + column
                        if (index > range.last) {
                            Spacer(Modifier.weight(1f))
                        } else {
                            val tile = tiles[index]
                            val at = PanelFocus.OnTile(index)
                            Tile(
                                label = tile.label,
                                icon = rememberVectorPainter(tile.icon),
                                focused = inFocus && focus == at,
                                onClick = { touch(Action.Confirm, at) },
                                modifier = Modifier.weight(1f),
                                active = tile.active,
                                running = tile.running,
                                enabled = tile.enabled,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Sizes.PanelGap))
        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = Sizes.PanelFooterAlpha },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Legend(listOf(host.legendEntry(Action.Options, stringResource(R.string.panel_legend_page))))
            Legend(listOf(host.legendEntry(Action.Back, stringResource(R.string.panel_legend_close))))
        }
    }
}

/** The focus with the [key] it was set under. A focus that was set under another key reads as the start. */
internal data class KeyedFocus(val key: Int, val focus: PanelFocus) {
    fun at(current: Int): PanelFocus = if (current == key) focus else StartFocus
}

/** The temperature, the fan speed and the power. A reading that the host cannot read has no text. */
@Composable
private fun readingsText(state: DeviceState): String {
    val locale = LocalConfiguration.current.locales[0]
    return listOfNotNull(
        state.cpuTemperature?.let { stringResource(R.string.hub_temperature, it.roundToInt()) },
        state.fanSpeed?.let { stringResource(R.string.panel_fan_speed, it) },
        state.power?.let { powerText(it, locale) },
    ).joinToString(", ")
}

/** The name of a mode. A value that has no name shows as its number. */
@Composable
private fun modeText(value: Int?, names: ModeNames): String {
    if (value == null) return NoValue
    return names.text(value)?.let { stringResource(it) } ?: value.toString()
}

@Composable
private fun percent(place: Int?, last: Int): String =
    sliderPercent(place, last)?.let { stringResource(R.string.panel_percent, it) } ?: NoValue

private fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val edge = by.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + 2 * edge,
            maxWidth = constraints.maxWidth + 2 * edge,
            minHeight = constraints.minHeight + 2 * edge,
            maxHeight = constraints.maxHeight + 2 * edge,
        ),
    )
    layout(placeable.width - 2 * edge, placeable.height - 2 * edge) { placeable.place(-edge, -edge) }
}
