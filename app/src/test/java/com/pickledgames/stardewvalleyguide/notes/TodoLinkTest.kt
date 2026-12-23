package com.pickledgames.stardewvalleyguide.notes

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

/**
 * ASV-426: [TodoLink], a port of iOS `TodoLinkTests` (`Packages/FarmStorage/Tests/FarmStorageTests/TodoLinkTests.swift`
 * at `034ccf35`). The shipped two-argument shape ([TodoLink.withoutDueDay]) ignores a due day; the due path carries it
 * into the store.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class TodoLinkTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("todo-link-test", Context.MODE_PRIVATE)

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    @Test
    fun testTheShippedTwoArgumentInitForwardsIdAndTitleAndIgnoresADueDay() = runBlocking {
        val calls = mutableListOf<String>()
        val link = TodoLink.withoutDueDay(isAdded = { "(O)24|Parsnip" in calls }, add = { id, title -> calls += "$id|$title" })
        assertFalse(link.isAdded())
        link.add("(O)24", "Parsnip")
        assertEquals(listOf("(O)24|Parsnip"), calls)
        assertTrue(link.isAdded())
        link.add("(O)24", "Parsnip", dueDay = 40)
        assertEquals("the shipped add takes no due day", listOf("(O)24|Parsnip", "(O)24|Parsnip"), calls)
    }

    @Test
    fun testTheDuePathHandsTheDueDayToTheHost() = runBlocking {
        val calls = mutableListOf<String>()
        val link = TodoLink(isAdded = { false }, addDue = { id, title, due -> calls += "$id|$title|${due ?: "nil"}" })
        link.add("quest:x", "Order", dueDay = 92)
        link.add("bundle:Spring Crops", "Spring Crops")
        assertEquals(listOf("quest:x|Order|92", "bundle:Spring Crops|Spring Crops|nil"), calls)
    }

    /** Over a real store: the due day lands on the to-do, a second add of the link adds nothing, and no flag is set. */
    @Test
    fun testOverTheStoreTheDueDayIsSetAndTheLinkDedupesWithoutAFlag() = runBlocking {
        val farmDao = room.db.getFarmDao()
        val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
        val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
        val todos = TodoStore(store, farm, today = { 80 })
        val link = TodoLink.forEntity(todos, "quest:x")
        assertFalse(link.isAdded())
        link.add("quest:x", "Order", dueDay = 92)
        link.add("quest:x", "Order", dueDay = 92)
        assertEquals(1, todos.all().size)
        val record = todos.all().first()
        assertEquals(92, record.dueDay)
        assertEquals("quest:x", record.linkedEntityId)
        assertTrue(link.isAdded())
        assertEquals(emptySet<String>(), store.completedIds(farm, TodoStore.DOMAIN).first())
    }

    /**
     * ASV-538: [TodoLink.currentFarm], the link the item, bundle and quest pages share (iOS
     * `AppShellCoordinator.todoLink(entityId:)`). Each emission is recorded as whether its link reads added, null for
     * no link. A day change on the current farm keeps its store (the farm-id key, A13), so it emits nothing: a second
     * store would emit its link once more. After the switch, a change on the old farm reaches no link (ASV-634).
     */
    @Test
    fun currentFarm_isNullWithNoFarm_andFollowsAFarmSwitch() = runBlocking {
        val farmDao = room.db.getFarmDao()
        val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
        val emissions = MutableStateFlow<List<Boolean?>>(emptyList())
        val scope = room.scope()
        scope.launch {
            TodoLink.currentFarm(store, ENTITY).collect { link -> emissions.value += link?.isAdded() }
        }
        suspend fun await(predicate: (List<Boolean?>) -> Boolean) =
            withTimeout(10_000) { emissions.first(predicate) }

        assertEquals("no farm: no link", listOf<Boolean?>(null), await { it == listOf(null) })

        val a = farmDao.insertFarm(Farm("A", FarmType.Standard))
        assertEquals("A's link, not added", listOf(null, false), await { it == listOf(null, false) })

        TodoStore(store, a, today = { 1 }).add("Parsnip", ENTITY)
        assertEquals("added on A", listOf(null, false, true), await { it == listOf(null, false, true) })

        store.updateContext(a) { it.copy(day = it.day + 1) }
        withTimeout(10_000) { store.currentFarm().first { it?.id == a && it.context.day == 2 } }
        delay(QUIET_MS) // room for a second store's emission, which the farm-id key never makes
        assertEquals("a day change built a second store", listOf(null, false, true), emissions.value)

        val b = farmDao.insertFarm(Farm("B", FarmType.Standard))
        store.selectFarm(b)
        shadowOf(Looper.getMainLooper()).idle() // the preference listener FarmStore.currentFarm follows
        assertEquals(
            "B's link, not added", listOf(null, false, true, false), await { it == listOf(null, false, true, false) },
        )

        TodoStore(store, a, today = { 1 }).add("Ancient Seed", OTHER_ENTITY)
        withTimeout(10_000) { TodoStore(store, a, today = { 1 }).todos().first { it.size == 2 } }
        delay(QUIET_MS) // room for A's link to (wrongly) emit again
        assertEquals("a change on farm A reached B's link", listOf(null, false, true, false), emissions.value)

        TodoStore(store, b, today = { 1 }).add("Parsnip", ENTITY)
        assertEquals(
            "added on B",
            listOf(null, false, true, false, true),
            await { it == listOf(null, false, true, false, true) },
        )
    }

    @Test
    fun theButtonsWordsAreIos() {
        assertEquals("Add to to-do", TodoLink.ADD_TITLE)
        assertEquals("Added", TodoLink.ADDED_TITLE)
    }

    private companion object {
        const val ENTITY = "(O)24"
        const val OTHER_ENTITY = "(O)114"

        /** How long a change that must not emit gets to (wrongly) emit. */
        const val QUIET_MS = 500L
    }
}
