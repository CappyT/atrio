package sh.cappyt.atrio.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.root.RootResult

/** Adversarial checks of `HomeHandover.atStart` as the Hub wires it (review of task 4.3). */
class ReviewHomeHandoverTest {
    /**
     * The owner turned the service on in the system settings, which list it as
     * `sh.cappyt.atrio/sh.cappyt.atrio.OverlayService`. The service runs, and `homeProtection` is true. Each start of
     * the Hub process should leave the vendor key at 0.
     */
    @Test
    fun atStartSeesAServiceListedInTheFullForm() = runTest {
        val commands = mutableListOf<String>()
        val handover = HomeHandover(
            readKey = { 0 },
            runRoot = { command, _ ->
                commands += command
                RootResult.Output(emptyList(), 0)
            },
            homeProtection = { true },
            setHomeProtection = {},
            enabledServices = { "io.unom.punktfunk/.KeyCaptureService:sh.cappyt.atrio/sh.cappyt.atrio.OverlayService" },
        )
        handover.atStart()
        assertEquals(emptyList(), commands, "atStart gave the protection back to the vendor while the service is on")
    }
}
