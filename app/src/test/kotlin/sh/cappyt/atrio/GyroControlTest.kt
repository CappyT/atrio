package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.driver.GyroConfig

@OptIn(ExperimentalCoroutinesApi::class)
class GyroControlTest {
    private var driver: GyroConfig? = GyroConfig(sensitivity = 70, minX = 9)
    private val writes = mutableListOf<GyroConfig>()
    private var works = true
    private var failures = 0
    private var during: () -> Unit = {}

    private fun write(config: GyroConfig): Boolean {
        writes += config
        during()
        if (works) driver = config
        return works
    }

    @Test
    fun theRowsShowWhatTheDriverHoldsAndAChangeGoesToIt() = runTest {
        val control = GyroControl({ driver }, ::write, backgroundScope) { failures++ }
        assertEquals(null, control.state.value)
        control.refresh()
        runCurrent()
        val shown = checkNotNull(control.state.value)
        assertEquals(70, shown.sensitivity)
        control.set(shown.copy(on = true, deadZone = 90))
        runCurrent()
        assertEquals(GyroConfig(on = true, sensitivity = 70, deadZone = 35, minX = 9), driver)
        assertEquals(driver, control.state.value)
    }

    @Test
    fun aFailedWriteShowsTheDriverAgain() = runTest {
        val control = GyroControl({ driver }, ::write, backgroundScope) { failures++ }
        works = false
        control.set(GyroConfig(on = true))
        runCurrent()
        assertEquals(1, failures)
        assertEquals(driver, control.state.value)
    }

    @Test
    fun aFailedWriteDoesNotHideANewerValue() = runTest {
        val control = GyroControl({ driver }, ::write, backgroundScope) { failures++ }
        works = false
        during = {
            during = { works = true }
            control.set(GyroConfig(sensitivity = 30))
        }
        control.set(GyroConfig(sensitivity = 20))
        runCurrent()
        assertEquals(listOf(20, 30), writes.map { it.sensitivity })
        assertEquals(30, control.state.value?.sensitivity)
        assertEquals(30, driver?.sensitivity)
    }
}
