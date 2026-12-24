package com.pickledgames.stardewvalleyguide.machines

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.MachineChainCalculator
import com.pickledgames.stardewvalleyguide.farmcalc.MachineOption
import com.pickledgames.stardewvalleyguide.farmcalc.ProfitCalculator
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.skills.ProfessionToggle
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One way to process the input (iOS `ChainRow`): FarmCalc's [MachineOption] in the app's words. */
data class ChainRow(
    val option: MachineOption,
    /** "Keg", "Keg → Cask". */
    val title: String,
    /** "Wine · 1650g each · 6.3 days · 175.7g a day"; "Smoked · 225g each · 50 minutes · +125g a run". */
    val detail: String,
    val outputItemId: String,
) {
    val id: String get() = option.id
}

/** The farm's Artisan and Tiller for the viewed player, as stored now. */
data class ChainProfessions(val artisan: Boolean = false, val tiller: Boolean = false)

/** One snapshot of the chain calculator (iOS `ChainCalculatorViewModel`'s published values after `reload()`). */
data class ChainCalculatorState(
    /** False until the current farm's professions have been read once. */
    val isLoaded: Boolean = false,
    /** The farm and the viewed player the professions were read for; null with no farm. */
    val farmId: Long? = null,
    val playerId: String? = null,
    /** The chosen input; null when none is chosen (the screen opens empty, or preset). */
    val input: ItemRow? = null,
    val quality: CropQuality = CropQuality.NORMAL,
    val artisan: Boolean = false,
    val tiller: Boolean = false,
    /** `MachineChainCalculator.outputs`, then `.chains`, for the input; empty with no input or no option. */
    val rows: List<ChainRow> = emptyList(),
    /** "Sell raw: 550g each"; null with no input or no Items price for it. */
    val rawText: String? = null,
    /** The search field's text. */
    val search: String = "",
    /** The candidates whose name the search matches; empty while the search is not active. */
    val results: List<ItemRow> = emptyList(),
) {
    /** The search's results list replaces the calculator while the search has text (iOS `showsResults`). */
    val showsResults: Boolean get() = StardewListSearch(search).isActive

    /** "No results for “zzz”" when an active search finds nothing (iOS `noResultsMessage`). */
    val noResultsMessage: String?
        get() {
            val query = StardewListSearch(search)
            return if (query.isActive && results.isEmpty()) query.noResultsMessage else null
        }

    /** [ChainCalculatorModel.NO_ROWS_TEXT] when an input is chosen and no machine makes anything from it. */
    val noRowsText: String? get() = if (input != null && rows.isEmpty()) ChainCalculatorModel.NO_ROWS_TEXT else null
}

