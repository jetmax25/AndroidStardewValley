package com.pickledgames.stardewvalleyguide.ui.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * D3: Stardew controls draw no Material ripple (ASV-009, `docs/design-system/ANDROID.md`). `StardewTheme` wraps
 * `MaterialTheme`, whose `LocalIndication` is a ripple, so every `clickable` / `selectable` / `toggleable` /
 * `combinedClickable` in the app's Compose code must pass `indication = null`. A code check over `src/main/java`
 * (the unit tests run in the module folder), added for ASV-142's Clear button.
 */
class NoRippleSourceTest {

    @Test
    fun everyTapModifierPassesNoIndication() {
        val root = File("src/main/java")
        assertTrue("run from the app module: ${root.absolutePath}", root.isDirectory)
        val calls = Regex("""\.(clickable|selectable|toggleable|combinedClickable)\(""")
        var checked = 0
        val offenders = mutableListOf<String>()
        root.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val text = file.readText()
            calls.findAll(text).forEach { match ->
                val arguments = balanced(text, match.range.last)
                checked += 1
                if (!arguments.contains(Regex("""indication\s*=\s*null"""))) {
                    val line = text.substring(0, match.range.first).count { it == '\n' } + 1
                    offenders += "${file.path}:$line"
                }
            }
            if (Regex("""\bripple\(|rememberRipple\(""").containsMatchIn(text)) offenders += "${file.path}: ripple"
        }
        assertTrue("no tap modifier found: the check is looking in the wrong place", checked > 0)
        assertEquals("tap modifiers that would draw a ripple", emptyList<String>(), offenders)
    }

    /** The text between the `(` at [open] and its matching `)`. */
    private fun balanced(text: String, open: Int): String {
        var depth = 0
        for (index in open until text.length) {
            when (text[index]) {
                '(' -> depth += 1
                ')' -> if (--depth == 0) return text.substring(open + 1, index)
            }
        }
        return text.substring(open + 1)
    }
}
