package sh.cappyt.atrio.schemes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sh.cappyt.atrio.profiles.EditorRowKind

class SchemeEditorBindingTest {
    private val texts = SchemeTexts(
        appLabel = "Game", tag = "Touch scheme", notice = "notice", confirm = "Select", back = "Back", on = "On", off = "Off",
        directions = listOf("Up", "Down", "Left", "Right"),
        input = { "<$it>" }, element = { input, kind -> "$input $kind" }, builtIn = { "Use $it" }, row = { it.toString() },
    )

    private fun state(vararg elements: SchemeElement) = SchemeEditorModel.start(TouchScheme(elements.toList()), stored = false)

    private fun open(element: SchemeElement) = state(element).copy(page = SchemePage.Element(0), focus = SchemeRow.Input)

    @Test
    fun theListNamesEachElementAndDimsWhatDoesNotWork() {
        val built = listOf(BuiltInScheme("Arena", TouchScheme.Empty))
        val view = SchemeEditorModel.withBuiltIns(state(SchemeElement.swipe("B")), built).copy(focus = SchemeRow.Item(0))
            .view(texts, active = false)
        assertEquals(listOf("Switch", "<B> Swipe", "AddTap", "AddSwipe", "AddStick", "Use Arena", "Save"), view.rows.map { it.label })
        assertEquals(1, view.focused)
        assertFalse(view.serviceOn)
        val empty = state().view(texts, active = true)
        assertTrue(empty.serviceOn)
        assertFalse(assertIs<EditorRowKind.Button>(empty.rows.last().kind).enabled)
        assertEquals(0, assertIs<EditorRowKind.Segment>(empty.rows.first().kind).index)
    }

    @Test
    fun anElementShowsItsValues() {
        val swipe = open(SchemeElement.swipe("B").copy(type = SchemeTypes.SwipeLeft, width = 300)).view(texts, active = true).rows
        val input = assertIs<EditorRowKind.Segment>(swipe[0].kind)
        assertEquals("<B>", input.choices[input.index])
        assertEquals(2, assertIs<EditorRowKind.Segment>(swipe[1].kind).index)
        val length = assertIs<EditorRowKind.Slider>(swipe[2].kind)
        assertEquals(listOf(28, 28, "300"), listOf(length.place, length.last, length.text))

        val size = assertIs<EditorRowKind.Slider>(open(SchemeElement.stick("LEFT_JOYSTICK").copy(radius = 1879)).view(texts, true).rows[1].kind)
        assertEquals(listOf(5, 16, "19%"), listOf(size.place, size.last, size.text))
        val small = assertIs<EditorRowKind.Slider>(open(SchemeElement.stick("LEFT_JOYSTICK").copy(radius = 0)).view(texts, true).rows[1].kind)
        assertEquals(0, small.place)
    }

    @Test
    fun aTapStepsTheRowThatItHits() {
        val steps = open(SchemeElement.swipe("B")).tapChange(2, 3)
        assertEquals(listOf(60, 70, 80), steps.map { it.state.scheme.elements[0].width })
        assertEquals(SchemeRow.Length, steps.last().state.focus)
        assertEquals(40, open(SchemeElement.swipe("B")).tapChange(2, -1).last().state.scheme.elements[0].width)
        assertEquals(emptyList(), open(SchemeElement.swipe("B")).tapChange(9, 1))
    }

    @Test
    fun aTapBelowAValueBetweenTwoStepsReachesThePlaceThatItHits() {
        fun size(radius: Int, step: Int) = open(SchemeElement.stick("LEFT_JOYSTICK").copy(radius = radius)).tapChange(1, step)
            .last().state.scheme.elements[0].radius
        assertEquals(1500, size(1879, -1))
        assertEquals(2000, size(1879, 1))
        assertEquals(1250, size(1500, -1))
    }

    @Test
    fun aTapOnAButtonConfirmsIt() {
        assertEquals(SchemePage.Element(0), state(SchemeElement.tap("A")).tapConfirm(1)?.state?.page)
        assertEquals(SchemePage.List, open(SchemeElement.tap("A")).tapConfirm(2)?.state?.page)
        assertNull(state().tapConfirm(20))
    }
}
