package sh.cappyt.atrio

import androidx.compose.runtime.snapshots.Snapshot
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PageStackReviewTest {
    // HomeActivity builds a new PageStack in each onCreate, and the saveable state holder of Content restores the
    // states that the earlier instance saved, by entry id. A recreation in the same process (a configuration change)
    // then gives a page that opens later the state of a dead entry with the same id.
    // HomeActivityReviewDeviceTest shows the effect on the device.
    @Ignore("review finding 3")
    @Test
    fun aStackBuiltAfterARecreationGivesNoIdThatTheEarlierStackUsed() {
        val before = PageStack()
        before.push(Page.Library)
        val saved = before.ids.toSet()

        val after = PageStack()
        after.push(Page.Library)
        assertTrue(after.ids.none { it in saved }, "the new stack ${after.ids} reuses the saved ids $saved")
    }

    @Test
    fun resetAndPushNeverRepeatAnIdInOneStack() {
        val stack = PageStack()
        val seen = mutableSetOf(stack.topId)
        repeat(50) {
            if (it % 3 == 0) stack.reset() else stack.push(if (it % 2 == 0) Page.Library else Page.Settings)
            if (stack.topId !in seen) seen += stack.topId
        }
        assertTrue(stack.ids.distinct() == stack.ids)
        assertTrue(seen.size >= 30)
    }

    // Hub reads pages.top in a snapshotFlow on Dispatchers.Default, while the main thread runs reset(): clear(),
    // then add(). A snapshot taken between the two sees an empty stack, and top throws NoSuchElementException in the
    // scope of the Hub, which has no exception handler.
    @Ignore("review finding 7")
    @Test
    fun aSnapshotOnAnotherThreadNeverSeesAnEmptyStack() {
        val stack = PageStack()
        val stop = AtomicBoolean(false)
        val failures = AtomicInteger()
        val reader = thread {
            while (!stop.get()) {
                val snapshot = Snapshot.takeSnapshot()
                try {
                    if (snapshot.enter { runCatching { stack.top }.isFailure }) failures.incrementAndGet()
                } finally {
                    snapshot.dispose()
                }
            }
        }
        val deadline = System.nanoTime() + 3_000_000_000L
        while (System.nanoTime() < deadline && failures.get() == 0) stack.reset()
        stop.set(true)
        reader.join()
        assertEquals(0, failures.get(), "pages.top threw on another thread during reset()")
    }
}
