package sh.cappyt.atrio

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.overlay.Front
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

class CloseAppTest {
    private val calls = mutableListOf<String>()

    private suspend fun close(app: Front.App, result: RootResult) = closeApp(
        app = app,
        runRoot = { command, limit ->
            calls += "root $command ${limit.inWholeSeconds}"
            result
        },
        goHome = { calls += "home" },
        notClosed = { calls += "not closed $it" },
    )

    private val game = Front.App("a.b", "Game")

    @Test
    fun anEmptyOutputMeansTheAppClosedAndTheHomeScreenComes() = runTest {
        close(game, RootResult.Output(emptyList(), 1))
        assertEquals(listOf("root am force-stop a.b; sleep 0.3; pidof a.b 5", "home"), calls)
    }

    @Test
    fun aPidInTheOutputGivesTheMessageAfterTheHomeScreen() = runTest {
        close(game, RootResult.Output(listOf("4321"), 0))
        assertEquals(listOf("root am force-stop a.b; sleep 0.3; pidof a.b 5", "home", "not closed Game"), calls)
    }

    @Test
    fun aFailedRootCallGivesTheMessage() = runTest {
        close(game, RootResult.Failure(RootFailure.Timeout))
        assertEquals(listOf("root am force-stop a.b; sleep 0.3; pidof a.b 5", "home", "not closed Game"), calls)
    }

    @Test
    fun aPackageThatIsNotANameSendsNothing() = runTest {
        close(Front.App("a;b.c", "Odd"), RootResult.Output(emptyList(), 1))
        assertEquals(listOf("home", "not closed Odd"), calls)
    }
}
