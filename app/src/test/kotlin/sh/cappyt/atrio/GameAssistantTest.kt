package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

class GameAssistantTest {
    private var enabled: Boolean? = true
    private var works = true
    private val commands = mutableListOf<String>()
    private val assistant = GameAssistant({ enabled }) { command, _ ->
        commands += command
        if (works) enabled = command.startsWith("pm enable")
        if (works) RootResult.Output(emptyList(), 0) else RootResult.Failure(RootFailure.Timeout)
    }

    @Test
    fun theSwitchRunsTheCommandAndReadsTheStateAgain() = runTest {
        assertTrue(assistant.set(false))
        assertEquals(false, assistant.state.value)
        assertTrue(assistant.set(true))
        assertEquals(true, assistant.state.value)
        assertEquals(listOf("pm disable-user --user 0 com.rp.gameassistant && killall com.rp.gameassistant", "pm enable com.rp.gameassistant"), commands)
    }

    @Test
    fun aFailedCommandKeepsTheStateOfTheSystem() = runTest {
        works = false
        assertFalse(assistant.set(false))
        assertEquals(true, assistant.state.value)
    }

    @Test
    fun aChangeFromOutsideCountsAfterARefresh() {
        enabled = null
        assistant.refresh()
        assertNull(assistant.state.value)
    }

    @Test
    fun theBuiltInSchemesGroupByPackageAndSkipWhatDoesNotParse() {
        val files = mapOf(
            "a.json" to """{"packageName":"com.a","titles":{"default":"First"},"keyConfigs":[]}""",
            "b.json" to """{"packageName":"com.a"}""",
            "c.json" to "{",
            "d.json" to """{"titles":{"default":"No package"}}""",
        )
        val schemes = builtInSchemes(files.keys.toList() + "gone.json", files::get)
        assertEquals(setOf("com.a"), schemes.keys)
        assertEquals(listOf("First", "b"), schemes.getValue("com.a").map { it.title })
    }
}
