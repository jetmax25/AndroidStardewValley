package com.pickledgames.stardewvalleyguide.ui.search

import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.SearchProviders
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Where each search result opens (ASV-143), as iOS `AppShellCoordinator.openSearchResult(_:on:)` at `034ccf35`:
 * an item id opens the item, a villager its page, every other kind Coming soon naming its list's hub row until that
 * list is built.
 */
class SearchRoutingTest {

    private fun entity(kind: SearchKind, title: String = "Title", itemId: String? = null) =
        SearchEntity("${kind.rawValue}:1", kind, title, null, emptyList(), itemId)

    /** Every kind, with no item id. A new [SearchKind] fails here until it is given a destination. */
    private val expected: Map<SearchKind, SearchDestination> = mapOf(
        SearchKind.ITEM to SearchDestination.Item("Title"),
        SearchKind.VILLAGER to SearchDestination.Villager("Title"),
        SearchKind.BUNDLE to SearchDestination.ComingSoon("Community Center"),
        SearchKind.RECIPE to SearchDestination.Item("Title"),
        SearchKind.MUSEUM to SearchDestination.ComingSoon("Museum"),
        SearchKind.MONSTER to SearchDestination.ComingSoon("Monsters"),
        SearchKind.FESTIVAL to SearchDestination.ComingSoon("Calendar"),
        SearchKind.MACHINE to SearchDestination.ComingSoon("Machines"),
        SearchKind.ANIMAL to SearchDestination.ComingSoon("Animals"),
        SearchKind.CRAFTING to SearchDestination.ComingSoon("Crafting"),
        SearchKind.UPGRADE to SearchDestination.ComingSoon("Buildings"),
        SearchKind.QUEST to SearchDestination.ComingSoon("Quests"),
        SearchKind.SECRET_NOTE to SearchDestination.ComingSoon("Secret Notes"),
        SearchKind.SKILL to SearchDestination.ComingSoon("Skills"),
        SearchKind.SHOP to SearchDestination.ComingSoon("Shops"),
        SearchKind.ACHIEVEMENT to SearchDestination.ComingSoon("Achievements"),
        SearchKind.HEART_EVENT to SearchDestination.ComingSoon("Heart Events"),
    )

    @Test
    fun everyKindMapsToADestination() {
        assertEquals("every SearchKind is routed", SearchKind.entries.toSet(), expected.keys)
        SearchKind.entries.forEach { kind ->
            assertEquals(kind.rawValue, expected.getValue(kind), SearchRouting.destination(entity(kind)))
        }
    }

    @Test
    fun anItemIdOpensTheItem_whateverTheKind() {
        SearchKind.entries.forEach { kind ->
            assertEquals(kind.rawValue, SearchDestination.Item("(O)128"), SearchRouting.destination(entity(kind, itemId = "(O)128")))
        }
    }

    @Test
    fun aVillagerOpensItsPageByName() {
        assertEquals(SearchDestination.Villager("Mr. Qi"), SearchRouting.destination(entity(SearchKind.VILLAGER, "Mr. Qi")))
    }

    @Test
    fun everyComingSoonNamesAHubRow() {
        val hubRows = ShellTab.entries.flatMap { tab -> tab.hubRows.map { it.title } }.toSet()
        SearchKind.entries.mapNotNull(SearchRouting::comingSoonFeature).forEach { feature ->
            assertTrue("$feature is a hub row", feature in hubRows)
        }
    }

    @Test
    fun everyShippedResultRoutes_andTheItemKindsAlwaysCarryAnItemId() {
        val entities = runBlocking {
            SearchProviders.all(SearchTestContent.guideData).flatMap { it.searchEntities() }
        }
        assertEquals("every kind is registered", SearchKind.entries.toSet(), entities.map { it.kind }.toSet())
        entities.forEach { entity ->
            val destination = SearchRouting.destination(entity)
            if (entity.kind == SearchKind.ITEM || entity.kind == SearchKind.RECIPE) {
                assertEquals(entity.id, SearchDestination.Item(entity.itemId!!), destination)
            }
        }
    }
}
