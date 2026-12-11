package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-580: [IslandDomains], [FieldOfficeProgress], [IslandCounter] and [IslandText] over [IslandFixtures], iOS
 * `IslandProgress.swift` and `IslandText.swift` at `034ccf35`. The counter halves of iOS
 * `WalnutTrackerViewModelTests` (`testTheSavedKeysAndListIDsAreFrozenLiterals`, `:81`
 * `testQisWalnutRoomUnlocksAtOneHundredNotNinetyNine`); the list-id halves come with their models (ASV-581..583).
 */
class IslandProgressTest {

    private val walnuts = IslandFixtures.walnuts
    private val unlocks = IslandFixtures.unlocks

    private fun counter(found: Set<String>, bought: Set<String> = emptySet()) =
        IslandCounter.of(walnuts, unlocks, found, bought)

    /** Saved keys are frozen once shipped: pin them with literals (and their scope: only the scraps are per player). */
    @Test
    fun theDomainNamesAreFrozenLiterals() {
        assertEquals("walnuts", IslandDomains.WALNUTS)
        assertEquals("parrotUnlocks", IslandDomains.PARROT_UNLOCKS)
        assertEquals("fieldOffice", IslandDomains.FIELD_OFFICE)
        assertEquals("journalScraps", IslandDomains.JOURNAL_SCRAPS)
        assertEquals(listOf("walnuts", "parrotUnlocks", "fieldOffice", "journalScraps"), IslandDomains.ALL)
        val large = IslandFixtures.collections.single { it.id == "large" }
        assertEquals("large.(O)823", FieldOfficeProgress.slotId(large, large.slots.single { it.itemId == IslandFixtures.LEG }))
        assertEquals(
            listOf(ProgressScope.HOST, ProgressScope.HOST, ProgressScope.HOST, "sam"),
            IslandDomains.ALL.map { ProgressScope.storedPlayerId(it, "sam") },
        )
    }

    @Test
    fun aCollectionIsEarnedOnlyWhenEverySlotIsDonated() {
        val large = IslandFixtures.collections.single { it.id == "large" }
        val ribs = FieldOfficeProgress.slotId(large, large.slots[0])
        val leg = FieldOfficeProgress.slotId(large, large.slots[1])
        assertEquals(0, FieldOfficeProgress.donated(large, emptySet()))
        assertEquals(1, FieldOfficeProgress.donated(large, setOf(ribs)))
        assertFalse(FieldOfficeProgress.isEarned(large, setOf(ribs)))
        assertEquals(0, FieldOfficeProgress.earnedWalnuts(IslandFixtures.collections, setOf(ribs)))
        assertTrue(FieldOfficeProgress.isEarned(large, setOf(ribs, leg)))
        assertEquals(2, FieldOfficeProgress.donated(large, setOf(ribs, leg, "bat.(O)827")))
        assertEquals(6, FieldOfficeProgress.earnedWalnuts(IslandFixtures.collections, setOf(ribs, leg)))
        assertEquals(7, FieldOfficeProgress.earnedWalnuts(IslandFixtures.collections, setOf(ribs, leg, "bat.(O)827")))
        assertFalse("another collection's slot id counted", FieldOfficeProgress.isEarned(large, setOf("bat.(O)824", leg)))

        val empty = FieldOfficeCollection("empty", "Empty", 3, emptyList(), 5, "fo-empty")
        assertFalse("a collection with no slots is earned", FieldOfficeProgress.isEarned(empty, emptySet()))
        assertEquals(0, FieldOfficeProgress.earnedWalnuts(listOf(empty), setOf("empty.")))
    }

