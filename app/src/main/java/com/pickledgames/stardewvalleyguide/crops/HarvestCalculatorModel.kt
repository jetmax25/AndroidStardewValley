package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.BestUse
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthCalculator
import com.pickledgames.stardewvalleyguide.farmcalc.GrowthModifiers
import com.pickledgames.stardewvalleyguide.farmcalc.HarvestPlanner
import com.pickledgames.stardewvalleyguide.farmcalc.MachineOption
import com.pickledgames.stardewvalleyguide.farmcalc.Processing
import com.pickledgames.stardewvalleyguide.farmcalc.ProfitCalculator
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.skills.GrowthModifierRow
import com.pickledgames.stardewvalleyguide.skills.ProfessionToggle
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The calculator's inputs (iOS `HarvestCalculatorModel`'s `@Published` inputs, `HarvestCalculatorModel.swift` at
 * `034ccf35`): the planting date (the farm's today to start), the fertilizer's `GrowthModifiers.json` row id (null for
 * none), Agriculturist, paddy near water, where it is planted, how many, and the quality Best use ranks at. None is
 * stored: the screen keeps them saveable ([saved] / [restore], DECISIONS A13).
 */
data class HarvestCalculatorInputs(
    val plantDay: Int,
    val plantSeason: Season,
    val plantYear: Int,
    val fertilizerId: String? = null,
    val agriculturist: Boolean = false,
    val paddyNearWater: Boolean = false,
    val location: FarmLocation = FarmLocation.OUTDOOR,
    val quantity: Int = 1,
    val bestUseQuality: CropQuality = CropQuality.NORMAL,
) {
    /**
     * The planting date: the year at least 1 (iOS `max(1, plantYear)`); the day kept to 1…28, which iOS's stepper
     * bounds and Kotlin's [FarmDate] requires.
     */
    val plantedOn: FarmDate
        get() = FarmDate(day = plantDay.coerceIn(1, FarmDate.DAYS_PER_SEASON), season = plantSeason, year = maxOf(1, plantYear))

    /** The inputs as plain values (ints, strings, booleans) a `rememberSaveable` list saver can hold. */
    fun saved(): List<Any?> = listOf(
        plantDay, plantSeason.raw, plantYear, fertilizerId, agriculturist, paddyNearWater, location.raw, quantity,
        bestUseQuality.name,
    )

    companion object {
        /** iOS's start: the farm's today, nothing else chosen. */
        fun startingOn(today: FarmDate): HarvestCalculatorInputs =
            HarvestCalculatorInputs(plantDay = today.day, plantSeason = today.season, plantYear = today.year)

        /** [saved]'s values back; null when they are not a saved set. */
        fun restore(values: List<Any?>): HarvestCalculatorInputs? {
            if (values.size != 9) return null
            return HarvestCalculatorInputs(
                plantDay = values[0] as? Int ?: return null,
                plantSeason = Season.entries.firstOrNull { it.raw == values[1] } ?: return null,
                plantYear = values[2] as? Int ?: return null,
                fertilizerId = values[3] as String?,
                agriculturist = values[4] as? Boolean ?: return null,
                paddyNearWater = values[5] as? Boolean ?: return null,
                location = FarmLocation.fromRaw(values[6] as? String ?: return null) ?: return null,
                quantity = values[7] as? Int ?: return null,
                bestUseQuality = CropQuality.entries.firstOrNull { it.name == values[8] } ?: return null,
            )
        }
    }
}

/** The farm's Artisan and Tiller for the player, as stored now. */
data class HarvestProfessions(val artisan: Boolean = false, val tiller: Boolean = false)

/**
 * One row of the profit table: a quality and its Raw, Keg and Jar per-day figures, in [HarvestCalculatorModel.PROCESSINGS]
 * order, null where FarmCalc has none (iOS `ProfitRow`).
 */
data class HarvestProfitRow(val quality: CropQuality, val title: String, val perDay: List<Double?>) {
    /** "12.5", "—" ([CropsText.figure]). */
    val texts: List<String> get() = perDay.map(CropsText::figure)
}

/**
 * One Best use entry in words (iOS `BestUseRow`): "Keg" or "Sell raw", then "Wine 1650g each · 6.3 days" and, for a
 * chain, "→ Cask: Wine 3300g each · 62.3 days"; a raw entry's one line is "550g each".
 */
data class HarvestBestUseRow(val entry: BestUse.Entry, val title: String, val lines: List<String>) {
    val id: String get() = entry.machineItemId ?: "raw"

    /** What a screen reader says: the title and its lines. */
    val spoken: String get() = (listOf(title) + lines).joinToString(", ")
}

/** A chip on the calculator: one item it names, opened on the item page (iOS `Chip`). */
data class HarvestChip(val kind: Kind, val itemId: String, val name: String) {
    enum class Kind(val raw: String) { ITEM("item"), SEED("seed"), FERTILIZER("fertilizer") }

    /** Its screen-reader action and button words: "Open Cauliflower". */
    val actionName: String get() = CropsText.open(name)
}

/** Everything the calculator shows for one set of inputs and professions. Every figure is FarmCalc's. */
data class HarvestCalculatorState(
    val inputs: HarvestCalculatorInputs,
    val professions: HarvestProfessions,
    val fertilizer: GrowthModifierRow?,
    /** "Speed-Gro", or "No fertilizer". */
    val fertilizerTitle: String,
    /** Paddy near water is offered only for a paddy crop: FarmCalc ignores it for any other. */
    val offersPaddy: Boolean,
    val modifiers: GrowthModifiers,
    val growthDays: Int,
    val harvestDates: List<FarmDate>,
    /** "Summer 3, year 1" per harvest. */
    val harvestTexts: List<String>,
    /** In the planting season, outdoors; null when no day of it is early enough. */
    val lastSafeDay: Int?,
    val lastSafeText: String,
    /** "12 days to grow · 1 harvest", or "No harvest before the crop dies". */
    val harvestSummary: String,
    /** Normal, Silver, Gold, Iridium. */
    val profitRows: List<HarvestProfitRow>,
    /** The top [HarvestCalculatorModel.BEST_USE_COUNT] of `BestUse.rank` at [HarvestCalculatorInputs.bestUseQuality]. */
    val bestUse: List<HarvestBestUseRow>,
    /** The crop's item, its seed, and the chosen fertilizer: those with an item id. */
    val chips: List<HarvestChip>,
    /** What the last "Add planting" said; null before one. */
    val confirmation: String?,
) {
    val artisan: Boolean get() = professions.artisan
    val tiller: Boolean get() = professions.tiller
    val plantedOn: FarmDate get() = inputs.plantedOn

    /** One profit cell; null where FarmCalc has no figure. */
    fun perDay(quality: CropQuality, processing: Processing): Double? =
        profitRows.firstOrNull { it.quality == quality }?.perDay?.getOrNull(HarvestCalculatorModel.PROCESSINGS.indexOf(processing))
}

/**
 * The crop page's harvest calculator: a port of iOS `HarvestCalculatorModel` (`Packages/CropsFeature/Sources/
 * CropsFeature/HarvestCalculatorModel.swift:18-316` at `034ccf35`), without the view. A planting date (the farm's today
 * by default), a fertilizer, Agriculturist, paddy near water and where it is planted give the harvest dates, the last
 * safe planting day, a profit-per-day table by quality × Raw / Keg / Jar and the top three Best uses. Every figure is
 * FarmCalc's ([GrowthCalculator], [HarvestPlanner], [ProfitCalculator], [BestUse]); this model chooses the inputs and
 * words the answers ([CropsText]).
 *
 * - The inputs are [inputs], changed with [update]; nothing about them is stored.
 * - Artisan and Tiller are the farm's one setting per player (`professionToggles`, per player): read for [playerId]
 *   from the store ([state] follows it, so the Skills page's change shows here) and flipped one at a time by
 *   [flipProfession] through [SkillsProgress.flipToggle] for the player the caller looks up when the write runs (the
 *   screen's viewed player, sprint 6a README decision 9), with no branch rule (sprint 6a README decision 6): under that
 *   farm's and player's lock, the stored value is read and its opposite written. An edit, never a check-off.
 * - "Add planting" ([addPlanting]) stores the inputs as they stand through [PlantingsStore.add] (an edit); the date is
 *   not checked against the season, so a greenhouse planting can start any day.
 * - "See all" ([seeAllMachineChains]) calls [showMachineChains] with the crop's item id: the screen wires it to
 *   `machines/calculator?input={id}`; null hides it.
 *
 * The model is the page's own, for farm [farmId] (the screen keys it on the farm id and the player, DECISIONS A13).
 */
class HarvestCalculatorModel(
    val crop: CropRow,
    val catalog: FarmCalcCatalog,
    private val store: FarmStore,
    val farmId: Long,
    today: FarmDate,
    val playerId: String = ProgressScope.HOST,
    private val showMachineChains: ((String) -> Unit)? = null,
    private val openItem: (String) -> Unit = {},
    saved: HarvestCalculatorInputs? = null,
) {
    private val inputState = MutableStateFlow(saved ?: HarvestCalculatorInputs.startingOn(today))
    private val confirmationState = MutableStateFlow<String?>(null)
    private val plantings = PlantingsStore(store)

    /** Reads [playerId]'s chosen toggles ([professions]); it never reads the profession tree. Writes are [flipProfession]'s. */
    private val professionReads = SkillsProgress(store, farmId, professions = emptyList(), playerId = playerId)

    /** The inputs as they stand. */
    val inputs: StateFlow<HarvestCalculatorInputs> = inputState.asStateFlow()

    /** What the last "Add planting" said, for the screen to show and a screen reader to announce. */
    val confirmation: StateFlow<String?> = confirmationState.asStateFlow()

    /** The Speed-Gro fertilizers the picker offers, in table order ("No fertilizer" first is the screen's). */
    val fertilizers: List<GrowthModifierRow> get() = catalog.fertilizers

    /** Paddy near water is offered only for a paddy crop. */
    val offersPaddy: Boolean get() = crop.isPaddy

    /** Whether "Add planting" can store anything: the crop needs an item id to be found again. */
    val canAdd: Boolean get() = crop.itemId.isNotEmpty()

    /** "See all" is offered when the host can open the chain calculator and the crop has an item. */
    val offersSeeAll: Boolean get() = showMachineChains != null && crop.itemId.isNotEmpty()

    fun update(change: (HarvestCalculatorInputs) -> HarvestCalculatorInputs) = inputState.update(change)

    /** Artisan and Tiller on [farmId] for [playerId], now and after every change (one read of the domain). */
    fun professions(): Flow<HarvestProfessions> = professionReads.chosenIds()
        .map { HarvestProfessions(ProfessionToggle.ARTISAN.raw in it, ProfessionToggle.TILLER.raw in it) }
        .distinctUntilChanged()

    /** The calculator after every input, profession and confirmation change. */
    fun state(): Flow<HarvestCalculatorState> =
        combine(inputState, professions(), confirmationState) { inputs, professions, confirmation ->
            answers(inputs, professions, confirmation)
        }.distinctUntilChanged()

    /** The calculator for [inputs] and [professions], worked out now. */
    fun answers(
        inputs: HarvestCalculatorInputs,
        professions: HarvestProfessions,
        confirmation: String? = confirmationState.value,
    ): HarvestCalculatorState {
        val fertilizer = fertilizer(inputs)
        val modifiers = modifiers(inputs)
        val plantedOn = inputs.plantedOn
        val harvests = HarvestPlanner.harvests(crop, plantedOn, modifiers, inputs.location)
        val lastSafe = HarvestPlanner.lastSafePlantingDay(crop, inputs.plantSeason, modifiers)
        val growthDays = GrowthCalculator.growthDays(crop, modifiers)
        return HarvestCalculatorState(
            inputs = inputs,
            professions = professions,
            fertilizer = fertilizer,
            fertilizerTitle = fertilizer?.name ?: CropsText.NO_FERTILIZER_TITLE,
            offersPaddy = offersPaddy,
            modifiers = modifiers,
            growthDays = growthDays,
            harvestDates = harvests,
            harvestTexts = harvests.map(CropsText::date),
            lastSafeDay = lastSafe,
            lastSafeText = CropsText.lastSafePlantingDay(inputs.plantSeason, lastSafe),
            harvestSummary = CropsText.harvestSummary(growthDays, harvests.size),
            profitRows = CropQuality.entries.map { quality ->
                HarvestProfitRow(
                    quality = quality,
                    title = CropsText.qualityTitle(quality),
                    perDay = PROCESSINGS.map { perDay(inputs, professions, quality, it) },
                )
            },
            bestUse = bestUse(inputs.bestUseQuality, professions),
            chips = chips(fertilizer),
            confirmation = confirmation,
        )
    }

    /** The chosen fertilizer's row; null for none or an id the catalog does not have. */
    fun fertilizer(inputs: HarvestCalculatorInputs): GrowthModifierRow? =
        fertilizers.firstOrNull { it.id == inputs.fertilizerId }

    /** FarmCalc's modifiers for [inputs]; paddy near water only for a paddy crop. */
    fun modifiers(inputs: HarvestCalculatorInputs): GrowthModifiers = catalog.growthModifiers(
        fertilizer = fertilizer(inputs),
        agriculturist = inputs.agriculturist,
        paddyNearWater = offersPaddy && inputs.paddyNearWater,
    )

    /** One profit cell: FarmCalc's per-day figure for one planting, null where it has none. */
    fun perDay(
        inputs: HarvestCalculatorInputs,
        professions: HarvestProfessions,
        quality: CropQuality,
        processing: Processing,
    ): Double? = ProfitCalculator.perDay(
        crop = crop,
        plantedOn = inputs.plantedOn,
        modifiers = modifiers(inputs),
        location = inputs.location,
        quality = quality,
        processing = processing,
        artisan = professions.artisan,
        tiller = professions.tiller,
        catalog = catalog,
    )?.perDay

    // Professions (iOS R13): one raw write each.

    /**
     * Artisan or Tiller flipped for [player] on this farm ([SkillsProgress.flipToggle]): under the farm's and [player]'s
     * lock, the stored value is read and its opposite written, one text write with no branch rule. [player] has no
     * default: every caller passes the player it looks up when the write runs (the screen's `ChecklistPlayer.forWrite`),
     * never this model's [playerId], the player it was built for. The [SkillsProgress] is built for [player] on each
     * call. Returns whether the toggle is now on. An edit.
     */
    suspend fun flipProfession(toggle: ProfessionToggle, player: String): Boolean =
        SkillsProgress(store, farmId, professions = emptyList(), playerId = player).flipToggle(toggle)

    // Best use (iOS SVG-228)

    /**
     * The top [BEST_USE_COUNT] entries of `BestUse.rank` for the crop's item at [quality] with the farm's Artisan and
     * Tiller; none without an item or an Items price (the section is then not drawn).
     */
    fun bestUse(quality: CropQuality, professions: HarvestProfessions): List<HarvestBestUseRow> {
        if (crop.itemId.isEmpty()) return emptyList()
        val entries = BestUse.rank(crop.itemId, quality, professions.artisan, professions.tiller, catalog)
        return entries.take(BEST_USE_COUNT).map { entry ->
            val machineId = entry.machineItemId
                ?: return@map HarvestBestUseRow(entry, CropsText.SELL_RAW_TITLE, listOf(CropsText.each(entry.best.value)))
            val lines = buildList {
                entry.single?.let { add(line(it)) }
                entry.chain?.let { add(CropsText.chainLine(line(it))) }
            }
            HarvestBestUseRow(entry, name(machineId), lines)
        }
    }

    /** Opens the Machines chain calculator preset to the crop's harvest item. */
    fun seeAllMachineChains() {
        if (crop.itemId.isEmpty()) return
        showMachineChains?.invoke(crop.itemId)
    }

    /** "Wine 1650g each · 6.3 days" for a single step; the last step's machine and output ("Cask: Wine") for a chain. */
    private fun line(option: MachineOption): String {
        val last = option.steps.last()
        val name = if (option.isChain) "${name(last.machineItemId)}: ${name(last.outputItemId)}" else name(last.outputItemId)
        return CropsText.bestUseLine(name, option.value, option.days)
    }

    private fun name(itemId: String): String = catalog.items[itemId]?.name ?: itemId

    // Chips

    private fun chips(fertilizer: GrowthModifierRow?): List<HarvestChip> = buildList {
        if (crop.itemId.isNotEmpty()) add(HarvestChip(HarvestChip.Kind.ITEM, crop.itemId, crop.name))
        crop.seedItemId?.let { add(HarvestChip(HarvestChip.Kind.SEED, it, crop.seedName ?: CropsText.seeds(crop.name))) }
        if (fertilizer?.itemId != null) add(HarvestChip(HarvestChip.Kind.FERTILIZER, fertilizer.itemId, fertilizer.name))
    }

    /** Opens the chip's item page. */
    fun open(chip: HarvestChip) = openItem(chip.itemId)

    // Add planting

    /**
     * Stores the inputs as they stand as a planting on this farm (an edit, not a check-off), says so in [confirmation]
     * ("Added 12 Cauliflower, planted Spring 1, year 1") and returns it; null when the crop has no item id.
     */
    suspend fun addPlanting(): Planting? {
        if (!canAdd) return null
        val inputs = inputState.value
        val planting = Planting(
            id = Planting.newId(),
            cropItemId = crop.itemId,
            plantedOn = Planting.PlantedOn(inputs.plantedOn),
            modifiers = Planting.Modifiers(
                fertilizerId = fertilizer(inputs)?.id,
                agriculturist = inputs.agriculturist,
                paddyNearWater = offersPaddy && inputs.paddyNearWater,
            ),
            location = inputs.location.raw,
            quantity = inputs.quantity,
        )
        plantings.add(farmId, planting)
        confirmationState.value = CropsText.added(inputs.quantity, crop.name, inputs.plantedOn)
        return planting
    }

    companion object {
        /** The profit table's columns. */
        val PROCESSINGS: List<Processing> = listOf(Processing.RAW, Processing.KEG, Processing.JAR)

        /** How many Best use entries the section shows. */
        const val BEST_USE_COUNT = 3

        /**
         * The calculator for [crop] on [store]'s current farm, starting on its today, over [catalog]; null with no farm
         * (iOS `make` without planning).
         */
        suspend fun forCurrentFarm(
            crop: CropRow,
            catalog: FarmCalcCatalog,
            store: FarmStore,
            playerId: String = ProgressScope.HOST,
            showMachineChains: ((String) -> Unit)? = null,
            openItem: (String) -> Unit = {},
            saved: HarvestCalculatorInputs? = null,
        ): HarvestCalculatorModel? {
            val farm = store.currentFarm().first() ?: return null
            val today = FarmDate(day = farm.context.day.coerceIn(1, FarmDate.DAYS_PER_SEASON), season = farm.context.season,
                year = maxOf(1, farm.context.year))
            return HarvestCalculatorModel(crop, catalog, store, farm.id, today, playerId, showMachineChains, openItem, saved)
        }

        /** As [forCurrentFarm], over the bundled tables and the active packs' items ([FarmCalcCatalog.load]). */
        suspend fun load(
            guideData: GuideData,
            crop: CropRow,
            store: FarmStore,
            playerId: String = ProgressScope.HOST,
            showMachineChains: ((String) -> Unit)? = null,
            openItem: (String) -> Unit = {},
            saved: HarvestCalculatorInputs? = null,
        ): HarvestCalculatorModel? =
            forCurrentFarm(crop, FarmCalcCatalog.load(guideData), store, playerId, showMachineChains, openItem, saved)
    }
}
