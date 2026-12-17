package sh.cappyt.atrio.icons

import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParserException
import java.io.StringReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AppFilterTest {
    private fun parse(xml: String) = parseAppFilter(KXmlParser().apply { setInput(StringReader(xml)) })

    @Test
    fun validFileMapsEachComponentToItsDrawable() {
        val map = parse(
            """<?xml version="1.0" encoding="utf-8"?>
            <resources>
              <iconback img1="back"/>
              <item component="ComponentInfo{org.ppsspp.ppsspp/org.ppsspp.ppsspp.PpssppActivity}" drawable="ppsspp"/>
              <item component="ComponentInfo{com.a/com.a.Main}" drawable="a"/>
              <calendar component="ComponentInfo{com.cal/com.cal.Main}" prefix="cal_"/>
            </resources>""",
        )
        assertEquals(
            mapOf("org.ppsspp.ppsspp/org.ppsspp.ppsspp.PpssppActivity" to "ppsspp", "com.a/com.a.Main" to "a"),
            map,
        )
    }

    @Test
    fun bothEntryFormsGiveTheSameKey() {
        val wrapped = parse("""<resources><item component="ComponentInfo{com.a/com.a.Main}" drawable="x"/></resources>""")
        val plain = parse("""<resources><item component="com.a/com.a.Main" drawable="x"/></resources>""")
        assertEquals(mapOf("com.a/com.a.Main" to "x"), wrapped)
        assertEquals(wrapped, plain)
    }

    @Test
    fun relativeClassNameIsExpanded() {
        val map = parse("""<resources><item component="ComponentInfo{com.a/.Main}" drawable="x"/></resources>""")
        assertEquals(mapOf("com.a/com.a.Main" to "x"), map)
    }

    @Test
    fun itemsWithoutAUsableComponentOrDrawableAreSkipped() {
        val map = parse(
            """<resources>
              <item component=":LAUNCHER_ACTION" drawable="x"/>
              <item component="ComponentInfo{com.a/}" drawable="x"/>
              <item component="ComponentInfo{com.b/com.b.Main}"/>
              <item drawable="x"/>
              <item component="ComponentInfo{com.c/com.c.Main}" drawable="c"/>
            </resources>""",
        )
        assertEquals(mapOf("com.c/com.c.Main" to "c"), map)
    }

    @Test
    fun firstEntryOfAComponentWins() {
        val map = parse(
            """<resources>
              <item component="com.a/com.a.Main" drawable="first"/>
              <item component="com.a/com.a.Main" drawable="second"/>
            </resources>""",
        )
        assertEquals(mapOf("com.a/com.a.Main" to "first"), map)
    }

    @Test
    fun fileWithoutItemsGivesAnEmptyMap() {
        assertEquals(emptyMap(), parse("<resources/>"))
    }

    @Test
    fun brokenFileThrows() {
        assertFailsWith<XmlPullParserException> {
            parse("""<resources><item component="com.a/com.a.Main" drawable="x"></resources>""")
        }
        assertFailsWith<XmlPullParserException> { parse("""<resources><item component="com.a/com.a.Main" drawable="x"/>""") }
    }
}
