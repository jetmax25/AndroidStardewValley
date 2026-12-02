package com.pickledgames.stardewvalleyguide.skills

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASV-305: the six skills tables over the committed assets (iOS `034ccf35`), in iOS loader order. */
class SkillsRowsTest {

    private val tables = SkillsTables(GuideDataTestFiles.guideData())

    @Test
    fun fiveSkillsInGameOrderWithLevelsOneToTen() = runBlocking {
        val skills = tables.skills()
        assertEquals(listOf("farming", "mining", "foraging", "fishing", "combat"), skills.map { it.id })
        skills.forEach { assertEquals(it.id, (1..10).toList(), it.levels.map(SkillLevelRow::level)) }
    }

    @Test
    fun professionsByInGameOrderEachLevel5ThenItsChildren() = runBlocking {
        val professions = tables.professions()
        assertEquals(30, professions.size)
        assertEquals((1..30).toList(), professions.map { it.inGameOrder })
        val agriculturist = professions.single { it.id == "agriculturist" }
        assertEquals("tiller", agriculturist.parentId)
        assertEquals("farming", agriculturist.skillId)
        assertNull(professions.single { it.id == "tiller" }.parentId)
        assertTrue(professions.filter { it.level == 5 }.all { it.parentId == null })
    }

    @Test
    fun masteriesRulesAndModifiers() = runBlocking {
        val masteries = tables.masteries()
        assertEquals(listOf("farming", "mining", "foraging", "fishing", "combat"), masteries.map { it.id })
        assertEquals("Iridium Scythe", masteries.first().toolName)
        assertNull(masteries.single { it.id == "combat" }.toolName)
        val rules = tables.skillRules()!!
        assertEquals(10000, rules.respecCostGold)
        assertEquals("The Sewers", rules.respecSourcePage)
        assertEquals(10, rules.masteryRequiredSkillLevel)
        val modifiers = tables.professionModifiers()
        assertEquals(modifiers.map { it.id }.sorted(), modifiers.map { it.id })
        assertEquals(40, tables.professionModifier("artisan")?.percent)
        assertEquals(ModifierGroup.ARTISAN_GOODS, tables.professionModifier("artisan")?.appliesTo)
        assertNull(tables.professionModifier("agriculturist"))
        val agriculturist = tables.growthModifiers().single { it.kind == GrowthModifierKind.PROFESSION }
        assertEquals("agriculturist", agriculturist.id)
        assertNull(agriculturist.itemId)
    }
}
