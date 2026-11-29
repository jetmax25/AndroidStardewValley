package com.pickledgames.stardewvalleyguide.ui.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The token rules ported from iOS CoreUI Foundation (ASV-003). */
class StardewTokensTest {

    @Test
    fun roleTable_hasEveryIosRole_andOnePaletteForBothAppearances() {
        // StardewColorRoles.swift declares 26 roles at 034ccf35.
        assertEquals(26, StardewColors.light.roles.size)
        assertEquals(26, StardewColors.light.roles.map { it.first }.toSet().size)
        assertEquals(StardewColors.light, StardewColors.dark)
    }

    @Test
    fun roleTable_valuesMatchIos() {
        val colors = StardewColors.light
        assertEquals(Color(0.16f, 0.19f, 0.38f, 1f), colors.surfaceOnArt)
        assertEquals(Color(0.55f, 0.92f, 0.45f, 1f), colors.controlOn)
        assertEquals(Color(0.47f, 0.47f, 0.50f, 0.36f), colors.controlOff)
        assertEquals(0.55f, colors.surfaceRow.alpha, 1f / 255)
        assertEquals(0.70f, colors.fillButton.alpha, 1f / 255)
        assertEquals(Color.White, colors.textPrimary)
    }

    @Test
    fun spacingAndRadius_matchIosSteps() {
        assertEquals(listOf(2, 4, 6, 8, 12, 16, 24), StardewSpace.steps.map { it.second.value.toInt() })
        assertEquals(listOf(4f, 10f, 12.5f, 15f), StardewRadius.steps.map { it.second.value })
        assertEquals(22.dp, StardewRadius.capsule(44.dp))
    }

    @Test
    fun hardShadow_isOneAtOrBelowTwenty_andTwoAbove() {
        assertEquals(DpOffset(1.dp, 1.dp), StardewElevation.TextHard.offset(20f))
        assertEquals(DpOffset(2.dp, 2.dp), StardewElevation.TextHard.offset(20.5f))
    }

    @Test
    fun hardShadow_followsTheDrawnSize_andOnlyThePixelFace() {
        val pixel = StardewTypography(FontStyle.Pixel, "en")
        // rowTitleCompact is 20: 1 × 1 at the default scale, 2 × 2 once the font scale grows it.
        val small = pixel.textStyle(StardewTextRole.RowTitleCompact, Density(1f, fontScale = 1f))
        val grown = pixel.textStyle(StardewTextRole.RowTitleCompact, Density(1f, fontScale = 1.3f))
        assertEquals(1f, small.shadow!!.offset.x, 0.001f)
        assertEquals(2f, grown.shadow!!.offset.x, 0.001f)
        assertEquals(0f, small.shadow!!.blurRadius, 0.001f)

        val system = StardewTypography(FontStyle.System, "en")
        assertNull(system.textStyle(StardewTextRole.RowTitle, Density(1f)).shadow)
    }

    @Test
    fun maximumSize_capsTheDrawnSize() {
        val density = Density(1f, fontScale = 2f)
        val style = StardewTypography(FontStyle.Pixel, "en").textStyle(
            StardewTextRole.SectionHeader,
            density,
            maximumSize = StardewTypography.BAR_TITLE_MAXIMUM,
        )
        // Whatever the density's sp conversion (linear, or Android 14+'s non-linear tables), the
        // capped size is drawn at exactly 28.
        assertEquals(28f, with(density) { style.fontSize.toDp().value }, 0.01f)
        // Below the cap the role keeps its own sp size.
        val body = StardewTypography(FontStyle.Pixel, "en").textStyle(StardewTextRole.Body, density, maximumSize = 100f)
        assertEquals(17f, body.fontSize.value, 0.001f)
    }

    @Test
    fun faces_followRoleStyleAndLanguage() {
        val pixel = StardewTypography(FontStyle.Pixel, "en")
        assertEquals(StardewFonts.upheaval, pixel.family(StardewTextRole.VillagerTileName))
        assertEquals(StardewFonts.pixellari, pixel.family(StardewTextRole.Body))
        assertEquals(FontFamily.Default, StardewTypography(FontStyle.System, "en").family(StardewTextRole.Body))
        // CJK draws the system font even with the pixel style chosen, and so has no shadow.
        val japanese = StardewTypography(FontStyle.Pixel, "ja-JP")
        assertFalse(japanese.drawsPixelFace)
        assertEquals(FontFamily.Default, japanese.family(StardewTextRole.VillagerName))
        assertNull(japanese.textStyle(StardewTextRole.Body, Density(1f)).shadow)
    }

    @Test
    fun pixelFaceDraws_latinOnly() {
        assertTrue(StardewTypography.pixelFaceDraws("pt-BR"))
        assertTrue(StardewTypography.pixelFaceDraws("es"))
        assertFalse(StardewTypography.pixelFaceDraws("zh-Hans"))
        assertFalse(StardewTypography.pixelFaceDraws("zh_TW"))
        assertFalse(StardewTypography.pixelFaceDraws("ko"))
    }

    @Test
    fun motion_isZeroUnderReduceMotion_andAmbientNeverStarts() {
        StardewMotion.tokens.forEach { (_, motion) -> assertEquals(0, motion.durationMillis(reduceMotion = true)) }
        assertEquals(250, StardewMotion.standard.durationMillis(reduceMotion = false))
        assertFalse(StardewMotion.ambient.shouldRun(reduceMotion = true))
        assertTrue(StardewMotion.ambient.shouldRun(reduceMotion = false))
        assertTrue(StardewMotion.press.shouldRun(reduceMotion = true))
    }

    @Test
    fun fontStyleKeys_areTheSavedValues() {
        assertEquals(listOf("pixel", "system"), FontStyle.entries.map { it.key })
    }
}
