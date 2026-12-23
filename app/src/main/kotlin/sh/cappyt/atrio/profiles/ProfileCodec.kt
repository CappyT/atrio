package sh.cappyt.atrio.profiles

/** The text of a profile and of a state, as the store keeps them. */
object ProfileCodec {
    private const val Active = "active"
    private const val BeforePrefix = "before."
    private const val Applied = "applied"
    private const val Boot = "boot"
    private val Limits = listOf(ProfileValue.CpuLimit, ProfileValue.GpuLimit)

    /** Null when the profile is not valid after the drop of the pairs that its values do not take. */
    fun profile(text: String): AppProfile? =
        AppProfile(values(pairs(text), "")).takeIf { it.isValid }

    fun text(profile: AppProfile): String = values(profile.values, "").joinToString(";")

    /**
     * Null when the text names no active package. The values of before follow no validity rule. A text with no
     * `applied` pair takes the values of the profile of the active package from [profiles].
     *
     * With [boot], the clock limits of before are "none" in a text of another start of the console, because a restart
     * ends them, and in a text of a build that did not know them.
     */
    fun state(text: String, profiles: Map<String, AppProfile> = emptyMap(), boot: String? = null): ProfileState? {
        val pairs = pairs(text)
        val active = pairs.lastOrNull { it.first == Active }?.second?.ifEmpty { null } ?: return null
        val applied = pairs.lastOrNull { it.first == Applied }?.second
            ?.split(',')?.mapNotNull { name -> ProfileValue.entries.firstOrNull { it.key == name } }?.toSet()
            ?: profiles[active]?.values?.keys.orEmpty()
        val before = values(pairs, BeforePrefix)
        if (boot == null) return ProfileState(active, before, applied)
        val sameStart = pairs.lastOrNull { it.first == Boot }?.second == boot
        val limits = Limits.associateWith { before[it].takeIf { _ -> sameStart } ?: 0 }
        return ProfileState(active, before + limits, applied)
    }

    fun text(state: ProfileState, boot: String? = null): String =
        (
            listOfNotNull(state.active?.let { "$Active=$it" }) + values(state.before, BeforePrefix) +
                "$Applied=${ProfileValue.entries.filter { it in state.applied }.joinToString(",") { it.key }}" +
                listOfNotNull(boot?.let { "$Boot=$it" })
            ).joinToString(";")

    private fun pairs(text: String): List<Pair<String, String>> =
        text.split(';').mapNotNull { part ->
            val at = part.indexOf('=')
            if (at < 0) null else part.substring(0, at) to part.substring(at + 1)
        }

    private fun values(pairs: List<Pair<String, String>>, prefix: String): Map<ProfileValue, Int> {
        val result = LinkedHashMap<ProfileValue, Int>()
        for (value in ProfileValue.entries) {
            val number = pairs.lastOrNull { it.first == prefix + value.key }?.second?.toIntOrNull() ?: continue
            if (value.takes(number)) result[value] = number
        }
        return result
    }

    private fun values(values: Map<ProfileValue, Int>, prefix: String): List<String> =
        ProfileValue.entries.mapNotNull { value -> values[value]?.let { "$prefix${value.key}=$it" } }
}
