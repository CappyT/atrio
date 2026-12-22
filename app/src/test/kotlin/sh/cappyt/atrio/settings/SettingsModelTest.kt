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
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.setup.SetupFailure
import sh.cappyt.atrio.setup.SetupResult
import sh.cappyt.atrio.store.HubState

class SettingsModelTest {
    private val alpha = AppEntry("a.pkg/a.Main", "Alpha")
    private val beta = AppEntry("b.pkg/b.Main", "beta")
    private val gamma = AppEntry("c.pkg/c.Main", "Gamma")
    private val lawn = IconPack("pack.lawn", "Lawnicons")
    private val arc = IconPack("pack.arc", "Arcticons")

    private fun res(id: Int) = RowText.Res(id)

    @Test
    fun backdropRowsMarkTheBackdropInUse() {
        val landscape = rows(Section.Backdrop, SettingsInput(HubState(backdrop = "landscape")))
        assertEquals(listOf(res(R.string.settings_backdrop_landscape), res(R.string.settings_backdrop_wallpaper)), landscape.map { it.label })
        assertEquals(listOf(res(R.string.settings_backdrop_in_use), null), landscape.map { it.value })
        assertEquals(listOf(RowAction.SetBackdrop("landscape"), RowAction.SetBackdrop("wallpaper")), landscape.map { it.confirm })

        val wallpaper = rows(Section.Backdrop, SettingsInput(HubState(backdrop = "wallpaper")))
        assertEquals(listOf(null, res(R.string.settings_backdrop_in_use)), wallpaper.map { it.value })
    }

    @Test
    fun iconRowsStartWithThePackAndListEveryAppWithItsSource() {
        val input = SettingsInput(
            state = HubState(iconPack = "pack.lawn"),
            apps = listOf(alpha, beta, gamma),
            packs = listOf(arc, lawn),
            sources = mapOf(alpha.component to IconSource.Owner, beta.component to IconSource.Pack),
        )
        val rows = rows(Section.Icons, input)
        assertEquals(
            SettingsRow("icon_pack", res(R.string.settings_icon_pack), RowText.Plain("Lawnicons"), confirm = RowAction.SetIconPack("")),
            rows[0],
        )
        assertEquals(
            SettingsRow(
                key = alpha.component,
                label = RowText.Plain("Alpha"),
                value = res(R.string.settings_source_owner),
                icon = alpha.component,
                confirm = RowAction.PickImage(alpha.component),
                options = RowAction.RemoveImage(alpha.component),
            ),
            rows[1],
        )
        assertEquals(res(R.string.settings_source_pack), rows[2].value)
        assertNull(rows[2].options)
        // The source of the last app is not resolved yet.
        assertNull(rows[3].value)
        assertEquals(RowAction.PickImage(gamma.component), rows[3].confirm)
    }

    @Test
    fun thePackRowShowsNoneForNoPackAndForAPackThatIsGone() {
        val none = rows(Section.Icons, SettingsInput())[0]
        assertEquals(res(R.string.settings_icon_pack_none), none.value)
        assertNull(none.confirm)

        val gone = rows(Section.Icons, SettingsInput(HubState(iconPack = "pack.gone"), packs = listOf(lawn)))[0]
        assertEquals(res(R.string.settings_icon_pack_none), gone.value)
        assertEquals(RowAction.SetIconPack("pack.lawn"), gone.confirm)
    }

    @Test
    fun nextIconPackWithNoPackStaysAtNone() {
        assertEquals("", nextIconPack("", emptyList()))
        assertEquals("", nextIconPack("pack.gone", emptyList()))
    }

    @Test
    fun nextIconPackWithOnePackSwitchesBetweenNoneAndThePack() {
        assertEquals("pack.lawn", nextIconPack("", listOf(lawn)))
        assertEquals("", nextIconPack("pack.lawn", listOf(lawn)))
        assertEquals("pack.lawn", nextIconPack("pack.gone", listOf(lawn)))
    }

    @Test
    fun nextIconPackWithTwoPacksGoesThroughNoneAndEachPack() {
        val packs = listOf(arc, lawn)
        assertEquals("pack.arc", nextIconPack("", packs))
        assertEquals("pack.lawn", nextIconPack("pack.arc", packs))
        assertEquals("", nextIconPack("pack.lawn", packs))
    }

    @Test
    fun eachIconSourceHasItsName() {
        assertEquals(
            listOf(
                R.string.settings_source_owner,
                R.string.settings_source_app,
                R.string.settings_source_pack,
                R.string.settings_source_silhouette,
            ),
            listOf(IconSource.Owner, IconSource.Monochrome, IconSource.Pack, IconSource.Silhouette).map(::sourceName),
        )
        assertEquals(4, IconSource.entries.size)
    }

