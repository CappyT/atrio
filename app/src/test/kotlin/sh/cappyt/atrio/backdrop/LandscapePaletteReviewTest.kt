package sh.cappyt.atrio.backdrop

import androidx.compose.ui.graphics.Color
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import sh.cappyt.atrio.design.ComponentColors

@OptIn(ExperimentalCoroutinesApi::class)
class LandscapePaletteReviewTest {
    @Test
    fun aNewPaletteComesAtEachMinuteBoundary() = runTest {
        val start = LocalDateTime.of(2026, 12, 17, 20, 59, 30, 250_000_000)
        val clock = { start.plusNanos(currentTime * 1_000_000) }
        val times = mutableListOf<Long>()
        backgroundScope.launch { landscapePalettes(clock).collect { times += currentTime } }
        advanceTimeBy(3 * 60_000L + 1)
        runCurrent()
        assertEquals(listOf(0L, 29_750L, 89_750L, 149_750L), times)
    }

    @Test
    fun aFixedClockGivesOnePalette() = runTest {
        val fixed = LocalDateTime.of(2026, 12, 17, 19, 0)
        val palettes = mutableListOf<LandscapePalette>()
        backgroundScope.launch { landscapePalettes { fixed }.collect { palettes += it } }
        advanceTimeBy(10 * 60_000L)
        runCurrent()
        assertEquals(listOf(Dusk), palettes)
    }

    @Test
    fun midnightKeepsTheNightPalette() = runTest {
        val start = LocalDateTime.of(2026, 12, 17, 23, 59, 59)
        val clock = { start.plusNanos(currentTime * 1_000_000) }
        val palettes = mutableListOf<LandscapePalette>()
        backgroundScope.launch { landscapePalettes(clock).collect { palettes += it } }
        advanceTimeBy(5 * 60_000L)
        runCurrent()
        assertEquals(listOf(Night), palettes)
    }

    @Test
    fun aWallpaperWithNoColoursGivesTheDefaultAccentAndAWhiteVeilInput() = runTest {
        val state = BackdropState(flowOf(BACKDROP_WALLPAPER), flowOf(null))
        assertEquals(ComponentColors(), state.colors.first())
        assertEquals(Color.White, state.veilInput.first())
        assertEquals(true, state.showsWallpaper.first())
    }

    @Test
    fun aModeChangeChangesTheAccentAndTheWallpaperFlag() = runTest {
        val mode = MutableStateFlow(BACKDROP_LANDSCAPE)
        val system = SystemColors(Color(0xFF2040C0), null, Color(0xFF2040C0))
        val state = BackdropState(mode, flowOf(system), flowOf(Dusk.colors))
        val accents = mutableListOf<Color>()
        val flags = mutableListOf<Boolean>()
        backgroundScope.launch { state.colors.collect { accents += it.accent } }
        backgroundScope.launch { state.showsWallpaper.collect { flags += it } }
        runCurrent()
        mode.value = BACKDROP_WALLPAPER
        runCurrent()
        mode.value = BACKDROP_LANDSCAPE
        runCurrent()
        assertEquals(listOf(false, true, false), flags)
        assertEquals(listOf(Dusk.accent, accentFrom(system.primary), Dusk.accent), accents)
    }
}
