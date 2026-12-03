package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchEntityProvider
import com.pickledgames.stardewvalleyguide.search.SearchKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The progress search providers (ASV-141) over the shipped tables. Counts are computed from the assets in the test;
 * each expected subtitle names the iOS line (at `034ccf35`) whose output it is.
 */
class ProgressSearchProvidersTest {

    private val guideData = GuideDataTestFiles.guideData()

    private fun rowCount(table: String): Int = runBlocking { guideData.untypedTable("$table.json").rows.size }

    private fun entities(provider: SearchEntityProvider) =
        runBlocking { provider.searchEntities() }

    private fun List<SearchEntity>.byId(id: String): SearchEntity = single { it.id == id }

    private fun assertWellFormed(entities: List<SearchEntity>, kind: SearchKind) {
        assertEquals("ids are unique", entities.size, entities.map { it.id }.toSet().size)
        entities.forEach {
            assertEquals(it.id, kind, it.kind)
            assertTrue(it.id, it.id.startsWith("${kind.rawValue}:"))
            assertNull(it.id, it.itemId)
        }
    }

    // Quests and special orders: one id space.

    @Test
    fun questsListEveryQuestAndSpecialOrder() {
        val quests = entities(QuestsSearchProvider(guideData))
        assertEquals(rowCount("Quests") + rowCount("SpecialOrders"), quests.size)
        assertWellFormed(quests, SearchKind.QUEST)
        quests.forEach { assertEquals(it.id.removePrefix("quest:"), QuestsSearchProvider.questId(it.id)) }
        assertNull(QuestsSearchProvider.questId("shop:pierres-general-store"))
    }

    @Test
    fun questSubtitlesMatchIos() {
        val quests = entities(QuestsSearchProvider(guideData))
        // QuestsSearchProvider.swift:25, "Story quest · From \($0)".
        assertEquals("Story quest · From Wizard", quests.byId("quest:a-dark-reagent").subtitle)
        assertEquals(listOf("Quest", "Story quest"), quests.byId("quest:a-dark-reagent").keywords)
        // QuestsSearchProvider.swift:26, a quest with no giver.
        assertEquals("Story quest", quests.byId("quest:advancement").subtitle)
        // QuestsSearchProvider.swift:31 with QuestsText.swift:40, a town order names its requester.
        val town = quests.byId("quest:a-curious-substance")
        assertEquals("Town special order · Wizard", town.subtitle)
        assertEquals(listOf("Quest", "Special order", "Town special order"), town.keywords)
        // QuestsSearchProvider.swift:31 with QuestsText.swift:41, a Qi order is the board alone.
        val qi = quests.byId("quest:danger-in-the-deep")
        assertEquals("Qi special order", qi.subtitle)
        assertEquals(listOf("Quest", "Special order", "Qi special order"), qi.keywords)
    }

    // Secret notes: title and hint, never the solution.

    @Test
    fun secretNotesNeverHoldTheSolution() {
        val notes = entities(SecretNotesSearchProvider(guideData))
        val rows = runBlocking { guideData.untypedTable("SecretNotes.json").rows }
        assertEquals(rows.size, notes.size)
        assertWellFormed(notes, SearchKind.SECRET_NOTE)
        for (row in rows) {
            val solution = row["solution"] as String
            assertTrue(solution.isNotBlank())
            val entity = notes.byId("secretNote:${row["id"]}")
            val fields = listOfNotNull(entity.id, entity.title, entity.subtitle) + entity.keywords
            fields.forEach { assertFalse("${entity.id} holds its solution", it.contains(solution)) }
        }
    }

    @Test
    fun secretNoteTitleAndHintMatchIos() {
        val note = entities(SecretNotesSearchProvider(guideData)).byId("secretNote:note-1")
        // GDSecretNote.title, "Secret Note #\(String(number))"; SecretNotesSearchProvider.swift:23, subtitle the hint.
        assertEquals("Secret Note #1", note.title)
        assertEquals("A diary page listing one villager's favourite things.", note.subtitle)
        assertEquals(listOf("Secret note"), note.keywords)
        assertEquals("note-1", SecretNotesSearchProvider.noteId(note.id))
    }

    // Skills and professions.

    @Test
    fun skillsListEverySkillThenEveryProfession() {
        val provider = SkillsSearchProvider(guideData)
        val skills = entities(provider)
        assertEquals(rowCount("Skills") + rowCount("Professions"), skills.size)
        assertWellFormed(skills, SearchKind.SKILL)
        // Skills first, in game order (Farming first), then professions.
        assertEquals("skill:farming", skills.first().id)
        assertEquals(rowCount("Skills"), skills.indexOfFirst { it.id.startsWith("skill:profession.") })
        runBlocking {
            assertEquals("combat", provider.skillId("skill:profession.acrobat"))
            assertEquals("fishing", provider.skillId("skill:fishing"))
            assertNull(provider.skillId("skill:cooking"))
            assertNull(provider.skillId("skill:profession.nobody"))
            assertNull(provider.skillId("quest:a-dark-reagent"))
        }
        assertEquals(SkillsSearchProvider.Target(null, "acrobat"), SkillsSearchProvider.target("skill:profession.acrobat"))
        assertEquals(SkillsSearchProvider.Target("combat", null), SkillsSearchProvider.target("skill:combat"))
    }

