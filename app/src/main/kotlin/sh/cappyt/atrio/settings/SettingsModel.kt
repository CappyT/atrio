package sh.cappyt.atrio.settings

import sh.cappyt.atrio.R
import sh.cappyt.atrio.apps.AppEntry
import sh.cappyt.atrio.apps.labelOrder
import sh.cappyt.atrio.backdrop.BACKDROP_LANDSCAPE
import sh.cappyt.atrio.backdrop.BACKDROP_WALLPAPER
import sh.cappyt.atrio.icons.IconPack
import sh.cappyt.atrio.icons.IconSource
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.FocusMenu
import sh.cappyt.atrio.input.MenuFocus
import sh.cappyt.atrio.input.Outcome
import sh.cappyt.atrio.setup.SetupResult
import sh.cappyt.atrio.store.HubState

enum class Section(val title: Int) {
    Backdrop(R.string.settings_section_backdrop),
    Icons(R.string.settings_section_icons),
    Feedback(R.string.settings_section_feedback),
    Overlay(R.string.settings_overlay),
    Hidden(R.string.settings_section_hidden),
    About(R.string.settings_section_about),
}

/** A text of a row: a string resource of Atrio, or a name that comes from the device. */
sealed interface RowText {
    data class Res(val id: Int) : RowText
    data class Plain(val text: String) : RowText
}

sealed interface RowAction {
    data class SetBackdrop(val mode: String) : RowAction
    data class SetIconPack(val packageName: String) : RowAction
    data class PickImage(val component: String) : RowAction
    data class RemoveImage(val component: String) : RowAction
    data class SetSounds(val on: Boolean) : RowAction
    data class SetHaptics(val on: Boolean) : RowAction
    data class SetReadingsOverApps(val on: Boolean) : RowAction
    data class SetHomeProtection(val on: Boolean) : RowAction
    data object TurnOnService : RowAction
    data class SwitchGameAssistant(val on: Boolean) : RowAction
    data class Unhide(val component: String) : RowAction
    data object TakeHomeRole : RowAction
}

/**
 * One option row. [icon] is the launch component of the app that the row names. [confirm] and [options] are
 * what the two buttons do on the row: a row with neither only shows its value.
 */
data class SettingsRow(
    val key: String,
    val label: RowText,
    val value: RowText? = null,
    val switch: Boolean? = null,
    val icon: String? = null,
    val confirm: RowAction? = null,
    val options: RowAction? = null,
)

/**
 * What the rows show. [rootAvailable] and [homeHeld] are null until the page knows them. [gameAssistant] is null when
 * Game Assistant is not installed.
 */
class SettingsInput(
    val state: HubState = HubState(),
    val apps: List<AppEntry> = emptyList(),
    val hidden: List<AppEntry> = emptyList(),
    val packs: List<IconPack> = emptyList(),
    val sources: Map<String, IconSource> = emptyMap(),
    val version: String = "",
    val rootAvailable: Boolean? = null,
    val homeHeld: Boolean? = null,
    val overlayOn: Boolean = false,
    val gameAssistant: Boolean? = null,
)

/** Every app of the three lists, by name: the list of the icons section. */
fun everyApp(pinned: List<AppEntry>, library: List<AppEntry>, hidden: List<AppEntry>): List<AppEntry> =
    (pinned + library + hidden).sortedWith(labelOrder())

/** The selected pack while it is installed, else null. */
fun activePack(selected: String, packs: List<IconPack>): IconPack? = packs.firstOrNull { it.packageName == selected }

/** The `icon_pack` value after [selected] in the cycle of none and each installed pack. */
fun nextIconPack(selected: String, packs: List<IconPack>): String {
    val choices = listOf("") + packs.map { it.packageName }
    return choices[(choices.indexOf(selected).coerceAtLeast(0) + 1) % choices.size]
}

fun sourceName(source: IconSource): Int = when (source) {
    IconSource.Owner -> R.string.settings_source_owner
    IconSource.Monochrome -> R.string.settings_source_app
    IconSource.Pack -> R.string.settings_source_pack
    IconSource.Silhouette -> R.string.settings_source_silhouette
}

fun rows(section: Section, input: SettingsInput): List<SettingsRow> = when (section) {
    Section.Backdrop -> backdropRows(input.state)
    Section.Icons -> iconRows(input)
    Section.Feedback -> feedbackRows(input.state)
    Section.Overlay -> overlayRows(input)
    Section.Hidden -> input.hidden.map {
        SettingsRow(it.component, RowText.Plain(it.label), icon = it.component, confirm = RowAction.Unhide(it.component))
    }
    Section.About -> aboutRows(input)
}

