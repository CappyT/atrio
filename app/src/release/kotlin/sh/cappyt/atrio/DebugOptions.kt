package sh.cappyt.atrio

import android.content.Intent
import android.view.KeyEvent
import java.time.LocalDateTime

@Suppress("UNUSED_PARAMETER")
object DebugOptions {
    fun clock(intent: Intent): (() -> LocalDateTime)? = null

    fun startPage(intent: Intent): Page? = null

    fun logKey(event: KeyEvent) {}
}
