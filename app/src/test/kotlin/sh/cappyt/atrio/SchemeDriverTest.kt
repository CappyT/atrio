package sh.cappyt.atrio

import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import sh.cappyt.atrio.driver.MouseSettings
import sh.cappyt.atrio.profiles.ProfileFront
import sh.cappyt.atrio.schemes.SchemeElement
import sh.cappyt.atrio.schemes.SchemeJson
import sh.cappyt.atrio.schemes.TouchScheme
import sh.cappyt.atrio.store.FakePreferences
import sh.cappyt.atrio.store.HubStore

@OptIn(ExperimentalCoroutinesApi::class)
class SchemeDriverTest {
    private val game = "com.example.game"
    private val other = "com.example.other"
    private val scheme = TouchScheme(listOf(SchemeElement.tap("A")))
    private val text = SchemeJson.text(scheme)

    private class FakeConnection(private val log: MutableList<String>) : SchemeConnection {
        var failing = 0

        override fun clearInputs(): Boolean {
            log += "clear"
            return true
        }

        override fun send(target: SchemeTarget): Boolean {
            if (failing > 0) {
                failing--
                log += "fail"
                return false
            }
            log += target.header?.id ?: target.packageName?.let { "$it:${target.scheme.elements.size}" } ?: "empty"
            return true
        }
    }

    private class FakeClient(private val connects: Boolean) : SchemeClient {
        val log = mutableListOf<String>()
        override val connection = MutableStateFlow<SchemeConnection?>(null)
        var current = FakeConnection(log)

        override fun open() {
            log += "open"
            if (connects) connection.value = current
        }

        override fun close() {
            log += "close"
            connection.value = null
        }

        fun restart() {
            connection.value = null
            current = FakeConnection(log)
        }
    }

    private class Rig(scope: CoroutineScope, connects: Boolean, assistant: Boolean?) {
        val client = FakeClient(connects)
        val store = HubStore(FakePreferences().prefs)
        val assistant = MutableStateFlow(assistant)
        val front = MutableStateFlow<ProfileFront?>(null)
        val overlay = MutableStateFlow(false)
        val unlocked = MutableStateFlow(true)
        val mouse = MutableStateFlow(false)
        val own = MutableStateFlow<MouseSettings?>(null)
        val said = mutableListOf<String>()
        val driver = SchemeDriver(store, client, this.assistant, scope, { mouse.value }) { "failed" }

        fun attach() = driver.attach(front, overlay, unlocked, mouse, own) { said += it }

        fun sends(): List<String> = client.log.filter { it != "clear" }.also { client.log.clear() }
    }

    private fun TestScope.settle() {
        advanceTimeBy(5_000)
        runCurrent()
    }

    private fun TestScope.rig(connects: Boolean = true, assistant: Boolean? = false, attach: Boolean = true) =
        Rig(backgroundScope, connects, assistant).also { rig ->
            rig.store.updateNow { it.copy(schemes = mapOf(game to text)) }
            if (attach) rig.attach()
            settle()
        }

    private fun input(
        front: ProfileFront? = ProfileFront.App(game),
        overlay: Boolean = false,
        unlocked: Boolean = true,
        mouse: Boolean = false,
        schemes: Map<String, String> = mapOf(game to text),
    ) = SchemeInput(front, overlay, unlocked, mouse, schemes)

    @Test
    fun theTableOfTheDesignGivesTheScheme() {
        assertEquals(SchemeTarget(game, scheme), schemeFor(input()))
        assertNull(schemeFor(input(mouse = true, overlay = true)))
        assertEquals(SchemeTarget.Empty, schemeFor(input(overlay = true)))
        assertEquals(SchemeTarget.Empty, schemeFor(input(unlocked = false)))
        assertEquals(SchemeTarget.Empty, schemeFor(input(front = null)))
        assertEquals(SchemeTarget.Empty, schemeFor(input(front = ProfileFront.Hub)))
        assertEquals(SchemeTarget.Empty, schemeFor(input(front = ProfileFront.App(other))))
        assertEquals(SchemeTarget.Empty, schemeFor(input(schemes = mapOf(game to SchemeJson.text(scheme.copy(on = false))))))
        assertEquals(SchemeTarget.Empty, schemeFor(input(schemes = mapOf(game to "{"))))
    }

