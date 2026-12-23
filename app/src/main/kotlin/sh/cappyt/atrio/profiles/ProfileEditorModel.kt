package sh.cappyt.atrio.profiles

import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.Outcome

enum class EditorRowId { Performance, CpuLimit, GpuLimit, FanMode, FanSpeed, RefreshRate, ControllerStyle, TriggerMode, Save, Remove }

sealed interface EditorBody {
    /** [index] is the place in [choices], and `choices.size` is "Do not change". */
    data class Segment(val value: ProfileValue, val choices: List<Int>, val index: Int) : EditorBody {
        val chosen: Int? get() = choices.getOrNull(index)
    }

    data class Slider(val value: Int) : EditorBody

    data object Button : EditorBody
}

data class EditorRow(val id: EditorRowId, val body: EditorBody, val shown: Boolean, val enabled: Boolean)

/** [rows] holds every row in order, also the ones that do not show. [focus] is always a row that shows. */
data class ProfileEditorState(val rows: List<EditorRow>, val focus: EditorRowId, val hasProfile: Boolean) {
    val visible: List<EditorRow> get() = rows.filter { it.shown }

    /** The profile that Save writes: the chosen values, and the fan speed with the custom fan mode. */
    val profile: AppProfile
        get() {
            val values = mutableMapOf<ProfileValue, Int>()
            for (row in rows) {
                val body = row.body
                if (body is EditorBody.Segment) body.chosen?.let { values[body.value] = it }
            }
            if (values[ProfileValue.FanMode] == ProfileValue.CustomFanMode) values[ProfileValue.FanSpeed] = speed
            return AppProfile(values)
        }

    val speed: Int get() = (rows.first { it.id == EditorRowId.FanSpeed }.body as EditorBody.Slider).value
}

sealed interface EditorEffect {
    data class Save(val profile: AppProfile) : EditorEffect

    data object Remove : EditorEffect
}

data class EditorHandled(val state: ProfileEditorState, val outcome: Outcome, val effect: EditorEffect? = null)

object ProfileEditorModel {
    const val SpeedStep = 5
    const val DefaultSpeed = 50

    /** The speed of the device counts only in the custom mode: in another mode the key is stale or absent, and reads 0. */
    private fun deviceSpeed(start: Map<ProfileValue, Int>): Int? =
        start[ProfileValue.FanSpeed].takeIf { start[ProfileValue.FanMode] == ProfileValue.CustomFanMode }

    private val valueRows = mapOf(
        EditorRowId.Performance to ProfileValue.Performance,
        EditorRowId.CpuLimit to ProfileValue.CpuLimit,
        EditorRowId.GpuLimit to ProfileValue.GpuLimit,
        EditorRowId.FanMode to ProfileValue.FanMode,
        EditorRowId.RefreshRate to ProfileValue.RefreshRate,
        EditorRowId.ControllerStyle to ProfileValue.ControllerStyle,
        EditorRowId.TriggerMode to ProfileValue.TriggerMode,
    )

    /**
     * The state at the start. With [existing], the rows start at its values, and the fan speed falls back to [start].
     * Without it, they start at [start]. A value that [choices] do not hold starts on "Do not change".
     */
    fun start(choices: Map<ProfileValue, List<Int>>, start: Map<ProfileValue, Int>, existing: AppProfile?): ProfileEditorState {
        val source = existing?.values ?: start
        val rows = EditorRowId.entries.map { id ->
            val value = valueRows[id]
            val body = when {
                value != null -> {
                    val list = choices[value].orEmpty()
                    EditorBody.Segment(value, list, list.indexOf(source[value]).takeIf { it >= 0 } ?: list.size)
                }
                id == EditorRowId.FanSpeed ->
                    EditorBody.Slider(snapSpeed(existing?.values?.get(ProfileValue.FanSpeed) ?: deviceSpeed(start) ?: DefaultSpeed))
                else -> EditorBody.Button
            }
            EditorRow(id, body, shown = true, enabled = true)
        }
        return refresh(ProfileEditorState(rows, EditorRowId.Performance, existing != null))
    }

    fun handle(state: ProfileEditorState, action: Action): EditorHandled {
        val visible = state.visible
        val at = visible.indexOfFirst { it.id == state.focus }.coerceAtLeast(0)
        val row = visible[at]
        val refused = EditorHandled(state, Outcome.Silent)
        fun moveTo(to: Int) = visible.getOrNull(to)?.let { EditorHandled(state.copy(focus = it.id), Outcome.Moved) } ?: refused
        return when (action) {
            Action.MoveUp -> moveTo(at - 1)
            Action.MoveDown -> moveTo(at + 1)
            Action.MoveLeft, Action.MoveRight -> {
                val direction = if (action == Action.MoveLeft) -1 else 1
                when (val body = row.body) {
                    is EditorBody.Segment -> {
                        val to = body.index + direction
                        if (to in 0..body.choices.size) {
                            EditorHandled(replace(state, row.id, body.copy(index = to)), Outcome.Confirmed)
                        } else {
                            refused
                        }
                    }
                    is EditorBody.Slider -> {
                        val to = (body.value + direction * SpeedStep).coerceIn(0, 100)
                        if (to != body.value) EditorHandled(replace(state, row.id, EditorBody.Slider(to)), Outcome.Moved) else refused
                    }
                    EditorBody.Button -> refused
                }
            }
            Action.Confirm -> when {
                row.body !is EditorBody.Button || !row.enabled -> refused
                row.id == EditorRowId.Save -> EditorHandled(state, Outcome.Confirmed, EditorEffect.Save(state.profile))
                else -> EditorHandled(state, Outcome.Confirmed, EditorEffect.Remove)
            }
            Action.Back, Action.Secondary, Action.Options -> EditorHandled(state, Outcome.NotHandled)
            else -> refused
        }
    }

    private fun snapSpeed(value: Int): Int = (Math.round(value / SpeedStep.toFloat()) * SpeedStep).coerceIn(0, 100)

    private fun replace(state: ProfileEditorState, id: EditorRowId, body: EditorBody): ProfileEditorState =
        refresh(state.copy(rows = state.rows.map { if (it.id == id) it.copy(body = body) else it }))

    /** Sets what shows and what is enabled from the chosen values, and keeps the focus on a row that shows. */
    private fun refresh(state: ProfileEditorState): ProfileEditorState {
        val custom = state.rows.firstOrNull { it.id == EditorRowId.FanMode }
            ?.let { (it.body as EditorBody.Segment).chosen == ProfileValue.CustomFanMode } == true
        val canSave = state.profile.values.isNotEmpty()
        val rows = state.rows.map {
            when (it.id) {
                EditorRowId.FanSpeed -> it.copy(shown = custom)
                EditorRowId.Save -> it.copy(enabled = canSave)
                EditorRowId.Remove -> it.copy(shown = state.hasProfile)
                else -> it
            }
        }
        val focus = if (rows.first { it.id == state.focus }.shown) state.focus else EditorRowId.FanMode
        return state.copy(rows = rows, focus = focus)
    }
}
