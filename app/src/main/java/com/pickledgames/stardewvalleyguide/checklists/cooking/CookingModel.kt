package com.pickledgames.stardewvalleyguide.checklists.cooking

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.RecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** One ingredient of a dish: iOS `Ingredient` (`Recipe.swift` at `034ccf35`). [itemId] is null for the generic "Fish". */
data class DishIngredient(val name: String, val count: Int, val itemId: String?) {
    /** "Egg ×2"; the name alone for one. iOS `displayLabel`. */
    val displayLabel: String get() = if (count > 1) "$name ×$count" else name
}

/**
 * One dish as the Cooking list shows it: iOS `Recipe` (`Recipe.swift` at `034ccf35`), built from a `Recipes.json` row of
 * kind `cooking`. [id] is the row's `legacyKey` (iOS `cookedDishId`), the key "cooked" is stored by; [itemId] is the
 * row's id, the dish's item. [energy] can be negative (a dish that costs energy): never clamped.
 */
data class Dish(
    val id: Int,
    val itemId: String,
    val name: String,
    val energy: Int,
    val health: Int,
    val price: Int,
    val sources: List<String>,
    val ingredients: List<DishIngredient>,
    val isCompleted: Boolean,
) {
    /** The entity id of this dish's row in [TrackerDomains.COOKED_DISHES]: `legacyKey` as a decimal string. */
    val entityId: String get() = id.toString()

    companion object {
        fun of(row: RecipeRow, isCompleted: Boolean): Dish = Dish(
            id = row.legacyKey,
            itemId = row.id,
            name = row.name,
            energy = row.stats.energy ?: 0,
            health = row.stats.health ?: 0,
            price = row.stats.price ?: 0,
            sources = row.sources,
            ingredients = row.ingredients.map { DishIngredient(it.name, it.count, it.itemId) },
            isCompleted = isCompleted,
        )
    }
}

/**
 * The Cooking list's sorts: iOS `CookingSort` (`CookingViewModel.swift:6-19`). In-game and A–Z are the shared
 * [ListSort]s; Price, Energy and Health are custom sorts, stored as [ListDisplayOptions.customSort] = [raw].
 */
enum class CookingSort(val raw: String) {
    IN_GAME("inGame"),
    ALPHABETICAL("alphabetical"),
    PRICE("price"),
    ENERGY("energy"),
    HEALTH("health"),
    ;

    /** True for the sorts that read a figure, the ones High / Low means anything to. */
    val isMetric: Boolean get() = this == PRICE || this == ENERGY || this == HEALTH

    /** The dish's figure this sort reads, or null for in-game and A–Z. */
    fun metric(dish: Dish): Int? = when (this) {
        IN_GAME, ALPHABETICAL -> null
        PRICE -> dish.price
        ENERGY -> dish.energy
        HEALTH -> dish.health
    }

    companion object {
        /**
         * The sort [options] stand for (iOS `CookingListViewController.apply`): a custom key this list offers, else the
         * saved standard sort. A saved custom key the list no longer offers falls back to [ListDisplayOptions.sort], as
         * the menu's mark does.
         */
        fun of(options: ListDisplayOptions): CookingSort =
            entries.firstOrNull { it.isMetric && it.raw == options.customSort }
                ?: if (options.sort == ListSort.IN_GAME) IN_GAME else ALPHABETICAL
    }
}

/** The dish detail's figures: one stats row, no quality (iOS `CookingDetailViewController.statRow`). */
data class DishStats(val gold: Int, val health: Int, val energy: Int)

/**
 * What the dish detail shows (iOS `CookingDetailViewController` at `034ccf35`): the header ([name], the sprite of
 * [itemId]), one stats row, the ingredients ("Recipe") and the sources ("How To Get"), "—" alone when the dish has none.
 */
data class DishDetail(
    val dish: Dish,
    val stats: DishStats,
    val sources: List<String>,
) {
    val name: String get() = dish.name
    val itemId: String get() = dish.itemId
    val ingredients: List<DishIngredient> get() = dish.ingredients
    val isCompleted: Boolean get() = dish.isCompleted
}

/**
 * One snapshot of the Cooking list: iOS `CookingViewModel` (`CookingViewModel.swift:21-85`) with its display choices
 * applied. [all] is every dish in table order with its completion as of this snapshot.
 */
