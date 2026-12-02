package com.pickledgames.stardewvalleyguide.achievements

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/**
 * [AchievementsTables] (ASV-310): iOS `AchievementRow.dto` (`PipelineRows.swift:1637-1661` at `034ccf35`) and the
 * loader's order, over the bundled `Achievements.json` and a fixture with rows iOS drops or keeps.
 */
class AchievementsRowsTest {

    @Test
    fun theBundledTableHas39RowsInGameOrderAndElevenCountedGoals() = runBlocking {
        val rows = AchievementsTables(GuideDataTestFiles.guideData()).achievements()
        assertEquals(39, rows.size)
        assertEquals((1..39).toList(), rows.map { it.inGameOrder })
        val greenhorn = rows.single { it.id == "greenhorn" }
        assertEquals("Greenhorn", greenhorn.name)
        assertEquals(AchievementPlatform.IN_GAME, greenhorn.platform)
        assertEquals(AchievementMetric(AchievementMetricKind.MONEY_EARNED, 15_000), greenhorn.metric)
        val counted = setOf(
            AchievementMetricKind.FISH_SPECIES, AchievementMetricKind.DISHES_COOKED,
            AchievementMetricKind.MUSEUM_DONATIONS, AchievementMetricKind.CRAFTED_ITEMS,
        )
        assertEquals(11, rows.count { it.metric?.kind in counted })
        assertEquals(12, rows.count { it.metric == null })
    }

    @Test
    fun anUnknownPlatformOrKindDropsTheRowAndEveryIosKindIsKept() = runBlocking {
        val rows = AchievementsTables(fixture(FIXTURE)).achievements()
        assertEquals(listOf("summit", "maxed", "fish"), rows.map { it.id })
        assertNull(rows[0].metric)
        assertEquals(AchievementMetric(AchievementMetricKind.SKILLS_MAXED, 5), rows[1].metric)
        assertEquals(listOf("(H)5", "(H)35"), rows[2].rewardHatItemIds)
    }

    @Test
    fun everyKindRoundTripsItsRawValue() {
        val raws = listOf(
            "fishSpecies", "dishesCooked", "museumDonations", "questsCompleted", "skillsMaxed", "moneyEarned",
            "friendsAt5", "friendsAt10", "cropsShipped", "craftedItems", "other",
        )
        assertEquals(raws, AchievementMetricKind.entries.map { it.raw })
        raws.forEach { assertEquals(it, AchievementMetricKind.fromRaw(it)?.raw) }
        assertNull(AchievementMetricKind.fromRaw("walnuts"))
        assertNull(AchievementPlatform.fromRaw("steam"))
    }

    private fun fixture(rows: String): GuideData {
        val json = """{"table": "Achievements", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
            "generatedBy": "fixture", "rows": $rows}"""
        return GuideData(GuideDataSource { path ->
            if (path == "Achievements.json") json.byteInputStream() else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
    }

    private companion object {
        /** Out of order; one unknown platform, one unknown kind; one `skillsMaxed` (no bundled row has one). */
        const val FIXTURE = """
        [{"id": "fish", "name": "Fish", "inGameOrder": 3, "platform": "inGame", "requirement": "Catch.",
          "rewardHatItemIds": ["(H)5", "(H)35"], "metric": {"kind": "fishSpecies", "threshold": 24}},
         {"id": "steam", "name": "Steam", "inGameOrder": 4, "platform": "steam", "requirement": "Play.",
          "rewardHatItemIds": [], "metric": null},
         {"id": "walnuts", "name": "Walnuts", "inGameOrder": 5, "platform": "inGame", "requirement": "Find.",
          "rewardHatItemIds": [], "metric": {"kind": "walnuts", "threshold": 130}},
         {"id": "maxed", "name": "Maxed", "inGameOrder": 2, "platform": "inGame", "requirement": "Max.",
          "rewardHatItemIds": [], "metric": {"kind": "skillsMaxed", "threshold": 5}},
         {"id": "summit", "name": "Summit", "inGameOrder": 1, "platform": "inGame", "requirement": "Climb.",
          "rewardHatItemIds": [], "metric": null}]
        """
    }
}
