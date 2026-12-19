package sh.cappyt.atrio.store

import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OverlayFieldsTest {
    @Test
    fun aStoreOfPhase2LoadsWithTheDefaultsOfTheNewFields() {
        val file = FakePreferences(
            mutableMapOf("pinned" to "a/A", "sounds" to false, "setup_done" to true, "backdrop" to "wallpaper"),
        )
        val state = HubStore(file.prefs).state.value
        assertEquals(false, state.readingsOverApps)
        assertNull(state.homeProtection)
        assertEquals(false, state.overlaySetupDone)
        assertEquals(listOf("a/A"), state.pinned)
        assertEquals(true, state.setupDone)
    }

    @Test
    fun eachFieldSurvivesUpdateAndANewRead() {
        val file = FakePreferences()
        HubStore(file.prefs).update { it.copy(readingsOverApps = true, homeProtection = true, overlaySetupDone = true) }
        val state = HubStore(file.prefs).state.value
        assertEquals(true, state.readingsOverApps)
        assertEquals(true, state.homeProtection)
        assertEquals(true, state.overlaySetupDone)
    }

    @Test
    fun homeProtectionFalseAndNullSurviveAsTheyAre() {
        val file = FakePreferences()
        val store = HubStore(file.prefs)
        store.update { it.copy(homeProtection = false) }
        assertEquals(false, HubStore(file.prefs).state.value.homeProtection)
        store.update { it.copy(homeProtection = null) }
        assertNull(HubStore(file.prefs).state.value.homeProtection)
    }

    @Test
    fun twoThreadsKeepBothChanges() {
        repeat(200) {
            val file = FakePreferences()
            val store = HubStore(file.prefs)
            val start = CountDownLatch(1)
            val one = thread { start.await(); store.update { it.copy(readingsOverApps = true) } }
            val two = thread { start.await(); store.update { it.copy(homeProtection = true) } }
            start.countDown()
            one.join()
            two.join()
            val state = HubStore(file.prefs).state.value
            assertEquals(true, state.readingsOverApps)
            assertEquals(true, state.homeProtection)
        }
    }
}
