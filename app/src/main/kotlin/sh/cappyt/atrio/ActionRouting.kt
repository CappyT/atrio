package sh.cappyt.atrio

import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.input.RepeatLimit

enum class Fallback { Nothing, Pop, Reset, OpenSettings, OpenLibrary }

/** The default of [action] when the page in front [page] does not handle it. */
fun fallbackFor(action: Action, page: Page): Fallback = when (action) {
    Action.Back -> if (page == Page.Home) Fallback.Nothing else Fallback.Pop
    Action.Home -> Fallback.Reset
    Action.Settings -> if (page == Page.Settings) Fallback.Nothing else Fallback.OpenSettings
    Action.Library -> if (page == Page.Home) Fallback.OpenLibrary else Fallback.Nothing
    else -> Fallback.Nothing
}

enum class FeedbackCall { FocusMove, Confirm, Back, PageOpen }

/** The one feedback call of [outcome], or null when it has none. */
fun feedbackFor(outcome: Outcome): FeedbackCall? = when (outcome) {
    Outcome.NotHandled, Outcome.Silent -> null
    Outcome.Moved -> FeedbackCall.FocusMove
    Outcome.Confirmed -> FeedbackCall.Confirm
    Outcome.Closed -> FeedbackCall.Back
    Outcome.Opened -> FeedbackCall.PageOpen
}

val Action.isMove: Boolean
    get() = this == Action.MoveUp || this == Action.MoveDown || this == Action.MoveLeft || this == Action.MoveRight

/**
 * Runs an action on the page in front. The handler of that page answers first. When it does not handle the
 * action, the default of [fallbackFor] runs. [report] gets the outcome, and [log] each action with its outcome.
 */
class ActionRouter(
    private val pages: PageStack,
    private val report: (Outcome) -> Unit,
    private val log: (Action, Page, Outcome) -> Unit = { _, _, _ -> },
) {
    private val handlers = HashMap<Int, (Action) -> Outcome>()

    /** Registers the handler of the stack entry [entryId]. The result removes it, unless another handler replaced it. */
    fun register(entryId: Int, handler: (Action) -> Outcome): () -> Unit {
        handlers[entryId] = handler
        return { if (handlers[entryId] === handler) handlers.remove(entryId) }
    }

    fun act(action: Action): Outcome {
        val page = pages.top
        val answer = handlers[pages.topId]?.invoke(action) ?: Outcome.NotHandled
        val outcome = if (answer == Outcome.NotHandled) apply(fallbackFor(action, page)) else answer
        log(action, page, outcome)
        report(outcome)
        return outcome
    }

    private fun apply(fallback: Fallback): Outcome = when (fallback) {
        Fallback.Nothing -> Outcome.NotHandled
        Fallback.Pop -> if (pages.pop()) Outcome.Closed else Outcome.NotHandled
        Fallback.Reset -> {
            pages.reset()
            Outcome.Silent
        }
        Fallback.OpenSettings -> open(Page.Settings)
        Fallback.OpenLibrary -> open(Page.Library)
    }

    private fun open(page: Page): Outcome {
        pages.push(page)
        return Outcome.Opened
    }
}

/** The key-press rule: a first press runs its action, and a repeat runs only for a move, through the repeat limit. */
class KeyPresses(private val limit: RepeatLimit = RepeatLimit()) {
    fun shouldRun(action: Action, repeatCount: Int, nowMs: Long): Boolean = when {
        repeatCount == 0 -> {
            if (action.isMove) {
                limit.reset()
                limit.allow(nowMs)
            }
            true
        }
        action.isMove -> limit.allow(nowMs)
        else -> false
    }
}

/** The readings run while the activity is resumed and the page in front shows them. */
fun readingsActive(resumed: Boolean, page: Page): Boolean = resumed && (page == Page.Home || page == Page.Library)