data class CookingState(
    val all: List<Dish>,
    val sort: CookingSort,
    /** Direction of Price, Energy and Health: true = high first. Low first while the `order` extra is absent. */
    val highFirst: Boolean,
    /** Hide completed ("Missing"). */
    val showOnlyIncomplete: Boolean,
    /** The search field's text. */
    val search: String = "",
) {
    /** The dishes the filters leave, in the sort, before the search. iOS `recipes`. */
    val recipes: List<Dish> get() = CookingModel.sorted(all.filter { !showOnlyIncomplete || !it.isCompleted }, sort, highFirst)

    /** [recipes] that match [search] (the list header's "Search dishes"). */
    fun recipes(search: String): List<Dish> {
        val query = StardewListSearch(search)
        return recipes.filter { query.matches(it.name) }
    }

    /** What the list draws now: [recipes] for this snapshot's [search]. */
    val rows: List<Dish> get() = recipes(search)

    /**
     * What to say when [recipes] for [search] is empty (iOS `reloadRows`): the filters' own state when they leave
     * nothing ("All done!" under Missing), [ListEmptyState.NoMatches] when the search alone does, null otherwise.
     */
    fun emptyState(search: String = this.search): ListEmptyState? {
        if (recipes.isEmpty()) {
            return ListEmptyState.resolve(
                hidingCompleted = showOnlyIncomplete,
                matchesWithCompleted = all.isNotEmpty(),
                filtersActive = false,
            )
        }
        return if (recipes(search).isEmpty()) ListEmptyState.NoMatches else null
    }

    /** Dish [id] (its `legacyKey`) with its completion as of this snapshot, whatever the filters hide. iOS `current`. */
    fun current(id: Int): Dish? = all.firstOrNull { it.id == id }
}

