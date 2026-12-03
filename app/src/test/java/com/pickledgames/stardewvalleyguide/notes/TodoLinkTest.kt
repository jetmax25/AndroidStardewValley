package com.pickledgames.stardewvalleyguide.notes

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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

    @Test
    fun theButtonsWordsAreIos() {
        assertEquals("Add to to-do", TodoLink.ADD_TITLE)
        assertEquals("Added", TodoLink.ADDED_TITLE)
    }
}
