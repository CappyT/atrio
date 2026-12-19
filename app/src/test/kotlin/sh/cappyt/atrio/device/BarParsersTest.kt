package sh.cappyt.atrio.device

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

class BarParsersTest {
    private val english = Locale.US
    private val italian = Locale.ITALY

    private fun parcel(counter: Long) = "Result: Parcel(%08x '....')".format(counter)

    private fun reply(cpu: String, counter: Long) = RootResult.Output(listOf(cpu, parcel(counter)), 0)

    @Test
    fun counterIsTheFirstEightHexDigits() {
        assertEquals(0x0000a1b2L, parseFrameCounter("Result: Parcel(0000a1b2 00000000 '........')"))
        assertEquals(0xfffffff0L, parseFrameCounter("Result: Parcel(fffffff0 '........')"))
    }

    @Test
    fun counterSkipsSpaceAfterThePrefix() {
        assertEquals(0x1234L, parseFrameCounter("Result: Parcel( 00001234 '........')"))
    }

    @Test
    fun aReplyThatIsNotAParcelGivesNoCounter() {
        assertNull(parseFrameCounter(null))
        assertNull(parseFrameCounter(""))
        assertNull(parseFrameCounter("service: not found"))
        assertNull(parseFrameCounter("Result: Parcel(Error: -1 'x')"))
        assertNull(parseFrameCounter("Result: Parcel(zzzzzzzz)"))
        assertNull(parseFrameCounter("Result: Parcel(12)"))
    }

    @Test
    fun frameRateIsTheCounterChangeOverTime() {
        assertEquals(60, frameRate(1000, 1060, 1.seconds))
        assertEquals(60, frameRate(1000, 1030, 500.milliseconds))
        assertEquals(0, frameRate(1000, 1000, 1.seconds))
    }

    @Test
    fun aCounterThatGoesBackGivesNoRate() {
        assertNull(frameRate(1000, 999, 1.seconds))
    }

    @Test
    fun noElapsedTimeGivesNoRate() {
        assertNull(frameRate(1000, 1060, kotlin.time.Duration.ZERO))
    }

    @Test
    fun theFirstReadGivesNoRateAndNoLoad() {
        val sampler = BarSampler(TestTimeSource())
        assertEquals(RootBarReadings(null, null), sampler.sample(reply("cpu  100 0 100 800 0 0 0 0", 5000)))
    }

    @Test
    fun theSecondReadGivesRateAndLoad() {
        val time = TestTimeSource()
        val sampler = BarSampler(time)
        sampler.sample(reply("cpu  100 0 100 800 0 0 0 0", 5000))
        time += 1.seconds
        assertEquals(
            RootBarReadings(60, 34),
            sampler.sample(reply("cpu  120 0 114 866 0 0 0 0", 5060)),
        )
    }

    @Test
    fun theRateUsesTheTimeBetweenTheReads() {
        val time = TestTimeSource()
        val sampler = BarSampler(time)
        sampler.sample(reply("cpu  1 1 1 1 1", 0))
        time += 2.seconds
        assertEquals(60, sampler.sample(reply("cpu  2 2 2 2 2", 120)).frameRate)
    }

    @Test
    fun aCounterThatGoesBackGivesNoRateForThatReadOnly() {
        val time = TestTimeSource()
        val sampler = BarSampler(time)
        sampler.sample(reply("cpu  1 1 1 1 1", 5000))
        time += 1.seconds
        assertNull(sampler.sample(reply("cpu  2 2 2 2 2", 10)).frameRate)
        time += 1.seconds
        assertEquals(60, sampler.sample(reply("cpu  3 3 3 3 3", 70)).frameRate)
    }

    @Test
    fun aFailedReadGivesBothNullAndKeepsTheLastCounters() {
        val time = TestTimeSource()
        val sampler = BarSampler(time)
        sampler.sample(reply("cpu  100 0 100 800 0 0 0 0", 1000))
        time += 1.seconds
        assertEquals(RootBarReadings(null, null), sampler.sample(RootResult.Failure(RootFailure.Busy)))
        time += 1.seconds
        assertEquals(60, sampler.sample(reply("cpu  120 0 114 866 0 0 0 0", 1120)).frameRate)
    }

