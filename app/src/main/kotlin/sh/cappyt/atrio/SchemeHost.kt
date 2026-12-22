package sh.cappyt.atrio

import android.content.Context
import sh.cappyt.atrio.schemes.ElementKind
import sh.cappyt.atrio.schemes.SchemeInputs
import sh.cappyt.atrio.schemes.SchemeRow
import sh.cappyt.atrio.schemes.SchemeTexts

/** The texts of the scheme editor. */
internal object SchemeHost {
    fun inputText(context: Context): (String) -> String = { name ->
        when (name) {
            SchemeInputs.LeftStick -> context.getString(R.string.scheme_left_stick)
            SchemeInputs.RightStick -> context.getString(R.string.scheme_right_stick)
            "UP" -> context.getString(R.string.scheme_dpad, context.getString(R.string.scheme_up))
            "DOWN" -> context.getString(R.string.scheme_dpad, context.getString(R.string.scheme_down))
            "LEFT" -> context.getString(R.string.scheme_dpad, context.getString(R.string.scheme_left))
            "RIGHT" -> context.getString(R.string.scheme_dpad, context.getString(R.string.scheme_right))
            else -> name
        }
    }

    /** The marker of a stick has one letter: its whole name would cover the markers near it. */
    fun markerText(context: Context): (String) -> String {
        val full = inputText(context)
        return { name ->
            when (name) {
                SchemeInputs.LeftStick -> "L"
                SchemeInputs.RightStick -> "R"
                else -> full(name)
            }
        }
    }

    fun texts(context: Context, appLabel: String): SchemeTexts = SchemeTexts(
        appLabel = appLabel,
        tag = context.getString(R.string.scheme_title),
        notice = context.getString(R.string.scheme_needs_off),
        confirm = context.getString(R.string.devicepage_legend_select),
        back = context.getString(R.string.devicepage_legend_back),
        on = context.getString(R.string.scheme_on),
        off = context.getString(R.string.scheme_off),
        directions = listOf(R.string.scheme_up, R.string.scheme_down, R.string.scheme_left, R.string.scheme_right)
            .map(context::getString),
        input = inputText(context),
        element = { input, kind -> context.getString(R.string.scheme_element, input, context.getString(kindText(kind))) },
        builtIn = { context.getString(R.string.scheme_built_in, it) },
        row = { context.getString(rowText(it)) },
    )

    private fun kindText(kind: ElementKind): Int = when (kind) {
        ElementKind.Tap -> R.string.scheme_kind_tap
        ElementKind.Swipe -> R.string.scheme_kind_swipe
        ElementKind.Stick -> R.string.scheme_kind_stick
        ElementKind.Other -> R.string.scheme_kind_other
    }

    private fun rowText(row: SchemeRow): Int = when (row) {
        SchemeRow.Switch -> R.string.scheme_state
        SchemeRow.AddTap -> R.string.scheme_add_tap
        SchemeRow.AddSwipe -> R.string.scheme_add_swipe
        SchemeRow.AddStick -> R.string.scheme_add_stick
        SchemeRow.Save -> R.string.scheme_save
        SchemeRow.Remove -> R.string.scheme_remove
        SchemeRow.Input -> R.string.scheme_input
        SchemeRow.Direction -> R.string.scheme_direction
        SchemeRow.Length -> R.string.scheme_length
        SchemeRow.Size -> R.string.scheme_size
        SchemeRow.Place -> R.string.scheme_place
        SchemeRow.RemoveElement -> R.string.scheme_remove_element
        is SchemeRow.Item, is SchemeRow.BuiltIn -> error("the row $row has a label of its own")
    }
}
