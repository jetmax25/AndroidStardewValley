package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import kotlin.math.floor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The "add a planting" editor's values. [cropItemId] is null when the season has no crop. */
data class PlanDraft(
    val cropItemId: String? = null,
    val count: Int = 1,
    val plantDay: Int = 1,
    val fertilizerId: String? = null,
    val replant: Boolean = false,
)

/** One planting line as the screen draws it. [index] is its position in the plan. */
data class SeasonPlanRow(
    val index: Int,
    /** "10 Parsnip". */
    val title: String,
    /** When it is planted and harvested, what seed costs, and its profit (or why it has none). */
    val subtitle: String,
    /** Whole gold; the season totals are the sums of the rows' values. */
    val profit: Int,
    val seedCost: Int,
    val revenue: Int,
)

/** One snapshot of the season plan screen. */
data class SeasonPlanState(
    /** False until the farm has been read: nothing but the header is drawn. */
    val isLoaded: Boolean = false,
    val isPro: Boolean = false,
    val farmId: Long? = null,
    val season: Season = Season.SPRING,
    val year: Int = 1,
    val quality: CropQuality = CropQuality.NORMAL,
    val lines: List<PlantingLine> = emptyList(),
    val draft: PlanDraft = PlanDraft(),
    /** The season's crops by name: item id and name. */
    val cropChoices: List<Pair<String, String>> = emptyList(),
    val rows: List<SeasonPlanRow> = emptyList(),
    val totalProfit: Int = 0,
    val totalSeedCost: Int = 0,
    val totalRevenue: Int = 0,
    /** Set when a line is still harvested after the plan's season. */
    val laterSeasonNote: String? = null,
    /** "Added 2 plantings to My plantings." after a commit; null again after a line or season change. */
    val committedText: String? = null,
    /** True while a line not yet committed has a planting to record. */
    val canCommit: Boolean = false,
) {
    val totalText: String get() = PlanText.totalText(totalProfit)
    val totalDetail: String get() = PlanText.totalDetail(totalSeedCost, totalRevenue)
}

/**
 * The season plan screen's state: iOS `SeasonPlanViewModel` (`SeasonPlanViewModel.swift` at `034ccf35`), held by the
 * screen's holder (A14).
 *
 * - The plan is this visit's: nothing is stored. The season starts as the farm's (an earlier season than the farm's is
 *   next year's), as read when the farm was first seen; changing it starts a new plan. A different farm starts over.
 * - [commit] records only the lines not yet committed, once; the sell quality changes no planting and never re-enables
 *   it. It is an edit, never a check-off. Screens run it through `launchEdit` (A13).
 */
