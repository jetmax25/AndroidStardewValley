package com.pickledgames.stardewvalleyguide.equipment

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-312: [EquipmentCatalog] over the committed tables and [EquipmentProgress] over a Room in-memory [FarmStore].
 * Ports the catalog half of iOS `EquipmentViewModelTests.swift` (`034ccf35`); the list, page and comparison halves
 * are ASV-313 and ASV-314's. iOS runs on a five-weapon fixture, these on the bundled 62 weapons.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class EquipmentCatalogTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(),
        context.getSharedPreferences("equipment-catalog-test", Context.MODE_PRIVATE), Dispatchers.Unconfined,
    )
    private val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
    private val progress = EquipmentProgress(store, farmA)

    private val catalog = runBlocking { EquipmentCatalog.load(GuideDataTestFiles.guideData()) }

    /** The farm's flags as a model would combine them. */
    private fun state(progress: EquipmentProgress = this.progress, island: Boolean = false) = runBlocking {
        EquipmentFarmState(progress.ownedIds().first(), progress.hasCombatMastery().first(), island)
    }

    private fun row(collection: EquipmentCollection, id: String, state: EquipmentFarmState): EquipmentRow =
        catalog.rows(collection, state).single { it.id == id }

    // Lists (R24, R25)

    /** iOS `testListIDsAndPlaceholdersAreTheFrozenOnes`, with the domain's scope (iOS `ProgressScope.swift:48`). */
    @Test
    fun testListIDsAndPlaceholdersAreTheFrozenOnes() {
        assertEquals(
            listOf("equipment.weapons", "equipment.rings", "equipment.boots", "equipment.hats", "equipment.trinkets"),
            EquipmentCollection.entries.map { it.listId },
        )
        assertEquals(
            listOf("Search weapons", "Search rings", "Search boots", "Search hats", "Search trinkets"),
            EquipmentCollection.entries.map { it.placeholder },
        )
        assertEquals(listOf("Weapons", "Rings", "Boots", "Hats", "Trinkets"), EquipmentCollection.entries.map { it.title })
        assertEquals("equipmentOwned", EquipmentProgress.DOMAIN)
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(EquipmentProgress.DOMAIN))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(EquipmentProgress.MASTERY_DOMAIN))
        assertTrue(ProgressScope.isClassified(EquipmentProgress.DOMAIN))
    }

    /** iOS `testTheBoxStoresTheOwnedFlagUnderTheRowsOwnSlug`: one completion flag, entity id = the row slug. */
    @Test
    fun testTheBoxStoresTheOwnedFlagUnderTheRowsOwnSlug() = runBlocking {
        progress.toggle("small-glow-ring")
        val stored = db.getTrackerProgressDao().allRows(farmA).single()
        assertEquals("equipmentOwned", stored.domain)
        assertEquals("small-glow-ring", stored.entityId)
        assertEquals(ProgressScope.HOST, stored.playerId)
        assertTrue(stored.completed)
        assertNull(stored.intValue)
        assertNull(stored.textValue)
        assertTrue(row(EquipmentCollection.RINGS, "small-glow-ring", state()).isCompleted)
        assertTrue(progress.isOwned("small-glow-ring").first())
        progress.toggle("small-glow-ring")
        assertTrue(db.getTrackerProgressDao().allRows(farmA).isEmpty())
        assertFalse(row(EquipmentCollection.RINGS, "small-glow-ring", state()).isCompleted)
    }

    /** iOS `testOwnedFlagsOnFarmAAreAbsentOnFarmB` (AC5), and a farmhand's flags are their own (per-player). */
    @Test
    fun testOwnedFlagsOnFarmAAreAbsentOnFarmB() = runBlocking {
        progress.toggle("small-glow-ring")
        val onB = EquipmentProgress(store, farmB)
        assertFalse("farm A's flag shows on farm B", row(EquipmentCollection.RINGS, "small-glow-ring", state(onB)).isCompleted)
        assertTrue("farm A lost its flag", row(EquipmentCollection.RINGS, "small-glow-ring", state()).isCompleted)
        val farmhand = EquipmentProgress(store, farmA, "p2")
        assertFalse(farmhand.isOwned("small-glow-ring").first())
        farmhand.toggle("galaxy-sword")
        assertEquals("p2", db.getTrackerProgressDao().allRows(farmA).single { it.entityId == "galaxy-sword" }.playerId)
        assertFalse(progress.isOwned("galaxy-sword").first())
    }

    /** iOS `testTheRootSaysOwnedOverTotalPerCollection`, over the bundled counts (62, 29, 17, 117, 8). */
    @Test
    fun testTheRootSaysOwnedOverTotalPerCollection() = runBlocking {
        val lines = { owned: Set<String> -> EquipmentCollection.entries.map { catalog.ownedLine(it, owned) } }
        assertEquals(
            listOf("0 / 62 owned", "0 / 29 owned", "0 / 17 owned", "0 / 117 owned", "0 / 8 owned"),
            lines(state().owned),
        )
        progress.toggle("galaxy-sword")
        assertEquals("1 / 62 owned", lines(state().owned).first())
        assertEquals("0 / 29 owned", lines(state().owned)[1])
    }

    // Doable now (AC4, gate G2, R28: one test per class)

    /** iOS `testIslandOnlyWeaponIsRelevantOnlyWithGingerIslandUnlocked`: the Volcano-only cutlass; a mainland sword has no class. */
    @Test
    fun testIslandOnlyWeaponIsRelevantOnlyWithGingerIslandUnlocked() {
        var cutlass = row(EquipmentCollection.WEAPONS, "dragontooth-cutlass", state(island = false))
        assertEquals(false, cutlass.relevantNow)
        assertFalse(cutlass.isToggleable)
        assertEquals("Ginger Island", cutlass.badge)
        assertNull("a mainland sword is gated", row(EquipmentCollection.WEAPONS, "galaxy-sword", state()).relevantNow)
        assertTrue(row(EquipmentCollection.WEAPONS, "galaxy-sword", state()).isToggleable)

        cutlass = row(EquipmentCollection.WEAPONS, "dragontooth-cutlass", state(island = true))
        assertEquals(true, cutlass.relevantNow)
        assertTrue(cutlass.isToggleable)
        assertNull(cutlass.badge)
    }

    /** iOS `testTrinketsAreRelevantOnlyAfterCombatMastery`: only the `mastery` flag `combat` opens trinkets. */
    @Test
    fun testTrinketsAreRelevantOnlyAfterCombatMastery() = runBlocking {
        var box = row(EquipmentCollection.TRINKETS, "fairy-box", state(island = true))
        assertEquals(false, box.relevantNow)
        assertFalse(box.isToggleable)
        assertEquals("After Combat Mastery", box.badge)

        store.setCompleted(farmA, "mastery", "combat", true)
        box = row(EquipmentCollection.TRINKETS, "fairy-box", state(island = true))
        assertEquals(true, box.relevantNow)
        assertTrue(box.isToggleable)
        assertNull(box.badge)

        store.setCompleted(farmA, "mastery", "farming", true)
        store.setCompleted(farmA, "mastery", "combat", false)
        assertEquals(
            "another mastery opened trinkets",
            false, row(EquipmentCollection.TRINKETS, "fairy-box", state(island = true)).relevantNow,
        )
    }

    /** iOS `testAnOwnedRowStaysVisibleAndUntickable` (G2): owned, it stays relevant and keeps its box. */
    @Test
    fun testAnOwnedRowStaysVisibleAndUntickable() = runBlocking {
        store.setCompleted(farmA, EquipmentProgress.DOMAIN, "dragontooth-cutlass", true)
        val cutlass = row(EquipmentCollection.WEAPONS, "dragontooth-cutlass", state(island = false))
        assertEquals(true, cutlass.relevantNow)
        assertTrue(cutlass.isToggleable)
        assertTrue(cutlass.isCompleted)
        assertEquals("Ginger Island", cutlass.badge)
    }

    // Item → row, subtitles, sections

    @Test
    fun rowIdForItemFindsTheRowAcrossTheFiveTables() {
        assertEquals("galaxy-sword", catalog.rowId(forItem = "(W)4"))
        assertEquals("official-cap", catalog.rowId(forItem = "(H)5"))
        assertEquals("cinderclown-shoes", catalog.rowId(forItem = "(O)853"))
        assertNull(catalog.rowId(forItem = "(O)24"))
    }

    @Test
    fun galaxySwordSaysItsKindLevelAndDamageUnderTheSwordsSection() {
        val galaxy = row(EquipmentCollection.WEAPONS, "galaxy-sword", state())
        assertEquals("Galaxy Sword", galaxy.title)
        assertEquals("Sword · Level 13 · 60–80 damage", galaxy.subtitle)
        assertEquals("Swords", galaxy.sectionTitle)
        val slingshot = catalog.entries(EquipmentCollection.WEAPONS).first { it.weapon?.kind == WeaponKind.SLINGSHOT }
        assertEquals("Slingshot", slingshot.summary)
        assertEquals("Slingshots", slingshot.sectionTitle)
        assertEquals(
            listOf("Swords", "Daggers", "Clubs", "Slingshots"),
            catalog.rows(EquipmentCollection.WEAPONS, state()).mapNotNull { it.sectionTitle }.distinct(),
        )
    }

    @Test
    fun otherCollectionsSubtitlesAndHatRewards() {
        assertEquals("Defense 6 · Immunity 5", row(EquipmentCollection.BOOTS, "cinderclown-shoes", state()).subtitle)
        assertEquals("Increases knockback by 10%.", row(EquipmentCollection.RINGS, "amethyst-ring", state()).subtitle)
        assertEquals("Reward for: Ol' Mariner", row(EquipmentCollection.HATS, "official-cap", state()).subtitle)
        assertEquals(listOf(HatReward("ol-mariner", "Ol' Mariner")), catalog.rewards("(H)5"))
        val partyHat = row(EquipmentCollection.HATS, "party-hat-red", state())
        assertEquals("Party Hat", partyHat.title)
        assertEquals("Tailoring", partyHat.subtitle)
        assertEquals(emptyList<HatReward>(), catalog.rewards(null))
        assertEquals("Monster drops", row(EquipmentCollection.TRINKETS, "basilisk-paw", state()).subtitle)
    }
}
