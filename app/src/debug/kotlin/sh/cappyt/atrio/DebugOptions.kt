package sh.cappyt.atrio

import android.content.Intent
import android.util.Log
import android.view.KeyEvent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.store.HubState

object DebugOptions {
    private const val TAG = "AtrioInput"

    fun clock(intent: Intent): (() -> LocalDateTime)? {
        val time = intent.getStringExtra("atrio.time") ?: return null
        val fixed = LocalDateTime.of(LocalDate.now(), LocalTime.parse(time))
        return { fixed }
    }

    fun startPage(intent: Intent): Page? {
        val name = intent.getStringExtra("atrio.page") ?: return null
        return Page.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    /** [state] after the setting `key=value` of the extra `atrio.set`. An unknown key or value leaves it as it is. */
    fun setting(intent: Intent, state: HubState): HubState {
        val entry = intent.getStringExtra("atrio.set") ?: return state
        val next = state.withSetting(entry)
        if (next == null) Log.w(TAG, "atrio.set: cannot use '$entry'") else Log.d(TAG, "atrio.set: $entry")
        return next ?: state
    }

    fun logKey(event: KeyEvent) {
        if (event.action == KeyEvent.ACTION_DOWN) {
            Log.d(TAG, "${KeyEvent.keyCodeToString(event.keyCode)} source=${event.source} repeat=${event.repeatCount}")
        }
    }

    fun logAction(action: Action, page: Page, outcome: Outcome) {
        Log.d(TAG, "action=$action page=$page outcome=$outcome")
    }
}
