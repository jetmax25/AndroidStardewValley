package com.pickledgames.stardewvalleyguide.equipment

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// ASV-314: iOS `WeaponComparisonViewModel` (`Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViewModels.swift`
// lines 128-153 and 217-266 at `034ccf35`). The words are read through the catalog (ASV-665).

/**
 * What the comparison screen keeps for the session and restores through `rememberSaveable` (as Crafting's filters): the
 * picks in pick order, the Type filter (null is every type) and the search text. Never stored: no list id, no tracker
 * domain (iOS R21, gate G4).
 */
data class CompareWeaponsSession(
    val picks: List<String> = emptyList(),
    val type: WeaponKind? = null,
    val search: String = "",
)

/** One weapon the picker offers (iOS `Candidate`). */
data class CompareCandidate(
    val id: String,
    val name: String,
    /** [EquipmentCatalog.summary]: "Sword · Level 13 · 60–80 damage". */
    val summary: String,
    val isPicked: Boolean,
) {
    /** What the row says at its trailing edge: [CompareWeaponsModel.PICKED_TITLE] once picked, else nothing. */
    val detail: String? get() = if (isPicked) CompareWeaponsModel.PICKED_TITLE else null
}

/** One weapon's cell in a stat line (iOS `Cell`). */
data class CompareCell(val weaponId: String, val text: String, val isBest: Boolean)

/** One stat's line: its label, then one cell per picked weapon in pick order (iOS `StatLine`). */
data class CompareStatLine(val stat: WeaponComparison.Stat, val cells: List<CompareCell>) {
    val title: String get() = stat.title
}

/** One snapshot of the comparison. */
data class CompareWeaponsState(
    val session: CompareWeaponsSession = CompareWeaponsSession(),
    /** The column heads: the picked weapons' names, in pick order. */
    val columns: List<String> = emptyList(),
    /** One line per [WeaponComparison.Stat]; empty until two weapons are picked. */
    val table: List<CompareStatLine> = emptyList(),
    /** [CompareWeaponsModel.PROMPT] while the table is empty, else null. */
    val prompt: String? = CompareWeaponsModel.PROMPT,
    val candidates: List<CompareCandidate> = emptyList(),
    /** [ListEmptyState.NoMatches] when the Type filter and the search leave no weapon. */
    val emptyState: ListEmptyState? = null,
) {
    val picks: List<String> get() = session.picks
    val type: WeaponKind? get() = session.type
    val search: String get() = session.search
}

/**
 * Compare weapons (iOS `WeaponComparisonViewModel`): pick two or three weapons and read their stats side by side.
 *
 * - The picks, the Type filter and the search are this screen's session state ([CompareWeaponsSession]); the screen
 *   saves [session] and hands it back through [restore]. A pick is not a check-off and writes nothing (R21): the model
 *   holds no store at all.
 * - The picker lists every weapon by its page order, whatever the farm can have now (Ginger Island locked included), so
 *   a weapon the player plans towards stays reachable on a fresh farm (iOS sprint-7 RETRO lesson 2).
 * - A fourth pick drops the oldest ([MAX_PICKS]). The best value per stat line is [WeaponComparison.best].
 * - [menu] is a session-only choice model with one section, Type (All, Sword, Dagger, Club, Slingshot), as Schedule's.
 */
class CompareWeaponsModel(private val catalog: EquipmentCatalog) {

    private val weaponsById: Map<String, WeaponRow> = catalog.weapons.associateBy { it.id }
    private val byOrder: List<WeaponRow> = catalog.weapons.sortedBy { it.order }

    private val _state = MutableStateFlow(build(CompareWeaponsSession()))

    /** The table, the prompt, the candidates and the empty state as they stand now. */
    val state: StateFlow<CompareWeaponsState> = _state.asStateFlow()

    /** The choice model the header's pills and the filter sheet draw. Session only: it writes nothing. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.sessionOnly(
        showsSortSection = false,
        showsCompletedSection = false,
        extraSections = { listOf(typeSection()) },
    )

    /** What the screen saves (`rememberSaveable`). */
    val session: CompareWeaponsSession get() = _state.value.session

    val picks: List<String> get() = session.picks
    val type: WeaponKind? get() = session.type
    val search: String get() = session.search
    val table: List<CompareStatLine> get() = _state.value.table
    val candidates: List<CompareCandidate> get() = _state.value.candidates
    val emptyState: ListEmptyState? get() = _state.value.emptyState

