package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import sh.cappyt.atrio.design.Palette

/** The two colours of one ridge: the faces toward the sun are near [light], the others near [dark]. */
data class RidgeColors(val light: Color, val dark: Color)

/**
 * The colours of the landscape at one time of day. [sky] has five colours from the top to the horizon,
 * [ridges] three pairs from the far ridge to the near one. The shapes do not change with the palette.
 */
data class LandscapePalette(
    val sky: List<Color>,
    val sun: Color,
    val cloud: Color,
    val ridges: List<RidgeColors>,
    val pine: Color,
    val accent: Color,
    val plate: Color,
)

private val SkyStops = doubleArrayOf(0.0, 0.42, 0.7, 0.9, 1.0)

private fun palette(sky: List<Long>, sun: Long, cloud: Long, ridges: List<Pair<Long, Long>>, pine: Long, accent: Color, plate: Color) =
    LandscapePalette(sky.map { Color(it) }, Color(sun), Color(cloud), ridges.map { RidgeColors(Color(it.first), Color(it.second)) }, Color(pine), accent, plate)

/** The palette of the approved mock. */
val Dusk = palette(
    sky = listOf(0xFF23254F, 0xFF4A3F7F, 0xFFB86A86, 0xFFF2A65A, 0xFFF7C98B),
    sun = 0xFFFBE3B0,
    cloud = 0xFFF7C98B,
    ridges = listOf(0xFF9A78B0 to 0xFF6A5390, 0xFF5D4A8C to 0xFF3A2F63, 0xFF332D5C to 0xFF1A1932),
    pine = 0xFF131227,
    accent = Palette.MockAccent,
    plate = Palette.MockPlate,
)

// Dawn, day and night keep Paper text readable under the mock veil at each text row of the home screen:
// the sky from its third colour down and the far ridge sit behind the app name and its line, where the veil is thin.
val Dawn = palette(
    sky = listOf(0xFF3B4A78, 0xFF6F7AA6, 0xFFAA8098, 0xFFDDA88C, 0xFFFBE2BF),
    sun = 0xFFFBE6C6,
    cloud = 0xFFFBE2BF,
    ridges = listOf(0xFF938DB4 to 0xFF7E7AA6, 0xFF6C6A98 to 0xFF48487A, 0xFF3A3C66 to 0xFF20223F),
    pine = 0xFF171830,
    accent = Color(0xFFF4B8A4),
    plate = Color(0xFF6A5687),
)

val Day = palette(
    sky = listOf(0xFF2C5A8A, 0xFF4A7DAB, 0xFF6590B6, 0xFF8FB4C4, 0xFFD6DCCB),
    sun = 0xFFF6EDC8,
    cloud = 0xFFEEF2EE,
    ridges = listOf(0xFF709A8E to 0xFF5A8580, 0xFF4A7672 to 0xFF2F5458, 0xFF26464A to 0xFF142A30),
    pine = 0xFF0E2024,
    accent = Color(0xFFA6D8C9),
    plate = Color(0xFF3F6A7A),
)

val Night = palette(
    sky = listOf(0xFF05060F, 0xFF0B0E22, 0xFF111630, 0xFF171D3A, 0xFF1C2444),
    sun = 0xFF9FABC9,
    cloud = 0xFF2A3358,
    ridges = listOf(0xFF1B2140 to 0xFF121630, 0xFF10142A to 0xFF0A0D1E, 0xFF080A17 to 0xFF04050C),
    pine = 0xFF020308,
    accent = Color(0xFFA9B8E6),
    plate = Color(0xFF3A4272),
)

/** The colour at [t] between [a] and [b], linear in RGB. It rounds each channel as the mock does. */
fun mix(a: Color, b: Color, t: Double): Color {
    val from = a.toArgb()
    val to = b.toArgb()
    fun channel(shift: Int): Int {
        val v = from shr shift and 0xFF
        return (v + ((to shr shift and 0xFF) - v) * t).roundToInt()
    }
    return Color(channel(16), channel(8), channel(0))
}

private fun mix(a: LandscapePalette, b: LandscapePalette, t: Double) = LandscapePalette(
    sky = a.sky.zip(b.sky) { from, to -> mix(from, to, t) },
    sun = mix(a.sun, b.sun, t),
    cloud = mix(a.cloud, b.cloud, t),
    ridges = a.ridges.zip(b.ridges) { from, to -> RidgeColors(mix(from.light, to.light, t), mix(from.dark, to.dark, t)) },
    pine = mix(a.pine, b.pine, t),
    accent = mix(a.accent, b.accent, t),
    plate = mix(a.plate, b.plate, t),
)

/** The colour of a polygon with [tint]. */
fun LandscapePalette.fill(tint: Tint): Color = when (tint) {
    is Tint.Sky -> {
        val t = tint.at.coerceIn(0.0, 1.0)
        val next = (1..SkyStops.lastIndex).first { t <= SkyStops[it] }
        mix(sky[next - 1], sky[next], (t - SkyStops[next - 1]) / (SkyStops[next] - SkyStops[next - 1]))
    }
    is Tint.Ridge -> mix(ridges[tint.ridge].light, ridges[tint.ridge].dark, tint.mix)
    Tint.Sun -> sun
    Tint.Cloud -> cloud
    Tint.Pine -> pine
}

/** What the palette gives to the interface. */
val LandscapePalette.colors: LandscapeColors
    get() = LandscapeColors(accent, plate)

/** The palette at [time]: night, dawn, day and dusk hold or turn into the next one. */
fun paletteAt(time: LocalTime): LandscapePalette {
    val minute = time.toSecondOfDay() / 60.0
    fun turn(from: LandscapePalette, to: LandscapePalette, start: Int, end: Int) = mix(from, to, (minute - start) / (end - start))
    return when {
        minute < 5 * 60 -> Night
        minute < 6 * 60 + 30 -> turn(Night, Dawn, 5 * 60, 6 * 60 + 30)
        minute < 9 * 60 -> turn(Dawn, Day, 6 * 60 + 30, 9 * 60)
        minute < 17 * 60 -> Day
        minute < 19 * 60 -> turn(Day, Dusk, 17 * 60, 19 * 60)
        minute < 22 * 60 -> turn(Dusk, Night, 19 * 60, 22 * 60)
        else -> Night
    }
}

/** The palette of the current minute of [clock], and then of each new minute. */
fun landscapePalettes(clock: () -> LocalDateTime = LocalDateTime::now): Flow<LandscapePalette> = flow {
    while (true) {
        val now = clock().toLocalTime()
        emit(paletteAt(now.truncatedTo(ChronoUnit.MINUTES)))
        delay(60_000 - now.toNanoOfDay() / 1_000_000 % 60_000)
    }
}.distinctUntilChanged()

/** The colours that the landscape gives to the interface, for [BackdropState]. */
fun landscapeColors(palettes: Flow<LandscapePalette>): Flow<LandscapeColors> = palettes.map { it.colors }.distinctUntilChanged()
