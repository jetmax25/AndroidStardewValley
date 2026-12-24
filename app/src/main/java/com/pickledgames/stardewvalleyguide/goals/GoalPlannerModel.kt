package com.pickledgames.stardewvalleyguide.goals

import android.os.Looper
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One row of a plan as the screen draws it. */
data class GoalPlanRow(
    /** The requirement's (or milestone's) id within its goal. */
    val id: String,
    val title: String,
    val subtitle: String,
    val itemId: String?,
    /** Only a requirement planned into the farm's current season has a box. */
    val isCheckable: Boolean,
)

/** One plank of a plan and its rows. [title] is drawn; [key] is its stable English name, never translated. */
data class GoalPlanSection(val title: String, val rows: List<GoalPlanRow>, val key: String = title)

/** The plans of the farm's stored goals, oldest first, as of [today]. */
data class GoalPlannerSnapshot(val today: FarmDate, val plans: List<GoalPlan>)

/**
 * The plans of the goals stored in [goals] as of [today], oldest first; a stored kind this build does not know is
 * skipped. Each goal's requirements and milestones are read from [data] once, so with no goal nothing is read.
 * [onPlan] is called where each plan is built.
 */
suspend fun storedGoalPlans(
    goals: GoalStore,
    data: GoalDataSource,
    today: FarmDate,
    onPlan: () -> Unit = {},
): List<GoalPlan> = goalPlans(goals, data, today, data::milestones, onPlan)

/** [storedGoalPlans] for Today's "Goal: today", which draws no milestones, so none is read. */
suspend fun todayGoalPlans(
    goals: GoalStore,
    data: GoalDataSource,
    today: FarmDate,
    onPlan: () -> Unit = {},
): List<GoalPlan> = goalPlans(goals, data, today, { emptyList() }, onPlan)

/** The one loop behind the Goal Planner screen and Today. */
private suspend fun goalPlans(
    goals: GoalStore,
    data: GoalDataSource,
    today: FarmDate,
    readMilestones: suspend (GoalKind) -> List<GoalMilestone>,
    onPlan: () -> Unit,
): List<GoalPlan> = goals.all()
    .mapNotNull { record ->
        val kind = GoalKind.fromRaw(record.kind) ?: return@mapNotNull null
        val season = record.targetSeason
        val year = record.targetYear
        Goal(kind, if (season != null && year != null) GoalDeadline(season, year) else null)
    }
    .map { goal ->
        val requirements = data.requirements(goal.kind)
        val milestones = readMilestones(goal.kind)
        onPlan()
        GoalPlanner.plan(goal, today, requirements, milestones)
    }

/** One snapshot of the goal planner screen. */
data class GoalPlannerState(
    val isPro: Boolean,
    /** True while the plans are read, and until a first load ends; false while locked. */
    val isLoading: Boolean,
    /** True once this farm's plans have landed once (iOS shows "Loading plan…" only before that). */
    val hasLoaded: Boolean,
    val selectedKind: GoalKind,
    val draftSeason: Season,
    val draftYear: Int,
    /** The shown goal's plan; null while that goal is not chosen, or before the first load. */
    val plan: GoalPlan?,
    /** The shown plan's sections, only those with rows, in the screen's order. */
    val sections: List<GoalPlanSection>,
) {
    /** Only the Community Center goal has a deadline. */
    val takesDeadline: Boolean get() = selectedKind.takesDeadline

    /** "By Winter 28, Year 1", or the no-deadline line; null with no plan. */
    val deadlineText: String?
        get() = plan?.let { p -> p.goal.deadline?.let { GoalStrings.by(it.text) } ?: GoalStrings.NO_DEADLINE }
}

/** What [GoalPlannerModel] reads and calls. */
class GoalPlannerDependencies(
    /** The current farm; null with none. */
    val farm: Flow<StoredFarm?>,
    /** The viewed player: a switch loads the plans again. */
    val player: Flow<String>,
    /** A [StateFlow], so an owner never sees the lock before the flag is read. */
    val isPro: StateFlow<Boolean>,
    val onShowPaywall: () -> Unit,
    val openItem: (String) -> Unit,
    val data: (StoredFarm) -> GoalDataSource,
    val goals: (farmId: Long) -> GoalStore,
    val checkOff: suspend (StoredFarm, GoalKind, String) -> Unit,
    /** Where the plans are read and built. */
    val planDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** A test's: hears whether a plan was built on the main thread. */
    val probe: ((onMainThread: Boolean) -> Unit)? = null,
)

