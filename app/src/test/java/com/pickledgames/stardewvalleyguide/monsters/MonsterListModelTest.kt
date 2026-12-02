package com.pickledgames.stardewvalleyguide.monsters

import android.app.Application
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import org.junit.After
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
 * [MonsterListModel] (ASV-302) over [MonstersFixtures] and a Room in-memory store: ports of iOS
 * `MonsterDetailViewModelTests`' monster-list cases (`MonsterDetailViewModelTests.swift:128-186` at `034ccf35`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MonsterListModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val bed = MonstersTestBed(room, "monster-list-model-test")

    @After
    fun clear() = bed.clear()

    private fun model() = MonsterListModel(bed.source(), bed.displayOptions, bed.scope)

    private fun MonsterListModel.awaitState(predicate: (MonsterListState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    /** iOS `testTheListGroupsByAreaWithEachMonsterUnderEachOfItsAreas`. */
    @Test
    fun listGroupsByArea() {
        val state = model().awaitState()
        assertEquals(
            listOf("The Mines", "Skull Cavern", "Volcano Dungeon", "Quarry Mine", "Elsewhere"),
            state.sections.map { it.title },
        )
        assertEquals(listOf("Green Slime", "Bat", "Shadow Brute", "Big Slime"), state.sections[0].rows.map { it.name })
        assertEquals(
            listOf(
                "Floors 1–120",
                "Floors 31–39, Floors 31–39 · Dangerous, Not reached yet",
                "Floors 81–119, Not reached yet",
                "Floors 41–79",
            ),
            state.sections[0].rows.map { it.subtitle },
        )
        assertEquals(listOf("Big Slime"), state.sections[3].rows.map { it.name })
        assertEquals(listOf("Green Slime"), state.sections[4].rows.map { it.name })
        assertEquals("an area-only location adds nothing", listOf(null), state.sections[4].rows.map { it.subtitle })
        assertEquals("Volcano Dungeon: no floors, then the badge", "Not reached yet", state.sections[2].rows.single().subtitle)
        val ids = state.shownRows.map { it.id }
        assertEquals("a row id is unique per area", ids.distinct(), ids)
        assertTrue("mines.green-slime" in ids && "other.green-slime" in ids)
    }

    /** iOS `testTheListsBadgeFollowsTheDeepestFloor`: the kept-open state follows the store (no reload call). */
    @Test
    fun listBadgeFollowsFloor() {
        val model = model()
        fun brute(state: MonsterListState) = state.shownRows.first { it.monsterId == "shadow-brute" }
        assertTrue(brute(model.awaitState()).isNotReached)
        bed.setDeepestFloor(81)
        val reached = brute(model.awaitState { !brute(it).isNotReached })
        assertFalse(reached.isNotReached)
        assertEquals("Floors 81–119", reached.subtitle)
        bed.setDeepestFloor(40)
        assertEquals("Floors 81–119, Not reached yet", brute(model.awaitState { brute(it).isNotReached }).subtitle)
        bed.setGingerIsland(true)
        val sprite = model.awaitState { s -> s.shownRows.any { it.monsterId == "magma-sprite" && !it.isNotReached } }
        assertNull(sprite.shownRows.first { it.monsterId == "magma-sprite" }.subtitle)
    }

    /** iOS `testTheListSortsSearchesAndClearsFromNoMatches`. */
    @Test
    fun listSortsSearchesClears() {
        val model = model()
        model.awaitState()
        select("A–Z", model.menu)
        assertEquals(
            listOf("Bat", "Big Slime", "Green Slime", "Shadow Brute"),
            model.awaitState { it.options.sort == ListSort.ALPHABETICAL }.sections[0].rows.map { it.name },
        )
        assertEquals(ListSort.ALPHABETICAL, bed.displayOptions.options(MonsterListModel.LIST_ID).sort)
        assertFalse(
            "a monster has nothing to complete",
            model.menu.sections.flatMap { it.choices }.any { it.title == "Hide completed" },
        )
        model.search.value = "slime"
        assertEquals(
            setOf("Green Slime", "Big Slime"),
            model.awaitState { it.search == "slime" }.shownRows.map { it.name }.toSet(),
        )
        model.search.value = "zzz"
        val none = model.awaitState { it.search == "zzz" }
        assertEquals(emptyList<MonsterListSection>(), none.sections)
        assertEquals(ListEmptyState.NoMatches, none.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        assertNull(model.awaitState { it.search == "" }.emptyState)
    }

    /** No search and no monsters: no empty state (iOS only says "no matches" while searching). */
    @Test
    fun anEmptyTableShowsNoEmptyState() {
        val state = MonsterListModel.state(emptyList(), NO_FARM_REACH, MonsterListModel(bed.source(), bed.displayOptions, bed.scope).menu.options.value, "")
        assertEquals(emptyList<MonsterListSection>(), state.sections)
        assertNull(state.emptyState)
    }

    /** iOS `testARowOpensItsMonster`. */
    @Test
    fun rowOpensMonster() {
        val model = model()
        val opened = mutableListOf<String>()
        model.openMonster = { opened += it }
        model.open("bat")
        assertEquals(listOf("bat"), opened)
        assertEquals("Search monsters", MonsterListModel.PLACEHOLDER)
        assertEquals("monsters.all", MonsterListModel.LIST_ID)
        assertEquals("Search monsters", KillGoalsModel.PLACEHOLDER)
        assertEquals("monsters.goals", KillGoalsModel.LIST_ID)
    }
}
