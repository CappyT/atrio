package sh.cappyt.atrio

import java.time.LocalTime
import java.time.format.DateTimeParseException

/** The time of the debug option `atrio.time`, or null when the text is not a time. */
fun optionTime(text: String): LocalTime? = try {
    LocalTime.parse(text)
} catch (e: DateTimeParseException) {
    null
}

/** The page of the debug option `atrio.page`, or null when the text names no page. */
fun optionPage(text: String): Page? = Page.entries.firstOrNull { it.name.equals(text, ignoreCase = true) }

/** True when the text of the debug option `atrio.panel` asks to open the Device Panel. */
fun optionPanel(text: String): Boolean = text.equals("open", ignoreCase = true)

/** Shows [page] for the debug option `atrio.page`: the home screen replaces the stack, another page opens over it. */
fun PageStack.show(page: Page) {
    if (page == Page.Home) reset() else push(page)
}
