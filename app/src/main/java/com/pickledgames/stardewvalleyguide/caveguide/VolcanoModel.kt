package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

// ASV-576: iOS `VolcanoFloorRow`, `VolcanoShopRow` and `VolcanoViewModel` (`Packages/CaveGuideFeature/Sources/
// CaveGuideFeature/CaveAreasViewModels.swift:65-304` at `034ccf35`) without the view, English word for word.

/**
 * One Volcano floor: its "reached" box (the row's one screen-reader stop), its features, the items its mining nodes
 * hold and its monsters (iOS `VolcanoFloorRow`).
 */
data class VolcanoFloorRow(
    /** The floor row's id, `volcano-<n>`. */
    val id: String,
    val floor: Int,
    val isReached: Boolean,
    val features: List<VolcanoFeature>,
    val resources: List<Item>,
    val monsters: List<Monster>,
    /** Whether monster names take a tap (`showMonster` is wired). */
    val monstersOpen: Boolean,
) {
    data class Item(val itemId: String, val name: String)

    data class Monster(val id: String, val name: String)

    /** "Floor 5". */
    val title: String get() = tr("Floor %@", floor)

    /** The features that are chips, in the table's order. */
    val chipFeatures: List<VolcanoFeature> get() = features.filter { it in CHIP_FEATURES }

    /** The other features, in words: "Parrot exit"; null when there are none. */
    val subtitle: String?
        get() {
            val words = features.filter { it !in CHIP_FEATURES }.map(CaveAreasText::featureName)
            return if (words.isEmpty()) null else words.joinToString(" · ")
        }

    /** "Monsters: Magma Sprite, …"; null on a floor with none. */
    val monstersText: String?
        get() = if (monsters.isEmpty()) null else tr("Monsters: %@", monsters.joinToString(", ") { it.name })

    /** "Reached" or "Not reached": the box's state, the row's screen-reader value. */
    val stateText: String get() = if (isReached) trc("CaveGuideFeature", "Reached") else tr("Not reached")

    /** What a screen reader reads for the whole row: the floor, every feature, the resources, the monsters. */
    val accessibilityLabel: String
        get() {
            val parts = mutableListOf(title)
            parts += features.map(CaveAreasText::featureName)
            if (resources.isNotEmpty()) parts += tr("Resources: %@", resources.joinToString(", ") { it.name })
            monstersText?.let { parts += it }
            return parts.joinToString(", ")
        }

    /** The row's custom actions in drawn order: the feature chips, one per resource, then (when they open) one per monster. */
    val actions: List<CaveAreaAction>
        get() = chipFeatures.map(::action) +
            resources.map { CaveAreaAction(tr("Open %@", it.name), CaveAreaAction.Target.Item(it.itemId)) } +
            if (monstersOpen) {
                monsters.map { CaveAreaAction(trc("CaveGuideFeature", "Show %@", it.name), CaveAreaAction.Target.Monster(it.id)) }
            } else {
                emptyList()
            }

    companion object {
        /** The features that take a tap: the Forge opens its screen, the Dwarf shop shows its section. */
        val CHIP_FEATURES: List<VolcanoFeature> = listOf(VolcanoFeature.FORGE, VolcanoFeature.DWARF_SHOP)

        /** A feature chip's tap: "Open Forge", "Show Dwarf shop". */
        fun action(feature: VolcanoFeature): CaveAreaAction = if (feature == VolcanoFeature.FORGE) {
            CaveAreaAction(tr("Open Forge"), CaveAreaAction.Target.Forge)
        } else {
            CaveAreaAction(trc("CaveGuideFeature", "Show %@", CaveAreasText.featureName(feature)), CaveAreaAction.Target.DwarfShop)
        }
    }
}

/** One item of the Volcano dwarf's stock: its name, its price in its currency, and when it is sold (iOS `VolcanoShopRow`). */
data class VolcanoShopRow(
    val id: String,
    val itemId: String,
    /** The item's name, "… recipe" when the dwarf sells the recipe. */
    val title: String,
    /** "1,000g" in gold, else "Cinder Shard ×100". */
    val priceText: String,
    /** "1,000g · Always in stock", "1,200g · 50% chance each day", "1,000g · Until bought · Limit 1". */
    val subtitle: String,
)