    @Test
    fun theMouseModeComesBeforeTheSchemeOfTheAppAndNotInTheHub() {
        val on = input().copy(mouse = MouseSettings())
        assertEquals("atrio:mouse", schemeFor(on)?.header?.id)
        val empty = listOf(
            on.copy(overlayPresent = true), on.copy(unlocked = false), on.copy(front = ProfileFront.Hub), on.copy(front = null),
            on.copy(front = ProfileFront.App("com.rp.factorytest")),
        )
        for (state in empty) assertEquals(SchemeTarget.Empty, schemeFor(state))
        assertNull(schemeFor(on.copy(mouseMode = true)))
    }

    @Test
    fun theMouseModeFollowsItsSwitchAndItsSpeed() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        settle()
        rig.sends()
        for (settings in listOf(MouseSettings(), MouseSettings(pointer = 80), null)) {
            rig.own.value = settings
            settle()
        }
        assertEquals(listOf("atrio:mouse", "atrio:mouse", "$game:1"), rig.sends())
    }

    @Test
    fun aStopSendsTheEmptySchemeAgainWhenACallFails() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        rig.own.value = MouseSettings()
        settle()
        rig.sends()
        rig.client.current.failing = 2
        rig.driver.detach()
        settle()
        assertEquals(listOf("fail", "fail", "empty", "close"), rig.sends())
    }

    /** The mouse scheme arrived, then a change of its speed failed: it still is in the Controller Driver. */
    @Test
    fun aMouseSchemeAfterAFailedChangeDoesNotStayEither() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        rig.own.value = MouseSettings()
        settle()
        rig.client.current.failing = 4
        rig.own.value = MouseSettings(pointer = 80)
        settle()
        rig.sends()
        rig.assistant.value = true
        settle()
        assertEquals(listOf("empty", "close"), rig.sends())
    }

    @Test
    fun theMouseSchemeDoesNotStayWhenGameAssistantComesOn() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        rig.own.value = MouseSettings()
        settle()
        rig.sends()
        rig.assistant.value = true
        settle()
        assertEquals(listOf("empty", "close"), rig.sends())
    }

    @Test
    fun theSchemeFollowsTheAppInFrontAndAnEqualStateSendsNothing() = runTest {
        val rig = rig()
        assertEquals(listOf("open", "empty"), rig.sends())
        rig.front.value = ProfileFront.App(game)
        settle()
        assertEquals(listOf("clear", "$game:1"), rig.client.log.toList())
        rig.client.log.clear()
        rig.front.value = ProfileFront.Hub
        settle()
        assertEquals(listOf("empty"), rig.sends())
        rig.front.value = ProfileFront.App(other)
        settle()
        assertEquals(emptyList(), rig.sends())
    }

    @Test
    fun theOverlayAndTheLockScreenKeepTheGamepad() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        settle()
        rig.sends()
        rig.overlay.value = true
        settle()
        rig.overlay.value = false
        settle()
        assertEquals(listOf("empty", "$game:1"), rig.sends())
        rig.unlocked.value = false
        settle()
        rig.unlocked.value = true
        settle()
        assertEquals(listOf("empty", "$game:1"), rig.sends())
    }

    @Test
    fun aSavedSchemeAppliesAtOnce() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(other)
        settle()
        rig.sends()
        rig.store.updateNow { it.copy(schemes = it.schemes + (other to text)) }
        settle()
        assertEquals(listOf("$other:1"), rig.sends())
    }

    @Test
    fun aNewBinderGetsTheSchemeAgain() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        settle()
        rig.sends()
        rig.client.restart()
        settle()
        assertEquals(emptyList(), rig.sends())
        rig.client.connection.value = rig.client.current
        settle()
        assertEquals(listOf("$game:1"), rig.sends())
    }

    @Test
    fun aFailedSendIsTriedAgainWithTheNewestState() = runTest {
        val rig = rig()
        rig.sends()
        rig.client.current.failing = 2
        rig.front.value = ProfileFront.App(game)
        advanceTimeBy(600)
        runCurrent()
        rig.front.value = ProfileFront.Hub
        settle()
        assertEquals(listOf("fail", "fail", "empty"), rig.sends())
        assertEquals(emptyList(), rig.said)
    }

    @Test
    fun threeRetriesThenAMessageAndTheNextChangeTriesAgain() = runTest {
        val rig = rig()
        rig.sends()
        rig.client.current.failing = 4
        rig.front.value = ProfileFront.App(game)
        settle()
        assertEquals(List(4) { "fail" }, rig.sends())
        assertEquals(listOf("failed"), rig.said)
        rig.overlay.value = true
        settle()
        assertEquals(listOf("empty"), rig.sends())
    }

    @Test
    fun theMouseModeOwnsTheDriverAndItsEndSendsTheSchemeAgain() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        settle()
        rig.sends()
        rig.mouse.value = true
        settle()
        rig.front.value = ProfileFront.Hub
        settle()
        rig.front.value = ProfileFront.App(game)
        settle()
        assertEquals(emptyList(), rig.sends())
        rig.mouse.value = false
        advanceTimeBy(400)
        runCurrent()
        assertEquals(emptyList(), rig.sends())
        settle()
        assertEquals(listOf("$game:1"), rig.sends())
    }

    @Test
    fun aStopInTheMouseModeLeavesTheSchemeOfTheVendor() = runTest {
        val rig = rig()
        rig.mouse.value = true
        settle()
        rig.sends()
        rig.driver.detach()
        settle()
        assertEquals(listOf("close"), rig.sends())
    }

    @Test
    fun nothingIsSentWhileGameAssistantIsOn() = runTest {
        val rig = rig(assistant = true)
        rig.front.value = ProfileFront.App(game)
        settle()
        assertEquals(emptyList(), rig.sends())
        rig.assistant.value = false
        settle()
        assertEquals(listOf("open", "$game:1"), rig.sends())
        rig.assistant.value = true
        settle()
        assertEquals(listOf("close"), rig.sends())
    }

    @Test
    fun theHandOverSendsTheEmptySchemeBeforeItReturns() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        settle()
        rig.sends()
        var returned = false
        backgroundScope.launch {
            rig.driver.handOver()
            returned = true
        }
        runCurrent()
        assertTrue(returned)
        assertEquals(listOf("empty", "close"), rig.sends())
        rig.front.value = ProfileFront.Hub
        settle()
        assertEquals(emptyList(), rig.sends())
        rig.driver.takeBack()
        settle()
        assertEquals(listOf("open", "empty"), rig.sends())
    }

    @Test
    fun aHandOverWithNoDriverEndsAfterTheLimit() = runTest {
        val rig = rig(connects = false)
        var returned = false
        backgroundScope.launch {
            rig.driver.handOver()
            returned = true
        }
        advanceTimeBy(1_900)
        assertFalse(returned)
        settle()
        assertTrue(returned)
        assertEquals(listOf("open", "close"), rig.sends())
    }

    @Test
    fun theStartOfTheHubSendsNothingOverTheMouseMode() = runTest {
        val rig = rig(attach = false)
        rig.mouse.value = true
        rig.driver.releaseAtStart()
        settle()
        assertEquals(listOf("open", "close"), rig.sends())
    }

    // Real threads: a binder call that hangs blocks its thread, and virtual time cannot show that.
    @Test
    fun aDriverThatHangsDoesNotHoldTheHandOver() = runBlocking {
        val free = CountDownLatch(1)
        val stuck = object : SchemeConnection {
            override fun clearInputs(): Boolean {
                free.await()
                return true
            }

            override fun send(target: SchemeTarget) = true
        }
        val client = object : SchemeClient {
            override val connection = MutableStateFlow<SchemeConnection?>(stuck)
            override fun open() = Unit
            override fun close() = Unit
        }
        val scope = CoroutineScope(Dispatchers.Default)
        try {
            val driver = SchemeDriver(
                HubStore(FakePreferences().prefs), client, MutableStateFlow(false), scope, { false }, handOverLimit = 50.milliseconds,
            ) { "failed" }
            driver.releaseAtStart()
            assertNotNull(withTimeoutOrNull(5.seconds) { driver.handOver() })
        } finally {
            free.countDown()
            scope.cancel()
        }
    }

    @Test
    fun theStopLeavesTheEmptySchemeAndANewAttachStartsAgain() = runTest {
        val rig = rig()
        rig.front.value = ProfileFront.App(game)
        settle()
        rig.sends()
        rig.driver.detach()
        settle()
        assertEquals(listOf("empty", "close"), rig.sends())
        rig.attach()
        settle()
        assertEquals(listOf("open", "$game:1"), rig.sends())
    }

    @Test
    fun theStartOfTheHubClearsASchemeThatADeadServiceLeft() = runTest {
        val rig = rig(attach = false)
        rig.driver.releaseAtStart()
        settle()
        assertEquals(listOf("open", "empty", "close"), rig.sends())

        rig.attach()
        settle()
        rig.sends()
        rig.driver.releaseAtStart()
        settle()
        assertEquals(emptyList(), rig.sends())

        val on = rig(assistant = true, attach = false)
        on.driver.releaseAtStart()
        settle()
        assertEquals(emptyList(), on.sends())
    }
}
