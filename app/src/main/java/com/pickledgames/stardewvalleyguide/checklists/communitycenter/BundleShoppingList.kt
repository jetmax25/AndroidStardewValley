package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.BundleItem
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch

// ASV-204: "What can I fill this season". iOS `BundleShoppingListBuilder.swift` and
// `CommunityCenterShoppingViewModel.swift` (SVG-207, `034ccf35`). Pure: the bundles the Community Center shows now
// (ASV-201's rooms), the bundle table and the farm's season in, the shopping list out.

/**
 * Where a line is grouped: the kinds of source the item table has. There is no artisan or shop group, because no item
 * source has such a kind. iOS `ShoppingSourceGroup`.
 */
enum class ShoppingSourceGroup(private val titleKey: String) {
    FORAGE(L("Forage")), CROPS(L("Crops")), FISH(L("Fish")), OTHER(L("Other"));

    val title: String get() = tr(titleKey)

    companion object {
        /**
         * The first of forage, grow, fish among [kinds], so an item that is both foraged and grown is Forage. Anything
         * else, a museum find or no source at all, is Other. iOS `ShoppingSourceGroup.of(kinds:)`.
         */
        fun of(kinds: List<String>): ShoppingSourceGroup = when {
            "forage" in kinds -> FORAGE
            "grow" in kinds -> CROPS
            "fish" in kinds -> FISH
            else -> OTHER
        }
    }
}

/**
 * One line of the shopping list: one item at one minimum quality, summed over every open slot. iOS `ShoppingLine`.
 *
 * [id] is the item's key (the table row's item id, else the row's name) and its minimum quality, `"<key>|<quality>"`
 * with `any` for none, as on iOS: two quality requirements of one item stay two lines. Never stored. [name] is the
 * bundle row's own ("Parsnip High Quality", "2,500g"). [itemId] is the item to open, draw, sort and group by:
 * [CcItem.itemId], else the builder's `itemIdForName` (a quality row's base item, "Parsnip High Quality" → Parsnip);
 * null for money. [minQuality] is the table's raw value (`silver`, `gold`), null for any. [bundles] are the bundles it
 * fills, in Community Center order, each once. [seasons] are the bundle row's own raw seasons; empty when the table
 * cannot say. [nextSeason] is set on an out-of-season line only.
 */
data class ShoppingLine(
    val id: String,
    val name: String,
    val itemId: String?,
    val quantity: Int,
    val minQuality: String?,
    val bundles: List<String>,
    val seasons: List<String>,
    val travelingMerchant: Boolean,
    val group: ShoppingSourceGroup,
    val isInSeason: Boolean,
    val nextSeason: Season?,
) {
    /**
     * "Also at the Traveling Cart": only an out-of-season line whose bundle item the Traveling Merchant sells. iOS
     * `showsTravelingCart`.
     */
    val showsTravelingCart: Boolean get() = !isInSeason && travelingMerchant
}

/**
 * The in-season lines by group (Forage, Crops, Fish, Other; empty groups left out), then every out-of-season line.
 * iOS `ShoppingList`.
 */
data class ShoppingList(val inSeason: List<Group>, val outOfSeason: List<ShoppingLine>) {
    data class Group(val group: ShoppingSourceGroup, val lines: List<ShoppingLine>)

    val inSeasonLines: List<ShoppingLine> get() = inSeason.flatMap { it.lines }
}

/**
 * Builds the [ShoppingList] of a farm's rooms: iOS `BundleShoppingListBuilder`. [table] is `Bundles.json`, standard
 * and remixed rows: each line's seasons, Traveling Cart flag, minimum quality and key come from its bundle's row.
 * [sourceKinds] gives the item table's source kinds of an item id (`forage`, `grow`, `fish`, `museum-find`).
 * [itemIdForName] gives a row with no item id its item: iOS `itemIDForName`, which the app sets to
 * `bundleItemIDForName` (the name, else a quality row's base name, `AppShellCoordinator.swift:2328-2342`).
 */
