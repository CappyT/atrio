package sh.cappyt.atrio.overlay

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TopTaskTest {
    private val game = "sh.cappyt.atrio.test"
    private val line = "    topResumedActivity=ActivityRecord{17c6b44 u0 $game/sh.cappyt.atrio.standin.StandInGame t1105}"

    @Test
    fun theLineOfThePackageGivesItsTaskId() {
        assertEquals(1105, topTaskId(line, game))
    }

    @Test
    fun theIdFollowsAClassThatEndsWithABrace() {
        val older = "    topResumedActivity=ActivityRecord{17c6b44 u0 $game/sh.cappyt.atrio.standin.StandInGame} t1105}"
        assertEquals(1105, topTaskId(older, game))
    }

    @Test
    fun aLineOfAnotherPackageGivesNoId() {
        assertNull(topTaskId(line, "sh.cappyt.atrio"))
        assertNull(topTaskId(line, "sh.cappyt"))
    }

    @Test
    fun aBrokenPipeAfterTheLineChangesNothing() {
        val pipe = "Failed to write while dumping service activity: Broken pipe"
        assertEquals(1105, topTaskId("$line\u001e$pipe", game))
        assertEquals(1105, topTaskId("$line\n$pipe", game))
    }

    @Test
    fun aBrokenPipeWithNoLineGivesNoId() {
        assertNull(topTaskId("Failed to write while dumping service activity: Broken pipe", game))
    }

    @Test
    fun anEmptyOutputGivesNoId() {
        assertNull(topTaskId("", game))
    }

    @Test
    fun aLineWithNoTaskIdGivesNoId() {
        assertNull(topTaskId("    topResumedActivity=ActivityRecord{17c6b44 u0 $game/sh.cappyt.atrio.standin.StandInGame}", game))
    }

    @Test
    fun theTopActivityGivesItsPackageAndClass() {
        assertEquals(TopActivity(game, "sh.cappyt.atrio.standin.StandInGame"), topActivity(line))
    }

    @Test
    fun aShortClassNameTakesThePackage() {
        val hub = "    topResumedActivity=ActivityRecord{17c6b44 u0 sh.cappyt.atrio/.HomeActivity t7}"
        assertEquals(TopActivity("sh.cappyt.atrio", "sh.cappyt.atrio.HomeActivity"), topActivity(hub))
    }

    @Test
    fun theTopActivityIgnoresABrokenPipeAfterTheLine() {
        val pipe = "Failed to write while dumping service activity: Broken pipe"
        assertEquals(TopActivity(game, "sh.cappyt.atrio.standin.StandInGame"), topActivity("$line\u001e$pipe"))
    }

    @Test
    fun anOutputWithNoTopActivityGivesNull() {
        assertNull(topActivity(""))
        assertNull(topActivity("Failed to write while dumping service activity: Broken pipe"))
        assertNull(topActivity("    topResumedActivity=null"))
    }
}
