package com.pickledgames.stardewvalleyguide.utils

import com.pickledgames.stardewvalleyguide.l10n.SourceScan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ASV-705: Android compiles patterns with ICU, which refuses some that the JVM of these tests accepts: an unescaped
 * `}` threw on the first answer of the assistant. Every pattern of `src/main` is read from the source, so it must be
 * written as a literal at its `Regex(`, `.toRegex()` or `Pattern.compile(`.
 *
 * It knows the two differences named in [refused], not every one, and does not see a pattern handed to a Java
 * `String` method (`split`, `replaceAll`, `matches`).
 */
class AndroidRegexSourceTest {

    /** Why ICU refuses [pattern], or null. */
    private fun refused(pattern: String): String? {
        var i = 0
        var classes = 0
        while (i < pattern.length) {
            val c = pattern[i]
            when {
                c == '\\' -> {
                    val next = pattern.getOrNull(i + 1)
                    i += when {
                        next == 'Q' -> pattern.indexOf("\\E", i + 2).let { if (it < 0) pattern.length - i else it + 2 - i }
                        next != null && next in "pPxN" && pattern.getOrNull(i + 2) == '{' -> {
                            if (pattern.startsWith("java", i + 3)) return "a java character class"
                            pattern.indexOf('}', i + 3) + 1 - i
                        }
                        else -> 2
                    }
                    continue
                }
                c == '[' -> {
                    classes++
                    // A "]" first in a class is one of its characters.
                    if (pattern.startsWith("^]", i + 1)) i += 2 else if (pattern.startsWith("]", i + 1)) i++
                }
                c == ']' && classes > 0 -> classes--
                classes > 0 -> Unit
                c == '{' -> QUANTIFIER.matchAt(pattern, i)?.let { i = it.range.last }
                c == '}' -> return "an unescaped } at index $i"
            }
            i++
        }
        return null
    }

    /** The patterns of one source, and the places whose pattern is not a literal (null). */
    private fun patterns(source: String): List<Pair<Int, String?>> {
        val tokens = SourceScan.tokens(source)
        fun text(at: Int) = tokens.getOrNull(at)?.takeUnless { it.isString }?.text

        /** The literal that starts at [from], its `+` parts joined; a template's code counts as "x". */
        fun literal(from: Int): String? {
            var at = from
            val out = StringBuilder()
            while (tokens.getOrNull(at)?.isString == true) {
                out.append(tokens[at++].text.replace("\${}", "x"))
                while (text(at) == "(") {
                    var depth = 0
                    do {
                        if (text(at) == "(") depth++ else if (text(at) == ")") depth--
                        at++
                    } while (depth > 0 && at < tokens.size)
                }
                if (text(at) != "+") return out.toString()
                at++
            }
            return null
        }

        return tokens.indices.mapNotNull { i ->
            when {
                text(i) == "Regex" && text(i + 1) == "(" -> tokens[i].line to literal(i + 2)
                text(i) == "Pattern" && text(i + 1) == "." && text(i + 2) == "compile" -> tokens[i].line to literal(i + 4)
                text(i) == "toRegex" && text(i + 1) == "(" -> tokens[i].line to literal(i - 2)
                else -> null
            }
        }
    }

    @Test
    fun itReadsWhatIcuRefuses() {
        val source = "val a = Regex(\"a}\" + \"b\"); val b = \"x{2}}\".toRegex(); val c = Pattern.compile(\"[}]\\\\}\")"
        assertEquals(listOf("a}b", "x{2}}", "[}]\\}"), patterns(source).map { it.second })
        assertEquals(listOf(true, true, false), patterns(source).map { refused(it.second!!) != null })
        for (fine in listOf("a{2,}", "\\p{Mn}+", "[^{}]+", "\\{x\\}", "[]}]", "\\Q}\\E")) assertEquals(fine, null, refused(fine))
    }

    @Test
    fun everyPatternOfTheAppCompilesOnAndroid() {
        val found = File("src/main").walk().filter { it.extension == "kt" || it.extension == "java" }.flatMap { file ->
            patterns(file.readText()).map { (line, pattern) -> "${file.path}:$line" to pattern }
        }.toList()
        assertTrue("${found.size}", found.size > 40)
        val problems = found.mapNotNull { (place, pattern) ->
            val why = if (pattern == null) "the pattern is not a literal" else refused(pattern)
            why?.let { "$place $it: $pattern" }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private companion object {
        val QUANTIFIER = Regex("\\{\\d+(,\\d*)?\\}")
    }
}
