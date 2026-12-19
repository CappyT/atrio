package sh.cappyt.atrio.overlay

sealed interface Front {
    data object Nothing : Front
    data object Hub : Front
    data class App(val packageName: String, val label: String) : Front
}

private const val HubPackage = "sh.cappyt.atrio"
private const val HubActivity = "sh.cappyt.atrio.HomeActivity"

/**
 * What is in front, from the window state events of the accessibility service. [isActivity] tells whether
 * a class is an activity of its package, and [labelOf] gives the label of a package.
 */
class FrontApp(
    private val isActivity: (packageName: String, className: String) -> Boolean,
    private val labelOf: (packageName: String) -> String,
) {
    var front: Front = Front.Nothing
        private set

    fun onWindowState(packageName: String, className: String) {
        if (packageName == HubPackage) {
            if (className == HubActivity) front = Front.Hub
            return
        }
        if (isActivity(packageName, className)) front = Front.App(packageName, labelOf(packageName))
    }
}