    @Test
    fun feedbackRowsShowTheSwitchesAndTurnThem() {
        val rows = rows(Section.Feedback, SettingsInput(HubState(sounds = true, haptics = false)))
        assertEquals(listOf(res(R.string.settings_sounds), res(R.string.settings_haptics)), rows.map { it.label })
        assertEquals(listOf<Boolean?>(true, false), rows.map { it.switch })
        assertEquals(listOf(RowAction.SetSounds(false), RowAction.SetHaptics(true)), rows.map { it.confirm })
    }

    @Test
    fun hiddenRowsListTheHiddenAppsAndUnhideThem() {
        val rows = rows(Section.Hidden, SettingsInput(hidden = listOf(alpha, gamma)))
        assertEquals(
            listOf(
                SettingsRow(alpha.component, RowText.Plain("Alpha"), icon = alpha.component, confirm = RowAction.Unhide(alpha.component)),
                SettingsRow(gamma.component, RowText.Plain("Gamma"), icon = gamma.component, confirm = RowAction.Unhide(gamma.component)),
            ),
            rows,
        )
        assertEquals(emptyList(), rows(Section.Hidden, SettingsInput()))
    }

    @Test
    fun aboutRowsShowTheVersionTheHelperTheHomeAppAndTheFont() {
        val rows = rows(Section.About, SettingsInput(version = "0.1.0", rootAvailable = true, homeHeld = false))
        assertEquals(
            listOf(
                SettingsRow("version", res(R.string.settings_version), RowText.Plain("0.1.0")),
                SettingsRow("root", res(R.string.settings_root_helper), res(R.string.settings_root_available)),
                SettingsRow("home", res(R.string.settings_home_app), res(R.string.settings_home_other), confirm = RowAction.TakeHomeRole),
                SettingsRow("font", res(R.string.settings_font), res(R.string.settings_font_value)),
            ),
            rows,
        )
        val unknown = rows(Section.About, SettingsInput())
        assertNull(unknown[1].value)
        assertEquals(res(R.string.settings_root_not_available), rows(Section.About, SettingsInput(rootAvailable = false))[1].value)
    }

    @Test
    fun theHomeRoleRowShowsTheHolderAndRunsTheStepsOnlyWhileAnotherAppHoldsTheRole() {
        assertEquals(res(R.string.settings_home_atrio), homeRoleRow(true).value)
        assertEquals(res(R.string.settings_home_other), homeRoleRow(false).value)
        assertNull(homeRoleRow(null).value)
        assertNull(homeRoleRow(true).confirm)
        for (held in listOf(false, null)) assertEquals(RowAction.TakeHomeRole, homeRoleRow(held).confirm)
    }

    @Test
    fun theHomeRoleStepsNeedAMessageAndADialogOnlyOnAFailure() {
        assertEquals(RoleStep(), roleStep<String>(SetupResult.Skipped))
        assertEquals(RoleStep(), roleStep<String>(SetupResult.AlreadyHeld))
        assertEquals(RoleStep(), roleStep<String>(SetupResult.TakenThroughHelper))
        val helper = SetupResult.NeedsDialog(SetupFailure.Helper(RootFailure.Timeout), R.string.setup_failed_timeout, "dialog")
        assertEquals(RoleStep(R.string.setup_failed_timeout, "dialog"), roleStep(helper))
        val refused = SetupResult.NeedsDialog(SetupFailure.NotGranted(1), R.string.setup_failed_not_granted, "dialog")
        assertEquals(RoleStep(R.string.setup_failed_not_granted, "dialog"), roleStep(refused))
    }

    @Test
    fun aRowActionWritesItsValueToTheStore() {
        val state = HubState(hidden = setOf(alpha.component, beta.component))
        assertEquals(state.copy(backdrop = "wallpaper"), state.after(RowAction.SetBackdrop("wallpaper")))
        assertEquals(state.copy(iconPack = "pack.lawn"), state.after(RowAction.SetIconPack("pack.lawn")))
        assertEquals(state.copy(sounds = false), state.after(RowAction.SetSounds(false)))
        assertEquals(state.copy(haptics = false), state.after(RowAction.SetHaptics(false)))
        assertEquals(state.copy(hidden = setOf(beta.component)), state.after(RowAction.Unhide(alpha.component)))
        for (action in listOf(RowAction.PickImage("x/y"), RowAction.RemoveImage("x/y"), RowAction.TakeHomeRole)) {
            assertEquals(state, state.after(action))
        }
    }

    @Test
    fun everyAppSortsTheThreeListsByName() {
        assertEquals(listOf(alpha, beta, gamma), everyApp(listOf(gamma), listOf(beta), listOf(alpha)))
    }

