package sh.cappyt.atrio.design

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class CommandGlyphTest {
    @Test
    fun `each glyph name gives its glyph`() {
        val glyphs = mapOf(
            "terminal" to Glyphs.Terminal,
            "shield" to Glyphs.Shield,
            "sync" to Glyphs.Sync,
            "power" to Glyphs.Power,
            "network" to Glyphs.Network,
            "speaker" to Glyphs.Speaker,
            "screen" to Glyphs.Screen,
            "rocket" to Glyphs.Rocket,
        )
        for ((name, glyph) in glyphs) assertSame(glyph, commandGlyph(name), name)
        assertEquals(8, glyphs.values.toSet().size)
    }

    @Test
    fun `a name that is not in the set gives the terminal glyph`() {
        assertSame(Glyphs.Terminal, commandGlyph("globe"))
        assertSame(Glyphs.Terminal, commandGlyph(""))
        assertSame(Glyphs.Terminal, commandGlyph("Power"))
    }
}
