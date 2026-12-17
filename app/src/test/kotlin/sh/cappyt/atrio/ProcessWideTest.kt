package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals

class ProcessWideTest {
    @Test
    fun onlyTheFirstClaimPasses() {
        val once = Once()
        assertEquals(listOf(true, false, false), List(3) { once.claim() })
    }
}
