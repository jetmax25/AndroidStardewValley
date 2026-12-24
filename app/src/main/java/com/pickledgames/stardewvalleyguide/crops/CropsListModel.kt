package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthModifiers
import com.pickledgames.stardewvalleyguide.farmcalc.HarvestPlanner
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * The Crops list's sorts: iOS `CropSort` (`CropsViewModel.swift:6-19` at `034ccf35`). In-game and A–Z are the shared
 * [ListSort]s; Price, Growth ("Time") and Gold per day are custom sorts, stored as [ListDisplayOptions.customSort] =
 * [raw]. Persisted: never change [raw].
 */
enum class CropSort(val raw: String) {
    IN_GAME("inGame"),
    ALPHABETICAL("alphabetical"),
    PRICE("price"),
    GROWTH("growth"),
    GOLD_PER_DAY("goldPerDay"),
    ;

    /** True for the sorts that read a figure, the ones High / Low means anything to. */
    val isMetric: Boolean get() = this == PRICE || this == GROWTH || this == GOLD_PER_DAY

    /**
     * The crop's figure this sort reads (legacy's formula): the table's normal-quality sell price, its summed growth
     * days and its `goldPerDay`, a missing value counting as 0. Null for in-game and A–Z.
     */
    fun metric(crop: CropRow): Double? = when (this) {
        IN_GAME, ALPHABETICAL -> null
        PRICE -> (crop.sellPrice ?: 0).toDouble()
        GROWTH -> crop.growthTime.toDouble()
        GOLD_PER_DAY -> crop.goldPerDay ?: 0.0
    }

    companion object {
        /**
         * The sort [options] stand for (iOS `CropsListViewController.apply`): a custom key this list offers, else the
         * saved standard sort. A stored key the list does not know falls back to [ListDisplayOptions.sort].
         */
        fun of(options: ListDisplayOptions): CropSort =
            entries.firstOrNull { it.isMetric && it.raw == options.customSort }
                ?: if (options.sort == ListSort.IN_GAME) IN_GAME else ALPHABETICAL
    }
}

/**
 * Every choice the list's rows depend on, as one value: iOS `CropsViewModel`'s properties. [farmDay] is null with no
 * farm, which turns the "plantable now" cut and the last safe day off (iOS with no farm services).
 */
data class CropsChoices(
    /** The season shown; null is "All seasons". Session state, never stored. */
    val season: Season?,
    /** The farm's season as the list last saw it: the Season section's default. */
    val farmSeason: Season,
    val farmDay: Int?,
    val sort: CropSort = CropSort.IN_GAME,
    /** Direction of Price, Time and Gold/Day: true = high first. Low first while the `order` extra is absent. */
    val highFirst: Boolean = false,
    /** "Too late to plant: Show" (extras `tooLate` = `on`). */
    val showsTooLate: Boolean = false,
    /** "Giant only" (extras `giant` = `on`). */
    val giantOnly: Boolean = false,
    /** "Regrowing only" (extras `regrowing` = `on`). */
    val regrowingOnly: Boolean = false,
) {
    /**
     * The farm's day while "plantable now" cuts the list (iOS `plantableNowDay`): the season shown is the farm's, the
     * farm's day is known and "Too late to plant" is on Hide. Null otherwise.
     */
    val plantableNowDay: Int? get() = if (!showsTooLate && season == farmSeason) farmDay else null

    /** Whether a crop row says its last safe day: the list shows the farm's season and knows the farm. */
    val showsLastSafeDay: Boolean get() = season == farmSeason && farmDay != null
}

