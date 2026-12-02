package com.pickledgames.stardewvalleyguide.monsters

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** ASV-301: the Monsters and EradicationGoals tables over the committed assets (iOS `034ccf35`), and [MonsterText]. */
class MonstersRowsTest {

    private val tables = MonstersTables(GuideDataTestFiles.guideData())

    @Test
    fun fiftyTwoMonstersInGameOrderWithTheirLocationsByArea() = runBlocking {
        val monsters = tables.monsters()
        assertEquals(52, monsters.size)
        assertEquals((1..52).toList(), monsters.map { it.inGameOrder })
        val byArea = monsters.flatMap { it.locations }.groupingBy { it.area }.eachCount()
        assertEquals(
            mapOf(
                MonsterArea.MINES to 48, MonsterArea.SKULL_CAVERN to 15, MonsterArea.OTHER to 13,
                MonsterArea.VOLCANO to 8, MonsterArea.QUARRY_MINE to 3, MonsterArea.BUG_LAIR to 2,
            ),
            byArea,
        )
        val shadowBrute = monsters.single { it.id == "shadow-brute" }
        assertEquals(MonsterLocation(MonsterArea.MINES, 81, 119, false), shadowBrute.locations.first())
        assertEquals("void-spirits", shadowBrute.eradicationGroupId)
        // The two season drops decode their season; an unconditional drop has no condition.
        val drops = monsters.flatMap { it.drops }
        assertEquals(
            setOf(Season.WINTER, Season.SPRING),
            drops.filter { it.condition == MonsterDropCondition.SEASON }.mapNotNull { it.season }.toSet(),
        )
        assertEquals(310, drops.count { it.condition == null })
    }

    @Test
    fun twelveGoalsInGameOrderAndMagmaSpritesRewardIsText() = runBlocking {
        val goals = tables.eradicationGoals()
        assertEquals(12, goals.size)
        assertEquals(goals.sortedBy { it.inGameOrder }, goals)
        assertEquals(EradicationReward.Text("Marlon's Phone Number"), goals.single { it.id == "magma-sprites" }.reward)
        assertEquals(EradicationReward.Item("(O)520", 1), goals.single { it.id == "slimes" }.reward)
    }

    /** iOS `PipelineRows.swift:676-765`: an unknown area, condition or season drops its row; so does an empty reward. */
    @Test
    fun aRowWithAnUnknownAreaConditionOrSeasonIsDroppedAndTheRestSortByInGameOrder() = runBlocking {
        val monsters = MonstersTables(fixture("Monsters", FIXTURE_MONSTERS)).monsters()
        assertEquals(listOf("bat", "green-slime"), monsters.map { it.id })
        val slime = monsters[1]
        assertEquals(
            listOf(
                MonsterDrop("(O)766", 80.0),
                MonsterDrop("(O)72", 9.5, MonsterDropCondition.QUEST, "Only during the quest"),
            ),
            slime.drops,
        )
        val goals = MonstersTables(fixture("EradicationGoals", FIXTURE_GOALS)).eradicationGoals()
        assertEquals(listOf("bats"), goals.map { it.id })
        assertEquals(EradicationReward.Item("(O)522", 1), goals.single().reward)
    }

