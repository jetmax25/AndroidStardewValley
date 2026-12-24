package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

// ASV-353: the Perfection screen's "Next best step", a port of iOS `NextBestStep`
// (`Packages/PerfectionFeature/Sources/PerfectionFeature/NextBestStep.swift:1-80`) and the production candidates
// (`PerfectionFeature.swift:198-252`), at `034ccf35`.

/** What a step points at, so a screen opens it without parsing text (iOS `NextBestStep.Target`). */
sealed interface NextBestStepTarget {
    /** A stardrop row ([StardropRow.id]). */
    data class Stardrop(val id: String) : NextBestStepTarget

    /** A shipping-collection row ([ShippingRow.id]) and its item. */
    data class Shipped(val rowId: String, val itemId: String) : NextBestStepTarget

    /** A fish ([FishRow.name]) and its item, when the table has one. */
    data class Fish(val name: String, val itemId: String?) : NextBestStepTarget

    /** The category as a whole (its list, or the category's screen). */
    data object Category : NextBestStepTarget
}

/** One category's next doable-now unit (iOS `NextBestStep.Candidate`): [label] is the action ("Catch a Sturgeon"). */
data class NextBestStepCandidate(
    val kind: PerfectionCategoryKind,
    val label: String,
    val target: NextBestStepTarget,
)

/** The step the Perfection screen shows (iOS `NextBestStep.Suggestion`). */
data class NextBestStepSuggestion(
    val kind: PerfectionCategoryKind,
    val target: NextBestStepTarget,
    /** Percentage points one unit adds to the full Perfection score ([NextBestStep.gain]). */
    val gainPercent: Double,
    /** "Catch a Sturgeon (+0.14%)", or "Get the Krobus stardrop (7 left for +10%)" for an all-or-nothing kind. */
    val text: String,
)

/**
 * One farm's progress the candidates read (iOS `PerfectionProviders`' trackers), with the two tables the doable-now
 * rule needs. Keyed on the farm id; the farm's date and island come in separately ([NextBestStep.candidates]).
 */
data class NextBestStepState(
    /** Every stardrop's status, by id ([PerfectionCalculator.stardropStatuses]). */
    val stardrops: Map<String, StardropStatus>,
    /** The shipped slots ([ShippedProgress.shippedIds]). */
    val shipped: Set<String>,
    /** Caught fish, by [FishRow.id] (domain [TrackerDomains.FISH], as the Fish list writes it). */
    val caughtFish: Set<String>,
    /** The spouse or roommate ([FriendshipProgress.spouseId]). */
    val spouseId: String?,
    /** Museum donations ([PerfectionCounting.museumDonations]'s completed). */
    val museumDonations: Int,
    /** `Fish.json`, in its order (iOS `loader.fish()`). */
    val fish: List<FishRow>,
    /** `Festivals.json`, for the Fair's date. */
    val festivals: List<FestivalRow>,
) {
    /** Today's doable-now rule for this farm (iOS `PerfectionProviders.doableNow`). */
    fun doableNow(context: FarmContext): PerfectionDoableNow =
        PerfectionDoableNow(context, spouseId, museumDonations, festivals)
}

/**
 * The Perfection screen's "Next best step" (iOS SVG-321, gate G5): of the categories with a remaining unit the farm can
 * do now, the one where one more unit adds the most to the overall percent.
 */
object NextBestStep {

    /**
     * Obelisks and the Gold Clock are suggested only when nothing else qualifies (G5): they cost millions of gold, so on
     * a realistic farm they are never the next step even though the Gold Clock's one unit is worth 10 %.
     */
    val LAST_RESORT_KINDS: Set<PerfectionCategoryKind> =
        setOf(PerfectionCategoryKind.OBELISKS, PerfectionCategoryKind.GOLDEN_CLOCK)