/**
 * The Cooking list's logic and the dish detail's data (ASV-207): a port of iOS `CookingViewModel` and the model half of
 * `CookingListViewController` / `CookingDetailViewController` (`Packages/CookingFeature` at `034ccf35`), as a plain class
 * fed by [Flow]s. Screens (ASV-219, ASV-220) collect [state] / [detail], set [search] and draw [menu].
 *
 * - Dishes: `Recipes.json` rows of kind `cooking` with all three stats (iOS `RecipeRow.dto`).
 * - Cooked: [TrackerDomains.COOKED_DISHES] (`eventIds`), entity = `legacyKey.toString()`, per-player ([ProgressScope]):
 *   [state] and [detail] read the viewed player's rows and re-key on a switch ([ChecklistPlayer.viewedOn]); [toggle] asks
 *   the player when it runs ([ChecklistPlayer.forWrite], ASV-412), never the player the screen drew.
 * - Display choices: saved under [LIST_ID]; Price, Energy and Health are custom sorts; High / Low is the `order` extra
 *   (`high` = high first, absent = low first), in the menu only while a metric sort is on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CookingModel(
    private val store: FarmStore,
    private val guideData: GuideData,
    displayOptions: ListDisplayOptionsStore,
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
) {
    /** The search field's text ("Search dishes"). */
    val search = MutableStateFlow("")

    /**
     * The list's "Sort & filter" choices, saved under [LIST_ID]: Sort (In-game order, A–Z, Price, Energy, Health),
     * Completed, then Order while the sort reads a figure. iOS `CookingListViewController.displayMenu`.
     */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
        listId = LIST_ID,
        store = displayOptions,
        customSorts = CUSTOM_SORTS,
        extraSections = { menu -> orderSections(menu) },
    )

    /**
     * The list for [farm]: re-emits on every cooked check-off of the viewed player, every switch of player, every menu
     * choice and every search.
     */
    fun state(farm: StoredFarm): Flow<CookingState> =
        combine(cooked(farm), menu.options, search) { cooked, options, text ->
            CookingState(
                all = dishRows(guideData).map { Dish.of(it, it.legacyKey.toString() in cooked) },
                sort = CookingSort.of(options),
                highFirst = isHighFirst(options),
                showOnlyIncomplete = !options.showCompleted,
                search = text,
            )
        }.distinctUntilChanged()

    /**
     * Flips [dish]'s cooked flag on [farm] for the player viewed **now** ([ChecklistPlayer.forWrite], iOS `farmhandID()`
     * at write time), the read and the write in one transaction. A check-off; iOS `toggleDish`.
     */
    suspend fun toggle(farm: StoredFarm, dish: Dish) {
        store.toggleCompleted(farm.id, TrackerDomains.COOKED_DISHES, dish.entityId, player.forWrite(farm.id))
    }

    /** The viewed player's cooked dishes on [farm], re-keyed on every switch. */
    private fun cooked(farm: StoredFarm): Flow<Set<String>> = player.viewedOn(farm.id).flatMapLatest { playerId ->
        store.completedIds(farm.id, TrackerDomains.COOKED_DISHES, playerId)
    }

    /** The detail of dish [dishId] (its `legacyKey`) on [farm], following its cooked flag; null for an unknown id. */
    fun detail(farm: StoredFarm, dishId: Int): Flow<DishDetail?> =
        cooked(farm).map { cooked ->
            dishRows(guideData).firstOrNull { it.legacyKey == dishId }?.let { row ->
                val dish = Dish.of(row, row.legacyKey.toString() in cooked)
                DishDetail(
                    dish = dish,
                    stats = DishStats(gold = dish.price, health = dish.health, energy = dish.energy),
                    sources = dish.sources.ifEmpty { listOf(NO_SOURCE) },
                )
            }
        }.distinctUntilChanged()

    /** The dish whose item is [itemId] (item detail's "Cooking details"), as its `legacyKey`; null when none. */
    suspend fun dishId(itemId: String): Int? = dishRows(guideData).firstOrNull { it.id == itemId }?.legacyKey

    /** The empty state's way out: show completed, or clear the search. Display choices only. */
    fun resolve(emptyState: ListEmptyState) {
        when (emptyState) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    /**
     * The Order section, only for a sort it means anything to (iOS `orderSections`): In-game and A–Z have none. It
     * writes the `order` extra, `high` for high first and nothing for low first.
     */
    private fun orderSections(menu: ListDisplayOptionsMenu): List<ListDisplayOptionsMenu.Section> {
        val options = menu.options.value
        if (!CookingSort.of(options).isMetric) return emptyList()
        return listOf(
            ListDisplayOptionsMenu.Section.highLow(isHighFirst(options)) { highFirst ->
                menu.update { it.withExtra(ORDER_EXTRA, if (highFirst) HIGH_FIRST_VALUE else null) }
            },
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it. iOS `CookingListViewController.listID`. */
        const val LIST_ID = "cooking"

        /** The extras key for High / Low. Persisted: never change it. iOS `orderExtra`. */
        const val ORDER_EXTRA = "order"

        /** Its value for high first; absent is low first. Persisted: never change it. iOS `highFirstValue`. */
        const val HIGH_FIRST_VALUE = "high"

        /** The `Recipes.json` kind the list reads. */
        const val COOKING_KIND = "cooking"

        // Words the list and the detail draw. English until the languages ticket (S9, D9).
        val PRICE_TITLE: String get() = tr("Price")
        val ENERGY_TITLE: String get() = tr("Energy")
        val HEALTH_TITLE: String get() = tr("Health")
        val PLACEHOLDER: String get() = tr("Search dishes")

        /** The one "How To Get" row of a dish with no source. iOS `CookingDetailViewController` ("—"). */
        const val NO_SOURCE = "—"

        /** "Missing | All" alone is a pill row; Sort and Order are in the sheet. iOS `pillSections`. */
        val PILL_SECTIONS: List<String> = listOf(ListDisplayOptionsMenu.COMPLETED_SECTION_KEY)

        /** Price, Energy and Health after In-game order and A–Z, keyed by [CookingSort.raw]. */
        val CUSTOM_SORTS: List<ListDisplayOptionsMenu.CustomSort> get() = listOf(
            ListDisplayOptionsMenu.CustomSort(CookingSort.PRICE.raw, PRICE_TITLE),
            ListDisplayOptionsMenu.CustomSort(CookingSort.ENERGY.raw, ENERGY_TITLE),
            ListDisplayOptionsMenu.CustomSort(CookingSort.HEALTH.raw, HEALTH_TITLE),
        )

        fun isHighFirst(options: ListDisplayOptions): Boolean = options.extras[ORDER_EXTRA] == HIGH_FIRST_VALUE

        /** Every dish row: `Recipes.json` rows of kind `cooking` with all three stats (iOS skips the rest), in table order. */
        suspend fun dishRows(guideData: GuideData): List<RecipeRow> =
            guideData.recipes().rows.filter {
                it.kind == COOKING_KIND && it.stats.price != null && it.stats.energy != null && it.stats.health != null
            }

        /**
         * [dishes] in [sort] (iOS `sorted`): in-game by item id with unnumbered dishes last; A–Z by name; a metric low or
         * high first, ties by name A–Z in either direction.
         */
        fun sorted(dishes: List<Dish>, sort: CookingSort, highFirst: Boolean): List<Dish> = when (sort) {
            CookingSort.IN_GAME -> dishes.sortedInGameOrder(id = { it.itemId }, name = { it.name })
            CookingSort.ALPHABETICAL -> dishes.sortedBy { it.name }
            CookingSort.PRICE, CookingSort.ENERGY, CookingSort.HEALTH -> dishes.sortedWith { one, two ->
                val a = sort.metric(one)
                val b = sort.metric(two)
                when {
                    a == null || b == null || a == b -> one.name.compareTo(two.name)
                    highFirst -> b.compareTo(a)
                    else -> a.compareTo(b)
                }
            }
        }
    }
}
