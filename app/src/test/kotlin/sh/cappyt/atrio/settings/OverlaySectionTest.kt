package sh.cappyt.atrio.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.R
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.store.HubState

class OverlaySectionTest {
    private fun overlay(state: HubState = HubState(), on: Boolean = false) =
        rows(Section.Overlay, SettingsInput(state, overlayOn = on))

    @Test
    fun theSectionSitsBetweenSoundAndHiddenApps() {
        val order = Section.entries
        assertEquals(order.indexOf(Section.Feedback) + 1, order.indexOf(Section.Overlay))
        assertEquals(order.indexOf(Section.Overlay) + 1, order.indexOf(Section.Hidden))
    }

    @Test
    fun theSwitchesShowTheStore() {
        val off = overlay()
        assertEquals(listOf(false, false), off.take(2).map { it.switch })
        assertEquals(RowAction.SetReadingsOverApps(true), off[0].confirm)
        assertEquals(RowAction.SetHomeProtection(true), off[1].confirm)

        val on = overlay(HubState(readingsOverApps = true, homeProtection = true))
        assertEquals(listOf(true, true), on.take(2).map { it.switch })
        assertEquals(RowAction.SetReadingsOverApps(false), on[0].confirm)
        assertEquals(RowAction.SetHomeProtection(false), on[1].confirm)
    }

    @Test
    fun aHomeProtectionThatWasNeverReadShowsOff() {
        assertEquals(false, overlay(HubState(homeProtection = null))[1].switch)
    }

    @Test
    fun theServiceRowShowsOffWithTheActionAndOnWithNone() {
        val off = overlay(on = false)[2]
        assertEquals(RowText.Res(R.string.settings_overlay_off), off.value)
        assertEquals(RowAction.TurnOnService, off.confirm)

        val on = overlay(on = true)[2]
        assertEquals(RowText.Res(R.string.settings_overlay_on), on.value)
        assertNull(on.confirm)
    }

    @Test
    fun theSwitchActionsWriteOnlyTheirField() {
        val start = HubState(readingsOverApps = false, homeProtection = null, sounds = false)
        assertEquals(start.copy(readingsOverApps = true), start.after(RowAction.SetReadingsOverApps(true)))
        assertEquals(start.copy(homeProtection = true), start.after(RowAction.SetHomeProtection(true)))
        assertEquals(start.copy(homeProtection = false), start.after(RowAction.SetHomeProtection(false)))
        assertEquals(start, start.after(RowAction.TurnOnService))
    }

    @Test
    fun theLegendNamesTheTurnOnAction() {
        val rows = overlay(on = false)
        val focus = MenuFocus(Section.Overlay.ordinal, true, 2)
        assertEquals(listOf(LegendItem.TurnOn, LegendItem.Back), legend(focus, rows))
        assertEquals(listOf(LegendItem.Change, LegendItem.Back), legend(focus.copy(row = 0), rows))
        assertEquals(listOf(LegendItem.Back), legend(focus, overlay(on = true)))
    }

    @Test
    fun theGameAssistantRowShowsOnlyWhileItIsInstalled() {
        assertEquals(null, rows(Section.Overlay, SettingsInput()).find { it.key == "game_assistant" })
        for (on in listOf(true, false)) {
            val rows = rows(Section.Overlay, SettingsInput(gameAssistant = on))
            val row = rows.last()
            assertEquals("game_assistant", row.key)
            assertEquals(on, row.switch)
            assertEquals(RowAction.SwitchGameAssistant(!on), row.confirm)
            val legend = legend(MenuFocus(Section.Overlay.ordinal, true, rows.lastIndex), rows)
            assertEquals(listOf(if (on) LegendItem.AssistantOff else LegendItem.AssistantOn, LegendItem.Back), legend)
            assertEquals(HubState(), HubState().after(RowAction.SwitchGameAssistant(!on)))
        }
    }
}
