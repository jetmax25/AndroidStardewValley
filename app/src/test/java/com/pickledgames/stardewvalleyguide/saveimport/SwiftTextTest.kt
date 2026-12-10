package com.pickledgames.stardewvalleyguide.saveimport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-549 (BACKLOG 14.1.7): [SwiftText], Swift's `Int(_:)`, `.whitespacesAndNewlines` and `Character.isWhitespace`
 * where Kotlin's `toIntOrNull`, `trim()` and `Char.isWhitespace()` differ. No iOS test to port: iOS uses the standard
 * library itself.
 */
class SwiftTextTest {
    /**
     * Swift's `Int(_:)`: an optional `+` or `-` and ASCII digits. Arabic-Indic (`١٢`) and full-width (`１２`) digits,
     * which Kotlin's `toIntOrNull` reads as 12, are null, as are the empty text, a lone sign and inner spaces.
     */
    @Test
    fun onlyAsciiDigitsAreNumbers() {
        for (read in listOf<(String) -> Number?>(SwiftText::int, SwiftText::long)) {
            assertNull(read("١٢"))
            assertNull(read("１２"))
            assertNull(read(""))
            assertNull(read("+"))
            assertNull(read("-"))
            assertNull(read(" 12"))
            assertNull(read("1 2"))
            assertNull(read("12g"))
        }
        assertEquals(12, SwiftText.int("+12"))
        assertEquals(-3, SwiftText.int("-3"))
        assertEquals(7, SwiftText.int("007"))
        assertEquals(12L, SwiftText.long("+12"))
        assertEquals(-3L, SwiftText.long("-3"))
        assertEquals("Swift's Int is 64-bit", 4_294_967_296L, SwiftText.long("4294967296"))
        assertNull("past Kotlin's Int", SwiftText.int("4294967296"))
        assertNull("past 64 bits", SwiftText.long("9223372036854775808"))
    }

    /**
     * NEL (U+0085) is whitespace to Swift's `.whitespacesAndNewlines` and `Character.isWhitespace`, not to Kotlin's
     * `trim()`; U+001C…U+001F are Kotlin whitespace, not Swift's. The no-break spaces (U+00A0, U+202F) and the line and
     * paragraph separators are whitespace to both Swift sets.
     */
    @Test
    fun nelIsWhitespace() {
        assertEquals("7", SwiftText.trim("\u0085 7 \u0085"))
        assertTrue(SwiftText.isWhitespace('\u0085'))
        for (c in listOf(' ', '\t', '\n', '\u000B', '\u000C', '\r', '\u00A0', '\u2007', '\u202F', '\u2028', '\u2029', '\u3000')) {
            assertTrue("U+%04X".format(c.code), SwiftText.isWhitespace(c))
        }
        for (c in listOf('\u001C', '\u001D', '\u001E', '\u001F', '\u200B', 'a', '7')) {
            assertFalse("U+%04X".format(c.code), SwiftText.isWhitespace(c))
        }
        // U+200B is in Foundation's `.whitespacesAndNewlines` (trimmed) but not `White_Space` (not isWhitespace).
        assertEquals("7", SwiftText.trim("\u200B7\u200B"))
        assertEquals("\u001C7", SwiftText.trim("\u001C7 "))
        assertEquals("", SwiftText.trim(" \u0085\n"))
        assertEquals("a b", SwiftText.trim("\u2028a b\u00A0"))
    }
}