/**
 * The goal planner screen's state: iOS `GoalPlannerViewModel` (`GoalPlannerViewModel.swift` at `034ccf35`), held by
 * [GoalPlannerModelHolder] (A14).
 *
 * - Nothing loads while Pro is off; a purchase loads without a new model.
 * - A load runs when the farm, the viewed player or Pro changes, after an edit, and on [reload] (the screen calls it
 *   when it is shown again, for a box ticked elsewhere). A newer one drops the load before it.
 * - One goal is shown at a time; the choice is this model's only, never stored.
 * - [startGoal], [setDeadline] and [removeGoal] are edits; [checkOff] is the one check-off. Screens run them through
 *   `launchEdit` (A13).
 */
class GoalPlannerModel(
    private val dependencies: GoalPlannerDependencies,
    scope: CoroutineScope,
) {
    private data class Visit(
        val farm: StoredFarm? = null,
        /** True once the farm has been read and there is none: nothing will load. */
        val noFarm: Boolean = false,
        val snapshot: GoalPlannerSnapshot? = null,
        val loading: Boolean = false,
        /** The last load failed: with no [snapshot] nothing is on the way. */
        val failed: Boolean = false,
        val selectedKind: GoalKind = GoalKind.COMMUNITY_CENTER,
        val draftSeason: Season = DEFAULT_DEADLINE.season,
        val draftYear: Int = DEFAULT_DEADLINE.year,
    )

    private val visit = MutableStateFlow(Visit())
    private val reloads = MutableStateFlow(0)

    val state: StateFlow<GoalPlannerState> = combine(visit, dependencies.isPro, ::render)
        .stateIn(scope, SharingStarted.Eagerly, render(visit.value, dependencies.isPro.value))

    init {
        scope.launch {
            combine(dependencies.farm, dependencies.player.distinctUntilChanged(), dependencies.isPro, reloads) {
                    farm, player, isPro, tick ->
                Request(farm, player, isPro, tick)
            }.distinctUntilChanged().collectLatest(::load)
        }
    }

    private data class Request(val farm: StoredFarm?, val player: String, val isPro: Boolean, val tick: Int)

    private suspend fun load(request: Request) {
        val farm = request.farm
        visit.update { v ->
            when {
                farm == null -> Visit(noFarm = true)
                // Another farm starts over, as its first load.
                v.farm != null && v.farm.id != farm.id -> Visit(farm = farm)
                else -> v.copy(farm = farm, noFarm = false)
            }
        }
        if (farm == null || !request.isPro) return
        visit.update { it.copy(loading = true, failed = false) }
        val loaded = try {
            withContext(dependencies.planDispatcher) { plans(farm) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFailure(e)
            visit.update { it.copy(loading = false, failed = true) }
            return
        }
        visit.update { apply(it, loaded) }
    }

    /** The stored goals' plans: each goal's requirements and milestones are read once. */
    private suspend fun plans(farm: StoredFarm): GoalPlannerSnapshot {
        val today = FarmDate.of(farm.context)
        val data = dependencies.data(farm)
        val plans = storedGoalPlans(dependencies.goals(farm.id), data, today) {
            dependencies.probe?.invoke(Looper.myLooper() == Looper.getMainLooper())
        }
        return GoalPlannerSnapshot(today, plans)
    }

    /**
     * Lands [loaded]: the first load shows the oldest goal when the selected kind has none; a shown goal that is not
     * planned never drafts a year already past.
     */
    private fun apply(v: Visit, loaded: GoalPlannerSnapshot): Visit {
        fun planned(kind: GoalKind) = loaded.plans.any { it.goal.kind == kind }
        val selected = if (v.snapshot == null && !planned(v.selectedKind)) {
            loaded.plans.firstOrNull()?.goal?.kind ?: v.selectedKind
        } else {
            v.selectedKind
        }
        val draftYear = if (!planned(selected) && v.draftYear < loaded.today.year) loaded.today.year else v.draftYear
        return v.copy(snapshot = loaded, loading = false, selectedKind = selected, draftYear = draftYear)
    }

    private fun render(v: Visit, isPro: Boolean): GoalPlannerState {
        val plan = v.snapshot?.plans?.firstOrNull { it.goal.kind == v.selectedKind }.takeIf { isPro }
        val today = v.snapshot?.today
        return GoalPlannerState(
            isPro = isPro,
            isLoading = isPro && !v.noFarm && (v.loading || (v.snapshot == null && !v.failed)),
            hasLoaded = v.snapshot != null,
            selectedKind = v.selectedKind,
            draftSeason = v.draftSeason,
            draftYear = v.draftYear,
            plan = plan,
            sections = if (plan != null && today != null) sections(plan, today) else emptyList(),
        )
    }

    fun showPaywall() = dependencies.onShowPaywall()

    /** Reads the plans again; nothing while locked. */
    fun reload() = reloads.update { it + 1 }

    fun selectKind(kind: GoalKind) = visit.update { it.copy(selectedKind = kind) }

    /** The deadline [startGoal] uses. */
    fun setDraft(season: Season, year: Int) =
        visit.update { it.copy(draftSeason = season, draftYear = year.coerceIn(YEAR_RANGE)) }

    /** Chooses the shown goal, with the drafted deadline when it takes one. */
    suspend fun startGoal() {
        val v = visit.value
        val farm = v.farm ?: return
        val takes = v.selectedKind.takesDeadline
        dependencies.goals(farm.id)
            .add(v.selectedKind.raw, v.draftSeason.takeIf { takes }, v.draftYear.takeIf { takes })
        reload()
    }

    /** Moves the shown goal's deadline. */
    suspend fun setDeadline(season: Season, year: Int) {
        val (farm, kind) = shownGoal() ?: return
        if (!kind.takesDeadline) return
        val goals = dependencies.goals(farm.id)
        val goal = goals.goalOfKind(kind.raw) ?: return
        goals.update(goal.id, season, year.coerceIn(YEAR_RANGE))
        reload()
    }

    suspend fun removeGoal() {
        val (farm, kind) = shownGoal() ?: return
        val goals = dependencies.goals(farm.id)
        val goal = goals.goalOfKind(kind.raw) ?: return
        goals.remove(goal.id)
        reload()
    }

    /** A row's box: its tracker's check-off, then the plans are read again. A row with no box writes nothing. */
    suspend fun checkOff(row: GoalPlanRow) {
        if (!row.isCheckable) return
        val v = visit.value
        val farm = v.farm ?: return
        dependencies.checkOff(farm, v.selectedKind, row.id)
        reload()
    }

    /** A row's body: its item, when it is one. */
    fun open(row: GoalPlanRow) {
        row.itemId?.let(dependencies.openItem)
    }

    /** The farm and kind of the plan shown, or null when none is. */
    private fun shownGoal(): Pair<StoredFarm, GoalKind>? {
        val v = visit.value
        val farm = v.farm ?: return null
        if (v.snapshot?.plans?.none { it.goal.kind == v.selectedKind } != false) return null
        return farm to v.selectedKind
    }

    private fun logFailure(e: Exception) {
        Log.w(TAG, "goal plans not read", e)
    }

    companion object {
        private const val TAG = "GoalPlannerModel"

        /** The year steppers' range. */
        val YEAR_RANGE = 1..99

        private val DEFAULT_DEADLINE = checkNotNull(GoalKind.COMMUNITY_CENTER.defaultDeadline)

        /**
         * The sections of [plan] on [today]: At risk, the seasons, No known source, Locked and Milestones, each only
         * with rows. Only the current season's rows are checkable.
         */
        fun sections(plan: GoalPlan, today: FarmDate): List<GoalPlanSection> {
            fun row(item: GoalRequirement, subtitle: String, checkable: Boolean = false) =
                GoalPlanRow(item.id, item.title, subtitle, item.itemId, checkable)

            val atRisk = GoalPlanSection(
                GoalStrings.AT_RISK, plan.atRisk.map { row(it.requirement, it.reason) }, GoalStrings.AT_RISK_KEY,
            )
            val seasons = plan.seasons.map { bucket ->
                val now = bucket.season == today.season && bucket.year == today.year
                GoalPlanSection(
                    bucket.title,
                    bucket.items.map {
                        row(it, if (now) it.groupText else "${it.groupText} · ${GoalStrings.NOT_YET_NOTE}", now)
                    },
                    bucket.key,
                )
            }
            val rest = listOf(
                GoalPlanSection(
                    GoalStrings.NO_KNOWN_SOURCE,
                    plan.noKnownSource.map { row(it, "${it.groupText} · ${GoalStrings.NO_SOURCE_NOTE}") },
                    GoalStrings.NO_KNOWN_SOURCE_KEY,
                ),
                GoalPlanSection(
                    GoalStrings.LOCKED,
                    plan.locked.map { row(it, "${it.groupText} · ${it.lockedReason ?: GoalStrings.LOCKED}") },
                    GoalStrings.LOCKED_KEY,
                ),
                GoalPlanSection(
                    GoalStrings.MILESTONES,
                    plan.milestones.map {
                        GoalPlanRow(it.id, it.title, GoalStrings.progress(it.completed, it.total), null, false)
                    },
                    GoalStrings.MILESTONES_KEY,
                ),
            )
            return (listOf(atRisk) + seasons + rest).filter { it.rows.isNotEmpty() }
        }
    }
}

/** Holds the goal planner's model in its back-stack entry (A14); [build] takes the model's scope. */
class GoalPlannerModelHolder(build: (CoroutineScope) -> GoalPlannerModel) : ViewModel() {
    val model: GoalPlannerModel = build(viewModelScope)
}
