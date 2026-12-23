package sh.cappyt.atrio.devicepage

import kotlin.math.abs
import kotlinx.coroutines.flow.StateFlow
import sh.cappyt.atrio.driver.GyroConfig

/** The config of the gyroscope for the page. */
interface GyroAccess {
    /** Null while the driver does not answer. */
    val state: StateFlow<GyroConfig?>

    fun refresh()

    fun set(config: GyroConfig)
}

/** A row of the gyroscope: its places, the place of a config, and the config with another place. */
class GyroField(val last: Int, val place: (GyroConfig) -> Int, val set: (GyroConfig, Int) -> GyroConfig)

private fun numbers(values: List<Int>, get: (GyroConfig) -> Int, set: (GyroConfig, Int) -> GyroConfig) = GyroField(
    last = values.lastIndex,
    // The driver can hold a value between two places.
    place = { config -> values.indices.minBy { abs(values[it] - get(config)) } },
    set = { config, place -> set(config, values[place]) },
)

fun gyroField(control: Control): GyroField? = when (control) {
    Control.GyroOn -> GyroField(1, { if (it.on) 1 else 0 }, { config, place -> config.copy(on = place == 1) })
    Control.GyroButton -> GyroField(
        last = GyroConfig.Buttons.lastIndex,
        place = { GyroConfig.Buttons.indexOf(it.safe().button) },
        set = { config, place -> config.copy(button = GyroConfig.Buttons[place]) },
    )
    Control.GyroStick -> GyroField(1, { if (it.rightStick) 1 else 0 }, { config, place -> config.copy(rightStick = place == 1) })
    Control.GyroSensitivity -> numbers(GyroConfig.Sensitivities, { it.sensitivity }, { config, value -> config.copy(sensitivity = value) })
    Control.GyroDeadZone -> numbers(GyroConfig.DeadZones, { it.deadZone }, { config, value -> config.copy(deadZone = value) })
    else -> null
}