    private val iconRows = rows(
        Section.Icons,
        SettingsInput(apps = listOf(alpha, beta), sources = mapOf(alpha.component to IconSource.Owner, beta.component to IconSource.Silhouette)),
    )
    private val aboutRows = rows(Section.About, SettingsInput())

    @Test
    fun theLegendOfTheMenuIsOpenAndBack() {
        assertEquals(listOf(LegendItem.Open, LegendItem.Back), legend(MenuFocus(1), iconRows))
        assertEquals(listOf(LegendItem.Back), legend(MenuFocus(3), emptyList()))
    }

    @Test
    fun theLegendOfTheContentFollowsTheRow() {
        // The pack row with no pack, a row with an owner image, a row without, a row that only shows a value.
        assertEquals(listOf(LegendItem.Back), legend(MenuFocus(1, true, 0), iconRows))
        assertEquals(listOf(LegendItem.Change, LegendItem.RemoveImage, LegendItem.Back), legend(MenuFocus(1, true, 1), iconRows))
        assertEquals(listOf(LegendItem.Change, LegendItem.Back), legend(MenuFocus(1, true, 2), iconRows))
        assertEquals(listOf(LegendItem.Back), legend(MenuFocus(4, true, 0), aboutRows))
        assertEquals(listOf(LegendItem.Change, LegendItem.Back), legend(MenuFocus(4, true, 2), aboutRows))
    }

    @Test
    fun theLegendOfAHiddenAppRowNamesItsAction() {
        val hiddenRows = rows(Section.Hidden, SettingsInput(hidden = listOf(alpha, gamma)))
        assertEquals(listOf(LegendItem.Show, LegendItem.Back), legend(MenuFocus(3, true, 1), hiddenRows))
        assertEquals(listOf(LegendItem.Open, LegendItem.Back), legend(MenuFocus(3), hiddenRows))
        assertEquals(R.string.settings_legend_show, LegendItem.Show.text)
    }

    @Test
    fun theLegendItemsRunTheirActions() {
        assertEquals(
            listOf(Action.Confirm, Action.Confirm, Action.Confirm, Action.Confirm, Action.Confirm, Action.Confirm, Action.Options, Action.Back),
            LegendItem.entries.map { it.action },
        )
    }

    @Test
    fun upAndDownMoveInTheMenuAndStopAtItsEnds() {
        assertEquals(Handled(MenuFocus(1), Outcome.Moved), handle(Action.MoveDown, MenuFocus(0), iconRows))
        assertEquals(Handled(MenuFocus(0), Outcome.Silent), handle(Action.MoveUp, MenuFocus(0), iconRows))
        val last = Section.entries.lastIndex
        assertEquals(Handled(MenuFocus(last), Outcome.Silent), handle(Action.MoveDown, MenuFocus(last), aboutRows))
        assertEquals(Handled(MenuFocus(0), Outcome.Silent), handle(Action.MoveLeft, MenuFocus(0), iconRows))
    }

    @Test
    fun rightAndConfirmEnterTheContent() {
        assertEquals(Handled(MenuFocus(1, true, 0), Outcome.Moved), handle(Action.MoveRight, MenuFocus(1), iconRows))
        assertEquals(Handled(MenuFocus(1, true, 0), Outcome.Confirmed), handle(Action.Confirm, MenuFocus(1), iconRows))
    }

    @Test
    fun aSectionWithNoRowKeepsTheFocusInTheMenu() {
        assertEquals(Handled(MenuFocus(3), Outcome.Silent), handle(Action.MoveRight, MenuFocus(3), emptyList()))
        assertEquals(Handled(MenuFocus(3), Outcome.NotHandled), handle(Action.Confirm, MenuFocus(3), emptyList()))
    }

    @Test
    fun inTheContentUpAndDownMoveBetweenRowsAndLeftReturnsToTheMenu() {
        assertEquals(Handled(MenuFocus(1, true, 1), Outcome.Moved), handle(Action.MoveDown, MenuFocus(1, true, 0), iconRows))
        assertEquals(Handled(MenuFocus(1, true, 2), Outcome.Silent), handle(Action.MoveDown, MenuFocus(1, true, 2), iconRows))
        assertEquals(Handled(MenuFocus(1, true, 0), Outcome.Silent), handle(Action.MoveUp, MenuFocus(1, true, 0), iconRows))
        assertEquals(Handled(MenuFocus(1, false, 2), Outcome.Moved), handle(Action.MoveLeft, MenuFocus(1, true, 2), iconRows))
        assertEquals(Handled(MenuFocus(1, true, 2), Outcome.Silent), handle(Action.MoveRight, MenuFocus(1, true, 2), iconRows))
    }

