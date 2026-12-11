package com.pickledgames.stardewvalleyguide.villagers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ASV-534 (DECISIONS A20): no villager source defaults its write player, so a new writer that forgets it fails to
 * compile instead of writing for the player the source was built with. A code check over the villager sources in
 * `src/main/java` (the unit tests run in the module folder), modelled on `NoRippleSourceTest`.
 */
class WritePlayerSourceTest {

    @Test
    fun noVillagerSourceDefaultsItsWritePlayer() {
        val root = File("src/main/java/com/pickledgames/stardewvalleyguide/villagers")
        assertTrue("run from the app module: ${root.absolutePath}", root.isDirectory)
        val declared = Regex("""writePlayer: suspend \(\) -> String""")
        val defaulted = Regex("""writePlayer:\s*(suspend\s*)?\(?\s*\(\s*\)\s*->\s*String\)?\s*=""")
        var checked = 0
        val offenders = mutableListOf<String>()
        root.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val text = file.readText()
            checked += declared.findAll(text).count()
            defaulted.findAll(text).forEach { match ->
                val line = text.substring(0, match.range.first).count { it == '\n' } + 1
                offenders += "${file.path}:$line"
            }
        }
        assertTrue("no write player declared: the check is looking in the wrong place", checked > 0)
        assertEquals("villager write players with a default", emptyList<String>(), offenders)
    }
}
