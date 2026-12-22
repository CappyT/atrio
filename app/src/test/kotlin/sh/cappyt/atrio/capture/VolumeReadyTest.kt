package sh.cappyt.atrio.capture

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class VolumeReadyTest {
    private var calls = 0

    private fun missingFor(times: Int): () -> Unit = {
        calls++
        if (calls <= times) throw IllegalArgumentException("Volume external_primary not found")
    }

    @Test
    fun theActionRunsAgainUntilTheStorageIsThere() = runTest {
        whenVolumeReady(action = missingFor(2))
        assertEquals(3, calls)
        assertEquals(4_000, currentTime)
    }

    @Test
    fun aStorageThatNeverComesEndsWithNoCrash() = runTest {
        whenVolumeReady(tries = 5, action = missingFor(100))
        assertEquals(5, calls)
    }
}