    @Test
    fun skillSubtitlesMatchIos() {
        val skills = entities(SkillsSearchProvider(guideData))
        // SkillsSearchProvider.swift:14, "Skill".
        assertEquals("Skill", skills.byId("skill:combat").subtitle)
        assertEquals(emptyList<String>(), skills.byId("skill:combat").keywords)
        // SkillsText.swift:65, "\(skillName) profession · level \(String(level))".
        val acrobat = skills.byId("skill:profession.acrobat")
        assertEquals("Acrobat", acrobat.title)
        assertEquals("Combat profession · level 10", acrobat.subtitle)
        assertEquals(listOf("Profession"), acrobat.keywords)
    }

    // Shops.

    @Test
    fun shopsMatchIos() {
        val shops = entities(ShopsSearchProvider(guideData))
        assertEquals(rowCount("Shops"), shops.size)
        assertWellFormed(shops, SearchKind.SHOP)
        val guild = shops.byId("shop:adventurers-guild")
        // ShopsSearchProvider.swift:23, "\(shop.ownerName) · \(shop.location)".
        assertEquals("Marlon · The Mountain", guild.subtitle)
        assertEquals(listOf("Shop", "Marlon"), guild.keywords)
        assertEquals("adventurers-guild", ShopsSearchProvider.shopId(guild.id))
        // Shops by id (PipelineGuideDataLoader.swift:735-736).
        assertEquals(shops.map { it.id }.sorted(), shops.map { it.id })
    }

    // Achievements.

    @Test
    fun achievementsMatchIos() {
        val achievements = entities(AchievementsSearchProvider(guideData))
        assertEquals(rowCount("Achievements"), achievements.size)
        assertWellFormed(achievements, SearchKind.ACHIEVEMENT)
        val bigHelp = achievements.byId("achievement:a-big-help")
        // AchievementsSearchProvider.swift:23, subtitle the requirement.
        assertEquals("Finish 40 Help Wanted requests. Weekly special orders count too.", bigHelp.subtitle)
        assertEquals(listOf("Achievement"), bigHelp.keywords)
        assertEquals("a-big-help", AchievementsSearchProvider.achievementId(bigHelp.id))
    }

    /**
     * ASV-447 (BACKLOG 11.5.1): a row the Achievements screens drop (`AchievementsTables`: an unknown metric kind, as
     * iOS `dto`) is not a search result either, so no result opens an achievement with no list row; an unknown
     * platform is dropped as before.
     */
    @Test
    fun anAchievementWithAnUnknownMetricKind_isNotAResult() {
        val achievements = entities(AchievementsSearchProvider(achievementsFixture(ACHIEVEMENTS_FIXTURE)))
        assertEquals(listOf("achievement:summit", "achievement:fish"), achievements.map { it.id })
        assertEquals("Catch.", achievements.byId("achievement:fish").subtitle)
    }

    private fun achievementsFixture(rows: String): GuideData {
        val json = """{"table": "Achievements", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
            "generatedBy": "fixture", "rows": $rows}"""
        return GuideData(
            GuideDataSource { path ->
                if (path == "Achievements.json") {
                    json.byteInputStream()
                } else {
                    File(GuideDataTestFiles.assetsDir, path).inputStream()
                }
            },
        )
    }

    // Heart events.

    @Test
    fun heartEventsListEveryVillagersEvent() {
        val events = entities(HeartEventsSearchProvider(guideData))
        val expected = runBlocking { guideData.untypedTable("Villagers.json").rows }
            .sumOf { (it["events"] as List<*>).size }
        assertEquals(expected, events.size)
        assertWellFormed(events, SearchKind.HEART_EVENT)
        events.forEach { assertEquals(it.id.removePrefix("heartEvent:").toInt(), HeartEventsSearchProvider.eventId(it.id)) }
        assertNull(HeartEventsSearchProvider.eventId("heartEvent:abc"))
        assertNull(HeartEventsSearchProvider.eventId("quest:133"))
    }

    @Test
    fun heartEventTitlesMatchIos() {
        val events = entities(HeartEventsSearchProvider(guideData))
        // HeartEventsSearchProvider.swift:36, "\(villager): \(hearts) hearts", English plural "1 heart".
        val abigail = events.byId("heartEvent:133")
        assertEquals("Abigail: 2 hearts", abigail.title)
        assertEquals("Enter Pierre's General Store when Abigail is there, any day except Saturday.", abigail.subtitle)
        assertEquals(listOf("Heart event", "Abigail"), abigail.keywords)
        assertEquals("Clint: 1 heart", events.byId("heartEvent:107").title)
    }

    private companion object {
        /** Out of order; one unknown metric kind (`walnuts`), one unknown platform (`steam`). */
        const val ACHIEVEMENTS_FIXTURE = """
        [{"id": "fish", "name": "Fish", "inGameOrder": 3, "platform": "inGame", "requirement": "Catch.",
          "rewardHatItemIds": [], "metric": {"kind": "fishSpecies", "threshold": 24}},
         {"id": "walnuts", "name": "Walnuts", "inGameOrder": 2, "platform": "inGame", "requirement": "Find.",
          "rewardHatItemIds": [], "metric": {"kind": "walnuts", "threshold": 130}},
         {"id": "steam", "name": "Steam", "inGameOrder": 4, "platform": "steam", "requirement": "Play.",
          "rewardHatItemIds": [], "metric": null},
         {"id": "summit", "name": "Summit", "inGameOrder": 1, "platform": "inGame", "requirement": "Climb.",
          "rewardHatItemIds": [], "metric": null}]
        """
    }
}