class BundleShoppingListBuilder(
    private val table: List<BundleRow>,
    private val itemIdForName: (String) -> String? = { null },
    private val sourceKinds: (String) -> List<String>,
) {
    private val byId: Map<String, BundleRow> = LinkedHashMap<String, BundleRow>().apply {
        for (row in table) putIfAbsent(row.id, row)
    }

    /**
     * Every open slot of every open bundle in [rooms], the set the Community Center shows now (ASV-201's mode and slot
     * choices, its check-offs), as of the farm's [season]. iOS `build(rooms:season:)`.
     *
     * - A bundle is open while it is not complete; a slot is open while it is not checked.
     * - In season: the row's seasons hold [season], or are empty (58 remixed rows of the shipped table: Mead, …).
     * - Out of season: labelled with the next season after [season], cyclically, that the item has.
     */
    fun build(rooms: List<CcRoom>, season: Season): ShoppingList {
        val lines = LinkedHashMap<String, ShoppingLine>()
        for (bundle in rooms.flatMap { it.bundles }) {
            if (bundle.isCompleted) continue
            val row = byId[bundle.bundleId]
            for (item in bundle.items) {
                if (item.isCompleted) continue
                val tableItem: BundleItem? = row?.items?.firstOrNull { it.name == item.name }
                // iOS `item.itemID ?? tableItem?.itemID ?? item.name`: a standard record carries no id of its own and a
                // remixed one carries its row's, so the key is the row's id, never the by-name lookup that
                // [CcItem.itemId] falls back to ("Parsnip High Quality" keys by its name).
                val key = tableItem?.itemId ?: item.name
                val minQuality = tableItem?.minQuality
                val id = "$key|${minQuality ?: "any"}"
                val existing = lines[id]
                if (existing != null) {
                    lines[id] = existing.copy(
                        quantity = existing.quantity + item.quantity,
                        bundles = if (bundle.name in existing.bundles) existing.bundles else existing.bundles + bundle.name,
                    )
                    continue
                }
                val seasons = tableItem?.seasons ?: item.seasons
                val inSeason = isInSeason(seasons, season)
                val itemId = item.itemId ?: itemIdForName(item.name)
                lines[id] = ShoppingLine(
                    id = id,
                    name = item.name,
                    itemId = itemId,
                    quantity = item.quantity,
                    minQuality = minQuality,
                    bundles = listOf(bundle.name),
                    seasons = seasons,
                    travelingMerchant = tableItem?.travelingMerchant ?: item.travelingMerchant,
                    group = itemId?.let { ShoppingSourceGroup.of(sourceKinds(it)) } ?: ShoppingSourceGroup.OTHER,
                    isInSeason = inSeason,
                    nextSeason = if (inSeason) null else nextSeason(season, seasons),
                )
            }
        }
        val all = lines.values.toList()
        val inSeason = all.filter { it.isInSeason }
        return ShoppingList(
            inSeason = ShoppingSourceGroup.entries.mapNotNull { group ->
                inSeason.filter { it.group == group }.takeIf { it.isNotEmpty() }?.let { ShoppingList.Group(group, it) }
            },
            outOfSeason = all.filter { !it.isInSeason },
        )
    }

    companion object {
        /**
         * The builder over the shipped `Bundles.json` and the item graph: a row's item by its name, else by its quality
         * row's base name ([BundleItemNames.itemId], iOS `bundleItemIDForName`), and the item's source kinds.
         */
        suspend fun of(guideData: GuideData): BundleShoppingListBuilder {
            val graph = guideData.itemGraph()
            return BundleShoppingListBuilder(
                table = guideData.bundles().rows,
                itemIdForName = { name -> BundleItemNames.itemId(name, graph) },
                sourceKinds = { id -> graph.item(id)?.sources.orEmpty().map { it.kind } },
            )
        }

        /** [seasons] (raw values) hold [season], or are empty: a row the table cannot judge is in every season. */
        fun isInSeason(seasons: List<String>, season: Season): Boolean = seasons.isEmpty() || season.raw in seasons

        /** The first of the three seasons after [season], in order, that [seasons] holds. iOS `nextSeason(after:in:)`. */
        fun nextSeason(season: Season, seasons: List<String>): Season? {
            val all = Season.entries
            val start = all.indexOf(season)
            return (1 until all.size).map { all[(start + it) % all.size] }.firstOrNull { it.raw in seasons }
        }
    }
}

