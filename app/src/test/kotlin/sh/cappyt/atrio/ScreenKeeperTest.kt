package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.device.VendorSource

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenKeeperTest {
    private val stored = MutableStateFlow<String?>("1 boot-a")
    private val screen = MutableStateFlow(true)
    private var held = false
    private var clears = 0
    private var writes = true
    private val vendor = object : VendorSource {
        override fun read(key: String): String? = stored.value
        override fun observe(key: String): Flow<String?> = stored
    }
    private val keeper = ScreenKeeper(vendor, { held = it }, { clears++; if (writes) stored.value = "0" }, { "boot-a" })

    private fun TestScope.start() = backgroundScope.launch { keeper.run(screen) }.also { runCurrent() }

    @Test
    fun theLockFollowsTheKeyOfThisStart() = runTest {
        start()
        assertEquals(true, held)
        for (text in listOf("0", "1 boot-old", null)) {
            stored.value = "1 boot-a"
            runCurrent()
            stored.value = text
            runCurrent()
            assertEquals(false, held, "for $text")
        }
    }

    @Test
    fun aScreenOffEndsItAndANewRequestStartsAgain() = runTest {
        start()
        screen.value = false
        runCurrent()
        assertEquals("0", stored.value)
        screen.value = true
        runCurrent()
        assertEquals(false, held)
        stored.value = "1 boot-a"
        runCurrent()
        assertEquals(true, held)
    }

    @Test
    fun aKeyThatDoesNotChangeDoesNotBringTheLockBack() = runTest {
        writes = false
        start()
        screen.value = false
        runCurrent()
        screen.value = true
        runCurrent()
        assertEquals(false, held)
        assertEquals(2, clears)
    }

    @Test
    fun theStopReleasesTheLock() = runTest {
        val job = start()
        job.cancel()
        runCurrent()
        assertEquals(false, held)
    }
}
