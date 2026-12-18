package sh.cappyt.atrio.design

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** The time that a slider shows the place of a move after the last move. */
const val SLIDER_HOLD_MILLIS = 500L

/**
 * The place that a slider shows. While the owner moves the slider, and until [SLIDER_HOLD_MILLIS] after the last
 * move, it is the place of that move. At each other time it is the place of the device.
 * Each time is in milliseconds of one clock that never goes back.
 */
class SliderHold {
    private var moved = 0
    private var until = Long.MIN_VALUE

    fun move(place: Int, now: Long) {
        moved = place
        until = now + SLIDER_HOLD_MILLIS
    }

    /** [device] is null when the Hub cannot read the value: the slider then has no place, outside a move. */
    fun shown(device: Int?, now: Long): Int? = if (now < until) moved else device

    /** The time until the slider shows the place of the device again. 0 when it shows it now. */
    fun remaining(now: Long): Long = (until - now).coerceAtLeast(0)
}

/** The place that a slider shows, and the call that tells a move of the owner. */
class HeldPlace(val shown: Int?, val move: (Int) -> Unit)

/** The percent that a slider shows for [place] among the places 0 to [last]. Null when the slider has no place. */
fun sliderPercent(place: Int?, last: Int): Int? = place?.let { if (last > 0) (it * 100f / last).roundToInt() else 0 }

/**
 * A [SliderHold] for one slider of a composable. [device] is the place of the device, null when the Hub cannot read it. A drag and a held direction
 * both call [HeldPlace.move] with the new place.
 */
@Composable
fun rememberSliderHold(device: Int?): HeldPlace {
    val hold = remember { SliderHold() }
    var moves by remember { mutableIntStateOf(0) }
    var ends by remember { mutableIntStateOf(0) }
    val move: (Int) -> Unit = remember {
        { place ->
            hold.move(place, SystemClock.uptimeMillis())
            moves++
        }
    }
    LaunchedEffect(moves) {
        if (moves == 0) return@LaunchedEffect
        while (true) {
            val left = hold.remaining(SystemClock.uptimeMillis())
            if (left == 0L) break
            delay(left)
        }
        ends++
    }
    // A move and the end of a hold each take the time again, and compose the caller again.
    val now = remember(moves, ends) { SystemClock.uptimeMillis() }
    return HeldPlace(hold.shown(device, now), move)
}
