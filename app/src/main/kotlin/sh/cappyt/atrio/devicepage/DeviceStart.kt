package sh.cappyt.atrio.devicepage

/** The section that the Hub asks the Device Page to open on, and the app whose editor opens with it. */
data class DeviceStartRequest(val section: Section, val packageName: String)

/** A start request for the next Device Page. The page takes it once. */
class DeviceStart {
    private var pending: DeviceStartRequest? = null

    fun set(section: Section, packageName: String) {
        pending = DeviceStartRequest(section, packageName)
    }

    fun take(): DeviceStartRequest? = pending.also { pending = null }
}