    /**
     * iOS `NextBestStep.suggest(summary:candidates:)`:
     * - a candidate counts only for a category in [summary] that has a count and is incomplete;
     * - gain = the overall-percent points one more unit adds in the game's scoring ([gain]); a zero-gain candidate ranks
     *   below every positive one and its text says what completing the category earns, never a fractional "+x%";
     * - Obelisks / Gold Clock ([LAST_RESORT_KINDS]) only when no other candidate is left;
     * - the highest gain wins; a tie goes to the category earlier in the tracker's order (`inGameOrder`);
     * - null when no candidate qualifies (every category complete, or nothing doable now).
     */
    fun suggest(summary: PerfectionSummary, candidates: List<NextBestStepCandidate>): NextBestStepSuggestion? {
        val scored = candidates.mapNotNull { candidate ->
            val progress = summary.progress(candidate.kind) ?: return@mapNotNull null
            val count = progress.count ?: return@mapNotNull null
            if (count.isComplete || count.total <= 0) return@mapNotNull null
            Scored(candidate, progress.category, count, gain(progress.category, count))
        }
        val preferred = scored.filter { it.candidate.kind !in LAST_RESORT_KINDS }
        val pool = preferred.ifEmpty { scored }
        val best = pool.minWithOrNull(
            compareByDescending<Scored> { it.gain }.thenBy { it.category.inGameOrder },
        ) ?: return null
        val suffix = if (best.gain > 0) {
            "+${String.format(Locale.ROOT, "%.2f", best.gain)}%"
        } else {
            tr("%@ left for +%@%%", best.count.total - best.count.completed, best.category.weight)
        }
        return NextBestStepSuggestion(best.candidate.kind, best.candidate.target, best.gain, "${best.candidate.label} ($suffix)")
    }

    /**
     * Percentage points one more unit adds to the game's score (iOS `gain`, G7): weight / total per unit; for an
     * all-or-nothing kind ([ALL_OR_NOTHING_KINDS]) its whole weight when exactly one unit remains, else 0.
     */
    fun gain(category: PerfectionCategoryRow, count: ProgressCount): Double {
        if (category.kind !in ALL_OR_NOTHING_KINDS) return category.weight.toDouble() / count.total
        return if (count.total - count.completed == 1) category.weight.toDouble() else 0.0
    }

    /**
     * One candidate per category that has a unit doable now on a farm at [context] (iOS
     * `PerfectionProviders.candidates`, G5, R28), in [PerfectionCategoryKind] order:
     * - stardrops: the first not-done stardrop the farm can get today ([PerfectionDoableNow.isDoable]);
     * - shipping: the first not-shipped row doable today (island, season);
     * - fish: the first uncaught counted fish doable today (season; Ginger Island for an island-only fish), never one of
     *   [PerfectionCounting.FISH_EXCLUDED_FROM_PERFECTION];
     * - walnuts: only with Ginger Island;
     * - every other category: the category itself ([suggest] drops complete ones).
     */
    fun candidates(data: PerfectionData, state: NextBestStepState, context: FarmContext): List<NextBestStepCandidate> {
        val doable = state.doableNow(context)
        return PerfectionCategoryKind.entries.mapNotNull { kind ->
            when (kind) {
                PerfectionCategoryKind.STARDROPS ->
                    data.stardrops.sortedBy { it.inGameOrder }
                        .firstOrNull { state.stardrops[it.id]?.done != true && doable.isDoable(it) }
                        ?.let { NextBestStepCandidate(kind, tr("Get the %@ stardrop", it.name), NextBestStepTarget.Stardrop(it.id)) }
                PerfectionCategoryKind.PRODUCE_SHIPPED ->
                    data.shipping.sortedBy { it.inGameOrder }
                        .firstOrNull { it.id !in state.shipped && doable.isDoable(it) }
                        ?.let { NextBestStepCandidate(kind, tr("Ship %@", it.name), NextBestStepTarget.Shipped(it.id, it.itemId)) }
                PerfectionCategoryKind.FISH_CAUGHT ->
                    state.fish.firstOrNull {
                        it.name !in PerfectionCounting.FISH_EXCLUDED_FROM_PERFECTION &&
                            it.id !in state.caughtFish && doable.isDoable(it)
                    }?.let {
                        NextBestStepCandidate(kind, tr("Catch a %@", it.name), NextBestStepTarget.Fish(it.name, it.itemId.ifBlank { null }))
                    }
                PerfectionCategoryKind.GOLDEN_WALNUTS ->
                    if (doable.walnutsDoable) category(kind, tr("Find a Golden Walnut")) else null
                PerfectionCategoryKind.OBELISKS -> category(kind, tr("Build an obelisk"))
                PerfectionCategoryKind.GOLDEN_CLOCK -> category(kind, tr("Build the Gold Clock"))
                PerfectionCategoryKind.MONSTER_SLAYER -> category(kind, tr("Finish a Monster Eradication Goal"))
                PerfectionCategoryKind.GREAT_FRIENDS -> category(kind, tr("Befriend another villager"))
                PerfectionCategoryKind.FARMER_LEVEL -> category(kind, tr("Gain a skill level"))
                PerfectionCategoryKind.COOKING_RECIPES -> category(kind, tr("Cook a new recipe"))
                PerfectionCategoryKind.CRAFTING_RECIPES -> category(kind, tr("Craft a new recipe"))
            }
        }
    }

