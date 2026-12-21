package sh.cappyt.atrio.profiles

sealed interface ProfileFront {
    data class App(val packageName: String) : ProfileFront
    data object Hub : ProfileFront
}

sealed interface ProfileEvent {
    data class Front(val front: ProfileFront, val returnLive: Boolean) : ProfileEvent
    data class Edited(val packageName: String, val front: ProfileFront, val returnLive: Boolean) : ProfileEvent
    data object Stop : ProfileEvent
}

/** [active] is the package whose profile applies. [before] holds the values that the device held at the first apply. */
data class ProfileState(val active: String?, val before: Map<ProfileValue, Int>)

/** [target] holds the values that the device must hold after the step. [next] null means no active package. */
data class ProfileStep(val target: Map<ProfileValue, Int>, val next: ProfileState?)

/**
 * The rule of apply and release. [device] holds the values that the device holds now: a value that the driver
 * cannot read is missing. The first row of the table of the design that matches gives the step.
 */
fun step(
    state: ProfileState?,
    event: ProfileEvent,
    profiles: Map<String, AppProfile>,
    device: Map<ProfileValue, Int>,
): ProfileStep {
    val keep = ProfileStep(emptyMap(), state)
    val active = state?.active
    val release = ProfileStep(if (state != null && active != null) state.before else emptyMap(), null)

    fun first(profile: AppProfile, packageName: String) =
        ProfileStep(device + profile.values, ProfileState(packageName, device))

    fun switch(profile: AppProfile, packageName: String, held: ProfileState) =
        ProfileStep(held.before + profile.values, ProfileState(packageName, held.before))

    return when (event) {
        ProfileEvent.Stop -> release
        is ProfileEvent.Front -> {
            val front = event.front
            val packageName = (front as? ProfileFront.App)?.packageName
            val profile = packageName?.let { profiles[it] }
            when {
                front == ProfileFront.Hub && event.returnLive -> keep
                profile == null || packageName == null -> release
                state == null || active == null -> first(profile, packageName)
                active != packageName -> switch(profile, packageName, state)
                else -> keep
            }
        }
        is ProfileEvent.Edited -> {
            val packageName = event.packageName
            val profile = profiles[packageName]
            val inFront = event.front == ProfileFront.App(packageName) ||
                (event.front == ProfileFront.Hub && event.returnLive && active == packageName)
            when {
                !inFront -> keep
                profile != null && active == null -> first(profile, packageName)
                profile != null && state != null -> switch(profile, packageName, state)
                profile == null && active == packageName -> release
                else -> keep
            }
        }
    }
}
