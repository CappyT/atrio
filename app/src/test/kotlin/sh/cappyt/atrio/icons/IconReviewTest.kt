package sh.cappyt.atrio.icons

import java.io.StringReader
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParserException

class IconReviewTest {
    private fun litBox(mask: ByteArray): IntArray {
        var left = MASK_SIZE
        var top = MASK_SIZE
        var right = -1
        var bottom = -1
        for (y in 0 until MASK_SIZE) for (x in 0 until MASK_SIZE) {
            if (mask[y * MASK_SIZE + x].toInt() and 0xFF < 128) continue
            left = minOf(left, x); right = maxOf(right, x); top = minOf(top, y); bottom = maxOf(bottom, y)
        }
        return intArrayOf(left, top, right, bottom)
    }

    @Test
    fun onePixelGlyphGrowsToTheGlyphBox() {
        val mask = ByteArray(RULE_SIZE * RULE_SIZE).also { it[RULE_SIZE * 7 + 300] = -1 }
        val (left, top, right, bottom) = litBox(glyphMask(mask, RULE_SIZE, RULE_SIZE)!!)
        assertTrue(right - left + 1 in 100..104, "width ${right - left + 1}")
        assertTrue(bottom - top + 1 in 100..104, "height ${bottom - top + 1}")
    }

    @Test
    fun thinLineKeepsItsAspectAndSitsInTheMiddle() {
        val mask = ByteArray(RULE_SIZE * RULE_SIZE)
        for (y in 0 until RULE_SIZE) for (x in 10 until 18) mask[y * RULE_SIZE + x] = -1
        val (left, top, right, bottom) = litBox(glyphMask(mask, RULE_SIZE, RULE_SIZE)!!)
        assertTrue(right - left + 1 in 1..3, "width ${right - left + 1}")
        assertTrue(bottom - top + 1 in 100..104)
        assertTrue(left in 62..64, "left $left")
    }

    @Test
    fun transparentImageGivesNoMask() {
        val pixels = IntArray(RULE_SIZE * RULE_SIZE)
        assertNull(glyphMask(silhouetteMask(pixels, RULE_SIZE, RULE_SIZE), RULE_SIZE, RULE_SIZE))
    }

    @Test
    fun faintImageUnderTheLitThresholdGivesNoMask() {
        val pixels = IntArray(RULE_SIZE * RULE_SIZE) { 0x7FFFFFFF }
        assertNull(glyphMask(silhouetteMask(pixels, RULE_SIZE, RULE_SIZE), RULE_SIZE, RULE_SIZE))
    }

    @Test
    fun oneColourSquareBecomesAFullGlyph() {
        val pixels = IntArray(RULE_SIZE * RULE_SIZE) { 0xFF3366CC.toInt() }
        val (left, top, right, bottom) = litBox(glyphMask(silhouetteMask(pixels, RULE_SIZE, RULE_SIZE), RULE_SIZE, RULE_SIZE)!!)
        assertEquals(right - left, bottom - top)
        assertTrue(right - left + 1 in 100..104)
    }

    @Test
    fun noiseImageGivesAMaskAndDoesNotThrow() {
        val random = java.util.Random(7)
        val pixels = IntArray(RULE_SIZE * RULE_SIZE) { random.nextInt() }
        assertNotNull(silhouetteMask(pixels, RULE_SIZE, RULE_SIZE))
    }

    @Test
    fun fitOfAVeryWideImageKeepsOneRow() {
        val (left, top, right, bottom) = fitInSquare(10_000, 1, RULE_SIZE)
        assertEquals(0, left)
        assertEquals(RULE_SIZE, right)
        assertEquals(1, bottom - top)
    }

    @Test
    fun fitOfAnImageWithNoSizeFillsTheSquare() {
        assertContentEquals(intArrayOf(0, 0, RULE_SIZE, RULE_SIZE), fitInSquare(-1, -1, RULE_SIZE))
    }

    private fun parse(xml: String) = parseAppFilter(KXmlParser().apply { setInput(StringReader(xml)) })

    @Test
    fun largeAppFilterParsesInReasonableTime() {
        val items = (0 until 30_000).joinToString("\n") { """<item component="ComponentInfo{p$it/p$it.Main}" drawable="d$it"/>""" }
        val start = System.nanoTime()
        val map = parse("<resources>$items</resources>")
        val millis = (System.nanoTime() - start) / 1_000_000
        assertEquals(30_000, map.size)
        assertTrue(millis < 3_000, "$millis ms")
    }

    @Test
    fun oddItemsAreSkipped() {
        val map = parse(
            """<resources>
              <item component="ComponentInfo{}" drawable="x"/>
              <item component=":LAUNCHER_ACTION_APP_DRAWER" drawable="x"/>
              <item component="ComponentInfo{com.a/}" drawable="x"/>
              <item component="ComponentInfo{com.b/com.b.Main}"/>
              <item component="ComponentInfo{com.c/com.c.Main}" drawable=""/>
              <item drawable="x"/>
              <item component="ComponentInfo{com.d/com.d.Main}" drawable="d"/>
            </resources>""",
        )
        assertEquals(mapOf("com.d/com.d.Main" to "d"), map)
    }

    @Test
    fun truncatedAppFilterThrows() {
        kotlin.test.assertFailsWith<XmlPullParserException> {
            parse("""<resources><item component="ComponentInfo{com.d/com.d.Main}" drawable="d"/>""")
        }
    }

    private class Sources : IconSources {
        val packEntered = CountDownLatch(1)
        val packRelease = CountDownLatch(1)
        var installed = setOf("pack.one", "pack.two")
        override fun owner(component: String): ByteArray? = null
        override fun monochrome(component: String): ByteArray? = null
        override fun silhouette(component: String) = byteArrayOf(9)
        override fun packInstalled(packageName: String) = packageName in installed
        override fun pack(packageName: String, component: String): ByteArray? {
            if (packageName == "pack.one" && component == APP) {
                packEntered.countDown()
                packRelease.await(5, TimeUnit.SECONDS)
            }
            return byteArrayOf(if (packageName == "pack.one") 1 else 2)
        }
    }

    @Test
    fun uninstalledPackFallsBackToTheNextSource() {
        val sources = Sources()
        val resolver = IconResolver(sources)
        assertEquals(IconSource.Pack, resolver.resolve(OTHER, "pack.two")!!.source)
        sources.installed = emptySet()
        assertEquals(IconSource.Silhouette, resolver.resolve(OTHER, "pack.two")!!.source)
    }

    // The appIcon of the dock and the icon list of the settings resolve on other threads than the pack switch.
    @Ignore("review finding 7")
    @Test
    fun maskOfTheOldPackDoesNotOutliveAPackSwitch() {
        val sources = Sources()
        val resolver = IconResolver(sources)
        val slow = thread { resolver.resolve(APP, "pack.one") }
        assertTrue(sources.packEntered.await(5, TimeUnit.SECONDS))
        resolver.resolve(OTHER, "pack.two")
        sources.packRelease.countDown()
        slow.join()
        assertContentEquals(byteArrayOf(2), resolver.resolve(APP, "pack.two")!!.mask)
    }

    private companion object {
        const val APP = "com.a/com.a.Main"
        const val OTHER = "com.o/com.o.Main"
    }
}
