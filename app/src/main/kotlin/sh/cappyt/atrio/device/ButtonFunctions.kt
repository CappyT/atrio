package sh.cappyt.atrio.device

/** What M1, M2 and Back can do: the key codes of the vendor list. */
enum class ExtraButton(val key: String, val default: Int) {
    M1(VendorKeys.M1, 98),
    M2(VendorKeys.M2, 101),
    Back(VendorKeys.Back, ButtonFunctions.Back);

    /** The codes in the order of the row. The first one is the default, and no code is there twice. */
    val codes: List<Int> get() = (listOf(default) + ButtonFunctions.Codes).distinct()
}

object ButtonFunctions {
    const val None = 0
    const val Home = 3
    const val Back = 4
    const val Recents = 187
    const val Mode = 110

    /** The buttons and the D-pad of the gamepad, by their names in the Controller Driver. */
    val Gamepad: Map<Int, String> = linkedMapOf(
        109 to "SELECT", 108 to "START", 96 to "A", 97 to "B", 99 to "X", 100 to "Y", 102 to "L1", 104 to "L2", 106 to "L3",
        103 to "R1", 105 to "R2", 107 to "R3", 20 to "DOWN", 19 to "UP", 21 to "LEFT", 22 to "RIGHT",
    )

    val Codes: List<Int> = listOf(Mode, Recents, Home) + Gamepad.keys.take(2) + Back + Gamepad.keys.drop(2) + None
}