    @Test
    fun confirmRunsTheActionOfTheRow() {
        val at = MenuFocus(1, true, 2)
        assertEquals(Handled(at, Outcome.Confirmed, RowAction.PickImage(beta.component)), handle(Action.Confirm, at, iconRows))
        // The pack row with no pack and a row that only shows a value have no action.
        assertEquals(Handled(MenuFocus(1, true, 0), Outcome.NotHandled), handle(Action.Confirm, MenuFocus(1, true, 0), iconRows))
        assertEquals(Handled(MenuFocus(4, true, 0), Outcome.NotHandled), handle(Action.Confirm, MenuFocus(4, true, 0), aboutRows))
        assertEquals(
            Handled(MenuFocus(4, true, 2), Outcome.Confirmed, RowAction.TakeHomeRole),
            handle(Action.Confirm, MenuFocus(4, true, 2), aboutRows),
        )
    }

    @Test
    fun optionsRemovesTheImageOnlyOnARowWithAnOwnerImage() {
        val owner = MenuFocus(1, true, 1)
        assertEquals(Handled(owner, Outcome.Confirmed, RowAction.RemoveImage(alpha.component)), handle(Action.Options, owner, iconRows))
        assertEquals(Handled(MenuFocus(1, true, 2), Outcome.NotHandled), handle(Action.Options, MenuFocus(1, true, 2), iconRows))
        assertEquals(Handled(MenuFocus(1), Outcome.NotHandled), handle(Action.Options, MenuFocus(1), iconRows))
    }

    @Test
    fun backInTheContentReturnsToTheMenu() {
        assertEquals(Handled(MenuFocus(1, false, 2), Outcome.Closed), handle(Action.Back, MenuFocus(1, true, 2), iconRows))
        assertEquals(Handled(MenuFocus(4), Outcome.Closed), handle(Action.Back, MenuFocus(4, true, 0), aboutRows))
    }

    @Test
    fun backInTheMenuGoesToTheDefaultThatClosesThePage() {
        assertEquals(Handled(MenuFocus(1), Outcome.NotHandled), handle(Action.Back, MenuFocus(1), iconRows))
        // A section with no row has no content to be in.
        assertEquals(Handled(MenuFocus(3), Outcome.NotHandled), handle(Action.Back, MenuFocus(3, true, 0), emptyList()))
    }

    @Test
    fun theLegendShowsBackInTheMenuAndInTheContent() {
        assertEquals(LegendItem.Back, legend(MenuFocus(1), iconRows).last())
        assertEquals(LegendItem.Back, legend(MenuFocus(1, true, 2), iconRows).last())
    }

    @Test
    fun theOtherActionsGoToTheDefaults() {
        for (action in listOf(Action.Secondary, Action.Library, Action.Home, Action.Settings)) {
            assertEquals(Handled(MenuFocus(1, true, 1), Outcome.NotHandled), handle(action, MenuFocus(1, true, 1), iconRows))
            assertEquals(Handled(MenuFocus(1), Outcome.NotHandled), handle(action, MenuFocus(1), iconRows))
        }
    }

    @Test
    fun theFocusStaysOnItsRowWhenTheRowsChange() {
        val at = MenuFocus(3, true, 1)
        assertEquals(MenuFocus(3, true, 2), refocus(at, listOf("a", "b", "c"), listOf("0", "a", "b", "c")))
        assertEquals(MenuFocus(3, true, 0), refocus(at, listOf("a", "b", "c"), listOf("b", "c")))
    }

    @Test
    fun theFocusMovesToTheNearestRowWhenItsRowIsGone() {
        assertEquals(MenuFocus(3, true, 1), refocus(MenuFocus(3, true, 1), listOf("a", "b", "c"), listOf("a", "c")))
        assertEquals(MenuFocus(3, true, 1), refocus(MenuFocus(3, true, 2), listOf("a", "b", "c"), listOf("a", "b")))
    }

    @Test
    fun theFocusReturnsToTheMenuWhenTheLastRowIsGone() {
        assertEquals(MenuFocus(3, false, 0), refocus(MenuFocus(3, true, 0), listOf("a"), emptyList()))
    }

    @Test
    fun aNewSectionOnlyKeepsTheFocusInsideItsRows() {
        assertEquals(MenuFocus(1, true, 1), refocus(MenuFocus(1, true, 5), null, listOf("a", "b")))
        assertEquals(MenuFocus(2), refocus(MenuFocus(2), null, listOf("a", "b")))
        // In the menu, the row is not a focus: a new list does not move it.
        assertEquals(MenuFocus(2, false, 1), refocus(MenuFocus(2, false, 1), listOf("a", "b"), listOf("b", "a")))
    }
}
