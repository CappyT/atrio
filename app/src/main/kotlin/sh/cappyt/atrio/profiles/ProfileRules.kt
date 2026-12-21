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

/**
 * [active] is the package whose profile applies. [before] holds the values that the device held at the first apply.
 * [applied] holds the values that the profile of [active] set.
 */
data class ProfileState(val active: String?, val before: Map<ProfileValue, Int>, val applied: Set<ProfileValue>)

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

    // A value of the profile is part of a target only when the values of before hold it: the driver cannot give back
    // a value that it could not read.
    fun settable(profile: AppProfile, before: Map<ProfileValue, Int>) = profile.values.filterKeys { it in before }

    fun first(profile: AppProfile, packageName: String): ProfileStep {
        val set = settable(profile, device)
        return ProfileStep(device + set, ProfileState(packageName, device, set.keys))
    }

    fun switch(profile: AppProfile, packageName: String, held: ProfileState): ProfileStep {
        val set = settable(profile, held.before)
        return ProfileStep(held.before + set, ProfileState(packageName, held.before, set.keys))
    }

    fun edit(profile: AppProfile, packageName: String, held: ProfileState): ProfileStep {
        val set = settable(profile, held.before)
        val given = held.applied.filter { it !in profile.values && it in held.before }.associateWith { held.before.getValue(it) }
        return ProfileStep(device + given + set, ProfileState(packageName, held.before, set.keys))
    }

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
                profile != null && state != null -> edit(profile, packageName, state)
                profile == null && active == packageName -> release
                else -> keep
            }
        }
    }
}
