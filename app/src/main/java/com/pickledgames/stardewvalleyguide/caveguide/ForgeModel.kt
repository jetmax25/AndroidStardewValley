package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

// ASV-577: iOS `ForgeRow` and `ForgeViewModel` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/
// CaveAreasViewModels.swift:306-444` at `034ccf35`), English word for word.

/** One Forge entry: its name, its effect in the app's words, what it goes on and its cost chips (iOS `ForgeRow`). */
data class ForgeRow(
    val id: String,
    val name: String,
    val effect: String,
    /** "For: Axe, Hoe, Pickaxe". */
    val appliesToText: String,
    val costs: List<Cost>,
) {
    data class Cost(val itemId: String, val name: String, val quantity: Int) {
        /** The chip's words: "Cinder Shard ×20". */
        val chipTitle: String get() = "$name ×${CaveAreasText.number(quantity)}"
    }

    /** What a screen reader reads for the whole row. */
    val accessibilityLabel: String
        get() = (
            listOf(name, effect, appliesToText) +
                if (costs.isEmpty()) emptyList() else listOf(tr("Cost: %@", costs.joinToString(", ") { it.chipTitle }))
            ).joinToString(", ")

    /** One "Open <item>" per cost chip, in drawn order. */
    val actions: List<CaveAreaAction>
        get() = costs.map { CaveAreaAction(tr("Open %@", it.name), CaveAreaAction.Target.Item(it.itemId)) }
}

/** One snapshot of the Forge screen: iOS `ForgeViewModel`'s published values after `reload()`. */
data class ForgeState(
    val rows: List<ForgeRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** The pill picked; null is "All". */
    val appliesTo: ForgeTarget? = null,
    val search: String = "",
    val options: ListDisplayOptions = ListDisplayOptions(),
) {
    /** The names shown, top to bottom. */
    val shownNames: List<String> get() = rows.map { it.name }
}

/**
 * What the Forge can add, filtered by what it goes on (inline pills) and searched by name (iOS `ForgeViewModel`).
 *
 * Nothing here is per farm or read from the store, so [state] holds its real first value from construction (no
 * header-only frame). It is one flow over the saved display options, the pill inside them and the search; a menu
 * choice re-emits it. The model is built once per screen, on the screen's keyed scope (DECISIONS A14).
 *
 * Saved under [LIST_ID]: the "Applies to" pill is the list's `extras["appliesTo"]`, the target's raw value, absent for
 * "All" (device-wide, persisted: never change it). The in-game sort is titled "By item" (the stored value is still
 * `inGame`): entries grouped by the first target they go on, in the pills' order, then by name; A-Z is by name alone.
 * No completed section: nothing on the list completes. The search matches the name only.
 */
