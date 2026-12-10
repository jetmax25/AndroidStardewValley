package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

/**
 * ASV-402: the Farms list's model, ported by name from iOS `FarmCreationFeatureTests` (`034ccf35`). iOS's host hears a
 * switch through `onFarmSwitched`; here the shell follows [currentFarmId], so "reports the switch" is that flow
 * emitting the new farm's id once, and "reports no switch" is it emitting nothing after the first id.
 *
 * Where a test deletes the current farm, the farms are named so the primary farm (Android's hand-over, `FarmStore.
 * deleteFarm`) is also the first by name (iOS's): the two rules disagree only for other names (a follow-up).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmsListModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("farms-list-model-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val model = FarmsListModel(store, room.scope())

    /** Every id [currentFarmId] emitted: the shell's switch signal. */
    private val reported = CopyOnWriteArrayList<Long?>()

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun newFarm(name: String, type: FarmType = FarmType.Standard): Long =
        db.getFarmDao().insertFarm(Farm(name, type))

    private fun select(id: Long) = preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()

    private fun listen() {
        room.scope().launch { store.currentFarmId().collect { reported += it } }
        waitUntil { reported.isNotEmpty() }
    }

    /** Runs the main looper (the selection's listener posts there) until [done], for at most five seconds. */
    private fun waitUntil(done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!done()) {
            check(System.currentTimeMillis() < deadline) { "timed out" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    /** Lets every pending read and notification land, so a test can say that nothing more came. */
    private fun settle() {
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun rowsWhere(predicate: (List<FarmsListRow>) -> Boolean): List<FarmsListRow> {
        waitUntil { model.rows.value?.let(predicate) == true }
        return model.rows.value!!
    }

    private fun rawType(id: Long): String =
        db.query("SELECT farmType FROM Farm WHERE id = ?", arrayOf(id)).use { it.moveToFirst(); it.getString(0) }

    @Test
    fun testViewModelCreateAddsFarm() = runBlocking {
        val home = newFarm("Home")
        select(home)
        assertEquals(1, rowsWhere { it.size == 1 }.size)

        model.save(null, "Beach", FarmType.Riverland).join()

        val rows = rowsWhere { it.size == 2 }
        val created = rows.single { it.name == "Beach" }
        assertEquals(FarmType.Riverland, created.type)
        assertEquals("Riverland Farm", created.typeLine)
        assertFalse("a new farm is never the current one", created.isCurrent)
    }

    @Test
    fun testBeachMeadowlandsAndFourCornersAreSelectable() = runBlocking {
        assertEquals(
            setOf("Standard", "Riverland", "Forest", "Hilltop", "Wilderness", "Four Corners", "Beach", "Meadowlands"),
            FarmType.entries.map { it.displayName }.toSet(),
        )
        select(newFarm("Home"))
        model.save(null, "Shore", FarmType.Beach).join()
        model.save(null, "Meadow", FarmType.Meadowlands).join()
        model.save(null, "Corner", FarmType.FourCorners).join()

        val rows = rowsWhere { it.size == 4 }
        assertEquals(FarmType.Beach, rows.single { it.name == "Shore" }.type)
        assertEquals(FarmType.Meadowlands, rows.single { it.name == "Meadow" }.type)
        assertEquals("Four Corners Farm", rows.single { it.name == "Corner" }.typeLine)
    }

    @Test
    fun testATypeShowsItsNameAndSavesItsStoredString() = runBlocking {
        val home = newFarm("Home", FarmType.Forest)
        select(home)
        // The farms and the selection reach the rows through two reads: wait for "Current" itself (ASV-530).
        val row = rowsWhere { it.size == 1 && it.single().isCurrent }.single()
        assertEquals("Forest Farm · Current", row.typeLine)
        assertEquals("Forest", FarmType.Forest.displayName)
        assertEquals("Four Corners", FarmType.FourCorners.displayName)

        model.save(home, "Home", FarmType.Forest).join()
        assertEquals("Forest", rawType(home))
        model.save(home, "Home", FarmType.FourCorners).join()
        assertEquals("Four Corners", rawType(home))
    }

    @Test
    fun testAnEditSubmitsTheChange() = runBlocking {
        val home = newFarm("Home")
        select(home)
        rowsWhere { it.size == 1 }

        model.save(home, "Renamed", FarmType.Hilltop).join()

        val row = rowsWhere { it.single().name == "Renamed" && it.single().isCurrent }.single()
        assertEquals("Renamed Farm", row.title)
        assertEquals("Hilltop Farm · Current", row.typeLine)
    }

    @Test
    fun testSwitchReportsTheNewFarmToTheHost() = runBlocking {
        val home = newFarm("Home")
        val beach = newFarm("Beach", FarmType.Beach)
        select(home)
        listen()

        model.switchTo(beach).join()

        waitUntil { reported.size == 2 }
        settle()
        assertEquals(listOf<Long?>(home, beach), reported.toList())
        assertEquals(beach, rowsWhere { rows -> rows.singleOrNull { it.isCurrent }?.id == beach }.single { it.isCurrent }.id)
    }

    @Test
    fun testSwitchToTheCurrentFarmDoesNotStep() = runBlocking {
        val home = newFarm("Home")
        newFarm("Beach", FarmType.Beach)
        select(home)
        listen()

        model.switchTo(home).join()
        settle()

        assertEquals(listOf<Long?>(home), reported.toList())
        assertEquals(home, preferences.getLong(FarmRepository.SELECTED_FARM_ID, -1))
    }

    @Test
    fun testDeletingTheCurrentFarmRepaintsAndReportsTheSwitch() = runBlocking {
        val home = newFarm("Home")
        newFarm("Meadow", FarmType.Meadowlands)
        val hill = newFarm("Hill", FarmType.Hilltop)
        select(hill)
        listen()
        val before = rowsWhere { it.size == 3 && it.any { row -> row.isCurrent && row.id == hill } }
        assertFalse(before.single { it.id == home }.isCurrent)

        model.delete(hill).join()

        waitUntil { reported.size == 2 }
        settle()
        assertEquals(listOf<Long?>(hill, home), reported.toList())
        val rows = rowsWhere { it.size == 2 && it.any { row -> row.isCurrent && row.id == home } }
        assertEquals(listOf("Home", "Meadow"), rows.map { it.name })
        assertEquals("Standard Farm · Current", rows.single { it.id == home }.typeLine)
    }

    @Test
    fun testDeletingAnotherFarmReportsNoSwitch() = runBlocking {
        val home = newFarm("Home")
        val beach = newFarm("Beach", FarmType.Beach)
        select(home)
        listen()
        rowsWhere { it.size == 2 }

        model.delete(beach).join()
        rowsWhere { it.size == 1 }
        settle()

        assertEquals(listOf<Long?>(home), reported.toList())
    }

    @Test
    fun testSavingAFarmReportsNoSwitch() = runBlocking {
        val home = newFarm("Home")
        select(home)
        listen()

        model.save(home, "Renamed", FarmType.Beach).join()
        model.save(null, "Another", FarmType.Standard).join()
        rowsWhere { it.size == 2 && it.any { row -> row.name == "Renamed" } }
        settle()

        assertEquals(listOf<Long?>(home), reported.toList())
    }

    /** iOS's order (`SDFarmService.allSDFarms`): by name, binary, then by id; the primary farm offers no delete. */
    @Test
    fun theFarmsAreInIOSNameOrderAndThePrimaryCannotBeDeleted() = runBlocking {
        val zeta = newFarm("Zeta")
        val alpha = newFarm("alpha")
        val beta = newFarm("Beta")
        val beta2 = newFarm("Beta")
        select(alpha)

        // Wait for the selected farm's "Current" too, not only the four rows (ASV-530).
        val rows = rowsWhere { it.size == 4 && it.singleOrNull { row -> row.isCurrent }?.id == alpha }

        assertEquals(listOf(beta, beta2, zeta, alpha), rows.map { it.id })
        assertFalse(rows.single { it.id == zeta }.canDelete)
        assertTrue(rows.filter { it.id != zeta }.all { it.canDelete })
        assertEquals("alpha Farm", rows.single { it.isCurrent }.title)
    }
}