/** What a section of the shopping list is. iOS `CommunityCenterShoppingViewModel.SectionKind`. */
sealed interface ShoppingSectionKind {
    data class Group(val group: ShoppingSourceGroup) : ShoppingSectionKind

    /** The out-of-season lines; the screen's first row of it is the show / hide toggle. [count] whatever is drawn. */
    data class OutOfSeason(val count: Int) : ShoppingSectionKind

    /** A header and no rows: nothing to fill this season, or at all. */
    data object Note : ShoppingSectionKind
}

data class ShoppingSection(val kind: ShoppingSectionKind, val title: String, val lines: List<ShoppingLine>)

/**
 * What "What can I fill this season" (ASV-214) shows of a [ShoppingList]: iOS `CommunityCenterShoppingViewModel`
 * (`CommunityCenterShoppingViewModel.swift:1-151` at `034ccf35`), less the reads the screen makes (the farm's rooms
 * from ASV-201 and its season from `FarmContext.season`, built with [BundleShoppingListBuilder]).
 *
 * - List id [LIST_ID], placeholder [PLACEHOLDER]. Its Sort & filter holds Sort alone (in-game by item, or A–Z): every
 *   line is an open slot, so there is no completed row to hide, and no extras.
 * - In season: one section per group. Out of season: one section, collapsed until its toggle row is tapped; that
 *   choice is the screen's, not saved.
 * - A search matches an item's name or a bundle it fills.
 */
class BundleShoppingList {

    /** The options last [apply]ed: the list's saved entry, read from [menu]. */
    var options: ListDisplayOptions = ListDisplayOptions()
        private set

    val sort: ListSort get() = options.sort

    fun apply(options: ListDisplayOptions) {
        this.options = options
    }

    /**
     * The list's "Sort & filter", saved under [LIST_ID] in [store]: Sort only. Every choice is [apply]ed here before
     * [onChange] runs.
     */
    fun menu(store: ListDisplayOptionsStore, onChange: (ListDisplayOptions) -> Unit = {}): ListDisplayOptionsMenu {
        val menu = ListDisplayOptionsMenu.saved(
            listId = LIST_ID,
            store = store,
            showsCompletedSection = false,
            onChange = { changed ->
                apply(changed)
                onChange(changed)
            },
        )
        apply(menu.options.value)
        return menu
    }

    /**
     * What the list draws of [list] under [search] and [sort]. Empty only when a search matches nothing. With no
     * in-season line and no search, a [ShoppingSectionKind.Note] header: [NOTHING_THIS_SEASON] while something is out
     * of season, else [NOTHING_AT_ALL]. The out-of-season section carries its lines only while [showsOutOfSeason].
     * iOS `sections`.
     */
    fun sections(
        list: ShoppingList,
        search: String = "",
        sort: ListSort = this.sort,
        showsOutOfSeason: Boolean = false,
    ): List<ShoppingSection> {
        val query = StardewListSearch(search)
        fun matches(line: ShoppingLine) = query.matches(line.name) || line.bundles.any { query.matches(it) }
        val groups = list.inSeason.mapNotNull { group ->
            val lines = sorted(group.lines.filter(::matches), sort)
            if (lines.isEmpty()) null else ShoppingSection(ShoppingSectionKind.Group(group.group), group.group.title, lines)
        }
        val out = sorted(list.outOfSeason.filter(::matches), sort)
        if (query.isActive && groups.isEmpty() && out.isEmpty()) return emptyList()
        val sections = groups.toMutableList()
        // The note says what the farm has left, so a search, which narrows the screen, shows none.
        if (groups.isEmpty() && !query.isActive) {
            sections += ShoppingSection(ShoppingSectionKind.Note, if (out.isEmpty()) NOTHING_AT_ALL else NOTHING_THIS_SEASON, emptyList())
        }
        if (out.isNotEmpty()) {
            sections += ShoppingSection(
                ShoppingSectionKind.OutOfSeason(out.size), OUT_OF_SEASON_TITLE, if (showsOutOfSeason) out else emptyList(),
            )
        }
        return sections
    }