private fun backdropRows(state: HubState): List<SettingsRow> {
    val wallpaper = state.backdrop == BACKDROP_WALLPAPER
    fun row(mode: String, label: Int, inUse: Boolean) = SettingsRow(
        key = mode,
        label = RowText.Res(label),
        value = if (inUse) RowText.Res(R.string.settings_backdrop_in_use) else null,
        confirm = RowAction.SetBackdrop(mode),
    )
    return listOf(
        row(BACKDROP_LANDSCAPE, R.string.settings_backdrop_landscape, !wallpaper),
        row(BACKDROP_WALLPAPER, R.string.settings_backdrop_wallpaper, wallpaper),
    )
}

private fun iconRows(input: SettingsInput): List<SettingsRow> {
    val pack = SettingsRow(
        key = "icon_pack",
        label = RowText.Res(R.string.settings_icon_pack),
        value = activePack(input.state.iconPack, input.packs)?.let { RowText.Plain(it.label) }
            ?: RowText.Res(R.string.settings_icon_pack_none),
        confirm = if (input.packs.isEmpty()) null else RowAction.SetIconPack(nextIconPack(input.state.iconPack, input.packs)),
    )
    return listOf(pack) + input.apps.map { app ->
        val source = input.sources[app.component]
        SettingsRow(
            key = app.component,
            label = RowText.Plain(app.label),
            value = source?.let { RowText.Res(sourceName(it)) },
            icon = app.component,
            confirm = RowAction.PickImage(app.component),
            options = if (source == IconSource.Owner) RowAction.RemoveImage(app.component) else null,
        )
    }
}

private fun feedbackRows(state: HubState) = listOf(
    SettingsRow("sounds", RowText.Res(R.string.settings_sounds), switch = state.sounds, confirm = RowAction.SetSounds(!state.sounds)),
    SettingsRow("haptics", RowText.Res(R.string.settings_haptics), switch = state.haptics, confirm = RowAction.SetHaptics(!state.haptics)),
)

private fun overlayRows(input: SettingsInput): List<SettingsRow> {
    val state = input.state
    return listOfNotNull(
        SettingsRow(
            key = "readings_over_apps",
            label = RowText.Res(R.string.settings_readings_over_apps),
            switch = state.readingsOverApps,
            confirm = RowAction.SetReadingsOverApps(!state.readingsOverApps),
        ),
        SettingsRow(
            key = "home_protection",
            label = RowText.Res(R.string.settings_home_protection),
            switch = state.homeProtection == true,
            confirm = RowAction.SetHomeProtection(state.homeProtection != true),
        ),
        SettingsRow(
            key = "overlay_service",
            label = RowText.Res(R.string.settings_overlay_service),
            value = RowText.Res(if (input.overlayOn) R.string.settings_overlay_on else R.string.settings_overlay_off),
            confirm = if (input.overlayOn) null else RowAction.TurnOnService,
        ),
        input.gameAssistant?.let { on ->
            SettingsRow(
                key = "game_assistant",
                label = RowText.Res(R.string.settings_game_assistant),
                switch = on,
                confirm = RowAction.SwitchGameAssistant(!on),
            )
        },
    )
}

private fun aboutRows(input: SettingsInput) = listOf(
    SettingsRow("version", RowText.Res(R.string.settings_version), RowText.Plain(input.version)),
    SettingsRow(
        key = "root",
        label = RowText.Res(R.string.settings_root_helper),
        value = input.rootAvailable?.let {
            RowText.Res(if (it) R.string.settings_root_available else R.string.settings_root_not_available)
        },
    ),
    homeRoleRow(input.homeHeld),
    SettingsRow("font", RowText.Res(R.string.settings_font), RowText.Res(R.string.settings_font_value)),
)

fun homeRoleRow(held: Boolean?) = SettingsRow(
    key = "home",
    label = RowText.Res(R.string.settings_home_app),
    value = held?.let { RowText.Res(if (it) R.string.settings_home_atrio else R.string.settings_home_other) },
    // While Atrio holds the role, the steps would change nothing.
    confirm = if (held == true) null else RowAction.TakeHomeRole,
)

/** What the page does after the home role steps: a message to show and a dialog to start, or nothing. */
data class RoleStep<D>(val message: Int? = null, val dialog: D? = null)