    private fun category(kind: PerfectionCategoryKind, label: String) =
        NextBestStepCandidate(kind, label, NextBestStepTarget.Category)

    private class Scored(
        val candidate: NextBestStepCandidate,
        val category: PerfectionCategoryRow,
        val count: ProgressCount,
        val gain: Double,
    )
}

/**
 * The trackers [NextBestStep.candidates] reads on one farm, as [playerId] sees it ([NextBestStepState]). Reads only;
 * re-emits on a write to any of them. The fish, festival and museum tables are read once per subscription.
 *
 * ASV-448 (BACKLOG 11.6.2): the five domains ([DOMAINS]) come from one [FarmStore.progressByDomain] query, so one Room
 * observer per farm (it was seven: the stardrop statuses' three, shipped, fish, spouse and museum). Each domain keeps
 * the shared or per-player scope `progressByDomain` resolves for it, and each input is derived as its own reader did:
 * the stardrop statuses through the calculator's one rule ([PerfectionCalculator.Companion.stardropStatuses]: the
 * hand ticks, the museum count and every counted fish), the shipped and caught ids as [ShippedProgress.shippedIds] and
 * the Fish list, the spouse as [FriendshipProgress.spouseId], the donations as [PerfectionCounting.museumDonations].
 */
class NextBestStepFeed(
    private val store: FarmStore,
    private val guideData: GuideData,
    private val calculator: PerfectionCalculator,
    private val playerId: String = ProgressScope.HOST,
) {
    fun state(farmId: Long): Flow<NextBestStepState> = flow {
        val fish = guideData.fish().rows
        val festivals = guideData.festivals().rows
        val countedFish = PerfectionCounting.countedFishIds(guideData)
        val museumIds = PerfectionCounting.museumDonationIds(guideData)
        val stardropRows = calculator.data.stardrops
        emitAll(
            store.progressByDomain(farmId, DOMAINS, playerId).map { byDomain ->
                fun done(domain: String): Set<String> =
                    byDomain[domain].orEmpty().filterValues { it.completed }.keys
                val caught = done(TrackerDomains.FISH)
                val museum = PerfectionCounting.count(museumIds, done(TrackerDomains.MUSEUM))
                val allFishCaught = PerfectionCounting.count(countedFish, caught)?.isComplete == true
                val ticked = done(PerfectionTrackers.STARDROP)
                val stardrops = PerfectionCalculator.stardropStatuses(stardropRows, ticked, museum, allFishCaught)
                val spouse = byDomain[TrackerDomains.SPOUSE]?.get(FriendshipProgress.SPOUSE_ENTRY_ID)?.textValue
                NextBestStepState(
                    stardrops, done(PerfectionTrackers.SHIPPED), caught, spouse, museum?.completed ?: 0, fish, festivals,
                )
            },
        )
    }.distinctUntilChanged()

    companion object {
        /** The domains [state] reads in its one query. */
        val DOMAINS: List<String> = listOf(
            PerfectionTrackers.STARDROP, PerfectionTrackers.SHIPPED, TrackerDomains.FISH, TrackerDomains.SPOUSE,
            TrackerDomains.MUSEUM,
        )
    }
}
