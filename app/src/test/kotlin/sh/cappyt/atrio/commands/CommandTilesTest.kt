package sh.cappyt.atrio.commands

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

@OptIn(ExperimentalCoroutinesApi::class)
class CommandTilesTest {
    private class Calls {
        val sent = mutableListOf<Pair<String, Duration>>()
        var gate: CompletableDeferred<RootResult> = CompletableDeferred()
        val call: suspend (String, Duration) -> RootResult = { command, limit ->
            sent += command to limit
            gate.await()
        }
    }

    private val calls = Calls()
    private val file = FakePrefs()

    // advanceUntilIdle skips the tasks of backgroundScope, so the runs go in a scope of their own.
    private fun TestScope.runScope() = CoroutineScope(UnconfinedTestDispatcher(testScheduler))

    private fun TestScope.tiles(prefs: FakePrefs = file) = CommandTiles(prefs.prefs, runScope(), calls.call)

    private fun CommandTiles.addTile(name: String = "Tile", command: String = "true"): Int =
        (add(name, "terminal", command) as SaveResult.Saved).id

    @Test
    fun aSavedTileSurvivesANewObject() = runTest {
        val first = tiles()
        val id = first.addTile("Reboot", "svc power reboot")
        assertEquals(1, id)
        assertEquals(listOf(CommandTile(1, "Reboot", "terminal", "svc power reboot")), tiles().tiles.value)
    }

    @Test
    fun theIdOfANewTileIsNeverAnIdThatWasUsedAfterARemoval() = runTest {
        val tiles = tiles()
        tiles.addTile()
        val second = tiles.addTile()
        tiles.addTile()
        tiles.remove(second)
        assertEquals(listOf(1, 3), tiles.tiles.value.map { it.id })
        assertEquals(4, tiles.addTile())
        tiles.remove(4)
        tiles.remove(3)
        assertEquals(5, tiles.addTile())
    }

    @Test
    fun aBlankNameIsRefused() = runTest {
        val tiles = tiles()
        assertEquals(SaveResult.Refused(TileProblem.BlankName), tiles.add("", "terminal", "true"))
        assertEquals(SaveResult.Refused(TileProblem.BlankName), tiles.add(" \n", "terminal", "true"))
        assertEquals(emptyList(), tiles.tiles.value)
        assertEquals(emptyMap(), file.values)
    }

    @Test
    fun aBlankCommandIsRefused() = runTest {
        val tiles = tiles()
        assertEquals(SaveResult.Refused(TileProblem.BlankCommand), tiles.add("a", "terminal", ""))
        assertEquals(SaveResult.Refused(TileProblem.BlankCommand), tiles.add("a", "terminal", " \n\t"))
        assertEquals(emptyList(), tiles.tiles.value)
    }

    @Test
    fun aNameHasAtMost24Characters() = runTest {
        val tiles = tiles()
        assertEquals(SaveResult.Refused(TileProblem.NameTooLong), tiles.add("a".repeat(25), "terminal", "true"))
        assertEquals(SaveResult.Saved(1), tiles.add("a".repeat(24), "terminal", "true"))
    }

    @Test
    fun aChangeIsRefusedForTheSameReasons() = runTest {
        val tiles = tiles()
        val id = tiles.addTile("a", "true")
        assertEquals(SaveResult.Refused(TileProblem.BlankName), tiles.change(id, " ", "terminal", "true"))
        assertEquals(SaveResult.Refused(TileProblem.BlankCommand), tiles.change(id, "a", "terminal", ""))
        assertEquals(SaveResult.Refused(TileProblem.NameTooLong), tiles.change(id, "a".repeat(25), "terminal", "true"))
        assertEquals(SaveResult.Refused(TileProblem.UnknownGlyph), tiles.change(id, "a", "nope", "true"))
        assertEquals(SaveResult.Refused(TileProblem.UnknownTile), tiles.change(99, "a", "terminal", "true"))
        assertEquals(listOf(CommandTile(1, "a", "terminal", "true")), tiles.tiles.value)
    }

    @Test
    fun aCommandHasNoLengthLimitAndKeepsItsLines() = runTest {
        val tiles = tiles()
        val command = "echo a\n".repeat(400)
        assertEquals(SaveResult.Saved(1), tiles.add("long", "rocket", command))
        assertEquals(command, tiles().tiles.value.single().command)
    }

    @Test
    fun aChangeKeepsTheResultOfTheLastRun() = runTest {
        val tiles = tiles()
        val id = tiles.addTile()
        tiles.run(id)
        calls.gate.complete(RootResult.Output(listOf("x"), 0))
        advanceUntilIdle()
        tiles.change(id, "New", "shield", "false")
        assertEquals(CommandTile(id, "New", "shield", "false", RunResult.Done, "x"), tiles.tiles.value.single())
    }

    @Test
    fun aRunSendsTheCommandWithALimitOf30Seconds() = runTest {
        val tiles = tiles()
        val id = tiles.addTile(command = "echo hi")
        assertEquals(RunRequest.Started, tiles.run(id))
        advanceUntilIdle()
        assertEquals(listOf("echo hi" to 30.seconds), calls.sent)
        assertEquals(id, tiles.runningId.value)
    }

    @Test
    fun nothingRunsAtStart() = runTest {
        file.values += CommandCodec.encode(listOf(CommandTile(1, "a", "terminal", "true")), 2)
        val tiles = tiles()
        advanceUntilIdle()
        assertEquals(emptyList(), calls.sent)
        assertEquals(null, tiles.runningId.value)
    }

