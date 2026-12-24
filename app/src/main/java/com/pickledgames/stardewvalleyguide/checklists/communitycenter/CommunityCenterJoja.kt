package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * One row of `JojaProjects.json`: iOS `GDJojaProject` at `034ccf35`. [id] is the entity id its check-off is stored
 * under in [TrackerDomains.JOJA] (ASV-008). [kind] is `membership` or `project`; [replacesRoom] is the bundle room the
 * development stands in for, null for the membership.
 */
data class JojaProjectRow(
    val id: String,
    val name: String,
    val kind: String,
    val goldCost: Int,
    val unlockText: String,
    val replacesRoom: String?,
) {
    val isMembership: Boolean get() = kind == MEMBERSHIP_KIND

    companion object {
        /** `JojaProjects.json`'s `kind` for the JojaMart membership (iOS `GDJojaProject.Kind.membership`). */
        const val MEMBERSHIP_KIND: String = "membership"

        /** `JojaProjects.json`'s `kind` for a community development (iOS `GDJojaProject.Kind.project`). */
        const val PROJECT_KIND: String = "project"

        /** The kinds iOS's `GDJojaProject.Kind` decodes; a row of any other kind is dropped. */
        val KNOWN_KINDS: Set<String> = setOf(MEMBERSHIP_KIND, PROJECT_KIND)
    }
}

/**
 * Every Joja project, in table order (iOS `PipelineGuideDataLoader.jojaProjects()`), less a row whose `kind` is not
 * [JojaProjectRow.KNOWN_KINDS] (iOS drops a row its `Kind` enum cannot decode).
 */
suspend fun GuideData.jojaProjects(): List<JojaProjectRow> =
    typedTable("JojaProjects", JojaProjectRow::class.java).rows.filter { it.kind in JojaProjectRow.KNOWN_KINDS }

/** A project as the checklist shows it, with this farm's check. iOS `CommunityCenterJojaViewModel.Row`. */
data class JojaRow(val project: JojaProjectRow, val isChecked: Boolean)

/**
 * Every Joja row of one farm as of one read of its check-offs. Pure: rows, the gold plank and the empty state are
 * derived from [allRows] (iOS `CommunityCenterJojaViewModel`, which re-reads its store on each call).
 */
data class JojaSnapshot(
    /** Every row, in-game order. iOS `allRows`. */
    val allRows: List<JojaRow>,
) {
    /**
     * What the list shows: searched by name, less the checked rows when [options] hide completed, in-game order or
     * A–Z by name. iOS `rows`.
     */
    fun rows(options: ListDisplayOptions, search: StardewListSearch = StardewListSearch()): List<JojaRow> {
        val shown = allRows.filter { search.matches(it.project.name) && (options.showCompleted || !it.isChecked) }
        return when (options.sort) {
            ListSort.IN_GAME -> shown
            ListSort.ALPHABETICAL -> shown.sortedBy { it.project.name }
        }
    }

    /** Σ gold cost of every unchecked row, whatever the search or Hide completed show. iOS `goldStillNeeded`. */
    val goldStillNeeded: Int get() = allRows.filter { !it.isChecked }.sumOf { it.project.goldCost }

    /** The plank over the list: "Gold still needed" and the sum, "140,000g". iOS `plank`. */
    val plank: StardewPlankForm.Columns
        get() = StardewPlankForm.Columns(CommunityCenterJoja.GOLD_TITLE, CommunityCenterJoja.gold(goldStillNeeded))

    /**
     * What the list says when it shows no row: the Hide completed way out, else null. Null while a search is up (the
     * screen's own "no results" row). iOS `emptyState`.
     */
    fun emptyState(options: ListDisplayOptions, search: StardewListSearch = StardewListSearch()): ListEmptyState? {
        if (rows(options, search).isNotEmpty() || search.isActive) return null
        return ListEmptyState.resolve(
            hidingCompleted = !options.showCompleted,
            matchesWithCompleted = allRows.isNotEmpty(),
            filtersActive = false,
        )
    }

    companion object {
        /** [projects] with their checks from [done] (entity ids), in-game order. */
        fun of(projects: List<JojaProjectRow>, done: Set<String>): JojaSnapshot =
            JojaSnapshot(inGameOrder(projects).map { JojaRow(it, CommunityCenterJoja.key(it) in done) })

        /** The membership first, then by gold cost (the order a farm can afford them), then by name. */
        fun inGameOrder(projects: List<JojaProjectRow>): List<JojaProjectRow> =
            projects.sortedWith(
                compareBy<JojaProjectRow> { if (it.isMembership) 0 else 1 }.thenBy { it.goldCost }.thenBy { it.name },
            )
    }
}

