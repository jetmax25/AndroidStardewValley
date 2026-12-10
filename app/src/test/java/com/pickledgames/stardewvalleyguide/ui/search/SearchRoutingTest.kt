package com.pickledgames.stardewvalleyguide.ui.search

import android.app.Application
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.SearchProviders
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterRoutes
import com.pickledgames.stardewvalleyguide.ui.checklists.museum.MuseumRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shops.ShopsRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Where each search result opens (ASV-143), as iOS `AppShellCoordinator.openSearchResult(_:on:)` at `034ccf35`:
 * an item id opens the item, a villager its page, every other kind Coming soon naming its list's hub row until that
 * list is built. ASV-200: a bundle or a lost book opens its Checklists route, built with `Uri.encode` (hence Robolectric).
 * ASV-173: a heart event opens its page, `event/{id}`, on the searched tab.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SearchRoutingTest {

    private fun entity(kind: SearchKind, title: String = "Title", itemId: String? = null) =
        SearchEntity("${kind.rawValue}:1", kind, title, null, emptyList(), itemId)

    /** Every kind, with no item id. A new [SearchKind] fails here until it is given a destination. */
    private val expected: Map<SearchKind, SearchDestination> = mapOf(
        SearchKind.ITEM to SearchDestination.Item("Title"),
        SearchKind.VILLAGER to SearchDestination.Villager("Title"),
        SearchKind.BUNDLE to SearchDestination.Route("tab/Checklists/bundle-record/Title"),
        SearchKind.RECIPE to SearchDestination.Item("Title"),
        SearchKind.MUSEUM to SearchDestination.Route("tab/Checklists/museum/1"),
        SearchKind.MONSTER to SearchDestination.Route("tab/Checklists/monster/1"),
        SearchKind.FESTIVAL to SearchDestination.Route("tab/Checklists/festival/1"),
        SearchKind.MACHINE to SearchDestination.Route("tab/Checklists/machine/1"),
        SearchKind.ANIMAL to SearchDestination.Route("tab/Checklists/animal/1"),
        SearchKind.CRAFTING to SearchDestination.Route("tab/Checklists/crafting/1"),
        SearchKind.UPGRADE to SearchDestination.Route("tab/Checklists/upgrade/1"),
        SearchKind.QUEST to SearchDestination.Route("tab/Checklists/quest/1"),
        SearchKind.SECRET_NOTE to SearchDestination.Route("tab/Checklists/secretNote/1"),
        SearchKind.SKILL to SearchDestination.Route("tab/Checklists/skill/1"),
        SearchKind.SHOP to SearchDestination.Route("tab/Checklists/shop/1"),
        SearchKind.ACHIEVEMENT to SearchDestination.Route("tab/Checklists/achievement/1"),
        SearchKind.HEART_EVENT to SearchDestination.Route("tab/Checklists/event/1"),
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

    /**
     * ASV-200: a bundle opens its page by name (its standard record, ASV-265), a lost book its museum page by row id, on
     * the searched tab. ASV-500: a shop opens its stock, `shop/<id>`, on the searched tab too (it was Coming soon "Shops"
     * until sprint 7).
     */
    @Test
    fun aBundleAndALostBook_openTheirChecklistsRoutes_onTheSearchedTab_andAShopOpensItsStock() {
        val bundle = SearchEntity("bundle:spring-crops-bundle", SearchKind.BUNDLE, "Spring Crops Bundle", "Pantry", emptyList(), null)
        val lostBook = SearchEntity("museum:lostbook:1", SearchKind.MUSEUM, "The Secret of the Stardrop", null, emptyList(), null)
        for (tab in ShellTab.entries) {
            assertEquals(
                SearchDestination.Route(CommunityCenterRoutes.standardBundle(tab, "Spring Crops Bundle")),
                SearchRouting.destination(bundle, tab),
            )
            assertEquals(SearchDestination.Route(MuseumRoutes.museum(tab, "lostbook:1")), SearchRouting.destination(lostBook, tab))
            assertEquals(SearchDestination.Route(ShopsRoutes.shop(tab, "1")), SearchRouting.destination(entity(SearchKind.SHOP), tab))
        }
        assertEquals("tab/Explore/bundle/Spring%20Crops%20Bundle", CommunityCenterRoutes.bundle(ShellTab.Explore, "Spring Crops Bundle"))
        assertEquals("tab/Today/museum/lostbook%3A1", MuseumRoutes.museum(ShellTab.Today, "lostbook:1"))
    }

    /**
     * ASV-173 (iOS `openSearchResult` `.heartEvent`): `heartEvent:<id>`, as `HeartEventsSearchProvider` writes it, opens
     * `event/<id>` on the searched tab; an id that does not parse goes to the page as it is, which shows the whole
     * Heart Events list for an id no villager lists (`HeartEventScreenTest`).
     */
    @Test
    fun aHeartEvent_opensItsPageOnTheSearchedTab_andAnUnparsedIdFallsBackThroughThePage() {
        val abigail = SearchEntity("heartEvent:154", SearchKind.HEART_EVENT, "Abigail: 14 hearts", null, emptyList(), null)
        val broken = SearchEntity("heartEvent:abc", SearchKind.HEART_EVENT, "Abigail: 14 hearts", null, emptyList(), null)
        for (tab in ShellTab.entries) {
            assertEquals(SearchDestination.Route(ShellRoutes.event(tab, "154")), SearchRouting.destination(abigail, tab))
            assertEquals(SearchDestination.Route(ShellRoutes.event(tab, "heartEvent:abc")), SearchRouting.destination(broken, tab))
        }
        assertEquals("tab/Today/event/154", ShellRoutes.event(ShellTab.Today, "154"))
        assertEquals("tab/Explore/event/heartEvent%3Aabc", ShellRoutes.event(ShellTab.Explore, "heartEvent:abc"))
        assertNull(SearchRouting.comingSoonFeature(SearchKind.HEART_EVENT))
    }

    /**
     * ASV-300: the kinds `ChecklistsRoutes.searchRoute` always routes never fall back to Coming soon (backlog 9.1.5);
     * ASV-400: nor do a machine, an animal and a building upgrade; ASV-500: nor do a festival and a shop.
     */
    @Test
    fun theRoutedChecklistsKinds_haveNoComingSoon() {
        val routed = listOf(
            SearchKind.BUNDLE, SearchKind.MUSEUM, SearchKind.MONSTER, SearchKind.SKILL, SearchKind.ACHIEVEMENT,
            SearchKind.MACHINE, SearchKind.ANIMAL, SearchKind.UPGRADE, SearchKind.FESTIVAL, SearchKind.SHOP,
        )
        for (kind in routed) {
            assertNull(kind.rawValue, SearchRouting.comingSoonFeature(kind))
        }
    }

    /**
     * ASV-500 (iOS `openSearchResult` `.festival`, `.shop`, `AppShellCoordinator.swift:2161-2167`, `:2211-2215`): a
     * festival opens `festival/<id>` and a shop `shop/<id>` on the searched tab, the ids read as their providers write
     * them; an entity id that does not parse opens the festival list or Shops.
     */
    @Test
    fun aFestivalAndAShop_openTheirPagesOnTheSearchedTab_andAnUnparsedIdOpensTheList() {
        val luau = SearchEntity("festival:luau", SearchKind.FESTIVAL, "Luau", "Summer 11", emptyList(), null)
        val blacksmith = SearchEntity("shop:blacksmith", SearchKind.SHOP, "Blacksmith", null, emptyList(), null)
        for (tab in ShellTab.entries) {
            assertEquals(SearchDestination.Route(CalendarRoutes.festival(tab, "luau")), SearchRouting.destination(luau, tab))
            assertEquals(SearchDestination.Route(ShopsRoutes.shop(tab, "blacksmith")), SearchRouting.destination(blacksmith, tab))
            assertEquals(
                SearchDestination.Route(CalendarRoutes.festivals(tab)),
                SearchRouting.destination(SearchEntity("luau", SearchKind.FESTIVAL, "Luau", null, emptyList(), null), tab),
            )
            assertEquals(
                SearchDestination.Route(ShopsRoutes.shops(tab)),
                SearchRouting.destination(SearchEntity("blacksmith", SearchKind.SHOP, "Blacksmith", null, emptyList(), null), tab),
            )
        }
        assertEquals("tab/Villagers/festival/luau", CalendarRoutes.festival(ShellTab.Villagers, "luau"))
        assertEquals("tab/Explore/shop/blacksmith", ShopsRoutes.shop(ShellTab.Explore, "blacksmith"))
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
