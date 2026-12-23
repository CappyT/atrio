package sh.cappyt.atrio.device

/** The Smart curve: the share of the fan in percent at each of [Degrees]. It never falls. */
data class FanCurve(val shares: List<Int>) {
    init {
        require(valid(shares)) { "not a fan curve: $shares" }
    }

    val text: String get() = shares.joinToString(",")

    /** Moves the point [index] by [steps]. The other points follow, so a hotter point never has a lower share. */
    fun moved(index: Int, steps: Int): FanCurve {
        val value = (shares[index] + steps * STEP).coerceIn(lowest(index), HIGHEST)
        return FanCurve(
            shares.mapIndexed { i, share ->
                when {
                    i == index -> value
                    i > index -> maxOf(share, value)
                    else -> minOf(share, value)
                }
            },
        )
    }

    companion object {
        val Degrees = listOf(25, 45, 65, 85, 105)
        val Default = FanCurve(listOf(20, 20, 45, 70, 100))
        private const val STEP = 5
        private const val LOWEST = 20
        private const val HIGHEST = 100

        /** The guard for heat gives only half of the duty, so the hottest point keeps more air than that. */
        private const val LOWEST_AT_THE_END = 70

        private fun lowest(index: Int) = if (index == Degrees.lastIndex) LOWEST_AT_THE_END else LOWEST

        private fun valid(shares: List<Int>) = shares.size == Degrees.size &&
            shares.withIndex().all { (i, share) -> share % STEP == 0 && share in lowest(i)..HIGHEST } &&
            shares.zipWithNext().all { (a, b) -> a <= b }

        /** The curve of a stored text. A text that is absent or not valid gives [Default]. */
        fun of(text: String?): FanCurve {
            val shares = text?.split(',')?.map { it.trim().toIntOrNull() ?: return Default } ?: return Default
            return if (valid(shares)) FanCurve(shares) else Default
        }
    }
}
