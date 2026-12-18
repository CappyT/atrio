package sh.cappyt.atrio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The Device Panel opens over the home screen and over the Library only. */
fun canOpenPanelOver(page: Page): Boolean = page == Page.Home || page == Page.Library

/**
 * The state "Device Panel open". The panel is a layer over the page in front, outside the page stack. While it is
 * open, the router gives each action to the panel and none to the page.
 */
class PanelLayer(private val pages: PageStack) {
    var open by mutableStateOf(false)
        private set

    /**
     * The number of opens. The panel keys its state on it, so each open starts on the first row, also when the panel
     * opens again while it still slides out.
     */
    var openings by mutableIntStateOf(0)
        private set

    /** Opens the panel. False when it is open, or when the page in front is not one that the panel opens over. */
    fun show(): Boolean {
        if (open || !canOpenPanelOver(pages.top)) return false
        open = true
        openings++
        return true
    }

    fun close() {
        open = false
    }

    /** A `HOME` intent closes the panel and resets the stack. */
    fun onHomeIntent() {
        pages.reset()
        close()
    }

    /** The panel does not outlive the activity in front. */
    fun onStop() = close()
}
