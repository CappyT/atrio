package sh.cappyt.atrio.overlay

import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import sh.cappyt.atrio.input.Action

const val ACTION_DEVICE_PAGE = "sh.cappyt.atrio.DEVICE_PAGE"

/** The app that the next Device Page of the Overlay returns to. */
data class ReturnRequest(val component: String?, val taskId: Int?)

/**
 * The service sets the target before it starts the Hub, and the Hub takes it once. The intent carries no target: an
 * intent of another app then opens the Device Page with none.
 */
class PendingReturn {
    private val request = AtomicReference<ReturnRequest?>(null)
    private val liveFlag = MutableStateFlow(false)

    /**
     * True from [set] until an app is in front again or the Hub drops the target. A profile of the app stays active
     * while it is true.
     */
    val live: StateFlow<Boolean> = liveFlag

    fun set(component: String?, taskId: Int?) {
        request.set(ReturnRequest(component, taskId))
        liveFlag.value = true
    }

    fun take(): ReturnRequest? = request.getAndSet(null)

    fun endLive() {
        liveFlag.value = false
    }

    /** A new `HomeActivity` with no pending target ends the live return. */
    fun activityCreated() {
        if (request.get() == null) liveFlag.value = false
    }
}

/** What the Hub does when the Device Page that the Overlay opened closes. */
sealed interface ReturnStep {
    data object None : ReturnStep
    data class MoveTask(val taskId: Int) : ReturnStep
    data class Start(val component: String) : ReturnStep
}

/**
 * The app that the Back key of one Device Page brings back: its task when known, else its launcher component.
 * [ended] runs when the return stops being live: the target is cleared, or its page closed with no step.
 */
class ReturnTarget(private val ended: () -> Unit = {}) {
    private var pageId: Int? = null
    private var component: String? = null
    private var taskId: Int? = null

    /** [pageId] is the Device Page that the Overlay opened. With neither [component] nor [taskId] there is no target. */
    fun set(pageId: Int, component: String?, taskId: Int?) {
        if (component == null && taskId == null) return clear()
        this.pageId = pageId
        this.component = component
        this.taskId = taskId
    }

    /** A `HOME` intent clears the target. */
    fun clear() {
        drop()
        ended()
    }

    private fun drop() {
        pageId = null
        component = null
        taskId = null
    }

    /**
     * The step after [action] ran. [openIds] are the ids of the pages in the stack. The target lives while its page does:
     * a page that closed with `Back` gives the step, a page that closed in another way drops the target.
     */
    fun after(action: Action, openIds: List<Int>): ReturnStep {
        val id = pageId ?: return ReturnStep.None
        if (id in openIds) return ReturnStep.None
        val step = if (action != Action.Back) ReturnStep.None else {
            taskId?.let(ReturnStep::MoveTask) ?: component?.let(ReturnStep::Start) ?: ReturnStep.None
        }
        drop()
        if (step == ReturnStep.None) ended()
        return step
    }
}

/**
 * Ends the live return when no App front comes within [limit] after the Hub brought the app back: the app can end while
 * the Device Page is open, and the profile must not stay over the Hub.
 */
class LiveReturnGuard(
    private val scope: CoroutineScope,
    private val live: StateFlow<Boolean>,
    private val endLive: () -> Unit,
    private val limit: Duration = 3.seconds,
) {
    private var job: Job? = null

    /** Call it after the Hub moved the task of the app or started it. */
    fun start() {
        job?.cancel()
        job = scope.launch {
            if (withTimeoutOrNull(limit) { live.first { !it } } == null) endLive()
        }
    }
}