/**
 * The Joja route's checklist over [FarmStore] and `JojaProjects.json` (ASV-203): a port of iOS
 * `CommunityCenterJojaViewModel` (`CommunityCenterJoja.swift:1-131` at `034ccf35`).
 *
 * Check-offs live in [TrackerDomains.JOJA], keyed by the project's `JojaProjects.json` id (ASV-008; a shared domain,
 * so the stored player id is `""`). The route is Farm Settings': this model writes nothing for it, and switching it
 * leaves both sides' check-offs as they are.
 *
 * Settings snapshot: [isActive] reads the route from the [StoredFarm] passed in; [snapshot] follows check-offs only.
 * Callers re-subscribe with `flatMapLatest` over [FarmStore.currentFarm].
 */
class CommunityCenterJoja(private val store: FarmStore, private val guideData: GuideData) {

    /** [farm] is on the Joja route. iOS `isActive`. */
    fun isActive(farm: StoredFarm): Boolean = farm.context.route == FarmRoute.JOJA

    /** [farm]'s Joja rows, re-read on every write to its check-offs. */
    fun snapshot(farm: StoredFarm): Flow<JojaSnapshot> = flow {
        val projects = guideData.jojaProjects()
        emitAll(store.completedIds(farm.id, TrackerDomains.JOJA).map { done -> JojaSnapshot.of(projects, done) })
    }

    /** The rows [farm]'s list shows as [options] and [search] choose. See [JojaSnapshot.rows]. */
    fun rows(
        farm: StoredFarm,
        search: StardewListSearch = StardewListSearch(),
        options: ListDisplayOptions = ListDisplayOptions(),
    ): Flow<List<JojaRow>> = snapshot(farm).map { it.rows(options, search) }

    /** [farm]'s gold still needed. See [JojaSnapshot.goldStillNeeded]. */
    fun goldStillNeeded(farm: StoredFarm): Flow<Int> = snapshot(farm).map { it.goldStillNeeded }

    /** Checks [project] off, or back on, for [farm]: the read and the write in one transaction. A check-off; iOS `toggle(_:)`. */
    suspend fun toggle(farm: StoredFarm, project: JojaProjectRow) {
        store.toggleCompleted(farm.id, TrackerDomains.JOJA, key(project))
    }

    companion object {
        /** The list's saved options entry. Persisted: never change it. iOS `CommunityCenterJojaViewModel.listID`. */
        const val LIST_ID: String = "communityCenter.joja"

        /** The search field's placeholder. iOS `placeholder`. */
        val SEARCH_PLACEHOLDER: String get() = tr("Search projects")

        /** The plank's title. English until the languages ticket (S9, D9). iOS `goldTitle`. */
        val GOLD_TITLE: String get() = tr("Gold still needed")

        /** The entity id [project]'s check is saved under: its own id. Persisted. iOS `CommunityCenterJojaKeys.project`. */
        fun key(project: JojaProjectRow): String = project.id

        /** The row's second line: its cost, then what it unlocks. iOS `details(of:)`. */
        fun details(project: JojaProjectRow): String = "${gold(project.goldCost)}\n${project.unlockText}"

        /** "25,000g", grouped with a comma in any locale. iOS `gold(_:)`. */
        fun gold(amount: Int): String = "${NumberFormat.getIntegerInstance(Locale.US).format(amount)}g"

        /** The list's "Sort & filter" menu, saved under [LIST_ID] in [store]: the standard Sort and Completed only. */
        fun menu(store: ListDisplayOptionsStore, onChange: (ListDisplayOptions) -> Unit = {}): ListDisplayOptionsMenu =
            ListDisplayOptionsMenu.saved(listId = LIST_ID, store = store, onChange = onChange)
    }
}
