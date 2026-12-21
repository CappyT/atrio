package sh.cappyt.atrio

import sh.cappyt.atrio.feedback.Feedback
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.input.RepeatLimit

enum class Fallback { Nothing, Pop, Reset, OpenSettings, OpenLibrary, OpenPanel }

/** The default of [action] when the page in front [page] does not handle it. */
fun fallbackFor(action: Action, page: Page): Fallback = when (action) {
    Action.Back -> if (page == Page.Home) Fallback.Nothing else Fallback.Pop
    Action.Home -> Fallback.Reset
    Action.Settings -> if (page == Page.Settings) Fallback.Nothing else Fallback.OpenSettings
    Action.Library -> if (page == Page.Home) Fallback.OpenLibrary else Fallback.Nothing
    Action.Secondary -> if (canOpenPanelOver(page)) Fallback.OpenPanel else Fallback.Nothing
    else -> Fallback.Nothing
}

enum class PanelFallback { Nothing, Close, OpenDevicePage }

/** The default of [action] while the Device Panel is open and the panel does not handle it. No other default applies. */
fun panelFallbackFor(action: Action): PanelFallback = when (action) {
    Action.Back, Action.Secondary -> PanelFallback.Close
    Action.Options -> PanelFallback.OpenDevicePage
    else -> PanelFallback.Nothing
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

/** Plays the feedback of [outcome]. */
internal fun Feedback.play(outcome: Outcome) {
    when (feedbackFor(outcome)) {
        FeedbackCall.FocusMove -> focusMove()
        FeedbackCall.Confirm -> confirm()
        FeedbackCall.Back -> back()
        FeedbackCall.PageOpen -> pageOpen()
        null -> Unit
    }
}

val Action.isMove: Boolean
    get() = this == Action.MoveUp || this == Action.MoveDown || this == Action.MoveLeft || this == Action.MoveRight

/**
 * Runs an action on the page in front. The handler of that page answers first. When it does not handle the
 * action, the default of [fallbackFor] runs. [report] gets the outcome, and [log] each action with its outcome.
 *
 * While [panel] is open, the layer of the panel takes each action and the page behind gets none. The handler of the
 * panel answers first, and [panelFallbackFor] runs when it does not handle the action.
 */
class ActionRouter(
    private val pages: PageStack,
    private val report: (Outcome) -> Unit,
    private val log: (Action, Page, Outcome) -> Unit = { _, _, _ -> },
    private val panel: PanelLayer = PanelLayer(pages),
) {
    private val handlers = HashMap<Int, (Action) -> Outcome>()
    private var panelHandler: ((Action) -> Outcome)? = null

    /** Registers the handler of the Device Panel. The result removes it, unless another handler replaced it. */
    fun registerPanel(handler: (Action) -> Outcome): () -> Unit {
        panelHandler = handler
        return { if (panelHandler === handler) panelHandler = null }
    }

    /** Registers the handler of the stack entry [entryId]. The result removes it, unless another handler replaced it. */
    fun register(entryId: Int, handler: (Action) -> Outcome): () -> Unit {
        handlers[entryId] = handler
        return { if (handlers[entryId] === handler) handlers.remove(entryId) }
    }

    fun act(action: Action): Outcome {
        val page = pages.top
        val outcome = if (panel.open) actInPanel(action) else actOnPage(action, page)
        log(action, page, outcome)
        report(outcome)
        return outcome
    }

    private fun actOnPage(action: Action, page: Page): Outcome {
        val answer = handlers[pages.topId]?.invoke(action) ?: Outcome.NotHandled
        return if (answer == Outcome.NotHandled) apply(fallbackFor(action, page)) else answer
    }

    private fun actInPanel(action: Action): Outcome {
        val answer = panelHandler?.invoke(action) ?: Outcome.NotHandled
        if (answer != Outcome.NotHandled) return answer
        return when (panelFallbackFor(action)) {
            PanelFallback.Nothing -> Outcome.NotHandled
            PanelFallback.Close -> {
                panel.close()
                Outcome.Closed
            }
            PanelFallback.OpenDevicePage -> {
                panel.close()
                open(Page.Device)
            }
        }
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
        Fallback.OpenPanel -> if (panel.show()) Outcome.Opened else Outcome.NotHandled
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

/** The readings of phase 1 run while the activity is resumed and the page in front shows them. */
fun readingsActive(resumed: Boolean, page: Page): Boolean =
    resumed && (page == Page.Home || page == Page.Library || page == Page.Device)

/** The Device Functions, the volume and the two new readings run while the Device Panel or the Device Page is in front. */
fun functionsActive(resumed: Boolean, page: Page, panelOpen: Boolean): Boolean =
    resumed && (panelOpen || page == Page.Device)
