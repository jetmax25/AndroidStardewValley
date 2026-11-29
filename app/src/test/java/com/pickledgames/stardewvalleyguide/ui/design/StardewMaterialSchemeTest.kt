package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every Material 3 colour role in the theme comes from a Stardew role, and none keeps Material's
 * baseline light or dark value (D3: not Material-default; ASV-003 review round 1).
 */
class StardewMaterialSchemeTest {

    /** Each `Color` getter of [ColorScheme] (a `Color` is a `long` on the JVM), by role name. */
    private fun roles(scheme: ColorScheme): Map<String, Long> =
        ColorScheme::class.java.methods
            .filter { it.parameterCount == 0 && it.returnType == java.lang.Long.TYPE && it.name.startsWith("get") }
            .associate { it.name.removePrefix("get").substringBefore('-') to it.invoke(scheme) as Long }

    private val baselines = listOf("light" to roles(lightColorScheme()), "dark" to roles(darkColorScheme()))

    /**
     * A table in which every Stardew role is its own odd colour, so a Material role that shows one
     * of them is provably wired to a Stardew role, and one that shows a baseline value is not.
     * (With the real table some roles are white, which Material's baseline also uses for
     * `onPrimary` and the like: equal by value, but still the Stardew role.)
     */
    private val sentinel: StardewColors = run {
        var n = 0
        fun next() = Color(red = 3 + n, green = 7 + 2 * n, blue = 11 + 3 * n++, alpha = 251)
        StardewColors(
            textPrimary = next(), textSecondary = next(), textSuccess = next(), textOnFill = next(),
            tint = next(), surfaceRow = next(), surfaceCard = next(), surfaceOnArt = next(),
            surfaceScreen = next(), fillButton = next(), fillPromo = next(), assistant = next(),
            messageUser = next(), messageError = next(), wood = next(), progressFill = next(),
            progressTrack = next(), controlOn = next(), controlOff = next(), separator = next(),
            tabTitle = next(), tabSelectedTitle = next(), textShadow = next(), shadowSoft = next(),
            planWatered = next(), planProtected = next(),
        )
    }

    @Test
    fun everyRoleIsWiredToAStardewRole_noneKeepsAMaterialBaselineValue() {
        val scheme = roles(stardewMaterialColorScheme(sentinel))
        // Material 3 1.4.0 has 48 colour roles; a lower count means the reflection missed some.
        assertEquals(48, scheme.size)
        val stardew = sentinel.roles.map { it.second.value.toLong() }.toSet() + Color.Transparent.value.toLong()
        val foreign = scheme.filterValues { it !in stardew }.keys
        assertTrue("roles not taken from a Stardew role: $foreign", foreign.isEmpty())
        baselines.forEach { (name, baseline) ->
            val kept = scheme.filter { (role, value) -> baseline[role] == value }.keys
            assertTrue("roles still equal to Material's $name baseline: $kept", kept.isEmpty())
        }
    }

    @Test
    fun realTables_takeEveryRoleFromTheStardewPalette() {
        listOf(StardewColors.light, StardewColors.dark).forEach { colors ->
            val scheme = roles(stardewMaterialColorScheme(colors))
            val stardew = colors.roles.map { it.second.value.toLong() }.toSet() + Color.Transparent.value.toLong()
            val foreign = scheme.filterValues { it !in stardew }.keys
            assertTrue("roles not in the Stardew palette: $foreign", foreign.isEmpty())
            // surfaceTint is the one role Material reads to tint elevated surfaces (purple by default).
            baselines.forEach { (_, baseline) -> assertTrue(scheme["SurfaceTint"] != baseline["SurfaceTint"]) }
        }
    }
}