    /** Puts back what the screen saved; an id no weapon has is dropped, and at most [MAX_PICKS] are kept. */
    fun restore(saved: CompareWeaponsSession) {
        val picks = saved.picks.filter { it in weaponsById }.distinct().takeLast(MAX_PICKS)
        set(saved.copy(picks = picks))
    }

    /** Picks or unpicks [id] in place (session state; writes nothing). A fourth pick drops the oldest. */
    fun togglePick(id: String) {
        if (id !in weaponsById) return
        val picks = session.picks.toMutableList()
        if (!picks.remove(id)) {
            picks += id
            if (picks.size > MAX_PICKS) picks.removeAt(0)
        }
        set(session.copy(picks = picks))
    }

    /** The Type filter (session state); null is every type. */
    fun setType(kind: WeaponKind?) = set(session.copy(type = kind))

    /** The search field's text ([PLACEHOLDER]). */
    fun setSearch(text: String) = set(session.copy(search = text))

    /** The empty state's way out: clear the search, else the Type filter. */
    fun resolve(@Suppress("UNUSED_PARAMETER") emptyState: ListEmptyState) {
        if (StardewListSearch(session.search).isActive) setSearch("") else setType(null)
    }

    /**
     * Takes [session] when it differs. A Type change also calls [ListDisplayOptionsMenu.refresh] (iOS `setType`,
     * `EquipmentViewModels.swift:246-249`): the Type lives outside the menu's options, so an open filter sheet redraws
     * on that signal and shows the new Type at once (ASV-316).
     */
    private fun set(session: CompareWeaponsSession) {
        val previous = _state.value.session
        if (session == previous) return
        _state.value = build(session)
        if (session.type != previous.type) menu.refresh()
    }

    private fun build(session: CompareWeaponsSession): CompareWeaponsState {
        val picked = session.picks.mapNotNull(weaponsById::get)
        val table = table(picked)
        val query = StardewListSearch(session.search)
        val candidates = byOrder.asSequence()
            .filter { session.type == null || it.kind == session.type }
            .mapNotNull { weapon ->
                val name = catalog.name(weapon)
                if (!query.matches(name)) return@mapNotNull null
                CompareCandidate(weapon.id, name, EquipmentCatalog.summary(weapon), weapon.id in session.picks)
            }
            .toList()
        return CompareWeaponsState(
            session = session,
            columns = picked.map(catalog::name),
            table = table,
            prompt = if (table.isEmpty()) PROMPT else null,
            candidates = candidates,
            emptyState = if (candidates.isEmpty()) ListEmptyState.NoMatches else null,
        )
    }

    private fun typeSection(): ListDisplayOptionsMenu.Section {
        val current = session.type
        val all = ListDisplayOptionsMenu.Choice(ALL_TYPES_TITLE, isOn = current == null, isDefault = true) { setType(null) }
        val kinds = WeaponKind.entries.map { kind ->
            ListDisplayOptionsMenu.Choice(EquipmentCatalog.title(kind), isOn = current == kind) { setType(kind) }
        }
        return ListDisplayOptionsMenu.Section(key = TYPE_SECTION_KEY, title = TYPE_TITLE, choices = listOf(all) + kinds)
    }

    companion object {
        /** The bar title and the root row's title. */
        val TITLE: String get() = tr("Compare weapons")

        /** The root row's stable key (`equipment.root.Compare weapons`): never localized (iOS SVG-538, R51). */
        const val KEY: String = "Compare weapons"

        /** The picker's search: the weapons list's placeholder, frozen once shipped (R24). */
        val PLACEHOLDER: String get() = EquipmentCollection.WEAPONS.placeholder

        /** The Type section's stable key: never localized (iOS SVG-538, R51). */
        const val TYPE_SECTION_KEY: String = "Type"
        val TYPE_TITLE: String get() = tr("Type")
        val ALL_TYPES_TITLE: String get() = trc("EquipmentFeature", "All")
        val PICKED_TITLE: String get() = tr("Comparing")
        val BEST_TITLE: String get() = tr("Best")
        val WEAPONS_PLANK_TITLE: String get() = tr("Weapons")
        val PROMPT: String get() = tr("Pick two or three weapons to compare them side by side.")
        const val MAX_PICKS: Int = 3

        /** One line per stat, each picked weapon's cell, the best highlighted; empty until two are picked. */
        fun table(picked: List<WeaponRow>): List<CompareStatLine> {
            if (picked.size < 2) return emptyList()
            return WeaponComparison.Stat.entries.map { stat ->
                val best = WeaponComparison.best(stat, picked)
                CompareStatLine(stat, picked.map { CompareCell(it.id, WeaponComparison.text(stat, it), it.id in best) })
            }
        }
    }
}
