package sh.cappyt.atrio.commands

import kotlin.test.Test
import kotlin.test.assertEquals

class CommandCodecTest {
    private val tiles = listOf(
        CommandTile(3, "Reboot", "power", "svc power reboot"),
        CommandTile(7, "Sync", "sync", "a\nb", RunResult.Failed(3), "out\nput"),
        CommandTile(9, "Slow", "rocket", "sleep 300", RunResult.Long, ""),
    )

    @Test
    fun theKeysFollowTheTable() {
        val stored = CommandCodec.encode(tiles, 12)
        assertEquals(12, stored["next"])
        assertEquals("3,7,9", stored["ids"])
        assertEquals("Reboot", stored["name.3"])
        assertEquals("power", stored["glyph.3"])
        assertEquals("svc power reboot", stored["command.3"])
        assertEquals(null, stored["result.3"])
        assertEquals(null, stored["output.3"])
        assertEquals("failed:3", stored["result.7"])
        assertEquals("out\nput", stored["output.7"])
        assertEquals("long", stored["result.9"])
    }

    @Test
    fun theCodecReadsWhatItWrites() {
        assertEquals(tiles, CommandCodec.decode(CommandCodec.encode(tiles, 10)))
        assertEquals(emptyList(), CommandCodec.decode(CommandCodec.encode(emptyList(), 1)))
    }

    @Test
    fun everyResultReadsBack() {
        for (result in listOf(RunResult.Done, RunResult.Failed(-1), RunResult.Failed(255), RunResult.Long, RunResult.Unstarted)) {
            val tile = CommandTile(1, "a", "terminal", "x", result, "o")
            assertEquals(listOf(tile), CommandCodec.decode(CommandCodec.encode(listOf(tile), 2)))
        }
    }

    @Test
    fun anEmptyFileHasNoTile() {
        assertEquals(emptyList(), CommandCodec.decode(emptyMap<String, Any?>()))
    }

    @Test
    fun aBrokenFileLosesOnlyTheBrokenTile() {
        val stored = mapOf(
            "ids" to "1,x,0,-2,2,3,4,2,5",
            "name.1" to "one", "command.1" to "c1",
            "name.2" to 5, "command.2" to "c2",
            "name.3" to "three",
            "name.4" to "  ", "command.4" to "c4",
            "name.5" to "five", "command.5" to "c5", "result.5" to "weird", "output.5" to 4,
        )
        assertEquals(
            listOf(CommandTile(1, "one", "terminal", "c1"), CommandTile(5, "five", "terminal", "c5")),
            CommandCodec.decode(stored),
        )
    }

    @Test
    fun aNewTileGetsTheHighestIdPlusOne() {
        assertEquals(1, CommandCodec.nextId(emptyList()))
        assertEquals(10, CommandCodec.nextId(tiles))
        assertEquals(4, CommandCodec.nextId(listOf(CommandTile(3, "a", "terminal", "x"))))
    }

    @Test
    fun theKeyNextOnlyGrows() {
        val stored = CommandCodec.encode(tiles, 12)
        assertEquals(12, CommandCodec.decodeNext(stored, tiles))
        assertEquals(12, CommandCodec.decodeNext(stored, emptyList()))
    }

    @Test
    fun aFileWithNoKeyNextStartsAtTheHighestIdPlusOne() {
        val legacy = CommandCodec.encode(tiles, 12).filterKeys { it != "next" }
        assertEquals(10, CommandCodec.decodeNext(legacy, CommandCodec.decode(legacy)))
        assertEquals(1, CommandCodec.decodeNext(emptyMap<String, Any?>(), emptyList()))
    }

    @Test
    fun aKeyNextBelowTheHighestIdIsRaisedAboveIt() {
        val stored = CommandCodec.encode(tiles, 2)
        assertEquals(10, CommandCodec.decodeNext(stored, tiles))
        assertEquals(10, CommandCodec.decodeNext(stored + ("next" to "x"), tiles))
    }
}