    @Test
    fun aConfirmOnTheTileThatRunsDoesNothing() = runTest {
        val tiles = tiles()
        val id = tiles.addTile()
        tiles.run(id)
        assertEquals(RunRequest.Ignored, tiles.run(id))
        advanceUntilIdle()
        assertEquals(1, calls.sent.size)
    }

    @Test
    fun aConfirmOnAnotherTileDuringARunIsRefused() = runTest {
        val tiles = tiles()
        val a = tiles.addTile("a")
        val b = tiles.addTile("b")
        tiles.run(a)
        assertEquals(RunRequest.OtherRuns, tiles.run(b))
        advanceUntilIdle()
        assertEquals(1, calls.sent.size)
        assertEquals(a, tiles.runningId.value)
        calls.gate.complete(RootResult.Output(emptyList(), 0))
        advanceUntilIdle()
        assertEquals(null, tiles.runningId.value)
        assertEquals(RunRequest.Started, tiles.run(b))
    }

    @Test
    fun aConfirmOnATileThatIsGoneDoesNothing() = runTest {
        assertEquals(RunRequest.Ignored, tiles().run(5))
    }

    private fun TestScope.resultOf(result: RootResult): Pair<CommandTile, RunEvent> {
        val gate = CompletableDeferred<RootResult>().also { calls.gate = it }
        val store = tiles()
        val id = store.addTile("Name")
        val events = mutableListOf<RunEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { store.events.toList(events) }
        store.run(id)
        gate.complete(result)
        advanceUntilIdle()
        assertEquals(null, store.runningId.value)
        assertEquals(store.tiles.value, tiles().tiles.value)
        return store.tiles.value.single() to events.single()
    }

    private fun TestScope.assertRow(result: RootResult, stored: RunResult, output: String) {
        val (tile, event) = resultOf(result)
        assertEquals(stored, tile.result)
        assertEquals(output, tile.output)
        assertEquals(RunEvent("Name", stored), event)
    }

    @Test
    fun exitCodeZeroIsDone() = runTest { assertRow(RootResult.Output(listOf("a", "b"), 0), RunResult.Done, "a\nb") }

    @Test
    fun anotherExitCodeIsFailed() = runTest { assertRow(RootResult.Output(listOf("bad"), 3), RunResult.Failed(3), "bad") }

    @Test
    fun theTimeoutIsLong() = runTest { assertRow(RootResult.Failure(RootFailure.Timeout), RunResult.Long, "") }

    @Test
    fun busyIsUnstarted() = runTest { assertRow(RootResult.Failure(RootFailure.Busy), RunResult.Unstarted, "") }

    @Test
    fun notAvailableIsUnstarted() = runTest { assertRow(RootResult.Failure(RootFailure.NotAvailable), RunResult.Unstarted, "") }

    @Test
    fun anOutputIsCutToItsLast4000Characters() = runTest {
        val lines = (1..1000).map { "line-%04d".format(it) }
        val whole = lines.joinToString("\n")
        assertTrue(whole.length > 4000)
        assertRow(RootResult.Output(lines, 0), RunResult.Done, whole.takeLast(4000))
        assertEquals(4000, whole.takeLast(4000).length)
    }

    @Test
    fun anOutputOf4000CharactersStaysWhole() = runTest {
        assertRow(RootResult.Output(listOf("a".repeat(4000)), 0), RunResult.Done, "a".repeat(4000))
    }

    @Test
    fun aRunThatThrowsIsUnstartedAndFreesTheSlot() = runTest {
        val tiles = CommandTiles(file.prefs, runScope()) { _, _ -> error("boom") }
        val id = tiles.addTile()
        tiles.run(id)
        advanceUntilIdle()
        assertEquals(RunResult.Unstarted, tiles.tiles.value.single().result)
        assertEquals(null, tiles.runningId.value)
    }

    @Test
    fun aRemovedTileThatRunsLeavesNoResult() = runTest {
        val tiles = tiles()
        val id = tiles.addTile()
        tiles.run(id)
        tiles.remove(id)
        calls.gate.complete(RootResult.Output(emptyList(), 0))
        advanceUntilIdle()
        assertEquals(emptyList(), tiles.tiles.value)
        assertEquals<Map<String, Any?>>(CommandCodec.encode(emptyList(), 2), file.values)
        assertEquals(null, tiles.runningId.value)
    }

    @Test
    fun aResultWithNoCollectorIsInTheStoreOnly() = runTest {
        val tiles = tiles()
        val id = tiles.addTile()
        tiles.run(id)
        calls.gate.complete(RootResult.Output(emptyList(), 0))
        advanceUntilIdle()
        assertEquals("done", file.values["result.$id"])
    }

    @Test
    fun aRemovedIdIsNeverGivenAgainEvenAfterTheProcessRestarts() = runTest {
        val first = tiles()
        first.addTile()
        val last = first.addTile()
        first.remove(last)
        assertEquals(last + 1, tiles().addTile())
    }

    @Test
    fun aTileThatExistedBeforeTheKeyNextGivesTheHighestIdPlusOneAsTheStart() = runTest {
        file.values += CommandCodec.encode(listOf(CommandTile(2, "a", "terminal", "true"), CommandTile(5, "b", "terminal", "true")), 1)
            .filterKeys { it != "next" }
        assertEquals(6, tiles().addTile())
    }
}
