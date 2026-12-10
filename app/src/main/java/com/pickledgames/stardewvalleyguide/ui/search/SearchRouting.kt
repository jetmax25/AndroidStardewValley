package com.pickledgames.stardewvalleyguide.ui.search

import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.HeartEventsSearchProvider
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsRoutes
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/** Where a search result opens (ASV-143). */
sealed interface SearchDestination {
    /** The universal item detail for [id]. */
    data class Item(val id: String) : SearchDestination

    /** The villager detail for the `Villagers.json` row [name]. */
    data class Villager(val name: String) : SearchDestination

    /** A feature's own [route] (it names the tab), built by its route file: a bundle, a lost book (ASV-200). */
    data class Route(val route: String) : SearchDestination

    /** Coming soon naming [feature]: the hub row of the kind's screen, until that screen's sprint binds it. */
    data class ComingSoon(val feature: String) : SearchDestination
}

/**
 * Where each search result opens, on the tab it was searched from. Port of iOS
 * `AppShellCoordinator.openSearchResult(_:on:)` (`AppShellCoordinator.swift:2133-2240` at `034ccf35`):
 *
 * - an entity with an item id (an item, a recipe, a museum entry with its item) opens that item's detail;
 * - an item or recipe without one opens the item detail for its title, as iOS opens `GDItemID(entity.title)`;
 * - a villager opens the villager detail;
 * - a bundle, or a museum entry with no item (a lost book), opens its Checklists route on [destination]'s tab
 *   ([ChecklistsRoutes.searchRoute], ASV-200); so do a crafting recipe, a quest, a secret note (ASV-240), a monster,
 *   a skill and an achievement (ASV-300), a machine, an animal and a building upgrade (their Farm routes, ASV-400);
 * - a heart event opens its page, `event/{id}` on the searched tab (ASV-173, iOS `.heartEvent`), the id read as
 *   [HeartEventsSearchProvider] writes it ([heartEventRoute]);
 * - a festival opens its page and a shop its stock on the searched tab, an unparsable id the festival list or Shops
 *   ([ExploreRoutes.searchRoute], ASV-500);
 * - every other kind would open its own detail, falling back to the list that holds it. None of those screens is
 *   in the new app yet, so each opens Coming soon naming that list's hub row ([comingSoonFeature]); each sprint
 *   that builds the screen replaces its line here.
 */
object SearchRouting {

    /**
     * Where [entity] opens when searched from [tab] (only a [SearchDestination.Route] names the tab; the default is
     * the Checklists tab, where those routes' hub rows live).
     */
    fun destination(entity: SearchEntity, tab: ShellTab = ShellTab.Checklists): SearchDestination {
        entity.itemId?.let { return SearchDestination.Item(it) }
        return when (entity.kind) {
            SearchKind.ITEM, SearchKind.RECIPE -> SearchDestination.Item(entity.title)
            SearchKind.VILLAGER -> SearchDestination.Villager(entity.title)
            SearchKind.HEART_EVENT -> SearchDestination.Route(heartEventRoute(entity, tab))
            SearchKind.FESTIVAL, SearchKind.SHOP ->
                SearchDestination.Route(checkNotNull(ExploreRoutes.searchRoute(entity, tab)))
            else -> ChecklistsRoutes.searchRoute(entity, tab)?.let { SearchDestination.Route(it) }
                ?: SearchDestination.ComingSoon(checkNotNull(comingSoonFeature(entity.kind)))
        }
    }

    /**
     * The hub row (its title in `ShellHubs`) whose screen a [kind] with no item id falls back to on iOS, or null for
     * a kind that never opens Coming soon (an item, a recipe, a villager, a heart event, and the kinds
     * [ChecklistsRoutes.searchRoute] always routes: a bundle, a museum entry, a monster, a skill, an achievement,
     * ASV-300; a machine, an animal, a building upgrade, ASV-400; a festival and a shop, [ExploreRoutes.searchRoute],
     * ASV-500). Exhaustive, so a new [SearchKind] does not compile until it is routed.
     */
    fun comingSoonFeature(kind: SearchKind): String? = when (kind) {
        SearchKind.ITEM, SearchKind.RECIPE, SearchKind.VILLAGER, SearchKind.HEART_EVENT,
        SearchKind.BUNDLE, SearchKind.MUSEUM, SearchKind.MONSTER, SearchKind.SKILL, SearchKind.ACHIEVEMENT,
        SearchKind.MACHINE, SearchKind.ANIMAL, SearchKind.UPGRADE, SearchKind.FESTIVAL, SearchKind.SHOP -> null
        SearchKind.CRAFTING -> "Crafting"
        SearchKind.QUEST -> "Quests"
        SearchKind.SECRET_NOTE -> "Secret Notes"
    }

    /**
     * A heart event result's page on [tab]: `event/<event id>`, the id parsed as [HeartEventsSearchProvider.eventId]
     * reads `heartEvent:<event id>`. An entity id that does not parse goes to the page as it is: the page shows the
     * whole Heart Events list for an id no villager lists, as iOS falls back to `makeEventsScreen` (ASV-173).
     */
    fun heartEventRoute(entity: SearchEntity, tab: ShellTab): String =
        ShellRoutes.event(tab, HeartEventsSearchProvider.eventId(entity.id)?.toString() ?: entity.id)

    /** Pushes [entity]'s destination on [tab], the tab it was searched from (iOS pushes on the search's own stack). */
    fun open(entity: SearchEntity, tab: ShellTab, navigator: ShellNavigator) {
        when (val destination = destination(entity, tab)) {
            is SearchDestination.Item -> navigator.openItem(tab, destination.id)
            is SearchDestination.Villager -> navigator.openVillager(tab, destination.name)
            is SearchDestination.Route -> navigator.push(destination.route)
            is SearchDestination.ComingSoon -> navigator.openComingSoon(tab, destination.feature)
        }
    }
}
