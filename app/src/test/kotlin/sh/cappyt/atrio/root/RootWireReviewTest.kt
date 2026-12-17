package sh.cappyt.atrio.root

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RootWireReviewTest {
    private fun parse(text: String) = parseReply(text.encodeToByteArray())

    private fun out(vararg lines: String, exitCode: Int = 0) = RootResult.Output(lines.toList(), exitCode)

    // The wrapper

    @Test
    fun theCommandSitsVerbatimInsideTheGroupForEverySpecialCharacter() {
        val commands = listOf(
            "echo 'a b'", "echo \"a\"", "echo a | echo b", "echo '#'", "echo }", "echo \$HOME", "echo \\\\",
            "echo a\necho b", "", "printf '%s' 'a\\nb'",
        )
        for (command in commands) {
            assertEquals(
                "o=\$({\n$command\n} 2>&1); c=\$?; s=\$(printf '\\036'); printf '%s\\n' \"\$c|\${o//\$'\\n'/\$s}\"",
                wrap(command),
            )
        }
    }

    @Test
    fun theProbeFitsTheHelper() {
        assertTrue(fitsTheHelper(wrap("id -u")))
    }

    @Test
    fun theLimitCountsUtf8BytesOfEveryWidth() {
        assertTrue(fitsTheHelper(wrap("😀".repeat(45))))
        assertEquals(255, wrap("😀".repeat(45)).encodeToByteArray().size)
        assertTrue(!fitsTheHelper(wrap("😀".repeat(45) + "a")))
        assertTrue(fitsTheHelper(wrap("€".repeat(59) + "aaa")))
        assertTrue(!fitsTheHelper(wrap("€".repeat(61))))
    }

    // The reply

    @Test
    fun keepsEveryBarAfterTheFirst() {
        assertEquals(out("a|b|c", "|"), parse("0|a|b|c\u001e|\n"))
        assertEquals(out("|"), parse("0||\n"))
    }

    @Test
    fun aSeparatorAtAnEdgeGivesAnEmptyLine() {
        assertEquals(out("", "a"), parse("0|\u001ea\n"))
        assertEquals(out("a", ""), parse("0|a\u001e\n"))
        assertEquals(out("", ""), parse("0|\u001e\n"))
    }

    @Test
    fun keepsACarriageReturn() {
        assertEquals(out("a\r", "b"), parse("0|a\r\u001eb\n"))
        assertEquals(out("a\r"), parse("0|a\r\n"))
    }

    @Test
    fun removesOnlyOneFinalNewline() {
        assertEquals(out("x"), parse("0|x"))
        assertEquals(out("x\n"), parse("0|x\n\n"))
    }

    @Test
    fun invalidUtf8BecomesTheReplacementCharacterAndDoesNotThrow() {
        val bytes = byteArrayOf('0'.code.toByte(), '|'.code.toByte(), 0xFF.toByte(), 0xC3.toByte(), '\n'.code.toByte())
        assertEquals(out("\uFFFD\uFFFD"), parseReply(bytes))
        assertNull(parseReply(byteArrayOf(0xFF.toByte(), '|'.code.toByte())))
    }

    @Test
    fun anExitCodeThatIsNotAnIntIsRejected() {
        assertNull(parse("2147483648|x\n"))
        assertNull(parse("99999999999999999999|x\n"))
        assertNull(parse(" 0|x\n"))
        assertNull(parse("0x1|x\n"))
        assertNull(parse("\n0|x\n"))
    }

    /** The wrapper cannot produce these codes. The parser takes them: recorded here, not a requirement. */
    @Test
    fun aCodeTheWrapperCannotProduceIsStillParsed() {
        assertEquals(out("x", exitCode = -1), parse("-1|x\n"))
        assertEquals(out("x", exitCode = 3), parse("+3|x\n"))
        assertEquals(out("x", exitCode = Int.MAX_VALUE), parse("2147483647|x\n"))
        assertEquals(out("x", exitCode = 3), parse("003|x\n"))
    }

    @Test
    fun aLongOutputIsParsedWhole() {
        val long = "z".repeat(10_000)
        assertEquals(out(long, long), parse("0|$long\u001e$long\n"))
    }
}
