package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [SkillsText] (ASV-305): ports of iOS `SkillsViewModelTests.testACardsFigureComesFromTheTables` and
 * `testTheStatueLineReadsTheRespecCostFromData` (`SkillsViewModelTests.swift:117-140` at `034ccf35`) at the text
 * level (the card models are ASV-306's), with the iOS fixture numbers, plus the relation and locked texts.
 */
class SkillsTextTest {

    private fun profession(id: String) = SkillsFixtures.professions.single { it.id == id }

    /** The fixture's modifier lookup: Tiller only (iOS `bed.dependencies().professionModifier`). */
    private fun figure(id: String): String? = SkillsText.figure(
        profession(id), if (id == "tiller") SkillsFixtures.tillerModifier else null, SkillsFixtures.growth,
    )

    /** R20: own percent / max health, else the joined modifier, else Agriculturist's growth row. */
    @Test
    fun testACardsFigureComesFromTheTables() {
        assertEquals("+77%", figure("tiller"))
        assertNull(figure("rancher"))
        assertEquals("13% faster", figure("agriculturist"))
        assertEquals(listOf("+10%, +15 max health", "+50%"), listOf(figure("fighter"), figure("scout")))
    }

    @Test
    fun ownPercentWinsOverTheModifierAndGrowthNeedsTheProfessionKind() {
        val scout = profession("scout")
        assertEquals("+50%", SkillsText.figure(scout, SkillsFixtures.tillerModifier, SkillsFixtures.growth))
        val fertilizer = listOf(GrowthModifierRow("agriculturist", GrowthModifierKind.FERTILIZER, "X", null, 13))
        assertNull(SkillsText.figure(profession("agriculturist"), null, fertilizer))
    }

    /** Scope 4: the Statue of Uncertainty line states the cost and place from SkillRules and that it applies overnight. */
    @Test
    fun testTheStatueLineReadsTheRespecCostFromData() = runBlocking {
        assertEquals(
            "The Statue of Uncertainty (The Sewers) changes this skill's professions for 12,345g. The change applies overnight.",
            SkillsText.respec(SkillsFixtures.rules),
        )
        val bundled = SkillsTables(GuideDataTestFiles.guideData()).skillRules()!!
        val text = SkillsText.respec(bundled)
        assertTrue(text, text.contains("10,000g"))
    }

    @Test
    fun relationsAndLockedTexts() {
        assertEquals("Leads to Artisan or Agriculturist", SkillsText.leadsTo(listOf("Artisan", "Agriculturist")))
        assertNull(SkillsText.leadsTo(emptyList()))
        assertEquals("Needs Tiller", SkillsText.needs("Tiller"))
        assertEquals("Reach level 5 to choose a profession.", SkillsText.reachLevel(5))
        assertEquals("At level 10, choose what Tiller leads to.", SkillsText.reachLevel10("Tiller"))
        assertEquals("At level 10, choose a level-10 profession.", SkillsText.reachLevel10(null))
        assertEquals("Farming level 5", SkillsText.level("Farming", 5))
        assertEquals("Level 10 · Tiller, Artisan", SkillsText.summary(10, listOf("Tiller", "Artisan")))
        assertEquals("Level 3 · No profession yet", SkillsText.summary(3, emptyList()))
        assertEquals("10,000g", SkillsText.gold(10000))
    }
}
