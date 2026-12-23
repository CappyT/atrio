package sh.cappyt.atrio.driver

import sh.cappyt.atrio.schemes.ParcelSink
import sh.cappyt.atrio.schemes.SchemeInputs

/** Where [GyroConfig] reads: an `android.os.Parcel` on the device, a list in a JVM test. */
interface ParcelSource {
    fun string(): String?
    fun int(): Int
    fun flag(): Boolean
}

/**
 * The sensor config of the Controller Driver, which stores it. While [button] is down, a turn of the console moves the
 * stick. The minimum and the offset are not shown: they keep the values that the driver holds.
 */
data class GyroConfig(
    val on: Boolean = false,
    val button: String = "L1",
    val rightStick: Boolean = false,
    val sensitivity: Int = 50,
    val deadZone: Int = 1,
    val minX: Int = 1,
    val minY: Int = 1,
    val offsetX: Int = 0,
    val offsetY: Int = 0,
) {
    fun write(sink: ParcelSink) = with(sink) {
        flag(on)
        string(button)
        int(if (rightStick) 1 else 0)
        listOf(sensitivity, deadZone, minX, minY, offsetX, offsetY).forEach(::int)
    }

    /** The same config with values that the rows can show and that turn the stick in the direction of the console. */
    fun safe(): GyroConfig = copy(
        button = button.takeIf { it in Buttons } ?: "L1",
        sensitivity = sensitivity.coerceIn(Sensitivities.first(), Sensitivities.last()),
        deadZone = deadZone.coerceIn(DeadZones.first(), DeadZones.last()),
    )

    companion object {
        val Buttons: List<String> = SchemeInputs.Keys
        val Sensitivities: List<Int> = (5..100 step 5).toList()

        /** With more, the formula of the driver divides by a negative number and the stick goes the wrong way. */
        val DeadZones: List<Int> = listOf(1) + (5..35 step 5)

        fun read(source: ParcelSource): GyroConfig = with(source) {
            GyroConfig(
                on = flag(),
                button = string() ?: "L1",
                rightStick = int() == 1,
                sensitivity = int(),
                deadZone = int(),
                minX = int(),
                minY = int(),
                offsetX = int(),
                offsetY = int(),
            )
        }
    }
}
