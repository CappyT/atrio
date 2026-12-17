package sh.cappyt.atrio.store

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

class HubStoreReadTest {
    // The store reads the file with `all` only, so a map is enough.
    private fun prefs(values: Map<String, Any?>): SharedPreferences = Proxy.newProxyInstance(
        javaClass.classLoader,
        arrayOf(SharedPreferences::class.java),
    ) { _, method, _ ->
        if (method.name == "getAll") values else error("unexpected call ${method.name}")
    } as SharedPreferences

    private fun read(vararg values: Pair<String, Any?>) = HubStore(prefs(mapOf(*values))).state.value

    @Test
    fun emptyFileGivesTheDefaults() {
        assertEquals(HubState(), read())
    }

    @Test
    fun everyKeyOfItsOwnTypeIsRead() {
        val state = read(
            "pinned" to "a/A\nb/B",
            "hidden" to setOf("c/C"),
            "backdrop" to "wallpaper",
            "icon_pack" to "pack",
            "sounds" to false,
            "haptics" to false,
            "setup_done" to true,
            "opened:a/A" to 7L,
        )
        assertEquals(
            HubState(listOf("a/A", "b/B"), setOf("c/C"), "wallpaper", "pack", false, false, mapOf("a/A" to 7L), true),
            state,
        )
    }

    @Test
    fun aValueOfAnotherTypeCountsAsAbsent() {
        val state = read(
            "pinned" to setOf("a/A"),
            "hidden" to "c/C",
            "backdrop" to 3,
            "icon_pack" to true,
            "sounds" to "yes",
            "haptics" to 1L,
            "setup_done" to "true",
            "opened:a/A" to 5,
            "opened:b/B" to "x",
        )
        assertEquals(HubState(), state)
    }

    @Test
    fun aSetThatHoldsAnotherTypeKeepsItsStrings() {
        assertEquals(setOf("c/C"), read("hidden" to setOf("c/C", 4)).hidden)
    }

    @Test
    fun aBadKeyDoesNotStopTheOthers() {
        val state = read("sounds" to "yes", "haptics" to false, "pinned" to "a/A")
        assertEquals(true, state.sounds)
        assertEquals(false, state.haptics)
        assertEquals(listOf("a/A"), state.pinned)
    }
}