/**
 * The Machines chain calculator: iOS `ChainCalculatorViewModel` (`Packages/ArtisanFeature/Sources/ArtisanFeature/
 * MachineViewModels.swift:186-306` at `034ccf35`) without the view. Pick an input item, its quality and Artisan; see
 * every machine output and depth-2 chain FarmCalc gives for it ([MachineChainCalculator.outputs], then
 * [MachineChainCalculator.chains]), with the value per input unit, time and gold per day. Every figure is FarmCalc's.
 *
 * - The input search ([PLACEHOLDER]) is the screen's own field, not a tracker list; it offers only [candidates], the
 *   items some machine takes. [select] chooses the input and clears the search. A preset input (the route's `input`
 *   argument, the crop calculator's "See all"; iOS `makeCalculator(inputItemID:)`) opens on its rows.
 * - The input and the quality are session state, never stored: the screen keeps them `rememberSaveable` and hands them
 *   back as [inputItemId] and [quality] when it rebuilds the model.
 * - Artisan and Tiller are the farm's one setting per player (`professionToggles`, sprint-6a README decision 9): read
 *   for the viewed player of the current farm ([ChecklistPlayer.keys], one source per farm id and player, LANES rule 3,
 *   DECISIONS A20), so a farm switch or a player switch re-reads them. Tiller moves only the raw baseline and has no
 *   switch here. The Artisan switch ([flipArtisan]) is one raw write, never a check-off and never the Skills page's
 *   branch rules (sprint-6a README decision 6): [SkillsProgress.flipToggle] on a [SkillsProgress] built at the tap for
 *   the current farm and the player [ChecklistPlayer.forWrite] names then.
 * - A row opens its output's item page ([open]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChainCalculatorModel(
    private val tables: ArtisanTables,
    private val store: FarmStore,
    /** Reads follow the viewed player of the current farm; a write asks it for the player when it runs. */
    private val player: ChecklistPlayer,
    scope: CoroutineScope,
    /** The preset input (or the one the screen saved); an id Items does not hold opens empty. */
    inputItemId: String? = null,
    quality: CropQuality = CropQuality.NORMAL,
    private val openItem: (String) -> Unit = {},
) {
    private val inputState = MutableStateFlow(inputItemId?.let { tables.catalog.items[it] })

    /** The search field's text. */
    val search = MutableStateFlow("")

    /** The input's quality (normal / silver / gold / iridium); session state. */
    val quality = MutableStateFlow(quality)

    /** The chosen input; null when none is chosen. */
    val input: StateFlow<ItemRow?> = inputState.asStateFlow()

    /** Items some machine takes, A–Z by (name, id): what the input search offers (iOS `candidates`). Read once. */
    val candidates: List<ItemRow> by lazy { candidates(tables) }

    /** The calculator after every input, quality, keystroke, farm switch, player switch and profession change. */
    val state: StateFlow<ChainCalculatorState> =
        combine(professions(), inputState, this.quality, search) { read, input, quality, text ->
            val query = StardewListSearch(text)
            state(tables, input, quality, read.professions).copy(
                isLoaded = true,
                farmId = read.farmId,
                playerId = read.playerId,
                search = text,
                results = if (query.isActive) candidates.filter { query.matches(it.name) } else emptyList(),
            )
        }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, ChainCalculatorState())

    /** Chooses the input and closes the search (iOS `select`); an id Items does not hold clears it. */
    fun select(itemId: String) {
        inputState.value = tables.catalog.items[itemId]
        search.value = ""
    }

    /**
     * The Artisan switch: flips `professionToggles/artisan` on the farm current **when the write runs**, for the player
     * [ChecklistPlayer.forWrite] names then (never the player the rows were drawn for), through a [SkillsProgress] built
     * for that player on this call ([SkillsProgress.flipToggle]: under the farm's and player's lock, the stored text is
     * read fresh and its opposite written; one write, no branch rule). Returns whether Artisan is now on; null with no
     * farm. An edit, never a check-off.
     */
    suspend fun flipArtisan(): Boolean? {
        val farmId = store.currentFarm().first()?.id ?: return null
        return SkillsProgress(store, farmId, professions = emptyList(), playerId = player.forWrite(farmId))
            .flipToggle(ProfessionToggle.ARTISAN)
    }

    /** Opens the row's output on its item page (iOS `open`). */
    fun open(row: ChainRow) {
        openItem(row.outputItemId)
    }

    private class Read(val farmId: Long?, val playerId: String?, val professions: ChainProfessions)

    /** Artisan and Tiller of the current farm's viewed player: one source per farm id and player. */
    private fun professions(): Flow<Read> = player.keys(store).flatMapLatest { key ->
        if (key == null) {
            flowOf(Read(null, null, ChainProfessions()))
        } else {
            SkillsProgress(store, key.farmId, professions = emptyList(), playerId = key.playerId).chosenIds()
                .map { ChainProfessions(ProfessionToggle.ARTISAN.raw in it, ProfessionToggle.TILLER.raw in it) }
                .distinctUntilChanged()
                .map { Read(key.farmId, key.playerId, it) }
        }
    }

    companion object {
        /** The bar title and the Machines root's second row (iOS `screenName`). */
        val SCREEN_NAME: String get() = tr("Chain calculator")

        /** The input search's field (iOS `placeholder`). */
        val PLACEHOLDER: String get() = tr("Item to process…")

        /** What the screen says when the input gives no row (iOS `noRowsText`). */
        val NO_ROWS_TEXT: String get() = tr("No machine makes anything from this item")

        /** The row shown with no input and no search (iOS `ChainCalculatorContent`, `ArtisanViews.swift`). */
        val NO_INPUT_TEXT: String get() = tr("Search for an item to see what the machines make from it")

        /** The quality menu's title (iOS `ChainCalculatorContent`). */
        val QUALITY_TITLE: String get() = tr("Quality")

        /** The Artisan switch's title (iOS `ChainCalculatorContent`). */
        val ARTISAN_TITLE: String get() = tr("Artisan")

        /** "Sell raw: 550g each". */
        fun sellRaw(price: Int): String = tr("Sell raw: %@ each", ArtisanText.gold(price.toDouble()))

        /** "1650g each" (a FarmCalc value, rounded as [ArtisanText.gold]). */
        fun each(value: Double): String = tr("%@ each", ArtisanText.gold(value))

        /** "+125g a run": a run under a day says its gain per run. */
        fun aRun(gain: Double): String = tr("+%@ a run", ArtisanText.gold(gain))

        /** "175.7g a day". */
        fun aDay(perDay: Double): String = tr("%@ a day", ArtisanText.gold(perDay))

        /** Items some machine takes at normal quality without Artisan, A–Z by (name, id) (iOS `candidates`). */
        fun candidates(tables: ArtisanTables): List<ItemRow> = tables.catalog.items.values
            .filter {
                MachineChainCalculator.outputs(it.id, CropQuality.NORMAL, artisan = false, catalog = tables.catalog)
                    .isNotEmpty()
            }
            .sortedWith(compareBy<ItemRow>({ it.name }, { it.id }))

        /** The rows and the raw line for [input] at [quality] with [professions] (iOS `reload()`). */
        fun state(
            tables: ArtisanTables,
            input: ItemRow?,
            quality: CropQuality,
            professions: ChainProfessions,
        ): ChainCalculatorState {
            val base = ChainCalculatorState(
                input = input, quality = quality, artisan = professions.artisan, tiller = professions.tiller,
            )
            if (input == null) return base
            val catalog = tables.catalog
            val (artisan, tiller) = professions
            val options = MachineChainCalculator.outputs(input.id, quality, artisan, tiller, catalog) +
                MachineChainCalculator.chains(input.id, quality, artisan, tiller, catalog)
            return base.copy(
                rows = options.map { row(tables, it) },
                rawText = ProfitCalculator.rawValue(input, quality, tiller, catalog)?.let(::sellRaw),
            )
        }

        /**
         * An option's row (iOS `row(for:)`): the machines joined " → "; the last output's name · "<g> each" · its days,
         * then "+<gain> a run" when a run is under a day (FarmCalc's gain ÷ days would read as many runs' gold), else
         * "<perDay> a day" when FarmCalc has one.
         */
        fun row(tables: ArtisanTables, option: MachineOption): ChainRow {
            val last = option.steps.last()
            val parts = buildList {
                add(tables.name(last.outputItemId))
                add(each(option.value))
                add(ArtisanText.days(option.days))
                if (option.days < 1) {
                    add(aRun(option.gainOverRaw))
                } else {
                    option.goldPerDay?.let { add(aDay(it)) }
                }
            }
            return ChainRow(
                option = option,
                title = option.steps.joinToString(" → ") { tables.name(it.machineItemId) },
                detail = parts.joinToString(" · "),
                outputItemId = last.outputItemId,
            )
        }
    }
}
