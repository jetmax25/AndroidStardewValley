package com.pickledgames.stardewvalleyguide.checklists.museum

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.MuseumRow
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * A museum kind: iOS `MuseumItem.Category` (`MuseumItem.swift:18-20`, `52-70` at `034ccf35`). Entry order is the
 * list's section order, the order the legacy screen shipped. [raw] is `Museum.json`'s `kind`.
 */
enum class MuseumCategory(
    val raw: String,
    /** The list's section header and its Kind pill. iOS `sectionTitle`. */
    private val sectionKey: String,
    /** The kind on the detail's header line. iOS `categoryDisplay`. */
    private val nameKey: String,
    /** The art legacy's plank drew for the kind, by iOS asset name. iOS `plankIconName`. */
    val plankIcon: String,
) {
    MINERAL("mineral", L("Minerals"), L("Mineral"), "Diamond"),
    LOST_BOOK("lostBook", L("Lost Books"), L("Lost Book"), "Lost Book"),
    ARTIFACT("artifact", L("Artifacts"), L("Artifact"), "Artifact"),
    ;

    val sectionTitle: String get() = tr(sectionKey)

    val displayName: String get() = tr(nameKey)

    companion object {
        /** The kind `Museum.json` calls [raw]; null for a kind iOS does not know (the row is dropped). */
        fun fromRaw(raw: String): MuseumCategory? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * One museum donation as the list and the detail show it: iOS `MuseumItem`. [id] is the `Museum.json` row id, the
 * key its donation is stored under in [TrackerDomains.MUSEUM] (ASV-008). [itemId] is the item graph's id for [name]
 * (iOS `itemIDForName`), null for every lost book. [price] is null when the table has none.
 */
data class MuseumEntry(
    val id: String,
    val name: String,
    val category: MuseumCategory,
    val itemId: String?,
    val description: String,
    val locations: List<String>,
    val price: Int?,
    val isCompleted: Boolean,
)

/** A category's donated count over the whole category, whatever the list hides. iOS `summary(for:)`. */
data class MuseumSummary(val donated: Int, val total: Int)

/**
 * One category as the list draws it: its plank, then [rows], or [emptyState]'s message in place of rows (iOS
 * `MuseumListViewController.Section`).
 */
data class MuseumSection(
    val category: MuseumCategory,
    val rows: List<MuseumEntry>,
    val emptyState: ListEmptyState?,
    val plank: StardewPlankForm.Progress,
)

/**
 * The museum detail's facts (iOS `MuseumDetailViewController`): [headerLine] is "Mineral · 200g" (the kind alone when
 * the price is 0 or absent), [locations] one row per place or "—" when none, and [showsDescription] false when the
 * description is blank (no plank for it).
 */
data class MuseumDetail(
    val entry: MuseumEntry,
    val headerLine: String,
    val locations: List<String>,
    val description: String,
) {
    val showsDescription: Boolean get() = description.isNotBlank()
}

/**
 * Every museum row of one farm as of one read of its donations. Pure: every list, plank, empty state and detail is
 * derived from [entries] (iOS `MuseumViewModel`, which re-reads its service on each call).
 */
data class MuseumSnapshot(
    /** Every row, in `Museum.json` order, kinds iOS does not know dropped. */
    val entries: List<MuseumEntry>,
) {
    /** The whole [category], whatever the list shows. */
    fun allRows(category: MuseumCategory): List<MuseumEntry> = entries.filter { it.category == category }

    /**
     * [category]'s rows as [options] show them: Hide completed drops the donated ones; in-game order is ascending game
     * number (the item id through the graph), then the rows with none (every lost book), A–Z; or A–Z. iOS
     * `items(in:)`.
     */
    fun rows(category: MuseumCategory, options: ListDisplayOptions): List<MuseumEntry> {
        val shown = allRows(category).filter { options.showCompleted || !it.isCompleted }
        return when (options.sort) {
            ListSort.IN_GAME -> shown.sortedInGameOrder(id = { it.itemId }, name = { it.name })
            ListSort.ALPHABETICAL -> shown.sortedWith(compareBy { it.name })
        }
    }

    /**
     * The sections the list draws: every category, or [kind] alone (the Kind pill; null is "All"), each with its rows
     * as [options] show them and matching [search]. While a search is up, a category with no match is left out, so
     * an empty result means the search matched nothing (the screen's "no matches" row). iOS
     * `MuseumListViewController.reloadRows`.
     */
    fun sections(
        options: ListDisplayOptions,
        kind: MuseumCategory? = null,
        search: StardewListSearch = StardewListSearch(),
    ): List<MuseumSection> = shownCategories(kind).mapNotNull { category ->
        val rows = rows(category, options).filter { search.matches(it.name) }
        if (search.isActive && rows.isEmpty()) return@mapNotNull null
        MuseumSection(
            category = category,
            rows = rows,
            emptyState = if (rows.isEmpty()) emptyState(category, options) else null,
            plank = plank(category),
        )
    }

    /** Counts the whole category: Hide completed never turns "1 / 42" into "0 / 41". iOS `summary(for:)`. */
    fun summary(category: MuseumCategory): MuseumSummary {
        val all = allRows(category)
        return MuseumSummary(all.count { it.isCompleted }, all.size)
    }

    /** The category's plank: its name, its icon and [summary]'s stacked count. iOS `plank(for:sprite:)`. */
    fun plank(category: MuseumCategory): StardewPlankForm.Progress {
        val summary = summary(category)
        return StardewPlankForm.Progress(category.sectionTitle, category.plankIcon, summary.donated, summary.total)
    }

    /** What [category]'s section says when [rows] is empty. iOS `emptyState(for:)`. */
    fun emptyState(category: MuseumCategory, options: ListDisplayOptions): ListEmptyState? =
        ListEmptyState.resolve(
            hidingCompleted = !options.showCompleted,
            matchesWithCompleted = allRows(category).isNotEmpty(),
            filtersActive = false,
        )

    /** Row [rowId] with its donated state as of this snapshot. iOS `current(_:)`. */
    fun current(rowId: String): MuseumEntry? = entries.firstOrNull { it.id == rowId }

    /**
     * The detail for [id]: the row with that `Museum.json` id (`lostbook:1`, from a search result), else the first row
     * whose name maps to that item id through the graph (`(O)96`, from the item screen's "Museum details"; iOS
     * `AppShellCoordinator.swift:2397`). Null when neither matches.
     */
    fun detail(id: String): MuseumDetail? {
        val entry = current(id) ?: entries.firstOrNull { it.itemId != null && it.itemId == id } ?: return null
        val price = entry.price?.takeIf { it > 0 }
        return MuseumDetail(
            entry = entry,
            headerLine = if (price != null) "${entry.category.displayName} · ${price}g" else entry.category.displayName,
            locations = entry.locations.ifEmpty { listOf(NO_LOCATIONS) },
            description = entry.description,
        )
    }

    companion object {
        /** A detail with no place listed shows this one row. */
        const val NO_LOCATIONS: String = "—"

        /** The categories the list draws: all, or [kind] alone. iOS `shownCategories`. */
        fun shownCategories(kind: MuseumCategory?): List<MuseumCategory> = kind?.let(::listOf) ?: MuseumCategory.entries
    }
}

/**
 * The Museum list's logic over [FarmStore] and `Museum.json` (ASV-205): a port of iOS `MuseumViewModel`
 * (`MuseumViewModel.swift:6-95` at `034ccf35`) and the list's menu (`MuseumListViewController.swift:20-48`, `97-110`).
 *
 * Donations live in [TrackerDomains.MUSEUM], keyed by `Museum.json` row id (ASV-008; a shared domain, so the stored
 * player id is `""`). iOS keys its museum service by name; Android keeps the ids every migrated donation uses.
 *
 * The Kind choice is never saved (iOS SVG-175): the screen holds it in a [MutableStateFlow], passed to [sections], whose
 * raw value it keeps in its saved state, so it lasts while that Museum screen stays open (Back from a detail, a tab
 * switch, recreation) and a list opened fresh from the hub starts at "All" (null).
 */
class MuseumModel(private val store: FarmStore, private val guideData: GuideData) {

    /** [farm]'s museum rows, re-read on every write to its donations. */
    fun snapshot(farm: StoredFarm): Flow<MuseumSnapshot> = flow {
        val table = guideData.museum().rows
        val graph = guideData.itemGraph()
        emitAll(
            store.completedIds(farm.id, TrackerDomains.MUSEUM).map { done ->
                MuseumSnapshot(
                    table.mapNotNull { row ->
                        val category = MuseumCategory.fromRaw(row.kind) ?: return@mapNotNull null
                        MuseumEntry(
                            id = row.id,
                            name = row.name,
                            category = category,
                            itemId = graph.itemNamed(row.name)?.id,
                            description = row.description,
                            locations = row.locations,
                            price = row.price,
                            isCompleted = row.id in done,
                        )
                    },
                )
            },
        )
    }

    /** The sections [farm]'s list draws as [options], [kind] and [search] choose. See [MuseumSnapshot.sections]. */
    fun sections(
        farm: StoredFarm,
        options: ListDisplayOptions,
        kind: MuseumCategory? = null,
        search: StardewListSearch = StardewListSearch(),
    ): Flow<List<MuseumSection>> = snapshot(farm).map { it.sections(options, kind, search) }

    /** Flips row [rowId]'s donation on [farm], the read and the write in one transaction. A check-off; iOS `toggle(_:)`. */
    suspend fun toggle(farm: StoredFarm, rowId: String) {
        store.toggleCompleted(farm.id, TrackerDomains.MUSEUM, rowId)
    }

    companion object {
        /**
         * Whether a `Museum.json` row counts as a donation toward Perfection: a kind the Museum list shows
         * ([MuseumCategory.fromRaw], as [snapshot] reads it), less [MuseumCategory.LOST_BOOK]. The one copy of the rule
         * (ASV-441); `PerfectionCounting.museumDonationIds` counts over it. iOS `museumDonations(museum:)`.
         */
        fun countsAsDonation(row: MuseumRow): Boolean =
            MuseumCategory.fromRaw(row.kind).let { it != null && it != MuseumCategory.LOST_BOOK }

        /** The list's saved options entry. Persisted: never change it. iOS `MuseumListViewController.listID`. */
        const val LIST_ID: String = "museum"

        /** The Kind section's stable key (never localized). iOS `kindSectionTitle`. */
        const val KIND_SECTION_KEY: String = "Kind"

        /** The Kind section's words. iOS `kindTitle`. */
        val KIND_TITLE: String get() = tr("Kind")

        /** The Kind section's default choice: every kind. */
        val ALL_KINDS_TITLE: String get() = trc("MuseumFeature", "All")

        /** The search field's placeholder (iOS `StardewListHeaderView.Placeholder.museum`). */
        val SEARCH_PLACEHOLDER: String get() = tr("Search donations")

        /** The pill rows, top to bottom: "Missing | All", then Kind. Sort stays in the sheet. iOS `pillSections`. */
        val PILL_SECTIONS: List<String> = listOf(ListDisplayOptionsMenu.COMPLETED_SECTION_KEY, KIND_SECTION_KEY)

        /**
         * The list's "Sort & filter" menu, saved under [LIST_ID] in [store]: Sort, Completed, then Kind ("All" first
         * and the default, then the kinds in section order). A Kind choice sets [kind] and writes nothing.
         */
        fun menu(
            store: ListDisplayOptionsStore,
            kind: MutableStateFlow<MuseumCategory?>,
            onChange: (ListDisplayOptions) -> Unit = {},
        ): ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
            listId = LIST_ID,
            store = store,
            extraSections = { listOf(kindSection(kind)) },
            onChange = onChange,
        )

        /** "All" first, then the kinds in the list's section order. iOS `kindSection`. */
        fun kindSection(kind: MutableStateFlow<MuseumCategory?>): ListDisplayOptionsMenu.Section {
            val choices = listOf<Pair<String, MuseumCategory?>>(ALL_KINDS_TITLE to null) +
                MuseumCategory.entries.map { it.sectionTitle to it }
            return ListDisplayOptionsMenu.Section(
                key = KIND_SECTION_KEY,
                title = KIND_TITLE,
                choices = choices.map { (title, category) ->
                    ListDisplayOptionsMenu.Choice(title, isOn = kind.value == category, isDefault = category == null) {
                        kind.value = category
                    }
                },
            )
        }
    }
}
