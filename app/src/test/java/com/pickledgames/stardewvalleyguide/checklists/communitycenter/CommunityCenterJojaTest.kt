package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import java.io.ByteArrayInputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-203 over the real `JojaProjects.json` and an in-memory Room. Ports of iOS `CommunityCenterJojaTests`
 * (`034ccf35`) name their iOS case; the screen cases (the Community Center list switching to the checklist) are
 * ASV-213's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CommunityCenterJojaTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val preferences = context.getSharedPreferences("cc-joja-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val joja = CommunityCenterJoja(store, guideData)

    private val all = ListDisplayOptions()
    private val hideCompleted = ListDisplayOptions(showCompleted = false)

    @After
    fun close() = db.close()

    private suspend fun farm(route: FarmRoute = FarmRoute.COMMUNITY_CENTER): StoredFarm {
        val id = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
        store.updateContext(id, FarmContext(route = route))
        return store.farms().first().single { it.id == id }
    }

    private suspend fun projects(): List<JojaProjectRow> = guideData.jojaProjects()

    private suspend fun project(id: String): JojaProjectRow = projects().single { it.id == id }

    private suspend fun snapshot(farm: StoredFarm): JojaSnapshot = joja.snapshot(farm).first()

    private suspend fun gold(farm: StoredFarm): Int = joja.goldStillNeeded(farm).first()

    private fun ids(rows: List<JojaRow>): List<String> = rows.map { it.project.id }

    /** Every tracker row of [farm], as (domain, entity id, player id). */
    private fun writes(farm: StoredFarm): List<Triple<String, String, String>> =
        db.getTrackerProgressDao().allRows(farm.id).map { Triple(it.domain, it.entityId, it.playerId) }

    private fun freshStore(): ListDisplayOptionsStore =
        ListDisplayOptionsStore(context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE))

    // Ticket criteria

    @Test
    fun sixRowsInGameOrderIsTheMembershipThenByGoldCost() = runBlocking {
        val table = projects()
        assertEquals(6, table.size)
        val byCost = table.filter { it.isMembership } + table.filterNot { it.isMembership }.sortedBy { it.goldCost }
        val expected = listOf("joja-membership", "joja-minecarts", "joja-panning", "joja-bridge", "joja-greenhouse", "joja-bus")
        assertEquals(expected, byCost.map { it.id })
        assertEquals(expected, ids(joja.rows(farm()).first()))
    }

    @Test
    fun aNewFarmNeeds140000gAndCheckingTheBridgeStoresJojaBridgeAndDropsItsCost() = runBlocking {
        val farm = farm(FarmRoute.JOJA)
        assertEquals(140_000, gold(farm))
        assertEquals("Gold still needed, 140,000g", snapshot(farm).plank.accessibilityLabel)
        val bridge = project("joja-bridge")
        joja.toggle(farm, bridge)
        assertEquals(listOf(Triple("joja", "joja-bridge", "")), writes(farm))
        assertEquals(140_000 - bridge.goldCost, gold(farm))
        assertEquals(listOf("joja-bridge"), ids(snapshot(farm).allRows.filter { it.isChecked }))
    }

    @Test
    fun hideCompletedAndSearchDoNotChangeTheSum() = runBlocking {
        val farm = farm(FarmRoute.JOJA)
        joja.toggle(farm, project("joja-bridge"))
        val snapshot = snapshot(farm)
        val sum = snapshot.goldStillNeeded
        assertEquals(5, snapshot.rows(hideCompleted).size)
        assertEquals(listOf("joja-bus"), ids(snapshot.rows(all, StardewListSearch("bus"))))
        assertEquals(emptyList<String>(), ids(snapshot.rows(hideCompleted, StardewListSearch("bridge"))))
        assertEquals(listOf("joja-bus"), ids(joja.rows(farm, StardewListSearch("bus"), hideCompleted).first()))
        // The sum is the farm's, not the screen's: the same whatever the list shows.
        assertEquals(115_000, sum)
        assertEquals(sum, gold(farm))
    }

    @Test
    fun isActiveIsFalseOnACommunityCenterRoute() = runBlocking {
        assertFalse(joja.isActive(farm(FarmRoute.COMMUNITY_CENTER)))
        assertTrue(joja.isActive(farm(FarmRoute.JOJA)))
    }

    @Test
    fun theGoldIsWrittenWithACommaInAnyLocale() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("140,000g", CommunityCenterJoja.gold(140_000))
            Locale.setDefault(Locale.FRANCE)
            assertEquals("25,000g", CommunityCenterJoja.gold(25_000))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun theMenuIsTheStandardSortAndCompletedSectionsOnly() {
        val menu = CommunityCenterJoja.menu(freshStore())
        assertEquals(
            listOf(ListDisplayOptionsMenu.SORT_SECTION_KEY, ListDisplayOptionsMenu.COMPLETED_SECTION_KEY),
            menu.sections.map { it.key },
        )
        assertEquals(emptyMap<String, String>(), menu.options.value.extras)
    }

    /** The Sprint 1 v4→v5 migration writes the legacy Joja checks under the same domain and ids this model reads. */
    @Test
    fun theV4MigrationWritesTheKeysThisModelReads() = runBlocking {
        val map = JSONObject(File(GuideDataTestFiles.assetsDir.parentFile, "migration/v4_id_map.json").readText())
        val jojaTargets = map.keys().asSequence().flatMap { column ->
            val entries = map.optJSONObject(column) ?: return@flatMap emptySequence()
            entries.keys().asSequence().map { entries.getJSONObject(it) }
        }.filter { it.optString("domain") == TrackerDomains.JOJA }.map { it.getString("entityId") }.toSet()
        assertEquals(setOf("joja-minecarts", "joja-panning", "joja-bridge", "joja-greenhouse", "joja-bus"), jojaTargets)
        assertTrue(projects().map(CommunityCenterJoja::key).containsAll(jojaTargets))
    }

    // iOS CommunityCenterJojaTests (view model)

    /** iOS `testTheChecklistIsActiveOnlyOnTheJojaRoute` (the no-store case has no Android form: the store is required). */
    @Test
    fun testTheChecklistIsActiveOnlyOnTheJojaRoute() = runBlocking {
        val farm = farm()
        assertFalse("a new farm is on the Community Center route", joja.isActive(farm))
        store.updateContext(farm.id, farm.context.copy(route = FarmRoute.JOJA))
        val onJoja = store.farms().first().single { it.id == farm.id }
        assertTrue(joja.isActive(onJoja))
        store.updateContext(farm.id, onJoja.context.copy(route = FarmRoute.COMMUNITY_CENTER))
        assertFalse(joja.isActive(store.farms().first().single { it.id == farm.id }))
    }

    /** iOS `testTheRowsAndGoldStillNeeded`. */
    @Test
    fun testTheRowsAndGoldStillNeeded() = runBlocking {
        val farm = farm(FarmRoute.JOJA)
        val rows = joja.rows(farm).first()
        assertEquals(
            listOf("JojaMart Membership", "Minecart Repair", "Glittering Boulder Removal", "Bridge Repair", "Greenhouse", "Bus Repair"),
            rows.map { it.project.name },
        )
        assertEquals(listOf(5_000, 15_000, 20_000, 25_000, 35_000, 40_000), rows.map { it.project.goldCost })
        assertEquals(140_000, gold(farm))
        assertEquals("Gold still needed, 140,000g", snapshot(farm).plank.accessibilityLabel)
        assertEquals(
            "25,000g\nFixes the broken bridge past the Mines and opens the Quarry.",
            CommunityCenterJoja.details(project("joja-bridge")),
        )

        joja.toggle(farm, project("joja-bridge"))
        joja.toggle(farm, project("joja-membership"))
        assertEquals(140_000 - 25_000 - 5_000, gold(farm))
        assertEquals("Gold still needed, 110,000g", snapshot(farm).plank.accessibilityLabel)
        assertEquals(listOf("joja-membership", "joja-bridge"), ids(joja.rows(farm).first().filter { it.isChecked }))
        // Search and hide-completed change the rows, never the farm's total.
        assertEquals(listOf("joja-bus"), ids(joja.rows(farm, StardewListSearch("bus"), hideCompleted).first()))
        assertEquals(110_000, gold(farm))
        joja.toggle(farm, project("joja-bridge"))
        assertEquals("unchecking adds it back", 135_000, gold(farm))
    }

    /** iOS `testHideCompletedAndSort`. */
    @Test
    fun testHideCompletedAndSort() = runBlocking {
        val farm = farm(FarmRoute.JOJA)
        joja.toggle(farm, project("joja-minecarts"))
        assertEquals(
            listOf("joja-membership", "joja-panning", "joja-bridge", "joja-greenhouse", "joja-bus"),
            ids(snapshot(farm).rows(ListDisplayOptions(sort = ListSort.IN_GAME, showCompleted = false))),
        )
        assertEquals(
            listOf("Bridge Repair", "Bus Repair", "Glittering Boulder Removal", "Greenhouse", "JojaMart Membership", "Minecart Repair"),
            snapshot(farm).rows(ListDisplayOptions(sort = ListSort.ALPHABETICAL, showCompleted = true)).map { it.project.name },
        )
        // Everything checked and hidden: the way out is "show completed".
        for (entry in projects()) if (entry.id != "joja-minecarts") joja.toggle(farm, entry)
        val done = snapshot(farm)
        assertTrue(done.rows(hideCompleted).isEmpty())
        assertEquals(ListEmptyState.AllDone, done.emptyState(hideCompleted))
        assertNull("rows shown, no empty state", done.emptyState(all))
        assertNull("a search's empty result is the screen's own row", done.emptyState(hideCompleted, StardewListSearch("zzz")))
    }

    /** iOS `testTheMembershipLeadsTheInGameOrderWhateverItCosts`. */
    @Test
    fun testTheMembershipLeadsTheInGameOrderWhateverItCosts() {
        val fixture = listOf(
            JojaProjectRow("b", "Cheap Project", "project", 100, "", null),
            JojaProjectRow("a", "Dear Membership", "membership", 900, "", null),
            JojaProjectRow("c", "Another Project", "project", 50, "", null),
        )
        assertEquals(listOf("a", "c", "b"), ids(JojaSnapshot.of(fixture, emptySet()).rows(all)))
    }

    /** iOS `testChecksPersistPerFarm`. */
    @Test
    fun testChecksPersistPerFarm() = runBlocking {
        val a = farm(FarmRoute.JOJA)
        val b = farm(FarmRoute.JOJA)
        joja.toggle(a, project("joja-bridge"))
        assertEquals(setOf("joja-bridge"), store.completedIds(a.id, TrackerDomains.JOJA).first())
        assertTrue("farm B is clean", snapshot(b).allRows.none { it.isChecked })
        assertEquals(140_000, gold(b))
        val fresh = CommunityCenterJoja(store, guideData)
        assertEquals("a new model reads A's", listOf("joja-bridge"), ids(fresh.snapshot(a).first().allRows.filter { it.isChecked }))
    }

    /** iOS `testTheSavedKeysAreTheFrozenLiterals`. */
    @Test
    fun testTheSavedKeysAreTheFrozenLiterals() = runBlocking {
        assertEquals("joja", TrackerDomains.JOJA)
        assertEquals("joja-bridge", CommunityCenterJoja.key(project("joja-bridge")))
        assertEquals(
            listOf("joja-bridge", "joja-bus", "joja-greenhouse", "joja-membership", "joja-minecarts", "joja-panning"),
            projects().map(CommunityCenterJoja::key).sorted(),
        )
        assertEquals("communityCenter.joja", CommunityCenterJoja.LIST_ID)
        assertEquals("Search projects", CommunityCenterJoja.SEARCH_PLACEHOLDER)
        val farm = farm(FarmRoute.JOJA)
        joja.toggle(farm, project("joja-greenhouse"))
        assertEquals(listOf(Triple("joja", "joja-greenhouse", "")), writes(farm))
    }

    /** iOS `testJojaDisplayOptionsAreItsOwnEntry`, the menu's half (the screen's is ASV-213's). */
    @Test
    fun testJojaDisplayOptionsAreItsOwnEntry() = runBlocking {
        val prefs = context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE)
        val menu = CommunityCenterJoja.menu(ListDisplayOptionsStore(prefs))
        menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        assertEquals("Bridge Repair", snapshot(farm(FarmRoute.JOJA)).rows(menu.options.value).first().project.name)
        val json = prefs.getString("communityCenter.joja", null)
        assertNotNull("nothing saved under communityCenter.joja", json)
        val saved = JSONObject(json!!)
        assertEquals("alphabetical", saved.getString("sort"))
        assertTrue(saved.getBoolean("showCompleted"))
        assertNull(prefs.getString(CommunityCenterListModel.LIST_ID, null))
    }

    @Test
    fun thePlankIsTheGoldColumns() = runBlocking {
        assertEquals(StardewPlankForm.Columns("Gold still needed", "140,000g"), snapshot(farm()).plank)
    }

    /**
     * ASV-334: a `JojaProjects.json` row whose `kind` is neither `membership` nor `project` is dropped, as iOS's
     * `GDJojaProject.Kind` cannot decode it; the six known rows and their sum stay.
     */
    @Test
    fun aRowOfAnUnknownKindIsDropped() = runBlocking {
        val dir = GuideDataTestFiles.assetsDir
        val table = JSONObject(File(dir, "JojaProjects.json").readText())
        val known = table.getJSONArray("rows").length()
        table.getJSONArray("rows").put(
            JSONObject()
                .put("id", "joja-casino")
                .put("name", "Casino")
                .put("kind", "casino")
                .put("goldCost", 1)
                .put("unlockText", "Not a Joja kind.")
                .put("replacesRoom", JSONObject.NULL),
        )
        val text = table.toString()
        val withUnknown = GuideData(GuideDataSource { path ->
            if (path == "JojaProjects.json") ByteArrayInputStream(text.toByteArray()) else File(dir, path).inputStream()
        })

        val rows = withUnknown.jojaProjects()
        assertEquals(known, rows.size)
        assertFalse(rows.any { it.id == "joja-casino" })
        val shown = CommunityCenterJoja(store, withUnknown).snapshot(farm(FarmRoute.JOJA)).first()
        assertFalse(shown.allRows.any { it.project.id == "joja-casino" })
        assertEquals(140_000, shown.goldStillNeeded)
    }
}
