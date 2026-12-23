package sh.cappyt.atrio.devicepage

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.profiles.AppProfile
import sh.cappyt.atrio.profiles.ProfileCodec
import sh.cappyt.atrio.profiles.ProfileEditorModel
import sh.cappyt.atrio.profiles.ProfileValue

class ProfilesModelTest {
    private val locale = Locale.ENGLISH
    private val section = Section.AppProfiles.ordinal
    private val choices = mapOf(
        ProfileValue.Performance to listOf(0, 1, 2),
        ProfileValue.FanMode to listOf(0, 1, 4, 5, 6),
        ProfileValue.RefreshRate to listOf(60, 120),
        ProfileValue.ControllerStyle to listOf(0, 1),
        ProfileValue.TriggerMode to listOf(0, 1, 2),
    )
    private val device = mapOf(ProfileValue.Performance to 1, ProfileValue.FanMode to 4, ProfileValue.FanSpeed to 40)

    private val installed = listOf(
        AppEntry("org.dolphin/.Main", "Dolphin"),
        AppEntry("org.retro/.Main", "RetroArch"),
        AppEntry("net.azahar/.Main", "azahar"),
        AppEntry("org.retro/.Other", "RetroArch 2"),
    )

    private fun text(vararg pairs: Pair<ProfileValue, Int>) = ProfileCodec.text(AppProfile(mapOf(*pairs)))

    private val stored = mapOf(
        "org.dolphin" to text(ProfileValue.Performance to 2),
        "org.retro" to text(ProfileValue.FanMode to 5),
        "net.azahar" to text(ProfileValue.RefreshRate to 60),
    )

    private val entries = profileList(stored, installed, locale)

    private val open: (ProfileEntry) -> ProfileSession = {
        ProfileSession(it.packageName, it.label, ProfileEditorModel.start(choices, device, it.profile))
    }

    private fun list(row: Int, inContent: Boolean = true) = ProfilesState(MenuFocus(section, inContent, row))

    private fun ProfilesState.act(action: Action, list: List<ProfileEntry> = entries) = handleProfiles(action, this, list, open)

    // The list

    @Test
    fun theListFollowsTheOrderOfTheLibraryByTheLabelOfTheApp() {
        assertEquals(listOf("azahar", "Dolphin", "RetroArch"), entries.map { it.label })
        assertEquals(listOf("net.azahar", "org.dolphin", "org.retro"), entries.map { it.packageName })
    }

    @Test
    fun anAppWithTwoLaunchActivitiesShowsTheFirstLabelAndItsComponent() {
        assertEquals("org.retro/.Main", entries.last().component)
        assertEquals("RetroArch", appLabel(installed, "org.retro", locale))
    }

    @Test
    fun aProfileOfAnAppThatIsNotInstalledStaysWithItsPackageName() {
        val list = profileList(stored + ("com.gone" to text(ProfileValue.Performance to 0)), installed, locale)
        val gone = list.single { it.packageName == "com.gone" }
        assertEquals("com.gone", gone.label)
        assertNull(gone.component)
        assertEquals(listOf("azahar", "com.gone", "Dolphin", "RetroArch"), list.map { it.label })
        assertEquals("com.gone", appLabel(installed, "com.gone", locale))
    }

    @Test
    fun aTextThatTheCodecDoesNotTakeLeavesTheList() {
        assertEquals(emptyList(), profileList(mapOf("org.dolphin" to "fan_speed=40", "org.retro" to "nonsense"), installed, locale))
    }

    @Test
    fun withNoProfileTheListIsEmpty() {
        assertEquals(emptyList(), profileList(emptyMap(), installed, locale))
    }

    @Test
    fun theRowOfAPackageIsItsPlaceInTheList() {
        assertEquals(1, profileRow(entries, "org.dolphin"))
        assertEquals(0, profileRow(entries, "com.gone"))
    }

    @Test
    fun theLegendOfTheListNamesSelectInTheMenuAndEditOnARow() {
        assertEquals(listOf(ProfilesLegend.Select, ProfilesLegend.Back), profilesLegend(list(0, inContent = false), 3))
        assertEquals(listOf(ProfilesLegend.Edit, ProfilesLegend.Back), profilesLegend(list(0), 3))
        assertEquals(listOf(ProfilesLegend.Back), profilesLegend(list(0, inContent = false), 0))
    }

    @Test
    fun theEditorShowsItsOwnLegend() {
        val state = list(1).act(Action.Confirm).state
        assertEquals(emptyList(), profilesLegend(state, 3))
    }

    // Navigation

    @Test
    fun confirmInTheMenuEntersTheListAndDownMovesTheRow() {
        val menu = list(0, inContent = false)
        val entered = menu.act(Action.Confirm)
        assertEquals(Outcome.Confirmed, entered.outcome)
        assertTrue(entered.state.focus.inContent)
        val moved = entered.state.act(Action.MoveDown)
        assertEquals(Outcome.Moved, moved.outcome)
        assertEquals(1, moved.state.focus.row)
    }