class ForgeModel(
    tables: CaveGuideTables,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
    /**
     * The search the model starts with: a rebuilt screen passes its saved text, so the first [state] is already filtered
     * and a restored scroll settles on the filtered list (iOS keeps the controller, so its list never moves).
     */
    initialSearch: String = "",
    /** Opens an item's detail (iOS `dependencies.openItem`). */
    openItem: (String) -> Unit,
) {
    private val itemOpener = openItem

    private val browser = ForgeBrowser(tables.caveAreas.forgeEnchantments) { tables.items.item(it)?.name }

    /** The search field's text (iOS `search`); a change re-emits [state]. */
    val search = MutableStateFlow(initialSearch)

    /** The "Sort & filter" menu: the sort ("By item", A-Z) and the "Applies to" pills; no completed section. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
        listId = LIST_ID,
        store = displayOptions,
        inGameSort = ListDisplayOptionsMenu.InGameSort(title = IN_GAME_SORT_TITLE),
        showsCompletedSection = false,
        extraSections = { listOf(appliesToSection(it)) },
    )

    val state: StateFlow<ForgeState> = combine(menu.options, search) { options, text -> state(options, text) }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, state(menu.options.value, search.value))

    private fun state(options: ListDisplayOptions, text: String): ForgeState {
        val appliesTo = appliesTo(options)
        val query = StardewListSearch(text)
        var entries = browser.entries(appliesTo, text)
        if (options.sort == ListSort.IN_GAME) {
            // Stable: `entries` is already by name, then id.
            entries = entries.sortedBy(::rank)
        }
        val rows = entries.map { entry ->
            ForgeRow(
                id = entry.id,
                name = entry.enchantment.name,
                effect = entry.enchantment.effect,
                appliesToText = tr("For: %@", entry.enchantment.appliesTo.joinToString(", ") { CaveAreasText.targetName(it) }),
                costs = entry.costLines.map { ForgeRow.Cost(it.itemId, it.name, it.quantity) },
            )
        }
        return ForgeState(
            rows = rows,
            emptyState = if (rows.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = false,
                    matchesWithCompleted = false,
                    filtersActive = appliesTo != null || query.isActive,
                )
            } else {
                null
            },
            appliesTo = appliesTo,
            search = text,
            options = options,
        )
    }

    /** The first pill (in [ForgeTarget] order) an entry goes on; an entry with none sorts last. */
    private fun rank(entry: ForgeBrowser.Entry): Int =
        entry.enchantment.appliesTo.minOfOrNull { it.ordinal } ?: ForgeTarget.entries.size

    /** The pill saved in [options]; a raw value this build does not know is "All". */
    private fun appliesTo(options: ListDisplayOptions): ForgeTarget? =
        options.extras[APPLIES_TO_EXTRA]?.let(ForgeTarget::fromRaw)

    /** "All", then one pill per target, in [ForgeTarget] order. "All" is the default. */
    private fun appliesToSection(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Section {
        val current = appliesTo(menu.options.value)
        val choices = listOf<ForgeTarget?>(null) + ForgeTarget.entries
        return ListDisplayOptionsMenu.Section(
            key = APPLIES_TO_SECTION_KEY,
            title = APPLIES_TO_SECTION_TITLE,
            choices = choices.map { target ->
                ListDisplayOptionsMenu.Choice(
                    title = target?.let(CaveAreasText::targetName) ?: ALL_TITLE,
                    isOn = target == current,
                    isDefault = target == null,
                ) { setAppliesTo(target) }
            },
        )
    }

    /** A pill: saved under the list's `appliesTo` extra (removed for "All"). A display choice, never a write to progress. */
    fun setAppliesTo(target: ForgeTarget?) {
        menu.update { it.withExtra(APPLIES_TO_EXTRA, target?.raw) }
    }

    /** A cost chip, or its custom action: only an item target opens anything. */
    fun perform(action: CaveAreaAction) {
        val target = action.target
        if (target is CaveAreaAction.Target.Item) itemOpener(target.itemId)
    }

    /** The empty-state row's way out: clear the pill and the search. */
    fun resolve(empty: ListEmptyState) {
        if (empty != ListEmptyState.NoMatches) return
        if (appliesTo(menu.options.value) != null) setAppliesTo(null)
        search.value = ""
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R4). */
        const val LIST_ID = "caveGuide.forge"
        val PLACEHOLDER: String get() = tr("Search enchantments")
        val SCREEN_NAME: String get() = tr("Forge")

        /** The `extras` key of the pill. Persisted: never change it. */
        const val APPLIES_TO_EXTRA = "appliesTo"

        /** The section's stable key (never localized); [APPLIES_TO_SECTION_TITLE] is the words drawn. */
        const val APPLIES_TO_SECTION_KEY = "Applies to"
        val APPLIES_TO_SECTION_TITLE: String get() = tr("Applies to")
        val ALL_TITLE: String get() = trc("CaveGuideFeature", "All")

        /** The in-game sort's title in the filter sheet: entries grouped by the item they go on. */
        val IN_GAME_SORT_TITLE: String get() = tr("By item")
    }
}
