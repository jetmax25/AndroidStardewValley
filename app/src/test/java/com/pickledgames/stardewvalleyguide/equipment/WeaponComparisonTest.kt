package com.pickledgames.stardewvalleyguide.equipment

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ASV-314: [WeaponComparison], the pure rule the comparison table's highlight reads. Ports iOS
 * `WeaponComparisonTests.swift` (`Packages/EquipmentFeature/Tests/EquipmentFeatureTests/` at `034ccf35`) case by case.
 */
class WeaponComparisonTest {

    private fun weapon(id: String, damage: Pair<Int, Int>? = 10 to 20, speed: Int = 0, precision: Int? = 0) = WeaponRow(
        id = id, itemId = null, unresolvedName = id, order = 1, kind = WeaponKind.SWORD, level = 1,
        damageMin = damage?.first, damageMax = damage?.second, critChance = 0.02, speed = speed, defense = 0,
        knockback = 0, critPower = 0, precision = precision, special = null, sources = emptyList(),
    )

    /** AC2: speeds (0, 2, -1) → the speed-2 weapon. */
    @Test
    fun testBestSpeedAmongZeroTwoAndMinusOnePicksTheSpeedTwoWeapon() {
        val weapons = listOf(weapon("zero", speed = 0), weapon("two", speed = 2), weapon("minus-one", speed = -1))
        assertEquals(setOf("two"), WeaponComparison.best(WeaponComparison.Stat.SPEED, weapons))
    }

    /** AC2: a tie returns both. */
    @Test
    fun testATieReturnsEveryTiedWeapon() {
        val weapons = listOf(weapon("a", speed = 2), weapon("b", speed = 2), weapon("c", speed = -1))
        assertEquals(setOf("a", "b"), WeaponComparison.best(WeaponComparison.Stat.SPEED, weapons))
    }

    /** G3: damage compares the mean of the range: 60–80 (70) beats 50–85 (67.5), though 85 is the larger maximum. */
    @Test
    fun testDamageComparesTheRangesMean() {
        val weapons = listOf(weapon("galaxy", damage = 60 to 80), weapon("wide", damage = 50 to 85))
        assertEquals(70.0, WeaponComparison.value(WeaponComparison.Stat.DAMAGE, weapons[0]))
        assertEquals(setOf("galaxy"), WeaponComparison.best(WeaponComparison.Stat.DAMAGE, weapons))
    }

    /** G3: equal means are a tie, so both cells are highlighted. */
    @Test
    fun testEqualDamageMeansAreATie() {
        val weapons = listOf(weapon("a", damage = 60 to 80), weapon("b", damage = 50 to 90))
        assertEquals(setOf("a", "b"), WeaponComparison.best(WeaponComparison.Stat.DAMAGE, weapons))
    }

    /** A weapon stating no value (a slingshot's damage, an unknown precision) takes no part; one value alone is none. */
    @Test
    fun testAWeaponWithNoValueTakesNoPart() {
        val sling = weapon("sling", damage = null, precision = null)
        val damage = listOf(weapon("a", damage = 1 to 3), sling, weapon("b", damage = 2 to 4))
        assertEquals(setOf("b"), WeaponComparison.best(WeaponComparison.Stat.DAMAGE, damage))
        assertEquals(emptySet<String>(), WeaponComparison.best(WeaponComparison.Stat.PRECISION, listOf(weapon("a"), sling)))
        assertEquals("—", WeaponComparison.text(WeaponComparison.Stat.DAMAGE, sling))
    }

    @Test
    fun testCellTexts() {
        val galaxy = WeaponRow(
            id = "g", itemId = null, unresolvedName = "g", order = 1, kind = WeaponKind.SWORD, level = 13, damageMin = 60,
            damageMax = 80, critChance = 0.025, speed = 4, defense = -1, knockback = 0, critPower = 50, precision = 0,
            special = null, sources = emptyList(),
        )
        assertEquals(
            listOf("60–80", "+4", "2.5%", "50", "-1", "0"),
            WeaponComparison.Stat.entries.map { WeaponComparison.text(it, galaxy) },
        )
        assertEquals(
            listOf("Damage", "Speed", "Crit. chance", "Crit. power", "Defense", "Precision"),
            WeaponComparison.Stat.entries.map { it.title },
        )
        // The cell test-tag keys, never localized (iOS `Stat.key`, `WeaponComparison.swift:14-23`).
        assertEquals(
            listOf("Damage", "Speed", "Crit. chance", "Crit. power", "Defense", "Precision"),
            WeaponComparison.Stat.entries.map { it.key },
        )
        // Beyond iOS: one number when min and max are equal, and a whole percent drops its decimal.
        assertEquals("25", WeaponComparison.text(WeaponComparison.Stat.DAMAGE, weapon("same", damage = 25 to 25)))
        assertEquals("2%", WeaponComparison.text(WeaponComparison.Stat.CRIT_CHANCE, weapon("two-percent")))
    }
}
