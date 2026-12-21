package sh.cappyt.atrio.profiles

object ProfileSummary {
    /**
     * The values of [profile] in the order of [ProfileValue], joined with ", " and given to [wrap]. [text] gives the
     * text of one value, so the host owns the strings.
     */
    fun text(profile: AppProfile, text: (ProfileValue, Int) -> String, wrap: (String) -> String): String =
        wrap(ProfileValue.entries.mapNotNull { value -> profile.values[value]?.let { text(value, it) } }.joinToString(", "))
}
