package sh.cappyt.atrio.schemes

/** Where [SchemeParcel] writes: an `android.os.Parcel` on the device, a list in a JVM test. */
interface ParcelSink {
    fun string(value: String?)
    fun int(value: Int)
    fun long(value: Long)
    fun float(value: Float)
    fun flag(value: Boolean)
}

/** The layout of `GamepadConfig` of the Controller Driver. `docs/device/touch-schemes.md` has the source. */
object SchemeParcel {
    /** Game Assistant has the same id for its empty scheme, and it sends nothing when the ids are equal. */
    private const val EMPTY_ID = "empty"
    private const val VERSION = 1

    fun write(scheme: TouchScheme, packageName: String?, sink: ParcelSink) = with(sink) {
        string(if (packageName == null) EMPTY_ID else "atrio:$packageName")
        int(0)
        int(0)
        flag(false)
        flag(false)
        int(0)
        float(1f)
        int(0)
        long(0)
        long(0)
        int(VERSION)
        string(packageName)
        val (sticks, keys) = scheme.elements.partition { it.isStick }
        list(sticks) { stick(it) }
        list(keys) { key(it) }
        int(0)
        int(0)
    }

    private inline fun ParcelSink.list(items: List<SchemeElement>, write: (SchemeElement) -> Unit) {
        int(items.size)
        for (item in items) {
            int(1)
            write(item)
        }
    }

    private fun ParcelSink.element(item: SchemeElement) {
        string(item.name)
        int(item.type)
        int(item.touchCenter)
        int(item.radius)
        int(item.sensitivity)
        flag(item.hidden)
    }

    private fun ParcelSink.stick(item: SchemeElement) {
        element(item)
        int(item.speed)
        int(item.duration)
        int(item.mouseMode)
        flag(item.reverseX)
        flag(item.reverseY)
        int(item.swipeUpOut * 1_000_000 + item.swipeUpScale * 1_000 + item.swipeUpPercentage)
        float(item.minRadius)
        flag(item.followIndicator)
    }

    private fun ParcelSink.key(item: SchemeElement) {
        element(item)
        int(item.targetCode)
        int(item.speed)
        int(item.width)
        int(item.duration)
        int(item.combType)
        flag(item.exclusiveJoystick)
        flag(item.reverseX)
        flag(item.reverseY)
        flag(item.followIndicator)
        float(item.minRadius)
        string(item.macroName)
        string(item.macroCancellationKey)
    }
}
