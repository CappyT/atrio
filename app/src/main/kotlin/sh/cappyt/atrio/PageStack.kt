package sh.cappyt.atrio

import androidx.compose.runtime.mutableStateListOf

class PageStack {
    private class Entry(val page: Page, val id: Int)

    private var nextId = 0
    private val stack = mutableStateListOf(newEntry(Page.Home))

    val top: Page get() = stack.last().page

    val topId: Int get() = stack.last().id

    val ids: List<Int> get() = stack.map { it.id }

    fun push(page: Page) {
        if (page != top) stack.add(newEntry(page))
    }

    fun pop(): Boolean {
        if (stack.size == 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun reset() {
        val home = newEntry(Page.Home)
        stack.clear()
        stack.add(home)
    }

    private fun newEntry(page: Page) = Entry(page, nextId++)
}
