package com.pickledgames.stardewvalleyguide.equipment

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASV-312: the five equipment tables over the committed assets (iOS `GDEquipment.swift`, `PipelineRows.swift:1884-2028`). */
class EquipmentRowsTest {

    private val tables = EquipmentTables(GuideDataTestFiles.guideData())

    @Test
    fun theFiveTablesHaveTheirCountsInPageOrder() = runBlocking {
        val weapons = tables.weapons()
        assertEquals(listOf(62, 29, 17, 117, 8),
            listOf(weapons.size, tables.rings().size, tables.boots().size, tables.hats().size, tables.trinkets().size))
        assertEquals((1..62).toList(), weapons.map { it.order })
        assertEquals((1..117).toList(), tables.hats().map { it.order })
        val galaxy = weapons.single { it.id == "galaxy-sword" }
        assertEquals("(W)4", galaxy.itemId)
        assertEquals(WeaponKind.SWORD, galaxy.kind)
        assertEquals(13, galaxy.level)
        assertEquals(60, galaxy.damageMin)
        assertEquals(80, galaxy.damageMax)
        assertEquals(0.02, galaxy.critChance, 1e-9)
        assertEquals(4, galaxy.speed)
        assertTrue(weapons.filter { it.kind == WeaponKind.SLINGSHOT }.all { it.level == null && it.damageMin == null })
    }

    @Test
    fun sourcesKeepKindShopFloorAndTheIslandFlag() = runBlocking {
        val weapons = tables.weapons()
        assertTrue(weapons.single { it.id == "dragontooth-cutlass" }.isIslandOnly)
        assertTrue(!weapons.single { it.id == "galaxy-sword" }.isIslandOnly)
        val sources = weapons.flatMap { it.sources }
        val remixed = weapons.single { it.id == "wooden-blade" }.sources.single { it.remixedOnly }
        assertEquals(EquipmentSourceKind.MINE_CHEST, remixed.kind)
        assertEquals(10, remixed.floor)
        assertTrue(sources.any { it.kind == EquipmentSourceKind.SHOP && it.shopId == "adventurers-guild" })
        val amethyst = tables.rings().single { it.id == "amethyst-ring" }
        assertEquals(listOf(RingStat(RingStatKind.KNOCKBACK, 10, RingStatUnit.PERCENT)), amethyst.stats)
        val partyHat = tables.hats().single { it.id == "party-hat-red" }
        assertNull(partyHat.itemId)
        assertEquals("Party Hat", partyHat.unresolvedName)
    }

    @Test
    fun aRowWithBothOrNeitherNameOrAnUnknownSourceKindIsDropped() {
        val source = EquipmentTables.SourceJson("Somewhere", "other", null, null, null, false, false)
        assertEquals(1, EquipmentTables.common("(W)4", null, listOf(source))?.size)
        assertNull(EquipmentTables.common("(W)4", "Galaxy Sword", listOf(source)))
        assertNull(EquipmentTables.common(null, null, listOf(source)))
        assertNull(EquipmentTables.common("(W)4", null, listOf(source.copy(kind = "volcano"))))
        val hat = EquipmentTables.HatJson("x", null, "X", 1, listOf(source.copy(floors = listOf(FloorRange(1, null)))))
        assertEquals(listOf(FloorRange(1, null)), hat.toRow()?.sources?.single()?.floors)
    }

    /** iOS drops a weapon of an unknown `type` and a ring naming an unknown stat or unit (ASV-312 review follow-up). */
    @Test
    fun aWeaponOfAnUnknownTypeOrARingWithAnUnknownStatIsDropped() {
        val source = EquipmentTables.SourceJson("Somewhere", "other", null, null, null, false, false)
        val weapon = EquipmentTables.WeaponJson(
            "x", "(W)4", null, 1, "sword", 1, 1, 2, 0.02, 0, 0, 0, 0, 0, null, listOf(source),
        )
        assertEquals(WeaponKind.SWORD, weapon.toRow()?.kind)
        assertNull(weapon.copy(type = "spear").toRow())
        val stat = EquipmentTables.RingJson.StatJson("defense", 1, "points")
        val ring = EquipmentTables.RingJson("r", "(O)1", null, 1, "Defense +1", listOf(stat), listOf(source))
        assertEquals(listOf(RingStat(RingStatKind.DEFENSE, 1, RingStatUnit.POINTS)), ring.toRow()?.stats)
        assertNull(ring.copy(stats = listOf(stat.copy(stat = "charm"))).toRow())
        assertNull(ring.copy(stats = listOf(stat.copy(unit = "furlongs"))).toRow())
    }
}