/** One snapshot of the Volcano Dungeon screen: iOS `VolcanoViewModel`'s published values after `reload()`. */
data class VolcanoState(
    /** False until the farm's Volcano flags and its row have been read once (the screen draws its header alone). */
    val isLoaded: Boolean = false,
    /** [VolcanoModel.LOCKED_BANNER_TEXT] while the farm's Ginger Island flag is off; null after. */
    val lockedBanner: String? = null,
    /** "Forge reached", or "Forge: not reached yet (floor 10)"; null when the table has no forge floor. */
    val forgeText: String? = null,
    val rows: List<VolcanoFloorRow> = emptyList(),
    val shopRows: List<VolcanoShopRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** Set by "Show Dwarf shop": the anchor the screen scrolls to, then clears ([VolcanoModel.clearScrollTarget]). */
    val scrollTarget: String? = null,
    val search: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
) {
    /** Every floor shown, top to bottom. */
    val shownFloors: List<Int> get() = rows.map { it.floor }
}

/**
 * The Volcano Dungeon on farm [farmId]: a locked banner while the farm has not unlocked Ginger Island, the
 * "Forge reached" line, the floor checklist (the list), then the Dwarf shop (iOS `VolcanoViewModel`).
 *
 * [state] is one flow over the farm's Volcano flags ([VolcanoProgress.reachedIds]), the farm's row
 * ([FarmStore.farms]: its Ginger Island flag), the saved display options, the search and the scroll target: a box, a
 * Farm Settings edit or a menu choice re-emits it (iOS reloads after each and on `farmContextDidChange`). The model is
 * keyed on the farm id (DECISIONS A13): a farm switch is a new model. `volcano` is shared, so the flags are the host's;
 * each write asks [player] at write time ([ChecklistPlayer.forWrite], A20). Writes are `suspend` (the screen runs them
 * through `launchEdit`) and land through the store's flow.
 *
 * Saved under [LIST_ID] with no sort section (floors have one order); hide-completed hides reached floors. The search
 * narrows the floors by title, feature, resource or monster name; the Dwarf shop is not part of the list and always
 * shows. Monster names are plain text when [showMonster] is null.
 */
