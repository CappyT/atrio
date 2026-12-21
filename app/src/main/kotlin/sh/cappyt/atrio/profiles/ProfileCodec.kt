package sh.cappyt.atrio.profiles

/** The text of a profile and of a state, as the store keeps them. */
object ProfileCodec {
    private const val Active = "active"
    private const val BeforePrefix = "before."

    /** Null when the profile is not valid after the drop of the pairs that its values do not take. */
    fun profile(text: String): AppProfile? =
        AppProfile(values(pairs(text), "")).takeIf { it.isValid }

    fun text(profile: AppProfile): String = values(profile.values, "").joinToString(";")

    /** Null when the text names no active package. The values of before follow no validity rule. */
    fun state(text: String): ProfileState? {
        val pairs = pairs(text)
        val active = pairs.lastOrNull { it.first == Active }?.second?.ifEmpty { null } ?: return null
        return ProfileState(active, values(pairs, BeforePrefix))
    }

    fun text(state: ProfileState): String =
        (listOfNotNull(state.active?.let { "$Active=$it" }) + values(state.before, BeforePrefix)).joinToString(";")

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
