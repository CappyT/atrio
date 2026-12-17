package sh.cappyt.atrio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The pages in front of each other, home at the bottom. [saved] is a result of [save] from an earlier instance of
 * the activity: the stack then has the same pages and ids, and an id of the earlier instance is never used again.
 */
class PageStack(saved: IntArray? = null) {
    private data class Entry(val page: Page, val id: Int)

    /** The entries and the next free id. Each change of the stack is one write of this value. */
    private data class State(val entries: List<Entry>, val nextId: Int)

    private var state by mutableStateOf(saved?.let(::decode) ?: State(listOf(Entry(Page.Home, 0)), 1))

    val top: Page get() = state.entries.last().page

    val topId: Int get() = state.entries.last().id

    val ids: List<Int> get() = state.entries.map { it.id }

    fun push(page: Page) {
        val now = state
        if (page != top) state = State(now.entries + Entry(page, now.nextId), now.nextId + 1)
    }

    fun pop(): Boolean {
        val now = state
        if (now.entries.size == 1) return false
        state = now.copy(entries = now.entries.dropLast(1))
        return true
    }

    fun reset() {
        val now = state
        state = State(listOf(Entry(Page.Home, now.nextId)), now.nextId + 1)
    }

    /** The stack as plain numbers for the instance state: the next id, then the page and the id of each entry. */
    fun save(): IntArray {
        val now = state
        return intArrayOf(now.nextId) + now.entries.flatMap { listOf(it.page.ordinal, it.id) }
    }

    private fun decode(saved: IntArray): State? {
        if (saved.size < 3 || saved.size % 2 == 0) return null
        val entries = (1 until saved.size step 2).map { i ->
            Entry(Page.entries.getOrNull(saved[i]) ?: return null, saved[i + 1])
        }
        val ids = entries.map { it.id }
        val valid = entries.first().page == Page.Home && ids.distinct() == ids && ids.all { it in 0 until saved[0] }
        return if (valid) State(entries, saved[0]) else null
    }
}
