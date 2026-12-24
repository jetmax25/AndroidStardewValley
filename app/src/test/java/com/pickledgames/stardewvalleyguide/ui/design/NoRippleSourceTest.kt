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
 *
 * One exemption (ASV-625): Glance's `GlanceModifier.clickable`, used by the home-screen widgets, takes no `indication`;
 * D3 is about the Compose controls inside the app. A `clickable` call is skipped only in a file that imports
 * `androidx.glance.action.clickable` and no Compose foundation tap modifier.
 */
class NoRippleSourceTest {

    @Test
    fun everyTapModifierPassesNoIndication() {
        val root = File("src/main/java")
        assertTrue("run from the app module: ${root.absolutePath}", root.isDirectory)
        var checked = 0
        val offenders = mutableListOf<String>()
        root.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val found = scan(file.path, file.readText())
            checked += found.checked
            offenders += found.offenders
        }
        assertTrue("no tap modifier found: the check is looking in the wrong place", checked > 0)
        assertEquals("tap modifiers that would draw a ripple", emptyList<String>(), offenders)
    }

    /** Glance's `clickable` is let through; a Compose one beside it is still reported. */
    @Test
    fun onlyAGlanceClickableIsExempt() {
        val glance = "import androidx.glance.action.clickable\n"
        val call = "val a = GlanceModifier.clickable(action)\n"
        assertEquals(emptyList<String>(), scan("W.kt", glance + call).offenders)
        val compose = "val b = Modifier.clickable(onClick = {})\n"
        for (import in listOf("clickable", "*")) {
            val text = glance + "import androidx.compose.foundation.$import\n" + compose
            assertEquals(import, listOf("W.kt:3"), scan("W.kt", text).offenders)
        }
        // Another tap modifier is never skipped, Glance file or not.
        val toggle = glance + "val c = Modifier.toggleable(value = true, onValueChange = {})\n"
        assertEquals(listOf("W.kt:2"), scan("W.kt", toggle).offenders)
    }

    private class Scan(val checked: Int, val offenders: List<String>)

    private fun scan(path: String, text: String): Scan {
        val glance = GLANCE_CLICKABLE.containsMatchIn(text) && !COMPOSE_TAP_IMPORT.containsMatchIn(text)
        var checked = 0
        val offenders = mutableListOf<String>()
        CALLS.findAll(text).forEach { match ->
            if (glance && match.groupValues[1] == "clickable") return@forEach
            val arguments = balanced(text, match.range.last)
            checked += 1
            if (!arguments.contains(Regex("""indication\s*=\s*null"""))) {
                val line = text.substring(0, match.range.first).count { it == '\n' } + 1
                offenders += "$path:$line"
            }
        }
        if (Regex("""\bripple\(|rememberRipple\(""").containsMatchIn(text)) offenders += "$path: ripple"
        return Scan(checked, offenders)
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

    private companion object {
        val CALLS = Regex("""\.(clickable|selectable|toggleable|combinedClickable)\(""")
        val GLANCE_CLICKABLE = Regex("""(?m)^import androidx\.glance\.action\.clickable\b""")
        val COMPOSE_TAP_IMPORT = Regex(
            """(?m)^import androidx\.compose\.foundation\.(selection\.)?(\*|clickable|selectable|toggleable|combinedClickable)""",
        )
    }
}
