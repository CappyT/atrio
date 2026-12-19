package sh.cappyt.atrio.overlay

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import sh.cappyt.atrio.R
import sh.cappyt.atrio.design.BarTexts
import sh.cappyt.atrio.device.DeviceState
import sh.cappyt.atrio.input.Action

class OverlayScreenTest {
    // Legend of the session panel, for each panel in focus

    @Test
    fun withTheSessionPanelInFocusTheLegendNamesTheDevicePanelAndClose() {
        assertEquals(
            listOf(
                LegendSpec(Action.Library, R.string.overlay_legend_device),
                LegendSpec(Action.Back, R.string.panel_legend_close),
            ),
            legendSpecs(OverlayPanel.Session),
        )
    }

    @Test
    fun withTheDevicePanelInFocusTheLegendNamesTheSessionPanelOnly() {
        assertEquals(listOf(LegendSpec(Action.Home, R.string.overlay_legend_session)), legendSpecs(OverlayPanel.Device))
    }

    // Record row

    @Test
    fun theRecordRowOffersToRecordWithNoRecording() {
        assertEquals("Record", recordRowText(null, "Record", "Stop recording").label)
    }

    @Test
    fun theRecordRowOffersToStopAndShowsNoTimeDuringARecording() {
        assertEquals("Stop recording", recordRowText(120_000, "Record", "Stop recording").label)
    }

    // Texts of the bar

    private val readings = DeviceState(
        frameRate = 60,
        cpuLoad = 34,
        memoryUsed = 3.14,
        cpuTemperature = 41.2,
        power = -6.2,
    )

    @Test
    fun theBarTextsFollowTheReadings() {
        assertEquals(
            BarTexts("60 fps", "34%", "3.1 GB", "41°", "6.2 W", "21:47"),
            barTexts(readings, "21:47", Locale.US),
        )
    }

    @Test
    fun theDecimalMarkIsTheOneOfTheLocale() {
        val texts = barTexts(readings, "21:47", Locale.ITALY)
        assertEquals("3,1 GB", texts.memoryUsed)
        assertEquals("6,2 W", texts.power)
    }

    @Test
    fun aReadingThatIsNullHasNoText() {
        assertEquals(BarTexts(clock = "21:47"), barTexts(DeviceState(), "21:47", Locale.US))
    }
}
