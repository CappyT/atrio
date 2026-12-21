package sh.cappyt.atrio.overlay

import java.util.concurrent.atomic.AtomicReference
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

    fun set(component: String?, taskId: Int?) = request.set(ReturnRequest(component, taskId))

    fun take(): ReturnRequest? = request.getAndSet(null)
}

/** What the Hub does when the Device Page that the Overlay opened closes. */
sealed interface ReturnStep {
    data object None : ReturnStep
    data class MoveTask(val taskId: Int) : ReturnStep
    data class Start(val component: String) : ReturnStep
}

/** The app that the Back key of one Device Page brings back: its task when known, else its launcher component. */
class ReturnTarget {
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
        clear()
        return step
    }
}
