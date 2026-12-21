package sh.cappyt.atrio.devicepage

import java.util.Locale
import sh.cappyt.atrio.R
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.apps.labelOrder
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusMenu
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.profiles.AppProfile
import sh.cappyt.atrio.profiles.EditorHandled
import sh.cappyt.atrio.profiles.EditorEffect
import sh.cappyt.atrio.profiles.ProfileCodec
import sh.cappyt.atrio.profiles.ProfileEditorModel
import sh.cappyt.atrio.profiles.ProfileEditorState
import sh.cappyt.atrio.profiles.tapChange
import sh.cappyt.atrio.profiles.tapConfirm

/** A row of the list: the profile of [packageName], by the label of its app. [component] is null while the app is not installed. */
data class ProfileEntry(val packageName: String, val label: String, val component: String?, val profile: AppProfile)

/** The label of the app [packageName]: the first label of its launch activities in the order of the Library, else the package name. */
fun appLabel(apps: List<AppEntry>, packageName: String, locale: Locale = Locale.getDefault()): String =
    apps.filter { it.packageName == packageName }.minWithOrNull(labelOrder(locale))?.label ?: packageName

/**
 * The profiles of the store in the order of the Library: by the label of the app, or by the package name when the
 * app is not installed. A text that the codec does not take is left out.
 */
fun profileList(texts: Map<String, String>, apps: List<AppEntry>, locale: Locale = Locale.getDefault()): List<ProfileEntry> {
    val order = labelOrder(locale)
    val first = apps.sortedWith(order).distinctBy { it.packageName }.associateBy { it.packageName }
    return texts.mapNotNull { (packageName, text) ->
        val profile = ProfileCodec.profile(text) ?: return@mapNotNull null
        val app = first[packageName]
        ProfileEntry(packageName, app?.label ?: packageName, app?.component, profile)
    }.sortedWith { a, b -> order.compare(AppEntry(a.packageName, a.label), AppEntry(b.packageName, b.label)) }
}

/** The row of [packageName] in [entries], or 0. */
fun profileRow(entries: List<ProfileEntry>, packageName: String): Int =
    entries.indexOfFirst { it.packageName == packageName }.coerceAtLeast(0)

/** The editor of one app profile: its package, the label of the app and the state of the editor. */
data class ProfileSession(val packageName: String, val label: String, val state: ProfileEditorState)

/** The section "App profiles": the focus, and the editor while it is open. */
data class ProfilesState(val focus: MenuFocus, val session: ProfileSession? = null)

/** What the page stores after an action: a save or a remove closes the editor. */
sealed interface ProfilesEffect {
    data class Save(val packageName: String, val profile: AppProfile) : ProfilesEffect

    data class Remove(val packageName: String) : ProfilesEffect
}

data class ProfilesHandled(val state: ProfilesState, val outcome: Outcome, val effect: ProfilesEffect? = null)

/** The actions that the editor leaves to the Hub: it moves the page, or has no use here. */
private val hubActions = setOf(Action.Home, Action.Library, Action.Settings, Action.Secondary, Action.Options)

/** The answer of the section to an action. [open] builds the editor of an entry of the list. */
fun handleProfiles(
    action: Action,
    state: ProfilesState,
    entries: List<ProfileEntry>,
    open: (ProfileEntry) -> ProfileSession,
): ProfilesHandled {
    val session = state.session
    if (session != null) return handleEditor(action, state, session)

    val sections = Section.entries.size
    val from = FocusMenu.clamp(state.focus, sections, entries.size)
    fun to(focus: MenuFocus, outcome: Outcome) = ProfilesHandled(ProfilesState(focus), outcome)

    return when (action) {
        Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight -> {
            val focus = FocusMenu.move(from, sections, entries.size, action).focus
            to(focus, if (focus != from) Outcome.Moved else Outcome.Silent)
        }
        Action.Confirm -> if (from.inContent) {
            ProfilesHandled(ProfilesState(from, open(entries[from.row])), Outcome.Confirmed)
        } else {
            val focus = FocusMenu.move(from, sections, entries.size, action).focus
            to(focus, if (focus != from) Outcome.Confirmed else Outcome.NotHandled)
        }
        // In the menu, back keeps the default of the Hub: it closes the page.
        Action.Back -> if (from.inContent) to(from.copy(inContent = false), Outcome.Closed) else to(from, Outcome.NotHandled)
        else -> to(from, Outcome.NotHandled)
    }
}

private fun handleEditor(action: Action, state: ProfilesState, session: ProfileSession): ProfilesHandled = when (action) {
    // Back drops the changes of the editor and shows the list.
    Action.Back -> ProfilesHandled(ProfilesState(state.focus.copy(inContent = true)), Outcome.Closed)
    in hubActions -> ProfilesHandled(state, Outcome.NotHandled)
    else -> afterEditor(state, session, ProfileEditorModel.handle(session.state, action))
}

private fun afterEditor(state: ProfilesState, session: ProfileSession, handled: EditorHandled): ProfilesHandled {
    val effect = when (val effect = handled.effect) {
        is EditorEffect.Save -> ProfilesEffect.Save(session.packageName, effect.profile)
        EditorEffect.Remove -> ProfilesEffect.Remove(session.packageName)
        null -> null
    }
    val next = if (effect == null) {
        ProfilesState(state.focus, session.copy(state = handled.state))
    } else {
        ProfilesState(state.focus.copy(inContent = true))
    }
    return ProfilesHandled(next, handled.outcome, effect)
}

/** A touch on the row [row] of the list: the focus goes to it, and it confirms. */
fun ProfilesState.tapRow(row: Int, entries: List<ProfileEntry>, open: (ProfileEntry) -> ProfileSession): ProfilesHandled =
    if (session != null || row !in entries.indices) {
        ProfilesHandled(this, Outcome.Silent)
    } else {
        handleProfiles(Action.Confirm, copy(focus = focus.copy(inContent = true, row = row)), entries, open)
    }

/** A touch on the row [row] of the editor: a change of [step] places. */
fun ProfilesState.tapChange(row: Int, step: Int): ProfilesHandled {
    val session = session ?: return ProfilesHandled(this, Outcome.Silent)
    val results = session.state.tapChange(row, step)
    val last = results.lastOrNull() ?: return ProfilesHandled(this, Outcome.Silent)
    return ProfilesHandled(copy(session = session.copy(state = last.state)), last.outcome)
}

/** A touch on a button row of the editor. */
fun ProfilesState.tapConfirm(row: Int): ProfilesHandled {
    val session = session ?: return ProfilesHandled(this, Outcome.Silent)
    val handled = session.state.tapConfirm(row) ?: return ProfilesHandled(this, Outcome.Silent)
    return afterEditor(this, session, handled)
}

enum class ProfilesLegend(val action: Action, val text: Int) {
    Select(Action.Confirm, R.string.devicepage_legend_select),
    Edit(Action.Confirm, R.string.devicepage_legend_edit),
    Back(Action.Back, R.string.devicepage_legend_back),
}

/** The actions that work in the list. The editor shows its own legend. */
fun profilesLegend(state: ProfilesState, rows: Int): List<ProfilesLegend> {
    if (state.session != null) return emptyList()
    val focus = FocusMenu.clamp(state.focus, Section.entries.size, rows)
    val first = when {
        focus.inContent -> ProfilesLegend.Edit
        rows > 0 -> ProfilesLegend.Select
        else -> null
    }
    return listOfNotNull(first, ProfilesLegend.Back)
}