class SeasonPlanModel(
    farm: Flow<StoredFarm?>,
    isPro: StateFlow<Boolean>,
    private val onShowPaywall: () -> Unit,
    private val planner: CropPlanner,
    /** Records the drafts on the farm ([CropPlanner.commitDrafts]). */
    private val commitDrafts: suspend (farmId: Long, drafts: List<PlantingDraft>) -> Unit,
    scope: CoroutineScope,
) {
    private data class Visit(
        val farmId: Long? = null,
        val isLoaded: Boolean = false,
        /** The farm's date: when the plan was started, for the season's year and the draft's day. */
        val today: FarmDate = FarmDate(absoluteDay = 0),
        val season: Season = Season.SPRING,
        val year: Int = 1,
        val quality: CropQuality = CropQuality.NORMAL,
        val lines: List<PlantingLine> = emptyList(),
        /** How many of [lines], from the first, are already on the farm: lines are only appended. */
        val committedLines: Int = 0,
        val committedCount: Int? = null,
        /** Counts line and season changes, so a finished write does not report over a newer plan. */
        val edits: Int = 0,
        val draft: PlanDraft = PlanDraft(),
    )

    private val visit = MutableStateFlow(Visit())

    /** The language the rows were made in. */
    private val language = MutableStateFlow(L10n.language)

    val state: StateFlow<SeasonPlanState> = combine(visit, isPro, language) { v, pro, _ -> render(v, pro) }
        .stateIn(scope, SharingStarted.Eagerly, SeasonPlanState(isPro = isPro.value))

    /** The fertilizers the picker offers after [PlanText.NO_FERTILIZER], in table order. */
    val fertilizers: List<GrowthModifierRow> get() = planner.catalog.fertilizers

    init {
        scope.launch { farm.collect(::onFarm) }
    }

    fun showPaywall() = onShowPaywall()

    /** Makes the rows' words again after a language change (the model outlives the screen). */
    fun retranslate() {
        language.value = L10n.language
    }

    /** Starts a new plan for [season]: next year's when it comes before the farm's season. */
    fun setSeason(season: Season) = visit.update { v ->
        if (season == v.season) return@update v
        val year = if (season.ordinal >= v.today.season.ordinal) v.today.year else v.today.year + 1
        v.copy(
            season = season, year = year, lines = emptyList(), committedLines = 0, committedCount = null,
            edits = v.edits + 1, draft = newDraft(season, year, v.today),
        )
    }

    fun setQuality(quality: CropQuality) = visit.update { it.copy(quality = quality) }

    fun updateDraft(change: (PlanDraft) -> PlanDraft) = visit.update { it.copy(draft = change(it.draft)) }

    /** Adds the editor's line, its count and day clamped. The editor keeps its values. */
    fun addDraft() = visit.update { v ->
        val crop = v.draft.cropItemId ?: return@update v
        val line = PlantingLine(
            cropItemId = crop,
            count = v.draft.count.coerceIn(1, MAX_COUNT),
            plantDay = v.draft.plantDay.coerceIn(1, FarmDate.DAYS_PER_SEASON),
            fertilizerId = v.draft.fertilizerId,
            replant = v.draft.replant,
        )
        v.copy(lines = v.lines + line, committedCount = null, edits = v.edits + 1)
    }

    /** Removes the line at [index]; removing a committed one lowers the committed mark. */
    fun remove(index: Int) = visit.update { v ->
        if (index !in v.lines.indices) return@update v
        v.copy(
            lines = v.lines.filterIndexed { i, _ -> i != index },
            committedLines = if (index < v.committedLines) v.committedLines - 1 else v.committedLines,
            committedCount = null,
            edits = v.edits + 1,
        )
    }

    /**
     * Records the plantings of the lines not committed yet. The lines are marked committed before the write starts, so a
     * second tap while it runs writes nothing.
     */
    suspend fun commit() {
        var farmId: Long? = null
        var drafts = emptyList<PlantingDraft>()
        var edits = 0
        while (true) {
            val v = visit.value
            farmId = v.farmId ?: return
            drafts = uncommittedDrafts(v)
            if (drafts.isEmpty()) return
            edits = v.edits
            if (visit.compareAndSet(v, v.copy(committedLines = v.lines.size))) break
        }
        commitDrafts(farmId!!, drafts)
        visit.update { if (it.edits == edits) it.copy(committedCount = drafts.size) else it }
    }

    private fun onFarm(farm: StoredFarm?) = visit.update { v ->
        when {
            farm == null -> Visit(isLoaded = true)
            // The same farm: its new date serves the next season change; the plan stays as it is.
            farm.id == v.farmId -> v.copy(today = FarmDate.of(farm.context))
            else -> {
                val today = FarmDate.of(farm.context)
                Visit(
                    farmId = farm.id, isLoaded = true, today = today, season = today.season, year = today.year,
                    draft = newDraft(today.season, today.year, today),
                )
            }
        }
    }

    private fun cropChoices(season: Season): List<Pair<String, String>> =
        planner.seasonalCrops(season).sortedBy { it.name }.map { it.itemId to it.name }

    private fun newDraft(season: Season, year: Int, today: FarmDate): PlanDraft {
        val choices = cropChoices(season)
        return PlanDraft(
            cropItemId = (choices.firstOrNull { it.second == DEFAULT_CROP } ?: choices.firstOrNull())?.first,
            plantDay = if (season == today.season && year == today.year) today.day else 1,
        )
    }

    private fun uncommittedDrafts(v: Visit): List<PlantingDraft> = planner.drafts(
        SeasonPlan(v.season, v.year, v.lines.drop(v.committedLines)),
        PlanOptions(quality = v.quality),
    )

    private fun render(v: Visit, isPro: Boolean): SeasonPlanState {
        val result = planner.evaluate(SeasonPlan(v.season, v.year, v.lines), PlanOptions(quality = v.quality))
        val rows = result.lines.mapIndexed { index, line -> row(index, line, v) }
        val later = result.lines.mapNotNull { line ->
            val last = line.harvests.lastOrNull() ?: return@mapNotNull null
            if (last.season == v.season && last.year == v.year) return@mapNotNull null
            PlanText.cropUntil(cropName(line.line.cropItemId), PlanText.date(last, v.year))
        }
        return SeasonPlanState(
            isLoaded = v.isLoaded,
            isPro = isPro,
            farmId = v.farmId,
            season = v.season,
            year = v.year,
            quality = v.quality,
            lines = v.lines,
            draft = v.draft,
            cropChoices = if (v.farmId == null) emptyList() else cropChoices(v.season),
            rows = rows,
            totalProfit = rows.sumOf { it.profit },
            totalSeedCost = rows.sumOf { it.seedCost },
            totalRevenue = rows.sumOf { it.revenue },
            laterSeasonNote = if (later.isEmpty()) null else PlanText.laterSeasonNote(v.season, later),
            committedText = v.committedCount?.let(PlanText::committed),
            canCommit = v.farmId != null && uncommittedDrafts(v).isNotEmpty(),
        )
    }

    private fun cropName(cropItemId: String): String = planner.crop(cropItemId)?.name.orEmpty()

    private fun row(index: Int, result: PlantingLineResult, v: Visit): SeasonPlanRow {
        val line = result.line
        val plantedOn = FarmDate(
            day = line.plantDay.coerceIn(1, FarmDate.DAYS_PER_SEASON), season = v.season, year = v.year,
        )
        val parts = mutableListOf(PlanText.planted(PlanText.date(plantedOn)))
        when (result.flag) {
            PlantingLineFlag.AFTER_LAST_SAFE_DAY ->
                parts += result.lastSafeDay?.let { PlanText.tooLateBy(v.season, it) } ?: PlanText.TOO_LATE
            PlantingLineFlag.OUT_OF_SEASON -> parts += PlanText.doesNotGrow(v.season)
            PlantingLineFlag.INVALID_LINE, PlantingLineFlag.UNKNOWN_CROP -> parts += PlanText.CANNOT_BE_PLANNED
            PlantingLineFlag.NO_PRICE, null -> {
                if (result.plantings.size > 1) parts += PlanText.replanted(result.plantings.size - 1)
                parts += harvestText(result.harvests, v.year)
                parts += PlanText.seed(result.seedCost)
                if (result.flag == PlantingLineFlag.NO_PRICE) parts += PlanText.NO_SELL_PRICE
            }
        }
        val profit = wholeGold(result.profit)
        if (result.harvests.isNotEmpty()) parts += PlanText.profit(profit)
        return SeasonPlanRow(
            index = index,
            title = PlanText.rowTitle(line.count, cropName(line.cropItemId)),
            subtitle = parts.joinToString(" · "),
            profit = profit,
            seedCost = result.seedCost,
            revenue = wholeGold(result.revenue),
        )
    }

    private fun harvestText(harvests: List<FarmDate>, year: Int): String {
        val first = harvests.firstOrNull() ?: return PlanText.NO_HARVEST
        val from = PlanText.date(first, year)
        if (harvests.size == 1) return PlanText.oneHarvest(from)
        return PlanText.harvests(harvests.size, from, PlanText.date(harvests.last(), year))
    }

    companion object {
        const val MAX_COUNT = 999

        /** The draft's crop when the season grows it. */
        private const val DEFAULT_CROP = "Parsnip"

        /** iOS `Int(x.rounded())`: halves away from zero. */
        private fun wholeGold(value: Double): Int =
            if (value < 0) -floor(-value + 0.5).toInt() else floor(value + 0.5).toInt()
    }
}
