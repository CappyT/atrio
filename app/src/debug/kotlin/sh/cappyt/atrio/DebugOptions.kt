package sh.cappyt.atrio

import android.content.Intent
import android.util.Log
import android.view.KeyEvent
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object DebugOptions {
    fun clock(intent: Intent): (() -> LocalDateTime)? {
        val time = intent.getStringExtra("atrio.time") ?: return null
        val fixed = LocalDateTime.of(LocalDate.now(), LocalTime.parse(time))
        return { fixed }
    }

    fun startPage(intent: Intent): Page? {
        val name = intent.getStringExtra("atrio.page") ?: return null
        return Page.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }

    fun logKey(event: KeyEvent) {
        if (event.action == KeyEvent.ACTION_DOWN) {
            Log.d("AtrioInput", "${KeyEvent.keyCodeToString(event.keyCode)} source=${event.source} repeat=${event.repeatCount}")
        }
    }
}
