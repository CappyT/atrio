package sh.cappyt.atrio.root

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RootWireTest {
    private fun parse(text: String) = parseReply(text.encodeToByteArray())

    @Test
    fun wrapperIsTheMeasuredCommand() {
        assertEquals(
            "o=\$({ id -u; } 2>&1); c=\$?; s=\$(printf '\\036'); echo \"\$c|\${o//\$'\\n'/\$s}\"",
            wrap("id -u"),
        )
    }

    @Test
    fun wrapperAdds67Bytes() {
        assertEquals(67, wrap("x").length - 1)
    }

    @Test
    fun aCommandOfTheLimitFitsAndOneByteMoreDoesNot() {
        assertTrue(fitsTheHelper(wrap("a".repeat(188))))
        assertFalse(fitsTheHelper(wrap("a".repeat(189))))
    }

    @Test
    fun theLimitCountsBytesNotCharacters() {
        assertTrue(fitsTheHelper(wrap("è".repeat(94))))
        assertFalse(fitsTheHelper(wrap("è".repeat(95))))
    }

    @Test
    fun parsesLinesAndExitCode() {
        assertEquals(RootResult.Output(listOf("a", "b", "c"), 0), parse("0|a\u001eb\u001ec\n"))
    }

    @Test
    fun parsesAnExitCodeWithNoOutput() {
        assertEquals(RootResult.Output(emptyList(), 3), parse("3|\n"))
    }

    @Test
    fun keepsABarInTheOutput() {
        assertEquals(RootResult.Output(listOf("a|b", "|c|"), 1), parse("1|a|b\u001e|c|\n"))
    }

    @Test
    fun keepsAnEmptyLineBetweenTwoLines() {
        assertEquals(RootResult.Output(listOf("a", "", "b"), 0), parse("0|a\u001e\u001eb\n"))
    }

    @Test
    fun acceptsAReplyWithoutTheFinalNewline() {
        assertEquals(RootResult.Output(listOf("x"), 0), parse("0|x"))
    }

    @Test
    fun rejectsAReplyWithoutABar() {
        assertNull(parse("0 a b\n"))
    }

    @Test
    fun rejectsAnEmptyReply() {
        assertNull(parse(""))
        assertNull(parse("\n"))
        assertNull(parseReply(null))
    }

    @Test
    fun rejectsAnExitCodeThatIsNotANumber() {
        assertNull(parse("x|a\n"))
        assertNull(parse("|a\n"))
    }
}
