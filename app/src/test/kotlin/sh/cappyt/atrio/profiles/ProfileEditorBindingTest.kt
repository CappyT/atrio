package sh.cappyt.atrio.profiles

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileEditorBindingTest {
    private val choices = mapOf(
        ProfileValue.Performance to listOf(0, 1, 2),
        ProfileValue.FanMode to listOf(0, 1, 4, 5, 6),
        ProfileValue.RefreshRate to listOf(60, 120),
        ProfileValue.ControllerStyle to listOf(0, 1),
        ProfileValue.TriggerMode to listOf(0, 1, 2),
    )
    private val device = mapOf(
        ProfileValue.Performance to 1,
        ProfileValue.FanMode to 4,
        ProfileValue.FanSpeed to 40,
        ProfileValue.RefreshRate to 120,
        ProfileValue.ControllerStyle to 0,
        ProfileValue.TriggerMode to 2,
    )
    private val texts = ProfileEditorTexts(
        appLabel = "Dolphin",
        tag = "Profilo app",
        serviceNotice = "needs service",
        keep = "Non cambiare",
        save = "Salva profilo",
        remove = "Rimuovi profilo",
        confirm = "Conferma",
        back = "Indietro",
        rowLabel = { it.name },
        valueText = { value, n -> "${value.name}:$n" },
    )

    @Test
    fun theViewShowsTheVisibleRowsWithKeepLastAndTheFocus() {
        val view = ProfileEditorModel.start(choices, device, null).view(texts, serviceOn = true)
        assertEquals(
            listOf("Performance", "CpuLimit", "GpuLimit", "FanMode", "RefreshRate", "ControllerStyle", "TriggerMode", "Salva profilo"),
            view.rows.map { it.label },
        )
        val performance = assertIs<EditorRowKind.Segment>(view.rows[0].kind)
        assertEquals(listOf("Performance:0", "Performance:1", "Performance:2", "Non cambiare"), performance.choices)
        assertEquals(1, performance.index)
        assertEquals(0, view.focused)
        assertEquals("Dolphin", view.appLabel)
    }

    @Test
    fun anExistingProfileAddsTheRemoveRowAndTheCustomModeShowsTheSlider() {
        val profile = AppProfile(mapOf(ProfileValue.FanMode to 6, ProfileValue.FanSpeed to 40))
        val view = ProfileEditorModel.start(choices, device, profile).view(texts, serviceOn = false)
        assertEquals("Rimuovi profilo", view.rows.last().label)
        val slider = assertIs<EditorRowKind.Slider>(view.rows[4].kind)
        assertEquals(8, slider.place)
        assertEquals(20, slider.last)
        assertEquals("FanSpeed:40", slider.text)
        assertEquals(false, view.serviceOn)
    }

    @Test
    fun aTapChangeMovesTheFocusToTheRowAndStepsIt() {
        val state = ProfileEditorModel.start(choices, device, null)
        val results = state.tapChange(index = 4, step = -1)
        val last = results.last().state
        assertEquals(EditorRowId.RefreshRate, last.focus)
        val rate = last.rows.first { it.id == EditorRowId.RefreshRate }.body as EditorBody.Segment
        assertEquals(60, rate.chosen)
    }

    @Test
    fun aTapConfirmOnSaveGivesTheSaveEffect() {
        val state = ProfileEditorModel.start(choices, device, null)
        val save = state.visible.indexOfFirst { it.id == EditorRowId.Save }
        val handled = state.tapConfirm(save)
        assertIs<EditorEffect.Save>(handled?.effect)
    }

    @Test
    fun aTapOnARowThatDoesNotExistDoesNothing() {
        val state = ProfileEditorModel.start(choices, device, null)
        assertTrue(state.tapChange(index = 40, step = 1).isEmpty())
        assertNull(state.tapConfirm(40))
    }
}
