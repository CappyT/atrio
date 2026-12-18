package sh.cappyt.atrio.commands

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Ignore
import sh.cappyt.atrio.root.RootResult

@OptIn(ExperimentalCoroutinesApi::class)
class CommandTilesReviewTest {
    private val gate = CompletableDeferred<RootResult>()
    private val call: suspend (String, Duration) -> RootResult = { _, _ -> gate.await() }

    private fun TestScope.tiles() =
        CommandTiles(FakePrefs().prefs, CoroutineScope(UnconfinedTestDispatcher(testScheduler)), call)

    /**
     * The owner runs a tile, removes it on the Device Page while it runs, and adds a new tile. The new tile gets the
     * same id, because a new tile gets the highest id plus 1. It must not show the ring of the run, and the result and
     * the output of the old run must not become its last run.
     */
    @Ignore("review: A1")
    @Test
    fun aRunOfARemovedTileGivesNothingToANewTileWithTheSameId() = runTest {
        val tiles = tiles()
        val old = (tiles.add("Old", "terminal", "sleep 20; echo old") as SaveResult.Saved).id
        assertEquals(RunRequest.Started, tiles.run(old))
        tiles.remove(old)
        val fresh = (tiles.add("New", "terminal", "echo new") as SaveResult.Saved).id
        assertEquals(old, fresh, "the id is used again")

        assertNull(tiles.runningId.value?.takeIf { it == fresh }, "the new tile never ran, so it shows no ring")
        // The old command still holds the one run: a confirm on the new tile must say "Another command runs".
        assertEquals(RunRequest.OtherRuns, tiles.run(fresh))

        gate.complete(RootResult.Output(listOf("old"), 0))
        advanceUntilIdle()
        val tile = tiles.tiles.value.single()
        assertNull(tile.result, "the new tile has no result of the old command")
        assertEquals("", tile.output)
    }
}
