package sh.cappyt.atrio.input

/** What a page did with an action. The Hub plays the feedback of the outcome. */
enum class Outcome {
    /** The page does not use the action: the Hub applies the default of the action. */
    NotHandled,

    /** The page used the action and nothing gives feedback. */
    Silent,
    Moved,
    Confirmed,
    Closed,
    Opened,
}