/** One snapshot of the Crops list: iOS `CropsListViewController.showFilters` without the table. */
data class CropsListState(
    val choices: CropsChoices,
    /** The crop rows the choices and the search leave, sorted. */
    val crops: List<CropListRow>,
    /** The fruit trees the choices and the search leave (section "Fruit trees"). */
    val fruitTrees: List<FruitTreeListRow>,
    /** [ListEmptyState.NoMatches] while no crop and no tree is left; null otherwise. */
    val emptyState: ListEmptyState?,
    /** Plantings on the farm not marked Harvested ("N growing"); null with no farm. */
    val growingCount: Int?,
    val search: String,
    val options: ListDisplayOptions,
) {
    val cropNames: List<String> get() = crops.map { it.name }

    /** The "My plantings" row: with a farm, and not while a search is on (iOS `showsPlantingsRow`). */
    val showsPlantingsRow: Boolean get() = growingCount != null && !StardewListSearch(search).isActive

    /** The "My plantings" row's subtitle, "N growing"; null while the row is hidden. */
    val growingText: String? get() = growingCount?.takeIf { showsPlantingsRow }?.let(CropsText::growing)
}

/**
 * The Crops list's logic: a port of iOS `CropsViewModel` (`CropsViewModel.swift:21-133`) and the model half of
 * `CropsListViewController` (`:46-337`) at `034ccf35`, without the views. The screen (ASV-420) collects [state], sets
 * [search], draws [menu] (Season as the pill row, [PILL_SECTIONS]) and calls [resolveNoMatches] from the empty row.
 *
 * - Rows: `Crops.json` ([GuideData.crops]) and `FruitTrees.json` ([fruitTrees]).
 * - Saved under [LIST_ID]: the sort, [ORDER_EXTRA], [TOO_LATE_EXTRA], [GIANT_EXTRA] and [REGROWING_EXTRA] (`on` or
 *   absent). The season is session state, never stored: it starts at the farm's season and follows it until changed
 *   ([followFarmSeason], iOS SVG-131).
 * - "Plantable now" ([CropsChoices.plantableNowDay]): while Season is the farm's season, a crop whose last safe planting
 *   day (FarmCalc, no modifiers) is before the farm's day, or that has none, is hidden unless "Too late to plant" is on
 *   Show. Fruit trees follow the season and the search, never the cut, and none show while a crop-only filter is on.
 * - "N growing": the farm's plantings ([CropsDomains.PLANTINGS], shared) not marked Harvested, season-over ones too.
 *
 * Loads are keyed on the farm id and its date (DECISIONS A13; LANES rule 3): one plantings source per farm id through
 * `distinctUntilChanged`, so a day change or a rename never rebuilds it. [playerId] is the viewed player (LANES rule
 * 12): the list reads only the shared `plantings` domain, which every player sees as the host's.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CropsListModel(
    private val crops: List<CropRow>,
    private val fruitTrees: List<FruitTreeRow>,
    private val store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
    farmSeason: Season,
    val playerId: String = ProgressScope.HOST,
) {
    private val seasonChoice = MutableStateFlow<Season?>(farmSeason)
    private val lastFarmSeason = MutableStateFlow(farmSeason)
    private val farmDayState = MutableStateFlow<Int?>(null)

    /** The season shown; null is "All seasons". Starts at the farm's season; the user can change or clear it. */
    val seasonFilter: StateFlow<Season?> = seasonChoice.asStateFlow()

    /** The farm season [followFarmSeason] last saw: the Season section's default. */
    val farmSeason: StateFlow<Season> = lastFarmSeason.asStateFlow()

    /** The farm's day as [state] last read it; null with no farm (no cut, no last safe day, no "Too late" section). */
    val farmDay: StateFlow<Int?> = farmDayState.asStateFlow()

    /** The search field's text ([CropsText.PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /**
     * The "Sort & filter" choices, saved under [LIST_ID] (iOS `displayMenu`): Sort (In-game order, A–Z, Price, Time,
     * Gold/Day), no Completed section, then Season, Order (metric sorts only), "Too late to plant" (with a farm),
     * "Giant crops" and "Regrowing".
     */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
        listId = LIST_ID,
        store = displayOptions,
        showsCompletedSection = false,
        customSorts = CUSTOM_SORTS,
        extraSections = { menu -> filterSections(menu) },
    )

    /** The choices as they stand now. */
    val choices: CropsChoices
        get() = choices(menu.options.value, seasonChoice.value, lastFarmSeason.value, farmDayState.value)

    /**
     * Moves the season choice to [season] only when the farm's season changed since the last call (iOS
     * `followFarmSeason`, SVG-131), so a return to the list does not undo "All seasons". [state] calls it on every farm
     * date it reads.
     */
    fun followFarmSeason(season: Season) {
        if (season == lastFarmSeason.value) return
        lastFarmSeason.value = season
        seasonChoice.value = season
        menu.refresh()
    }

    /** The Season section's choice; null is "All seasons". Never saved. */
    fun chooseSeason(season: Season?) {
        seasonChoice.value = season
        menu.refresh()
    }

    /**
     * The empty row's way out (iOS SVG-485): a search that leaves nothing is cleared; with the field empty, Season
     * becomes All seasons.
     */
    fun resolveNoMatches() {
        if (StardewListSearch(search.value).isActive) search.value = "" else chooseSeason(null)
    }

    /** The crop rows for the current choices and [searchText]. */
    fun cropRows(searchText: String = search.value): List<CropListRow> = cropRows(crops, choices, searchText)

    /** The fruit tree rows for the current choices and [searchText]. */
    fun fruitTreeRows(searchText: String = search.value): List<FruitTreeListRow> =
        fruitTreeRows(fruitTrees, choices, searchText)

    /** The crop's last safe planting day in the farm's season, no modifiers; null when none (iOS `lastSafeDay(of:)`). */
    fun lastSafeDay(crop: CropRow): Int? = lastSafeDay(crop, lastFarmSeason.value)

    /**
     * The list on the current farm after every farm date, planting, choice and keystroke. The farm's season and day
     * are read here ([followFarmSeason]); the plantings are one source per farm id.
     */
    fun state(): Flow<CropsListState> {
        val farm = store.currentFarm()
        val date = farm.map { current -> current?.context?.let { FarmDate(it.season, it.day) } }
            .distinctUntilChanged()
            .onEach { followFarm(it) }
        val growing = farm.map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
            if (id == null) flowOf(null) else growingCount(id)
        }
        val session = combine(seasonChoice, lastFarmSeason, search) { season, farmSeason, text ->
            Triple(season, farmSeason, text)
        }
        return combine(date, growing, menu.options, session) { today, count, options, (season, farmSeason, text) ->
            val choices = choices(options, season, farmSeason, today?.day)
            val cropRows = cropRows(crops, choices, text)
            val treeRows = fruitTreeRows(fruitTrees, choices, text)
            CropsListState(
                choices = choices,
                crops = cropRows,
                fruitTrees = treeRows,
                emptyState = if (cropRows.isEmpty() && treeRows.isEmpty()) ListEmptyState.NoMatches else null,
                growingCount = count,
                search = text,
                options = options,
            )
        }.distinctUntilChanged()
    }

    /** Plantings on farm [farmId] not marked Harvested: one read of the shared `plantings` domain. */
    private fun growingCount(farmId: Long): Flow<Int?> =
        store.progress(farmId, CropsDomains.PLANTINGS, playerId).map { rows ->
            PlantingsStore.plantings(rows).count { rows[it.id]?.completed != true }
        }.distinctUntilChanged()

    private fun followFarm(date: FarmDate?) {
        if (date != null) followFarmSeason(date.season)
        if (farmDayState.value != date?.day) {
            farmDayState.value = date?.day
            menu.refresh()
        }
    }

    /**
     * Season first, then Order for the sorts it means anything to, then the crop toggles (iOS `filterSections`).
     * "Too late to plant" shows only with a farm, as iOS only with its farm services.
     */
    private fun filterSections(menu: ListDisplayOptionsMenu): List<ListDisplayOptionsMenu.Section> {
        val options = menu.options.value
        val chosen = choices(options, seasonChoice.value, lastFarmSeason.value, farmDayState.value)
        return buildList {
            add(
                ListDisplayOptionsMenu.Section(
                    key = SEASON_SECTION_KEY,
                    title = CropsText.SEASON_TITLE,
                    choices = (listOf<Season?>(null) + Season.entries).map { season ->
                        ListDisplayOptionsMenu.Choice(
                            title = season?.let(CropsText::seasonTitle) ?: CropsText.ALL_SEASONS_TITLE,
                            pillTitle = if (season == null) CropsText.ALL_PILL_TITLE else null,
                            isOn = season == chosen.season,
                            isDefault = season == chosen.farmSeason,
                        ) { chooseSeason(season) }
                    },
                ),
            )
            if (chosen.sort.isMetric) {
                add(
                    ListDisplayOptionsMenu.Section.highLow(chosen.highFirst) { highFirst ->
                        menu.update { it.withExtra(ORDER_EXTRA, if (highFirst) HIGH_FIRST_VALUE else null) }
                    },
                )
            }
            if (chosen.farmDay != null) {
                add(
                    toggleSection(
                        menu, TOO_LATE_SECTION_KEY, CropsText.TOO_LATE_TITLE, CropsText.TOO_LATE_HIDE_TITLE,
                        CropsText.TOO_LATE_SHOW_TITLE, chosen.showsTooLate, TOO_LATE_EXTRA,
                    ),
                )
            }
            add(
                toggleSection(
                    menu, GIANT_SECTION_KEY, CropsText.GIANT_TITLE, CropsText.ALL_CROPS_TITLE,
                    CropsText.GIANT_ONLY_TITLE, chosen.giantOnly, GIANT_EXTRA,
                ),
            )
            add(
                toggleSection(
                    menu, REGROWING_SECTION_KEY, CropsText.REGROWING_TITLE, CropsText.ALL_CROPS_TITLE,
                    CropsText.REGROWING_ONLY_TITLE, chosen.regrowingOnly, REGROWING_EXTRA,
                ),
            )
        }
    }

    /** Two choices, the first the default, writing [extra] = [ON_VALUE] or removing it (iOS `toggleSection`). */
    private fun toggleSection(
        menu: ListDisplayOptionsMenu,
        key: String,
        title: String,
        off: String,
        on: String,
        isOn: Boolean,
        extra: String,
    ): ListDisplayOptionsMenu.Section = ListDisplayOptionsMenu.Section(
        key = key,
        title = title,
        choices = listOf(
            ListDisplayOptionsMenu.Choice(off, isOn = !isOn, isDefault = true) {
                menu.update { it.withExtra(extra, null) }
            },
            ListDisplayOptionsMenu.Choice(on, isOn = isOn) {
                menu.update { it.withExtra(extra, ON_VALUE) }
            },
        ),
    )

    /** The farm's season and day, the two parts of its date the list reads. */
    private data class FarmDate(val season: Season, val day: Int)

    companion object {
        /** The saved list id. Persisted: never change it. iOS `listID`. */
        const val LIST_ID = "crops"

        // The `extras` keys of the saved entry and their values. Persisted: never change them.
        /** High / Low: [HIGH_FIRST_VALUE] for high first, absent for low first. iOS `orderExtra`. */
        const val ORDER_EXTRA = "order"
        const val HIGH_FIRST_VALUE = "high"
        const val TOO_LATE_EXTRA = "tooLate"
        const val GIANT_EXTRA = "giant"
        const val REGROWING_EXTRA = "regrowing"

        /** The value of [TOO_LATE_EXTRA], [GIANT_EXTRA] and [REGROWING_EXTRA] when on; absent is off. */
        const val ON_VALUE = "on"

        // Section keys: the stable English names a pill row matches; never localized.
        const val SEASON_SECTION_KEY = "Season"
        const val TOO_LATE_SECTION_KEY = "Too late to plant"
        const val GIANT_SECTION_KEY = "Giant crops"
        const val REGROWING_SECTION_KEY = "Regrowing"

        /** Season alone is a pill row; Sort, Order and the toggles are in the sheet. iOS `pillSections`. */
        val PILL_SECTIONS: List<String> = listOf(SEASON_SECTION_KEY)

        /** Price, Time and Gold/Day after In-game order and A–Z, keyed by [CropSort.raw]. */
        val CUSTOM_SORTS: List<ListDisplayOptionsMenu.CustomSort>
            get() = listOf(
            ListDisplayOptionsMenu.CustomSort(CropSort.PRICE.raw, CropsText.PRICE_TITLE),
            ListDisplayOptionsMenu.CustomSort(CropSort.GROWTH.raw, CropsText.TIME_TITLE),
            ListDisplayOptionsMenu.CustomSort(CropSort.GOLD_PER_DAY.raw, CropsText.GOLD_PER_DAY_TITLE),
        )

        /** The model on [guideData]'s crops and fruit trees, starting at [store]'s current farm's season. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            displayOptions: ListDisplayOptionsStore,
            playerId: String = ProgressScope.HOST,
        ): CropsListModel = CropsListModel(
            crops = guideData.crops().rows,
            fruitTrees = guideData.fruitTrees().rows,
            store = store,
            displayOptions = displayOptions,
            farmSeason = store.currentFarm().first()?.context?.season ?: Season.SPRING,
            playerId = playerId,
        )

        /** The choices [options] save, with the session's season and the farm's date (iOS `apply`). */
        fun choices(options: ListDisplayOptions, season: Season?, farmSeason: Season, farmDay: Int?): CropsChoices =
            CropsChoices(
                season = season,
                farmSeason = farmSeason,
                farmDay = farmDay,
                sort = CropSort.of(options),
                highFirst = options.extras[ORDER_EXTRA] == HIGH_FIRST_VALUE,
                showsTooLate = options.extras[TOO_LATE_EXTRA] == ON_VALUE,
                giantOnly = options.extras[GIANT_EXTRA] == ON_VALUE,
                regrowingOnly = options.extras[REGROWING_EXTRA] == ON_VALUE,
            )

        /** The crop's last safe planting day in [farmSeason], outdoors and with no modifiers (FarmCalc). */
        fun lastSafeDay(crop: CropRow, farmSeason: Season): Int? =
            HarvestPlanner.lastSafePlantingDay(crop, farmSeason, GrowthModifiers.NONE)

        /** iOS `rows`: the season, Giant only, Regrowing only and the cut, sorted, then the search by name. */
        fun cropRows(crops: List<CropRow>, choices: CropsChoices, searchText: String): List<CropListRow> {
            val query = StardewListSearch(searchText)
            val cutDay = choices.plantableNowDay
            val kept = crops.filter { crop ->
                (choices.season == null || choices.season in crop.knownSeasons) &&
                    (!choices.giantOnly || crop.canBeGiant) &&
                    (!choices.regrowingOnly || crop.isRegrowing) &&
                    (cutDay == null || (lastSafeDay(crop, choices.farmSeason) ?: 0) >= cutDay) &&
                    query.matches(crop.name)
            }
            return sorted(kept, choices.sort, choices.highFirst).map { CropListRow(it, figures(it, choices)) }
        }

        /**
         * [crops] in [sort] (iOS `sorted`): in-game by item id with unnumbered crops last; A–Z by name; a metric low or
         * high first, ties by name A–Z in either direction, so a sort gives one order whatever was chosen before it.
         */
        fun sorted(crops: List<CropRow>, sort: CropSort, highFirst: Boolean): List<CropRow> = when (sort) {
            CropSort.IN_GAME -> crops.sortedInGameOrder(id = { it.itemId }, name = { it.name })
            CropSort.ALPHABETICAL -> crops.sortedBy { it.name }
            CropSort.PRICE, CropSort.GROWTH, CropSort.GOLD_PER_DAY -> crops.sortedWith { one, two ->
                val a = sort.metric(one)
                val b = sort.metric(two)
                when {
                    a == null || b == null || a == b -> one.name.compareTo(two.name)
                    highFirst -> b.compareTo(a)
                    else -> a.compareTo(b)
                }
            }
        }

        /**
         * A crop row's figures (iOS `figures(of:)`): the seed price (not under Gold/Day), the sell price, the days
         * ("10 (3)" for a regrowing crop), the gold per day under Gold/Day, then "Last safe day: N" while Season is the
         * farm's season. A figure the crop lacks is left out, never 0.
         */
        fun figures(crop: CropRow, choices: CropsChoices): List<CropFigure> = buildList {
            val byGoldPerDay = choices.sort == CropSort.GOLD_PER_DAY
            val seed = crop.seedPrice
            if (!byGoldPerDay && seed != null) {
                add(CropFigure(CropFigure.Kind.SEED_PRICE, "$seed", CropsText.seedsLabel(seed)))
            }
            crop.sellPrice?.let { add(CropFigure(CropFigure.Kind.SELL_PRICE, "$it", CropsText.sellsForLabel(it))) }
            add(
                CropFigure(
                    CropFigure.Kind.DAYS,
                    CropsText.days(crop.growthTime, crop.regrowth),
                    CropsText.daysLabel(crop.growthTime, crop.regrowth),
                ),
            )
            val perDay = crop.goldPerDay
            if (byGoldPerDay && perDay != null) {
                val text = CropsText.goldPerDay(perDay)
                add(CropFigure(CropFigure.Kind.GOLD_PER_DAY, CropsText.perDay(text), CropsText.perDayLabel(text)))
            }
            if (choices.showsLastSafeDay) {
                lastSafeDay(crop, choices.farmSeason)?.let {
                    add(CropFigure(CropFigure.Kind.LAST_SAFE_DAY, CropsText.lastSafeDay(it), CropsText.lastSafeDayLabel(it)))
                }
            }
        }

        /**
         * iOS `fruitTreeRows`: the trees of the season shown (all with no season), none while a crop-only filter is
         * on, then the search. In-game order, or A–Z under A–Z; the crop-figure sorts keep in-game. A tree with a season
         * name this build does not know is in no list ([isFullyKnown]): iOS's loader never holds it.
         */
        fun fruitTreeRows(trees: List<FruitTreeRow>, choices: CropsChoices, searchText: String): List<FruitTreeListRow> {
            if (choices.giantOnly || choices.regrowingOnly) return emptyList()
            val query = StardewListSearch(searchText)
            val shown = trees.filter { tree ->
                tree.isFullyKnown &&
                    (choices.season == null || choices.season in tree.knownSeasons) && query.matches(tree.name)
            }
            val sorted = if (choices.sort == CropSort.ALPHABETICAL) {
                shown.sortedBy { it.name }
            } else {
                shown.sortedWith(compareBy<FruitTreeRow, Int?>(nullsLast()) { it.inGameOrder }.thenBy { it.name })
            }
            return sorted.map { FruitTreeListRow(it, figures(it)) }
        }

        /** A fruit tree's seasons, days to mature and sapling price (iOS `figures(of tree:)`); a missing one left out. */
        fun figures(tree: FruitTreeRow): List<CropFigure> = buildList {
            val seasons = CropsText.seasons(tree.knownSeasons)
            if (seasons.isNotEmpty()) add(CropFigure(CropFigure.Kind.SEASONS, seasons, CropsText.fruitsInLabel(seasons)))
            add(
                CropFigure(
                    CropFigure.Kind.DAYS_TO_MATURE, "${tree.daysToMature}", CropsText.daysToMatureLabel(tree.daysToMature),
                ),
            )
            tree.saplingPrice?.let { add(CropFigure(CropFigure.Kind.SAPLING_PRICE, "$it", CropsText.saplingLabel(it))) }
        }
    }
}
