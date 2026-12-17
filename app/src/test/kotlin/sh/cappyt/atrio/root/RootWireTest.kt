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
            "o=\$({\nid -u\n} 2>&1); c=\$?; s=\$(printf '\\036'); printf '%s\\n' \"\$c|\${o//\$'\\n'/\$s}\"",
            wrap("id -u"),
        )
    }

    @Test
    fun wrapperAdds75Bytes() {
        assertEquals(75, wrap("x").length - 1)
    }

    @Test
    fun theWrapperPrintsWithPrintfBecauseEchoReadsBackslashEscapes() {
        assertTrue("printf '%s\\n'" in wrap("x"))
        assertFalse("echo" in wrap("x"))
    }

    @Test
    fun theCommandSitsOnItsOwnLineSoAHashEndsAtTheLineEnd() {
        assertEquals(listOf("id -u #x"), wrap("id -u #x").lines().drop(1).take(1))
    }

    @Test
    fun aCommandOfTheLimitFitsAndOneByteMoreDoesNot() {
        assertTrue(fitsTheHelper(wrap("a".repeat(180))))
        assertFalse(fitsTheHelper(wrap("a".repeat(181))))
    }

    @Test
    fun theLimitCountsBytesNotCharacters() {
        assertTrue(fitsTheHelper(wrap("è".repeat(90))))
        assertFalse(fitsTheHelper(wrap("è".repeat(91))))
    }

    @Test
    fun parsesLinesAndExitCode() {
        assertEquals(RootResult.Output(listOf("a", "b", "c"), 0), parse("0|a\u001eb\u001ec\n"))
    }

    @Test
    fun keepsABackslashInTheOutput() {
        assertEquals(RootResult.Output(listOf("a\\b", "a\\\\b", "a\\nb"), 0), parse("0|a\\b\u001ea\\\\b\u001ea\\nb\n"))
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
