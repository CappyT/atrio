package sh.cappyt.atrio.panel

import kotlin.test.Test
import kotlin.test.assertEquals

class KeyedFocusTest {
    private val moved = PanelFocus.OnTile(2)

    @Test
    fun theFocusHoldsUnderTheSameKey() {
        assertEquals(moved, KeyedFocus(0, moved).at(0))
    }

    @Test
    fun aNewKeyPutsTheFocusOnThePerformanceRow() {
        assertEquals(PanelFocus.OnRow(PanelRow.Performance), KeyedFocus(0, moved).at(1))
    }

    @Test
    fun aFocusSetUnderTheNewKeyHolds() {
        assertEquals(moved, KeyedFocus(1, moved).at(1))
    }
}