fun <D> roleStep(result: SetupResult<D>): RoleStep<D> = when (result) {
    is SetupResult.NeedsDialog -> RoleStep(result.message, result.dialog)
    SetupResult.Skipped, SetupResult.AlreadyHeld, SetupResult.TakenThroughHelper -> RoleStep()
}

/** The store after [action]. An action that does not write the store leaves it as it is. */
fun HubState.after(action: RowAction): HubState = when (action) {
    is RowAction.SetBackdrop -> copy(backdrop = action.mode)
    is RowAction.SetIconPack -> copy(iconPack = action.packageName)
    is RowAction.SetSounds -> copy(sounds = action.on)
    is RowAction.SetHaptics -> copy(haptics = action.on)
    is RowAction.SetReadingsOverApps -> copy(readingsOverApps = action.on)
    is RowAction.SetHomeProtection -> copy(homeProtection = action.on)
    is RowAction.Unhide -> unhide(action.component)
    is RowAction.PickImage, is RowAction.RemoveImage, RowAction.TakeHomeRole, RowAction.TurnOnService,
    is RowAction.SwitchGameAssistant,
    -> this
}

enum class LegendItem(val action: Action, val text: Int) {
    Open(Action.Confirm, R.string.settings_legend_open),
    Change(Action.Confirm, R.string.settings_legend_change),
    Show(Action.Confirm, R.string.settings_legend_show),
    TurnOn(Action.Confirm, R.string.settings_overlay_turn_on),
    AssistantOn(Action.Confirm, R.string.settings_game_assistant_turn_on),
    AssistantOff(Action.Confirm, R.string.settings_game_assistant_turn_off),
    RemoveImage(Action.Options, R.string.settings_legend_remove_image),
    Back(Action.Back, R.string.settings_legend_back),
}

/** The actions that work with [focus] on [rows], the rows of the section in focus. */
fun legend(focus: MenuFocus, rows: List<SettingsRow>): List<LegendItem> {
    val row = if (focus.inContent) rows.getOrNull(focus.row) else null
    return listOfNotNull(
        LegendItem.Open.takeIf { !focus.inContent && rows.isNotEmpty() },
        row?.confirm?.let {
            when (it) {
                is RowAction.Unhide -> LegendItem.Show
                RowAction.TurnOnService -> LegendItem.TurnOn
                is RowAction.SwitchGameAssistant -> if (it.on) LegendItem.AssistantOn else LegendItem.AssistantOff
                else -> LegendItem.Change
            }
        },
        LegendItem.RemoveImage.takeIf { row?.options != null },
        LegendItem.Back,
    )
}

/** The answer of the page to an action: the new focus, the outcome, and the row action to run. */
data class Handled(val focus: MenuFocus, val outcome: Outcome, val run: RowAction? = null)

fun handle(action: Action, focus: MenuFocus, rows: List<SettingsRow>, sections: Int = Section.entries.size): Handled {
    val from = FocusMenu.clamp(focus, sections, rows.size)
    val row = if (from.inContent) rows[from.row] else null
    return when (action) {
        Action.MoveUp, Action.MoveDown, Action.MoveLeft, Action.MoveRight -> {
            val to = FocusMenu.move(from, sections, rows.size, action).focus
            Handled(to, if (to != from) Outcome.Moved else Outcome.Silent)
        }
        Action.Confirm -> when {
            row == null -> {
                val to = FocusMenu.move(from, sections, rows.size, action).focus
                Handled(to, if (to != from) Outcome.Confirmed else Outcome.NotHandled)
            }
            row.confirm != null -> Handled(from, Outcome.Confirmed, row.confirm)
            else -> Handled(from, Outcome.NotHandled)
        }
        Action.Options -> row?.options?.let { Handled(from, Outcome.Confirmed, it) } ?: Handled(from, Outcome.NotHandled)
        // In the menu, back keeps the default of the Hub: it closes the page.
        Action.Back -> if (from.inContent) Handled(from.copy(inContent = false), Outcome.Closed) else Handled(from, Outcome.NotHandled)
        else -> Handled(from, Outcome.NotHandled)
    }
}

/**
 * The focus after the rows of the section changed from [before] to [after], both as row keys. The focus
 * stays on its row when the row is still there, and else on the row that took its place.
 */
fun refocus(focus: MenuFocus, before: List<String>?, after: List<String>, sections: Int = Section.entries.size): MenuFocus {
    val kept = before?.getOrNull(focus.row)?.let(after::indexOf)?.takeIf { focus.inContent && it >= 0 }
    return FocusMenu.clamp(if (kept != null) focus.copy(row = kept) else focus, sections, after.size)
}
