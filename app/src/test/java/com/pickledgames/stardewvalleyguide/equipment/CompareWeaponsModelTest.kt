package com.pickledgames.stardewvalleyguide.equipment

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-314: [CompareWeaponsModel] over the bundled 62 weapons. Ports the comparison cases of iOS
 * `EquipmentViewModelTests.swift` (`034ccf35`), which run on a five-weapon fixture: the counts here are the bundled
 * table's, the picks and cell texts are the same weapons'.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CompareWeaponsModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db

    private val catalog = runBlocking { EquipmentCatalog.load(GuideDataTestFiles.guideData()) }

    private fun comparison() = CompareWeaponsModel(catalog)

    /**
     * Sprint-7 RETRO lesson 2: on a fresh farm (island locked, default filters) the comparison still offers the
     * island-only weapon, and it can be picked. The model reads no farm at all, so a fresh farm is every farm.
     */
    @Test
    fun testTheComparisonOffersAnIslandOnlyWeaponOnAFreshFarm() {
        val compare = comparison()
        assertTrue(catalog.entry("dragontooth-cutlass")!!.isIslandOnly)
        assertTrue("the picker hides a planned weapon", compare.candidates.any { it.id == "dragontooth-cutlass" })
        compare.togglePick("dragontooth-cutlass")
        assertEquals(listOf("dragontooth-cutlass"), compare.picks)
        val picked = compare.candidates.single { it.id == "dragontooth-cutlass" }
        assertEquals(CompareWeaponsModel.PICKED_TITLE, picked.detail)
        assertNull(compare.candidates.first { !it.isPicked }.detail)
    }

    @Test
    fun testThePicksMakeTheTableAndTheBestDamageCellIsHighlighted() {
        val compare = comparison()
        assertEquals("a table with fewer than two weapons", emptyList<CompareStatLine>(), compare.table)
        assertEquals(CompareWeaponsModel.PROMPT, compare.state.value.prompt)
        compare.togglePick("rusty-sword")
        compare.togglePick("galaxy-sword")
        assertNull(compare.state.value.prompt)
        assertEquals(listOf("Rusty Sword", "Galaxy Sword"), compare.state.value.columns)
        assertEquals(WeaponComparison.Stat.entries, compare.table.map { it.stat })
        val damage = compare.table.single { it.stat == WeaponComparison.Stat.DAMAGE }
        assertEquals("Damage", damage.title)
        assertEquals(listOf("2–5", "60–80"), damage.cells.map { it.text })
        assertEquals(listOf(false, true), damage.cells.map { it.isBest })
        val defense = compare.table.single { it.stat == WeaponComparison.Stat.DEFENSE }
        assertEquals("a tie highlights both", listOf(true, true), defense.cells.map { it.isBest })
        compare.togglePick("carving-knife")
        compare.togglePick("dragontooth-cutlass")
        assertEquals(
            "a fourth pick replaces the oldest",
            listOf("galaxy-sword", "carving-knife", "dragontooth-cutlass"), compare.picks,
        )
        assertEquals(listOf("galaxy-sword", "carving-knife", "dragontooth-cutlass"), damage(compare).map { it.weaponId })
        compare.togglePick("carving-knife")
        assertEquals(listOf("galaxy-sword", "dragontooth-cutlass"), compare.picks)
    }

    private fun damage(compare: CompareWeaponsModel): List<CompareCell> =
        compare.table.single { it.stat == WeaponComparison.Stat.DAMAGE }.cells

    @Test
    fun testTheTypeFilterNarrowsTheCandidates() {
        val compare = comparison()
        fun choose(title: String) {
            compare.menu.sections.first { it.title == "Type" }.choices.first { it.title == title }.select()
        }
        assertEquals(listOf("Type"), compare.menu.sections.map { it.title })
        assertEquals(
            listOf("All", "Sword", "Dagger", "Club", "Slingshot"),
            compare.menu.sections.single().choices.map { it.title },
        )
        assertEquals("every weapon by its page order", (1..62).toList(), compare.candidates.map { catalog.entry(it.id)!!.order })
        choose("Dagger")
        assertEquals(WeaponKind.DAGGER, compare.type)
        assertEquals(16, compare.candidates.size)
        assertTrue(compare.candidates.all { catalog.entry(it.id)!!.weapon!!.kind == WeaponKind.DAGGER })
        assertTrue(compare.candidates.any { it.id == "carving-knife" })
        choose("All")
        assertEquals(62, compare.candidates.size)
        compare.setSearch("galaxy")
        assertEquals(listOf("galaxy-sword", "galaxy-dagger", "galaxy-hammer"), compare.candidates.map { it.id })
        compare.setSearch("zzz")
        assertEquals(ListEmptyState.NoMatches, compare.emptyState)
        compare.resolve(ListEmptyState.NoMatches)
        assertEquals("", compare.search)
        assertNull(compare.emptyState)
        // With no search, the way out resets Type (iOS `resolve`).
        compare.setType(WeaponKind.SLINGSHOT)
        compare.setSearch("galaxy")
        compare.setSearch("")
        compare.resolve(ListEmptyState.NoMatches)
        assertNull(compare.type)
    }

    /**
     * R21 (gate G4): picks, unpicks, the Type filter and the search are not check-offs and write nothing. The model is
     * built from the catalog alone (no store, no farm, no preferences), so the store-and-preferences checks below hold
     * by construction; what can actually fail here is the menu: it must be session only (no list id, as Schedule's).
     */
    @Test
    fun testComparisonPicksAndFiltersWriteNothing() = runBlocking {
        val prefs = context.getSharedPreferences("compare-weapons-test", Context.MODE_PRIVATE)
        val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), prefs, Dispatchers.Unconfined)
        val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
        val progress = EquipmentProgress(store, farmId)
        val compare = comparison()
        for (id in listOf("rusty-sword", "galaxy-sword", "carving-knife", "slingshot", "galaxy-sword")) compare.togglePick(id)
        for (section in compare.menu.sections) {
            for (choice in section.choices) choice.select()
            section.choices.first().select()
        }
        compare.menu.reload()
        compare.setSearch("sword")
        assertTrue("the comparison menu is session only", compare.menu.isSessionOnly)
        assertEquals("a pick wrote the store", emptyList<Any>(), db.getTrackerProgressDao().allRows(farmId))
        assertEquals(emptySet<String>(), progress.ownedIds().first())
        assertEquals("a comparison choice was saved", emptyMap<String, Any?>(), prefs.all)
    }

    /** Frozen strings (R24, iOS SVG-538/R51): the picker's placeholder, the root key and the Type key. */
    @Test
    fun theFrozenStringsAreTheIosOnes() {
        assertEquals("Search weapons", CompareWeaponsModel.PLACEHOLDER)
        assertEquals("Compare weapons", CompareWeaponsModel.KEY)
        assertEquals("Type", CompareWeaponsModel.TYPE_SECTION_KEY)
        assertEquals("Pick two or three weapons to compare them side by side.", CompareWeaponsModel.PROMPT)
    }

    /** The screen saves [CompareWeaponsModel.session] and restores it: an unknown id is dropped, at most three kept. */
    @Test
    fun theSessionRestoresPicksTypeAndSearch() {
        val compare = comparison()
        compare.restore(
            CompareWeaponsSession(listOf("rusty-sword", "galaxy-sword", "carving-knife", "slingshot", "nope"), WeaponKind.SWORD, "sw"),
        )
        // The unknown id is last: without the filter it would survive `takeLast(3)`.
        assertEquals(listOf("galaxy-sword", "carving-knife", "slingshot"), compare.picks)
        assertEquals(WeaponKind.SWORD, compare.type)
        assertEquals("sw", compare.search)
        assertEquals(compare.session, comparison().also { it.restore(compare.session) }.session)
    }

    /**
     * ASV-316 (iOS `setType`, `EquipmentViewModels.swift:246-249`): a Type change calls `menu.refresh()`, the signal an
     * open filter sheet redraws on, so the sheet shows the new Type at once. A pick or a search does not; nor does
     * choosing the Type already on, or restoring a session whose Type is the same.
     */
    @Test
    fun aTypeChange_refreshesTheMenu_andNothingElseDoes() {
        val compare = comparison()
        val start = compare.menu.revision.value
        compare.togglePick("galaxy-sword")
        compare.setSearch("sw")
        assertEquals("a pick or a search refreshed the menu", start, compare.menu.revision.value)

        compare.menu.sections.single().choices.first { it.title == "Slingshot" }.select()
        assertEquals(start + 1, compare.menu.revision.value)
        assertTrue(compare.menu.sections.single().choices.first { it.title == "Slingshot" }.isOn)

        compare.setType(WeaponKind.SLINGSHOT)
        compare.restore(compare.session)
        assertEquals("an unchanged Type refreshed the menu", start + 1, compare.menu.revision.value)

        compare.setType(null)
        assertEquals(start + 2, compare.menu.revision.value)
    }
}
