package sh.cappyt.atrio.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileStoreTest {
    private val full = HubState(
        pinned = listOf("a/A"),
        profiles = mapOf("org.dolphinemu" to "performance=2;fan_mode=5", "org.ppsspp" to "refresh_rate=60"),
        profileState = "active=org.dolphinemu;before.performance=0",
    )

    @Test
    fun aStoreOfPhase3LoadsWithTheDefaults() {
        val fake = FakePreferences(mutableMapOf("pinned" to "a/A", "sounds" to false, "opened:a/A" to 5L))
        val state = HubStore(fake.prefs).state.value
        assertEquals(emptyMap(), state.profiles)
        assertNull(state.profileState)
        assertEquals(HubState(pinned = listOf("a/A"), sounds = false, opened = mapOf("a/A" to 5L)), state)
    }

    @Test
    fun eachFieldSurvivesUpdateNowAndANewRead() {
        val fake = FakePreferences()
        HubStore(fake.prefs).updateNow { full }
        assertEquals(full, HubStore(fake.prefs).state.value)
    }

    @Test
    fun updateNowWritesWithCommitAndUpdateWithApply() {
        val calls = mutableListOf<String>()
        val fake = FakePreferences()
        val prefs = java.lang.reflect.Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(android.content.SharedPreferences::class.java),
        ) { _, method, args ->
            if (method.name != "edit") return@newProxyInstance method.invoke(fake.prefs, *(args ?: emptyArray()))
            val editor = fake.prefs.edit()
            lateinit var wrapper: android.content.SharedPreferences.Editor
            wrapper = java.lang.reflect.Proxy.newProxyInstance(
                javaClass.classLoader,
                arrayOf(android.content.SharedPreferences.Editor::class.java),
            ) { _, m, a ->
                if (m.name == "apply" || m.name == "commit") calls += m.name
                val result = m.invoke(editor, *(a ?: emptyArray()))
                if (result === editor) wrapper else result
            } as android.content.SharedPreferences.Editor
            wrapper
        } as android.content.SharedPreferences
        val store = HubStore(prefs)
        store.updateNow { it.copy(profileState = "active=a") }
        store.update { it.copy(profileState = "active=b") }
        assertEquals(listOf("commit", "apply"), calls)
    }

    @Test
    fun updateNowDoesNotWriteWhenTheStateIsTheSame() {
        val fake = FakePreferences()
        val store = HubStore(fake.prefs)
        store.updateNow { it }
        assertEquals(emptyMap(), fake.values)
    }

    @Test
    fun removePackageKeepsTheProfile() {
        val state = full.copy(pinned = listOf("org.dolphinemu/.Main"))
        val after = state.removePackage("org.dolphinemu")
        assertEquals(emptyList(), after.pinned)
        assertEquals(full.profiles, after.profiles)
        assertEquals(full.profileState, after.profileState)
    }

    @Test
    fun aValueOfAnotherTypeCountsAsAbsent() {
        val fake = FakePreferences(mutableMapOf("profile:a" to 3, "profile_state" to true, "profile:b" to "performance=1"))
        val state = HubStore(fake.prefs).state.value
        assertEquals(mapOf("b" to "performance=1"), state.profiles)
        assertNull(state.profileState)
    }
}
