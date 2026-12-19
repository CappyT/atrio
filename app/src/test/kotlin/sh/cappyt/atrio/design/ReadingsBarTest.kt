package sh.cappyt.atrio.design

import kotlin.test.Test
import kotlin.test.assertEquals

class ReadingsBarTest {
    private val all = BarTexts("60 fps", "34%", "3.1 GB", "41°", "6.2 W", "21:47")

    private fun slots(texts: BarTexts) = shownReadings(texts).map { it.slot }

    @Test
    fun sixReadingsShowInTheOrderOfTheDesign() {
        assertEquals(
            listOf(BarSlot.FrameRate, BarSlot.CpuLoad, BarSlot.MemoryUsed, BarSlot.Temperature, BarSlot.Power, BarSlot.Clock),
            slots(all),
        )
        assertEquals(listOf("60 fps", "34%", "3.1 GB", "41°", "6.2 W", "21:47"), shownReadings(all).map { it.text })
    }

    @Test
    fun aNullReadingAtTheStartIsHidden() {
        assertEquals(
            listOf(BarSlot.CpuLoad, BarSlot.MemoryUsed, BarSlot.Temperature, BarSlot.Power, BarSlot.Clock),
            slots(all.copy(frameRate = null)),
        )
    }

    @Test
    fun aNullReadingInTheMiddleIsHidden() {
        assertEquals(
            listOf(BarSlot.FrameRate, BarSlot.CpuLoad, BarSlot.Temperature, BarSlot.Power, BarSlot.Clock),
            slots(all.copy(memoryUsed = null)),
        )
    }

    @Test
    fun aNullReadingAtTheEndIsHidden() {
        assertEquals(
            listOf(BarSlot.FrameRate, BarSlot.CpuLoad, BarSlot.MemoryUsed, BarSlot.Temperature, BarSlot.Power),
            slots(all.copy(clock = null)),
        )
    }

    @Test
    fun twoHiddenReadingsKeepTheOthersInOrder() {
        assertEquals(
            listOf(BarSlot.CpuLoad, BarSlot.Temperature, BarSlot.Power, BarSlot.Clock),
            slots(all.copy(frameRate = null, memoryUsed = null)),
        )
    }

    @Test
    fun noTextGivesNoReading() {
        assertEquals(emptyList(), shownReadings(BarTexts()))
    }
}
