package sh.cappyt.atrio.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import sh.cappyt.atrio.R
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.icons.IconPack
import sh.cappyt.atrio.icons.IconSource
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.store.HubState

class SettingsModelReviewTest {
    private val alpha = AppEntry("a.pkg/a.Main", "Alpha")
    private val beta = AppEntry("b.pkg/b.Main", "Beta")
    private val lawn = IconPack("pack.lawn", "Lawnicons")
    private val hiddenSection = Section.Hidden.ordinal

    private fun hiddenRows(vararg apps: AppEntry) = rows(Section.Hidden, SettingsInput(hidden = apps.toList()))

    @Test
    fun unhideOfTheLastHiddenAppReturnsTheFocusToTheMenu() {
        val before = hiddenRows(alpha)
        val focus = MenuFocus(hiddenSection, inContent = true, row = 0)
        val handled = handle(Action.Confirm, focus, before)
        assertEquals(RowAction.Unhide(alpha.component), handled.run)
        val after = refocus(handled.focus, before.map { it.key }, emptyList())
        assertEquals(MenuFocus(hiddenSection, inContent = false, row = 0), after)
        assertEquals(listOf(LegendItem.Back), legend(after, emptyList()))
        assertEquals(Outcome.NotHandled, handle(Action.Confirm, after, emptyList()).outcome)
    }

    @Test
    fun unhideOfTheLastRowPutsTheFocusOnTheRowBefore() {
        val before = hiddenRows(alpha, beta)
        val after = refocus(MenuFocus(hiddenSection, true, 1), before.map { it.key }, listOf(alpha.component))
        assertEquals(MenuFocus(hiddenSection, true, 0), after)
    }

    @Test
    fun ownerImageRowOffersRemoveAndItsLegendSaysSo() {
        val rows = rows(Section.Icons, SettingsInput(apps = listOf(alpha), sources = mapOf(alpha.component to IconSource.Owner)))
        val focus = MenuFocus(Section.Icons.ordinal, true, 1)
        assertEquals(listOf(LegendItem.Change, LegendItem.RemoveImage, LegendItem.Back), legend(focus, rows))
        assertEquals(RowAction.RemoveImage(alpha.component), handle(Action.Options, focus, rows).run)
    }

    @Test
    fun uninstalledPackShowsNoneAndTheNextPressSelectsAnInstalledPack() {
        val rows = rows(Section.Icons, SettingsInput(HubState(iconPack = "pack.gone"), packs = listOf(lawn)))
        assertEquals(RowText.Res(R.string.settings_icon_pack_none), rows[0].value)
        assertEquals(RowAction.SetIconPack("pack.lawn"), rows[0].confirm)
    }

    @Test
    fun packRowWithNoPackHasNoAction() {
        val rows = rows(Section.Icons, SettingsInput())
        assertNull(rows[0].confirm)
        assertEquals(listOf(LegendItem.Back), legend(MenuFocus(Section.Icons.ordinal, true, 0), rows))
    }

    @Test
    fun backInTheContentReturnsToTheMenuAndBackInTheMenuKeepsTheDefault() {
        val rows = rows(Section.Feedback, SettingsInput())
        val inContent = MenuFocus(Section.Feedback.ordinal, true, 1)
        val handled = handle(Action.Back, inContent, rows)
        assertEquals(Outcome.Closed, handled.outcome)
        assertEquals(MenuFocus(Section.Feedback.ordinal, false, 1), handled.focus)
        assertEquals(Outcome.NotHandled, handle(Action.Back, handled.focus, rows).outcome)
    }

    @Test
    fun switchRowsWriteTheOppositeValue() {
        val state = HubState(sounds = true, haptics = false)
        val rows = rows(Section.Feedback, SettingsInput(state))
        assertEquals(false, state.after(rows[0].confirm!!).sounds)
        assertEquals(true, state.after(rows[1].confirm!!).haptics)
    }

    @Test
    fun aRowWithNoActionShowsOnlyBack() {
        val rows = rows(Section.About, SettingsInput(version = "1"))
        val focus = MenuFocus(Section.About.ordinal, true, 0)
        assertEquals(listOf(LegendItem.Back), legend(focus, rows))
        assertEquals(Outcome.NotHandled, handle(Action.Confirm, focus, rows).outcome)
    }

    // The hub-settings spec offers the home app setup when Atrio is not the home app, and only then.
    @Test
    fun homeRowOffersNoChangeWhileAtrioIsTheHomeApp() {
        assertNull(homeRoleRow(held = true).confirm)
    }

    @Test
    fun homeRowOffersTheStepsWhileAnotherAppHoldsTheRoleOrItIsNotKnown() {
        assertEquals(RowAction.TakeHomeRole, homeRoleRow(held = false).confirm)
        assertEquals(RowAction.TakeHomeRole, homeRoleRow(held = null).confirm)
    }

    @Test
    fun theLegendOfTheHomeRowShowsOnlyBackWhileAtrioHoldsTheRole() {
        val focus = MenuFocus(Section.About.ordinal, true, 2)
        val held = rows(Section.About, SettingsInput(homeHeld = true))
        assertEquals(listOf(LegendItem.Back), legend(focus, held))
        assertEquals(Outcome.NotHandled, handle(Action.Confirm, focus, held).outcome)
        val other = rows(Section.About, SettingsInput(homeHeld = false))
        assertEquals(listOf(LegendItem.Change, LegendItem.Back), legend(focus, other))
    }
}
