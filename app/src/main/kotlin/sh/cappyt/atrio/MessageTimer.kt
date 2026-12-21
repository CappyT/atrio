package sh.cappyt.atrio

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** One message at a time. A new message replaces the one on the screen. It shows for [duration], or for the time [say] gives. */
class MessageTimer(private val scope: CoroutineScope, private val duration: Duration = 4.seconds) {
    private val current = MutableStateFlow<String?>(null)
    private var job: Job? = null

    val text: StateFlow<String?> = current

    @Synchronized
    fun say(text: String, shownFor: Duration = duration) {
        job?.cancel()
        current.value = text
        job = scope.launch {
            delay(shownFor)
            current.value = null
        }
    }

    @Synchronized
    fun clear() {
        job?.cancel()
        current.value = null
    }
}
