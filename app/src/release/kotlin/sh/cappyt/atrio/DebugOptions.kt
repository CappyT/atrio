package sh.cappyt.atrio

import android.content.Intent
import android.view.KeyEvent
import java.time.LocalDateTime
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.store.HubState

@Suppress("UNUSED_PARAMETER")
object DebugOptions {
    fun clock(intent: Intent): (() -> LocalDateTime)? = null

    fun startPage(intent: Intent): Page? = null

    fun panelOpen(intent: Intent): Boolean = false

    fun setting(intent: Intent, state: HubState): HubState = state

    fun logKey(event: KeyEvent) {}

    fun logAction(action: Action, page: Page, outcome: Outcome) {}
}