    @Test
    fun monsterTextNamesAreasFloorsAndChances() = runBlocking {
        assertEquals(
            listOf("The Mines", "Skull Cavern", "Volcano Dungeon", "Quarry Mine", "Mutant Bug Lair", "Elsewhere"),
            MonsterArea.entries.map(MonsterText::areaName),
        )
        val band = MonsterLocation(MonsterArea.MINES, 31, 39, dangerousOnly = true)
        assertEquals("Floors 31–39", MonsterText.floors(band))
        assertEquals("Floor 5", MonsterText.floors(MonsterLocation(MonsterArea.MINES, 5, null, false)))
        assertEquals("Floor 5", MonsterText.floors(MonsterLocation(MonsterArea.MINES, 5, 5, false)))
        assertEquals("The Mines · Floors 31–39 · Dangerous", MonsterText.spawn(band))
        assertEquals("Volcano Dungeon", MonsterText.spawn(MonsterLocation(MonsterArea.VOLCANO, null, null, false)))
        assertNull(MonsterText.detail(MonsterLocation(MonsterArea.OTHER, null, null, false)))
        val slime = tables.monsters().single { it.id == "green-slime" }
        assertEquals("The Mines, Elsewhere", MonsterText.areas(slime))
        assertEquals("9.5%", MonsterText.chance(9.5))
        assertEquals("76%", MonsterText.chance(76.0))
        assertEquals("0.1%", MonsterText.chance(0.1))
        // Purple slime drops (O)485 at 0.125: Foundation rounds half to even, so iOS shows "0.12%" (ASV-301 review (c)).
        assertEquals("0.12%", MonsterText.chance(0.125))
        assertNull(MonsterText.chance(null))
    }

    private fun fixture(table: String, rows: String): GuideData {
        val json = """{"table": "$table", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
            "generatedBy": "fixture", "rows": $rows}"""
        return GuideData(GuideDataSource { path ->
            if (path == "$table.json") json.byteInputStream() else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
    }

    private companion object {
        /** Two good rows out of order, and one row each with area `monsoon`, condition `moonlight`, season `monsoon`. */
        const val FIXTURE_MONSTERS = """
        [{"id": "green-slime", "name": "Green Slime", "inGameOrder": 9, "hp": 24, "damage": 5, "xp": 3,
          "description": "A bouncing blob.", "eradicationGroupId": "slimes",
          "locations": [{"area": "mines", "floorMin": 1, "floorMax": 120, "dangerousOnly": false}],
          "drops": [{"itemId": "(O)766", "chancePercent": 80},
                    {"itemId": "(O)72", "chancePercent": 9.5, "condition": "quest",
                     "conditionNote": "Only during the quest"}]},
         {"id": "storm-bat", "name": "Storm Bat", "inGameOrder": 2, "hp": 1, "damage": 1, "xp": 1,
          "description": "Wet.", "eradicationGroupId": null,
          "locations": [{"area": "monsoon", "floorMin": null, "floorMax": null, "dangerousOnly": false}], "drops": []},
         {"id": "moon-slime", "name": "Moon Slime", "inGameOrder": 3, "hp": 1, "damage": 1, "xp": 1,
          "description": "Pale.", "eradicationGroupId": null, "locations": [],
          "drops": [{"itemId": "(O)766", "chancePercent": 1, "condition": "moonlight", "conditionNote": "At night"}]},
         {"id": "rain-slime", "name": "Rain Slime", "inGameOrder": 4, "hp": 1, "damage": 1, "xp": 1,
          "description": "Damp.", "eradicationGroupId": null, "locations": [],
          "drops": [{"itemId": "(O)766", "chancePercent": 1, "condition": "season", "conditionNote": "Only in monsoon",
                     "season": "monsoon"}]},
         {"id": "bat", "name": "Bat", "inGameOrder": 1, "hp": 24, "damage": 6, "xp": 3,
          "description": "Flaps.", "eradicationGroupId": "bats",
          "locations": [{"area": "mines", "floorMin": 31, "floorMax": 39, "dangerousOnly": false}], "drops": []}]
        """

        /** One goal with an item reward (no quantity: 1), one with neither an item nor a text. */
        const val FIXTURE_GOALS = """
        [{"id": "bats", "name": "Bats", "inGameOrder": 2, "memberMonsterIds": ["bat"], "killTarget": 200,
          "reward": {"itemId": "(O)522", "quantity": null, "text": null}},
         {"id": "nothing", "name": "Nothing", "inGameOrder": 1, "memberMonsterIds": [], "killTarget": 1,
          "reward": {"itemId": null, "quantity": null, "text": null}}]
        """
    }
}
