package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.root.RootResult

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceFunctionsReviewTest {
    private class Settings(val values: MutableMap<String, String>) : VendorSource {
        override fun read(key: String): String? = values[key]

        override fun observe(key: String): Flow<String?> = flowOf(values[key])
    }

    /**
     * The test of the same name in `DeviceFunctionsTest` fails on the output of the command (2 for an asked 1), so it
     * does not show that the read is checked. Here the output is right and only the read differs.
     */
    @Test
    fun aPerformanceWriteWithTheRightOutputAndAnotherReadIsAFailure() = runTest {
        val settings = Settings(mutableMapOf("performance_mode" to "0"))
        val functions = DeviceFunctions(
            { _, _ -> RootResult.Output(listOf("1"), 0) },
            settings,
            { 120.00001f },
            backgroundScope,
        )
        val failures = mutableListOf<String>()
        backgroundScope.launch { functions.failedWrites.collect { failures += it } }
        runCurrent()
        functions.performanceMode.set(1)
        runCurrent()
        assertEquals(listOf("performance_mode"), failures)
        assertEquals(0, functions.performanceMode.state.value)
    }
}
