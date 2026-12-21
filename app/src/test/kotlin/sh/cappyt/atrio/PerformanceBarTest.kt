package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import sh.cappyt.atrio.store.FakePreferences
import sh.cappyt.atrio.store.HubStore

class PerformanceBarTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Test
    fun theStateComesFromTheStore() {
        val file = FakePreferences(mutableMapOf("readings_over_apps" to true))
        val store = HubStore(file.prefs)
        assertEquals(true, store.performanceBar(scope).value)
        assertEquals(false, HubStore(FakePreferences().prefs).performanceBar(scope).value)
        scope.cancel()
    }

    @Test
    fun offToOnAndOnToOffReachTheFlowAndTheStore() {
        val file = FakePreferences()
        val store = HubStore(file.prefs)
        val bar = store.performanceBar(scope)
        assertEquals(false, bar.value)
        store.setPerformanceBar(true)
        assertEquals(true, bar.value)
        assertEquals(true, store.state.value.readingsOverApps)
        assertEquals(true, HubStore(file.prefs).state.value.readingsOverApps)
        store.setPerformanceBar(false)
        assertEquals(false, bar.value)
        assertEquals(false, store.state.value.readingsOverApps)
        scope.cancel()
    }

    @Test
    fun aWriteOfTheSettingsSwitchReachesTheTile() {
        val store = HubStore(FakePreferences().prefs)
        val bar = store.performanceBar(scope)
        store.update { it.copy(readingsOverApps = true) }
        assertEquals(true, bar.value)
        scope.cancel()
    }
}