    @Test
    fun cpuLoadFromTwoLines() {
        val before = parseCpuTimes("cpu  100 0 100 800 0 0 0 0")!!
        val after = parseCpuTimes("cpu  120 0 114 866 0 0 0 0")!!
        assertEquals(34, cpuLoad(before, after))
    }

    @Test
    fun iowaitCountsAsIdle() {
        val before = parseCpuTimes("cpu  0 0 0 0 0")!!
        val after = parseCpuTimes("cpu  0 0 0 50 50")!!
        assertEquals(0, cpuLoad(before, after))
    }

    @Test
    fun guestColumnsAreNotCountedTwice() {
        assertEquals(10, parseCpuTimes("cpu  10 0 0 0 0 0 0 0 10 0")!!.total)
    }

    @Test
    fun noChangeOfTheTotalGivesNoLoad() {
        val line = parseCpuTimes("cpu  100 0 100 800 0 0 0 0")!!
        assertNull(cpuLoad(line, line))
    }

    @Test
    fun aLineThatDoesNotStartWithCpuGivesNoTimes() {
        assertNull(parseCpuTimes("cpu0 100 0 100 800 0 0 0 0"))
        assertNull(parseCpuTimes("intr 1 2 3"))
        assertNull(parseCpuTimes(null))
        assertNull(parseCpuTimes("cpu  1 2 3"))
        assertNull(parseCpuTimes("cpu  a b c d e"))
    }

    @Test
    fun oneReplySplitsIntoItsTwoLines() {
        val (cpu, frames) = splitBarReply(listOf("cpu  1 2 3 4 5", "Result: Parcel(0000a1b2 '..')"))
        assertEquals("cpu  1 2 3 4 5", cpu)
        assertEquals("Result: Parcel(0000a1b2 '..')", frames)
    }

    @Test
    fun aReplyWithOneLineHasNoFrameLine() {
        val (cpu, frames) = splitBarReply(listOf("cpu  1 2 3 4 5"))
        assertNotNull(cpu)
        assertNull(frames)
        assertEquals(null to null, splitBarReply(emptyList()))
    }

    @Test
    fun frameLinesAreJoined() {
        assertEquals("a b", splitBarReply(listOf("cpu", "a", "b")).second)
    }

    @Test
    fun textsInEnglish() {
        assertEquals("60 fps", frameRateText(60))
        assertEquals("34%", cpuLoadText(34))
        assertEquals("3.1 GB", memoryText(3.14, english))
        assertEquals("41°", temperatureText(41.4))
    }

    @Test
    fun textsInItalian() {
        assertEquals("60 fps", frameRateText(60))
        assertEquals("34%", cpuLoadText(34))
        assertEquals("3,1 GB", memoryText(3.14, italian))
        assertEquals("41°", temperatureText(40.6))
    }

    @Test
    fun memoryInUseIsTotalMinusAvailableInGb() {
        val gb = 1024L * 1024 * 1024
        assertEquals(3.0, memoryUsed(12 * gb, 9 * gb))
        assertEquals("3.5 GB", memoryText(memoryUsed(12 * gb, 9 * gb - gb / 2), english))
    }

    @Test
    fun aMemoryValueThatIsNotPossibleGivesNull() {
        assertNull(memoryUsedGb(0, 0))
        assertNull(memoryUsedGb(100, 200))
        assertNull(memoryUsedGb(100, -1))
    }

    private fun memoryUsed(total: Long, available: Long): Double = memoryUsedGb(total, available)!!

    @Test
    fun aReadIsTimedAtTheMiddleOfItsCall() {
        fun reply(counter: Long) = RootResult.Output(
            listOf("cpu  1 0 0 1 0 0 0 0 0 0", "Result: Parcel(%08x    '....')".format(counter)),
            0,
        )
        val clock = TestTimeSource()
        val sampler = BarSampler(clock)
        val first = sampler.now()
        clock += 100.milliseconds
        sampler.sample(reply(6000), first)
        clock += 900.milliseconds
        val second = sampler.now()
        clock += 50.milliseconds
        val fps = assertNotNull(sampler.sample(reply(6060), second).frameRate)
        assertEquals(true, fps in 55..62, "fps $fps")
    }
}
