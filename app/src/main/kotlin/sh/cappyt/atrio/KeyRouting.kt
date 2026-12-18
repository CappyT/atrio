package sh.cappyt.atrio

import sh.cappyt.atrio.input.Action

/**
 * True when the activity gives a key event to the text field. While a row has the text focus, each key goes to the
 * field. Only the back action stays with the Hub: it ends the text focus.
 */
fun keyGoesToText(textFocus: Boolean, action: Action?): Boolean = textFocus && action != Action.Back
