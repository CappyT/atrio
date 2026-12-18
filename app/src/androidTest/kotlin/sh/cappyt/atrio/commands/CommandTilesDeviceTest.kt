package sh.cappyt.atrio.commands

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import sh.cappyt.atrio.root.RootFolders
import sh.cappyt.atrio.root.RootResult
import sh.cappyt.atrio.root.RootShell

/**
 * Runs a Command Tile through the Root Helper. It runs only with the instrumentation argument `deviceWrite`: it
 * writes a marker. It uses a preferences file of its own, never the file `commands`.
 */
class CommandTilesDeviceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var shell: RootShell

    @Before
    fun setUp() {
        assumeTrue(InstrumentationRegistry.getArguments().containsKey("deviceWrite"))
        context.deleteSharedPreferences(FILE)
        shell = RootShell(folder = RootFolders.Commands)
    }

    @After
    fun tearDown() {
        scope.cancel()
        context.deleteSharedPreferences(FILE)
        if (::shell.isInitialized) runBlocking { shell.run("rm -f $MARKER", 10.seconds) }
    }

    @Test
    fun aTileThatWritesAMarkerIsDone() = runBlocking {
        val tiles = CommandTiles(context.getSharedPreferences(FILE, Context.MODE_PRIVATE), scope, shell::runScript)
        val id = (tiles.add("Marker", "terminal", "echo marked > $MARKER") as SaveResult.Saved).id
        try {
            val event = scope.async(start = CoroutineStart.UNDISPATCHED) { tiles.events.first() }
            assertEquals(RunRequest.Started, tiles.run(id))
            assertEquals(RunEvent("Marker", RunResult.Done), withTimeout(40_000) { event.await() })
            assertEquals(RunResult.Done, tiles.tiles.value.single().result)
            assertEquals(RootResult.Output(emptyList(), 0), shell.run("test -e $MARKER", 10.seconds))
        } finally {
            tiles.remove(id)
        }
        assertEquals(emptyList<CommandTile>(), CommandTiles(context.getSharedPreferences(FILE, Context.MODE_PRIVATE), scope, shell::runScript).tiles.value)
    }

    private companion object {
        const val FILE = "command-tiles-test"
        const val MARKER = "/data/local/tmp/atrio-1-4"
    }
}