    @Test
    fun confirmInTheMenuOfAnEmptyListIsNotHandled() {
        assertEquals(Outcome.NotHandled, list(0, inContent = false).act(Action.Confirm, emptyList()).outcome)
    }

    @Test
    fun confirmOnARowOpensTheEditorOfThatApp() {
        val handled = list(1).act(Action.Confirm)
        assertEquals(Outcome.Confirmed, handled.outcome)
        val session = handled.state.session
        assertEquals("org.dolphin", session?.packageName)
        assertEquals("Dolphin", session?.label)
        assertTrue(session!!.state.hasProfile)
    }

    @Test
    fun backInTheListGoesToTheMenuAndBackInTheMenuIsLeftToTheHub() {
        assertEquals(Outcome.Closed, list(1).act(Action.Back).outcome)
        assertEquals(false, list(1).act(Action.Back).state.focus.inContent)
        assertEquals(Outcome.NotHandled, list(1, inContent = false).act(Action.Back).outcome)
    }

    // The editor

    @Test
    fun backInTheEditorDropsItAndShowsTheListOnTheSameRow() {
        val editing = list(2).act(Action.Confirm).state
        val back = editing.act(Action.Back)
        assertEquals(Outcome.Closed, back.outcome)
        assertNull(back.state.session)
        assertEquals(MenuFocus(section, true, 2), back.state.focus)
        assertNull(back.effect)
    }

    @Test
    fun homeLibraryAndSettingsInTheEditorAreLeftToTheHub() {
        val editing = list(0).act(Action.Confirm).state
        for (action in listOf(Action.Home, Action.Library, Action.Settings, Action.Secondary, Action.Options)) {
            assertEquals(Outcome.NotHandled, editing.act(action).outcome, "$action")
            assertEquals(editing, editing.act(action).state, "$action")
        }
    }

    @Test
    fun aChangeInTheEditorKeepsItOpen() {
        val editing = list(0).act(Action.Confirm).state
        val changed = editing.act(Action.MoveLeft)
        assertEquals(Outcome.Confirmed, changed.outcome)
        assertEquals(editing.session!!.packageName, changed.state.session!!.packageName)
        assertNull(changed.effect)
    }

    @Test
    fun saveGivesTheProfileOfTheEditorAndShowsTheList() {
        // The rows are performance, CPU, GPU, fan, rate, style, triggers, save: save is the eighth.
        var state = list(0).act(Action.Confirm).state
        repeat(7) { state = state.act(Action.MoveDown).state }
        val saved = state.act(Action.Confirm)
        val effect = assertIs<ProfilesEffect.Save>(saved.effect)
        assertEquals("net.azahar", effect.packageName)
        assertEquals(AppProfile(mapOf(ProfileValue.RefreshRate to 60)), effect.profile)
        assertNull(saved.state.session)
        assertTrue(saved.state.focus.inContent)
    }

    @Test
    fun removeGivesTheRemoveEffectAndShowsTheList() {
        var state = list(1).act(Action.Confirm).state
        repeat(8) { state = state.act(Action.MoveDown).state }
        val removed = state.act(Action.Confirm)
        assertEquals(ProfilesEffect.Remove("org.dolphin"), removed.effect)
        assertNull(removed.state.session)
    }

    // Touch

    @Test
    fun aTapOnARowOpensItsEditorAndAnOutOfRangeTapDoesNothing() {
        val handled = list(0, inContent = false).tapRow(2, entries, open)
        assertEquals("org.retro", handled.state.session?.packageName)
        assertEquals(2, handled.state.focus.row)
        assertEquals(Outcome.Silent, list(0).tapRow(5, entries, open).outcome)
        assertEquals(Outcome.Silent, handled.state.tapRow(0, entries, open).outcome)
    }

    @Test
    fun aTapOnAValueRowChangesItAndAConfirmOnTheSaveRowSaves() {
        val editing = list(0).act(Action.Confirm).state
        val changed = editing.tapChange(0, -1)
        assertEquals(Outcome.Confirmed, changed.outcome)
        assertTrue(changed.state.session !== editing.session)
        val saveRow = editing.session!!.state.visible.indexOfFirst { it.id == sh.cappyt.atrio.profiles.EditorRowId.Save }
        val saved = changed.state.tapConfirm(saveRow)
        assertIs<ProfilesEffect.Save>(saved.effect)
        assertNull(saved.state.session)
    }

    @Test
    fun aTouchOnTheEditorWithNoEditorDoesNothing() {
        assertEquals(Outcome.Silent, list(0).tapChange(0, 1).outcome)
        assertEquals(Outcome.Silent, list(0).tapConfirm(0).outcome)
    }
}