    /** iOS `testBuyingAnUnlockLowersAvailableByItsCost`'s arithmetic, and the decision that available is not clamped. */
    @Test
    fun availableIsFoundMinusSpentAndNeverClamped() {
        assertEquals(IslandCounter(found = 96, spent = 0, total = 106), counter(setOf("big")))
        assertEquals(86, counter(setOf("big"), setOf("west")).available)
        assertEquals(IslandCounter(found = 96, spent = 11, total = 106), counter(setOf("big"), setOf("west", "north")))
        assertEquals(85, counter(setOf("big"), setOf("west", "north")).available)
        val disagreeing = counter(setOf("dig"), setOf("west", "farmhouse"))
        assertEquals(1, disagreeing.found)
        assertEquals(30, disagreeing.spent)
        assertEquals(-29, disagreeing.available)
        assertEquals("ids outside the tables count nothing", IslandCounter(0, 0, 106), counter(setOf("nope"), setOf("nope")))
    }

    /** The counter half of iOS `WalnutTrackerViewModelTests:81`: 99 is not unlocked, 100 is; the bar stays full past it. */
    @Test
    fun qisRoomUnlocksAtOneHundredNotNinetyNine() {
        assertEquals(100, IslandCounter.QI_ROOM_TARGET)
        val ninetyNine = counter(setOf("big", "shrine"))
        assertEquals(99, ninetyNine.found)
        assertFalse(ninetyNine.qiUnlocked)
        assertEquals("Qi's Walnut Room: 99 / 100", ninetyNine.qiText)
        assertEquals(0.99, ninetyNine.qiFraction, 0.0001)
        val hundred = counter(setOf("big", "shrine", "dig"))
        assertTrue(hundred.qiUnlocked)
        assertEquals("Qi's Walnut Room: Unlocked", hundred.qiText)
        assertEquals(1.0, counter(setOf("big", "shrine", "dig", "frog")).qiFraction, 0.0)
    }

    @Test
    fun theCounterTextsAreIosBytes() {
        assertEquals("Found 0 of 106 walnuts", counter(emptySet()).foundText)
        assertEquals("Found 3 of 106 walnuts", counter(setOf("shrine")).foundText)
        assertEquals("Spent 0 · Available 96", counter(setOf("big")).balanceText)
        assertEquals("Spent 11 · Available 85", counter(setOf("big"), setOf("west", "north")).balanceText)
        assertEquals("Spent 30 · Available -29", counter(setOf("dig"), setOf("west", "farmhouse")).balanceText)
        assertEquals("Found 1234 of 5678 walnuts", IslandCounter(1234, 0, 5678).foundText)
    }

    @Test
    fun theAreaAndMethodNamesAreIosBytes() {
        assertEquals(
            listOf(
                "Anywhere", "Island East", "Island West", "Island North", "Island South", "Island Southeast", "Pirate Cove",
                "Volcano Dungeon", "Field Office",
            ),
            IslandArea.entries.map(IslandText::area),
        )
        assertEquals(
            listOf("Digging", "Bushes", "Puzzles", "Fishing", "Farming", "Collections", "Combat", "Minigames", "Other"),
            WalnutMethod.entries.map(IslandText::method),
        )
        assertEquals(listOf("0 walnuts", "1 walnut", "3 walnuts"), listOf(0, 1, 3).map(IslandText::walnuts))
    }

    @Test
    fun theLockedBannerIsIosBytes() {
        assertEquals(
            "Ginger Island is locked on this farm. Fix Willy's boat after the Community Center (or Joja) to sail there, then turn Ginger Island on in Farm Settings. You can still browse every walnut.",
            IslandText.LOCKED_BANNER,
        )
    }

    @Test
    fun theEnumsReadTheirRawValues() {
        assertEquals(IslandArea.entries.toList(), IslandArea.entries.map { IslandArea.fromRaw(it.raw) })
        assertEquals(WalnutMethod.entries.toList(), WalnutMethod.entries.map { WalnutMethod.fromRaw(it.raw) })
        assertEquals(
            listOf("always", "weekdays", "evenDays", "oddDays", "conditional"),
            TradeAvailability.entries.map { it.raw },
        )
        assertEquals(TradeAvailability.ODD_DAYS, TradeAvailability.fromRaw("oddDays"))
        assertEquals(listOf("item", "recipe"), TradeReceiveKind.entries.map { it.raw })
        assertEquals(null, IslandArea.fromRaw("IslandEast"))
    }
}