    /** The out-of-season section's toggle row: what tapping it does. iOS `outOfSeasonToggleTitle(count:)`. */
    fun outOfSeasonToggleTitle(count: Int, showsOutOfSeason: Boolean): String {
        return if (showsOutOfSeason) {
            trn(count, "Hide %lld out-of-season item", "Hide %lld out-of-season items")
        } else {
            trn(count, "Show %lld out-of-season item", "Show %lld out-of-season items")
        }
    }

    /** "Parsnip ×3", as a bundle row says it. iOS `title(of:)`. */
    fun title(line: ShoppingLine): String = if (line.quantity > 1) "${line.name} ×${line.quantity}" else line.name

    /**
     * The line's facts, one to a line: the minimum quality, the bundles it fills, then, out of season, the next season
     * it has and whether the Traveling Cart sells it. iOS `details(of:)`.
     */
    fun details(line: ShoppingLine): String {
        val parts = mutableListOf<String>()
        line.minQuality?.let(::qualityName)?.let { parts += tr("%@ quality or better", it) }
        parts += tr("For %@", line.bundles.joinToString(", "))
        line.nextSeason?.let { parts += tr("Next in %@", seasonName(it)) }
        if (line.showsTravelingCart) parts += TRAVELING_CART_LINE
        return parts.joinToString("\n")
    }

    private fun sorted(lines: List<ShoppingLine>, sort: ListSort): List<ShoppingLine> = when (sort) {
        // The line's id after its name, so two lines of one item (two qualities) keep one order.
        ListSort.IN_GAME -> lines.sortedInGameOrder(id = { it.itemId }, name = { "${it.name}|${it.id}" })
        ListSort.ALPHABETICAL -> lines.sortedWith(compareBy({ it.name }, { it.id }))
    }

    companion object {
        /** The list's display-options entry. Persisted: never change it. iOS `listID`. */
        const val LIST_ID: String = "communityCenter.shopping"

        // Words drawn. English until the languages ticket (S9, D9).
        val PLACEHOLDER: String get() = tr("Search items")
        val TITLE: String get() = tr("What can I fill this season")
        val OUT_OF_SEASON_TITLE: String get() = tr("Out of season")
        val NOTHING_THIS_SEASON: String get() = tr("Nothing left to fill this season")
        val NOTHING_AT_ALL: String get() = tr("Every open bundle is filled")
        val TRAVELING_CART_LINE: String get() = tr("Also at the Traveling Cart")

        /** The words a person reads for a table quality, never a raw value. Common is any quality: none. iOS `qualityName`. */
        /** iOS names the season in the reader's language on this line only (`CommunityCenterShoppingViewModel.swift:145-148`). */
        private fun seasonName(season: Season): String = when (season) {
            Season.SPRING -> tr("Spring")
            Season.SUMMER -> tr("Summer")
            Season.FALL -> tr("Fall")
            Season.WINTER -> tr("Winter")
        }

        fun qualityName(raw: String): String? = when (raw) {
            "silver" -> tr("Silver")
            "gold" -> tr("Gold")
            "iridium" -> tr("Iridium")
            else -> null
        }
    }
}
