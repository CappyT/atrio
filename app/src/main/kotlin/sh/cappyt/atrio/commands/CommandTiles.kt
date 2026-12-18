package sh.cappyt.atrio.commands

import android.content.Context
import android.content.SharedPreferences
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

/**
 * The store and the runner of the Command Tiles. The process builds one object. [runScript] is the call of the
 * client of the Root Helper, and a run goes on in [scope] when the screen that started it is gone.
 *
 * One run is in flight at a time. A result goes to the store, and then to [events] with no replay: with no
 * collector, the result is in the store only.
 */
class CommandTiles(
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope,
    private val runScript: suspend (command: String, limit: Duration) -> RootResult,
) {
    private val lock = Any()
    private val stored = prefs.all
    private val current = MutableStateFlow(CommandCodec.decode(stored))
    private var next = CommandCodec.decodeNext(stored, current.value)
    private val running = MutableStateFlow<Int?>(null)
    private val results = MutableSharedFlow<RunEvent>(extraBufferCapacity = 8)

    val tiles: StateFlow<List<CommandTile>> = current

    /** The id of the tile that runs. */
    val runningId: StateFlow<Int?> = running
    val events: SharedFlow<RunEvent> = results

    fun add(name: String, glyph: String, command: String): SaveResult = synchronized(lock) {
        problemOf(name, glyph, command)?.let { return SaveResult.Refused(it) }
        val id = next++
        save(current.value + CommandTile(id, name.trim(), glyph, command))
        SaveResult.Saved(id)
    }

    /** Changes each part of the tile. The tile keeps its last result. A tile that is gone stays gone. */
    fun change(id: Int, name: String, glyph: String, command: String): SaveResult = synchronized(lock) {
        problemOf(name, glyph, command)?.let { return SaveResult.Refused(it) }
        val old = current.value.firstOrNull { it.id == id } ?: return SaveResult.Refused(TileProblem.UnknownTile)
        save(current.value.map { if (it === old) old.copy(name = name.trim(), glyph = glyph, command = command) else it })
        SaveResult.Saved(id)
    }

    fun remove(id: Int) = synchronized(lock) { save(current.value.filter { it.id != id }) }

    /** Starts the tile on a confirm of the owner. The command and the name of the tile are the ones of this call. */
    fun run(id: Int): RunRequest {
        val tile = synchronized(lock) {
            val tile = current.value.firstOrNull { it.id == id } ?: return RunRequest.Ignored
            val runs = running.value
            if (runs == id) return RunRequest.Ignored
            if (runs != null) return RunRequest.OtherRuns
            running.value = id
            tile
        }
        scope.launch {
            val result = try {
                runScript(tile.command, RUN_LIMIT)
            } catch (e: Exception) {
                RootResult.Failure(RootFailure.NotAvailable)
            }
            val kind = kindOf(result)
            synchronized(lock) {
                if (current.value.any { it.id == id }) {
                    save(current.value.map { if (it.id == id) it.copy(result = kind, output = outputOf(result)) else it })
                }
                running.value = null
            }
            results.tryEmit(RunEvent(tile.name, kind))
        }
        return RunRequest.Started
    }

    private fun save(tiles: List<CommandTile>) {
        val editor = prefs.edit().clear()
        for ((key, value) in CommandCodec.encode(tiles, next)) {
            if (value is Int) editor.putInt(key, value) else editor.putString(key, value as String)
        }
        editor.apply()
        current.value = tiles
    }

    companion object {
        val RUN_LIMIT = 30.seconds

        fun open(
            context: Context,
            scope: CoroutineScope,
            runScript: suspend (String, Duration) -> RootResult,
        ): CommandTiles = CommandTiles(
            context.applicationContext.getSharedPreferences("commands", Context.MODE_PRIVATE),
            scope,
            runScript,
        )

        internal fun kindOf(result: RootResult): RunResult = when (result) {
            is RootResult.Output -> if (result.exitCode == 0) RunResult.Done else RunResult.Failed(result.exitCode)
            is RootResult.Failure -> if (result.failure == RootFailure.Timeout) RunResult.Long else RunResult.Unstarted
        }

        internal fun outputOf(result: RootResult): String =
            (result as? RootResult.Output)?.lines?.joinToString("\n")?.takeLast(OUTPUT_LIMIT).orEmpty()
    }
}