class VolcanoModel(
    private val tables: CaveGuideTables,
    store: FarmStore,
    /** The farm whose Volcano this screen shows. */
    val farmId: Long,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    player: ChecklistPlayer = ChecklistPlayer.HOST,
    /** Opens an item's detail (iOS `dependencies.openItem`). */
    openItem: (String) -> Unit,
    /** Opens a monster's page (iOS `dependencies.showMonster`); null: monster names are plain text. */
    showMonster: ((String) -> Unit)? = null,
) {
    private val itemOpener = openItem
    private val monsterShower = showMonster

    /**
     * Pushes the Forge screen ("Open Forge"). Set by the screen from composition and cleared on dispose (DECISIONS
     * A22); the model only calls it.
     */
    var openForge: (() -> Unit)? = null

    private val progress = VolcanoProgress(
        floors = tables.caveAreas.volcanoFloors,
        dwarfShop = tables.caveAreas.volcanoDwarfShop,
        store = store,
        farmId = farmId,
        player = player,
    )

    /** Monster names by id, the first row of an id winning (iOS `uniquingKeysWith: { first, _ in first }`). */
    private val monsterNames: Map<String, String> = LinkedHashMap<String, String>().apply {
        tables.monsters.forEach { putIfAbsent(it.id, it.name) }
    }

    /** The search field's text (iOS `search`); a change re-emits [state]. */
    val search = MutableStateFlow("")

    private val scrollTargetState = MutableStateFlow<String?>(null)

    /** The "Sort & filter" menu: saved under [LIST_ID], no sort section. */
    val menu: ListDisplayOptionsMenu =
        ListDisplayOptionsMenu.saved(listId = LIST_ID, store = displayOptions, showsSortSection = false)

    /** The farm's Ginger Island flag; the new-farm default (off) for a farm the store does not hold. */
    private val gingerIslandUnlocked = store.farms()
        .map { farms -> (farms.firstOrNull { it.id == farmId }?.context ?: FarmContext.NEW_FARM_DEFAULT).gingerIslandUnlocked }
        .distinctUntilChanged()


    val state: StateFlow<VolcanoState> = combine(
        progress.reachedIds(),
        gingerIslandUnlocked,
        menu.options,
        search,
        scrollTargetState,
    ) { reached, unlocked, options, text, scrollTarget ->
        state(reached, unlocked, options, text, scrollTarget)
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, VolcanoState())

    /** Whether monster names take a tap. */
    val monstersOpen: Boolean get() = monsterShower != null

    /** iOS `reload()`: every published value from one read. */
    private fun state(
        reached: Set<String>,
        unlocked: Boolean,
        options: ListDisplayOptions,
        text: String,
        scrollTarget: String?,
    ): VolcanoState {
        val query = StardewListSearch(text)
        val all = progress.floors.map { row(it, reached) }
        val matching = all.filter { matches(it, query) }
        val rows = matching.filter { options.showCompleted || !it.isReached }
        return VolcanoState(
            isLoaded = true,
            lockedBanner = if (unlocked) null else LOCKED_BANNER_TEXT,
            forgeText = progress.forgeFloor?.let { floor ->
                if (progress.forgeReached(reached)) FORGE_REACHED_TEXT else tr("Forge: not reached yet (floor %@)", floor.floor)
            },
            rows = rows,
            shopRows = progress.dwarfShop.map(::shopRow),
            emptyState = if (rows.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = matching.isNotEmpty(),
                    filtersActive = query.isActive,
                )
            } else {
                null
            },
            scrollTarget = scrollTarget,
            search = text,
            options = options,
        )
    }

    /** The item's graph name, else its raw id: no invented name (iOS `dependencies.name(of:)`). */
    private fun name(of: String): String = tables.items.item(of)?.name ?: of

    private fun row(floor: VolcanoFloor, reached: Set<String>): VolcanoFloorRow = VolcanoFloorRow(
        id = floor.id,
        floor = floor.floor,
        isReached = progress.isReached(floor, reached),
        features = floor.features,
        resources = floor.resources.map { VolcanoFloorRow.Item(it, name(it)) },
        monsters = floor.monsterIds.map { VolcanoFloorRow.Monster(it, monsterNames[it] ?: it) },
        monstersOpen = monstersOpen,
    )

    private fun shopRow(item: VolcanoShopItem): VolcanoShopRow {
        val name = name(item.itemId)
        val price = item.currencyItemId?.let { "${name(it)} ×${CaveAreasText.number(item.price)}" }
            ?: "${CaveAreasText.number(item.price)}g"
        val parts = mutableListOf(price)
        parts += when (item.availability) {
            VolcanoShopItem.Availability.ALWAYS -> tr("Always in stock")
            VolcanoShopItem.Availability.DAILY_CHANCE -> item.chancePercent?.let { tr("%@%% chance each day", it) } ?: tr("Some days")
            VolcanoShopItem.Availability.UNTIL_PURCHASED -> tr("Until bought")
        }
        item.limit?.let { parts += tr("Limit %@", it) }
        return VolcanoShopRow(
            id = item.id,
            itemId = item.itemId,
            title = if (item.kind == VolcanoShopItem.Kind.RECIPE) tr("%@ recipe", name) else name,
            priceText = price,
            subtitle = parts.joinToString(" · "),
        )
    }

    // Controls

    /**
     * The row's box. A check-off (iOS counts it through its host's check-off wrapper): flips floor
     * [floor]'s flag, read and written in one transaction ([VolcanoProgress.toggle]). A floor the table lacks does
     * nothing.
     */
    suspend fun toggle(floor: Int) {
        val row = progress.floors.firstOrNull { it.floor == floor } ?: return
        progress.toggle(row)
    }

    /** A chip, an icon or a monster name, or its custom action. */
    fun perform(action: CaveAreaAction) {
        when (val target = action.target) {
            is CaveAreaAction.Target.Item -> itemOpener(target.itemId)
            is CaveAreaAction.Target.Monster -> monsterShower?.invoke(target.monsterId)
            CaveAreaAction.Target.Forge -> openForge?.invoke()
            CaveAreaAction.Target.DwarfShop -> scrollTargetState.value = DWARF_SHOP_ANCHOR
        }
    }

    fun openItem(id: String) {
        itemOpener(id)
    }

    /** The screen has scrolled to the target: clears it (iOS sets `scrollTarget = nil`). */
    fun clearScrollTarget() {
        scrollTargetState.value = null
    }

    /** The empty-state row's way out: show completed, or clear the search. A display-choice change, never a write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID = "caveGuide.volcano"
        val PLACEHOLDER: String get() = tr("Search floors")
        val SCREEN_NAME: String get() = tr("Volcano Dungeon")
        val LOCKED_BANNER_TEXT: String
            get() = tr("The Volcano Dungeon is on Ginger Island, which this farm has not unlocked yet (Farm Settings)")
        val FORGE_REACHED_TEXT: String get() = tr("Forge reached")
        val FLOORS_TITLE: String get() = tr("Floors")
        val DWARF_SHOP_TITLE: String get() = tr("Dwarf shop")

        /** The id the Dwarf shop section scrolls to. */
        const val DWARF_SHOP_ANCHOR = "caveGuide.volcano.dwarfShop"

        /** The floor number, the features, the resources and the monsters (iOS `matches`). */
        fun matches(row: VolcanoFloorRow, query: StardewListSearch): Boolean {
            val haystack = listOf(row.title) + row.features.map(CaveAreasText::featureName) +
                row.resources.map { it.name } + row.monsters.map { it.name }
            return haystack.any(query::matches)
        }
    }
}
