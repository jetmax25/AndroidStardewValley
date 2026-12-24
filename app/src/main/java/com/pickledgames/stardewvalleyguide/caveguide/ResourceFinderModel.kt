package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

// ASV-567: iOS `MinesResourceFinderViewModel` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/
// MinesResourceFinderViewModel.swift` at `034ccf35`) without the view, English word for word.

/** One snapshot of the resource finder: iOS `MinesResourceFinderViewModel`'s published values after `reload()`. */
data class ResourceFinderState(
    /** False until the farm's Mines rows have been read once (the screen draws its header alone, LANES rule 6). */
    val isLoaded: Boolean = false,
    /** The field's text, as the screen gave it ([ResourceFinderModel.setSearch]). */
    val search: String = "",
    /** The item picked ([ResourceFinderModel.select]); null when none is, or typing cleared it. */
    val selectedItemId: String? = null,
    /** Items matching the field; empty while the field is. */
    val results: List<MinesResourceIndex.Item> = emptyList(),
    /** "No results for “x”" when the field matches nothing. */
    val noResultsMessage: String? = null,
    val chips: List<ResourceFinderModel.Chip> = emptyList(),
    val selection: ResourceFinderModel.Selection? = null,
    val dangerousMode: Boolean = false,
) {
    /** Whether the results list is drawn (loaded, the field holds text and no item is picked). */
    val showsResults: Boolean get() = isLoaded && StardewListSearch(search).isActive && selection == null
}

/**
 * The resource finder's model: a search field ("I need…"), quick chips, and, for the item picked, its best floors and
 * the monsters that drop it (iOS `MinesResourceFinderViewModel`), over ASV-566's [MinesResourceIndex] annotated with
 * farm [farmId]'s deepest floor.
 *
 * - Not a list: the field is the screen's own search, so it has no list id and no display options.
 * - An empty field shows the chips; typing shows the matching items (only items with a hit, by name); picking one
 *   shows its detail under the chips. Typing again clears the pick.
 * - Dangerous mode is the farm's (`mines` / `dangerousMode`), switched on the Mines home ([MinesHomeModel]); [state]
 *   follows [MinesProgress.observe], so the index is rebuilt when the stored mode differs from the one built, with no
 *   reload call (iOS re-reads it in `reload()`).
 * - "Best floors" lists every hit kind but monster drops, one line per kind, by lowest floor; monster drops are their
 *   own section, hidden when no monster drops the item.
 *
 * The search text and the picked item are the screen's `rememberSaveable` (DECISIONS A13): it passes them in
 * ([initialSearch], [initialSelection]); the field's text is the screen's own and goes to [setSearch] as it changes,
 * and the screen mirrors [ResourceFinderState.selectedItemId] back (typing clears the pick here). The model is keyed
 * on the farm id (A13); `mines` is shared, so the reads
 * are the host's. The finder writes nothing; [player] keeps the Cave Guide models' one constructor shape.
 */
class ResourceFinderModel(
    private val tables: CaveGuideTables,
    store: FarmStore,
    /** The farm whose deepest floor and Dangerous mode the finder reads. */
    val farmId: Long,
    scope: CoroutineScope,
    /** Who a write would land on; the finder writes nothing (the progress is read as the host's). */
    player: ChecklistPlayer = ChecklistPlayer.HOST,
    /** Opens an item's detail (iOS `dependencies.openItem`). */
    openItem: (String) -> Unit,
    /** Opens a monster's page (iOS `dependencies.showMonster`); null: monster names are plain text. */
    showMonster: ((String) -> Unit)? = null,
    /** The field's saved text. */
    initialSearch: String = "",
    /** The saved pick. */
    initialSelection: String? = null,
) {
    private val itemOpener = openItem
    private val monsterShower = showMonster

    data class Chip(val itemId: String, val name: String) {
        val id: String get() = itemId
    }

    /** One way to get the item, over the floors it happens on. */
    data class FloorLine(
        val kind: MinesResourceIndex.Kind,
        /** "Ore node". */
        val title: String,
        /** "Floors 40–79". */
        val floorsText: String,
        /** "Reachable now", or "Reach floor 40 first". */
        val statusText: String,
        /** "Nearest elevator: floor 40", or "Nearest elevator: the entrance". */
        val elevatorText: String,
    ) {
        val id: String get() = kind.raw

        /** "Floors 40–79 · Reach floor 40 first · Nearest elevator: floor 40". */
        val subtitle: String get() = listOf(floorsText, statusText, elevatorText).joinToString(" · ")
    }

    /** A monster that drops the item. */
    data class DropLine(
        val monsterId: String,
        val monsterName: String,
        /** "Floors 41–79". */
        val floorsText: String,
        /** "12%"; null when the data gives no chance. */
        val chanceText: String?,
        /** iOS SVG-494's note on a conditional drop ("Only while the quest … is active"); null with no condition. */
        val conditionNote: String?,
        /** Whether the name takes a tap ([showMonster] is wired). */
        val opens: Boolean,
    ) {
        val id: String get() = monsterId

        /** "Floors 41–79 · 12% · Only while …". */
        val subtitle: String get() = (listOf(floorsText) + listOfNotNull(chanceText, conditionNote)).joinToString(" · ")
    }

    /** The item picked, as the screen shows it. */
    data class Selection(
        val itemId: String,
        val name: String,
        val floors: List<FloorLine>,
        val drops: List<DropLine>,
    ) {
        /** The "Monster drops" section is drawn only when a monster drops the item. */
        val showsMonsterDrops: Boolean get() = drops.isNotEmpty()
    }

    /** What the screen holds: the field and the pick. */
    private data class Inputs(val search: String, val selectedId: String?)

    /** The index built for one Dangerous mode, with the progress it was last paired with. */
    private class Built(val mines: MinesState, val index: MinesResourceIndex)

    private val progress = MinesProgress(store, farmId, player)
    private val monsterNames: Map<String, String> =
        LinkedHashMap<String, String>().apply { tables.monsters.forEach { putIfAbsent(it.id, it.name) } }
    private val inputs = MutableStateFlow(Inputs(initialSearch, initialSelection))

    /** iOS `reload()`'s rebuild: a new index only when the stored Dangerous mode differs from the one built. */
    private val built = progress.observe()
        .runningFold<MinesState, Built?>(null) { previous, mines ->
            val index = if (previous != null && previous.mines.dangerousMode == mines.dangerousMode) {
                previous.index
            } else {
                MinesResourceIndex(
                    tables.mines.floors, tables.monsters, tables.items.allItems, dangerousMode = mines.dangerousMode,
                )
            }
            Built(mines, index)
        }
        .filterNotNull()

    val state: StateFlow<ResourceFinderState> = combine(built, inputs, ::state)
        .distinctUntilChanged()
        .stateIn(
            scope, SharingStarted.Eagerly, ResourceFinderState(search = initialSearch, selectedItemId = initialSelection),
        )

    /** Whether monster names take a tap. */
    val monstersOpen: Boolean get() = monsterShower != null

    /** iOS `reload()`: every published value from the index and the screen's inputs. */
    private fun state(built: Built, inputs: Inputs): ResourceFinderState {
        val index = built.index
        val query = StardewListSearch(inputs.search)
        val results = if (query.isActive) index.searchItems(query.text) else emptyList()
        return ResourceFinderState(
            isLoaded = true,
            search = inputs.search,
            selectedItemId = inputs.selectedId,
            results = results,
            noResultsMessage = if (query.isActive && results.isEmpty()) query.noResultsMessage else null,
            chips = CHIP_ITEM_IDS.filter { index.hits(it).isNotEmpty() }.map { Chip(it, name(it)) },
            selection = inputs.selectedId?.let { makeSelection(it, index, built.mines.deepestFloor) },
            dangerousMode = built.mines.dangerousMode,
        )
    }

    /**
     * The field changed (iOS `search` `didSet`, `guard search != oldValue`): the same search as before (compared
     * trimmed, as `StardewListSearch.text`) keeps the pick; a new non-empty search clears it.
     */
    fun setSearch(text: String) {
        inputs.update { current ->
            val query = StardewListSearch(text)
            if (StardewListSearch(current.search).text == query.text) {
                current.copy(search = text)
            } else {
                Inputs(text, if (query.isActive) null else current.selectedId)
            }
        }
    }

    /** A chip or a result row: shows the item's floors. */
    fun select(itemId: String) {
        inputs.update { it.copy(selectedId = itemId) }
    }

    /** The item header: the one item detail page. */
    fun openItem(id: String) {
        itemOpener(id)
    }

    /** A monster drop's name: calls [showMonster] when the host wired it. */
    fun showMonster(id: String) {
        monsterShower?.invoke(id)
    }

    // Building

    /** The item's graph name, else its raw id (iOS `name(of:)`). */
    private fun name(id: String): String = tables.items.item(id)?.name ?: id

    private fun makeSelection(itemId: String, index: MinesResourceIndex, deepest: Int): Selection {
        val annotated = index.find(itemId, deepest)
        val floors = annotated.filter { it.hit.kind != MinesResourceIndex.Kind.MONSTER_DROP }.map { hit ->
            FloorLine(
                kind = hit.hit.kind,
                title = kindName(hit.hit.kind),
                floorsText = floorsText(hit.hit.floorRanges),
                statusText = if (hit.reachableNow) tr("Reachable now") else tr("Reach floor %@ first", hit.hit.lowestFloor),
                elevatorText = if (hit.nearestElevator == 0) {
                    tr("Nearest elevator: the entrance")
                } else {
                    tr("Nearest elevator: floor %@", hit.nearestElevator)
                },
            )
        }
        val drops = annotated.filter { it.hit.kind == MinesResourceIndex.Kind.MONSTER_DROP }.mapNotNull { hit ->
            val monsterId = hit.hit.monsterId ?: return@mapNotNull null
            DropLine(
                monsterId = monsterId,
                monsterName = monsterNames[monsterId] ?: monsterId,
                floorsText = floorsText(hit.hit.floorRanges),
                chanceText = hit.hit.drop?.chancePercent?.let(::percent),
                conditionNote = hit.hit.drop?.conditionNote,
                opens = monsterShower != null,
            )
        }
        return Selection(itemId, name(itemId), floors, drops)
    }

    companion object {
        /** iOS `screenName`. */
        val SCREEN_NAME: String get() = tr("Resource finder")

        /** The field's placeholder (iOS `placeholder`, GUIDELINES "Search placeholders"). */
        val PLACEHOLDER: String get() = tr("I need…")

        /** The quick chips, in this order; a chip shows only when its item has a hit in the data. */
        val CHIP_ITEM_IDS: List<String> = listOf(
            "(O)378", // Copper Ore
            "(O)380", // Iron Ore
            "(O)384", // Gold Ore
            "(O)382", // Coal
            "(O)80", // Quartz
            "(O)66", // Amethyst
            "(O)84", // Frozen Tear
            "(O)72", // Diamond
        )

        fun kindName(kind: MinesResourceIndex.Kind): String = when (kind) {
            MinesResourceIndex.Kind.ORE_NODE -> tr("Ore node")
            MinesResourceIndex.Kind.GEM_NODE -> tr("Gem node")
            MinesResourceIndex.Kind.GEODE -> tr("Geode")
            MinesResourceIndex.Kind.FORAGE -> tr("Forage")
            MinesResourceIndex.Kind.MONSTER_DROP -> tr("Monster drop")
            MinesResourceIndex.Kind.TREASURE -> tr("Treasure chest")
        }

        /** "Floor 10", "Floors 40–79", "Floors 1–9, 11–19". */
        fun floorsText(ranges: List<IntRange>): String {
            val parts = ranges.map { if (it.first == it.last) "${it.first}" else "${it.first}–${it.last}" }
            val single = ranges.size == 1 && ranges[0].first == ranges[0].last
            val floors = parts.joinToString(", ")
            return if (single) tr("Floor %@", floors) else tr("Floors %@", floors)
        }

        /**
         * "12%", "0.5%": iOS `String(format: "%g%%", value)`. C's `%g`: six significant digits, rounded half-even from
         * the double's exact binary value (as printf), trailing zeros and a trailing point dropped, `e±XX` when the
         * exponent is below −4 or at least 6. Not `MonsterText.chance` (two decimals). Apple's `%g` keeps trailing
         * zeros on an exact tie that rounds down in exponent form (1500005 → "1.50000e+06"); that needs at least 1e6,
         * and drop chances are at most 100, so it is not reproduced.
         */
        fun percent(value: Double): String = "${printfG(value)}%"

        private const val G_PRECISION = 6

        internal fun printfG(value: Double): String {
            if (value.isNaN()) return "nan"
            if (value.isInfinite()) return if (value > 0) "inf" else "-inf"
            if (value == 0.0) return if (1.0 / value < 0) "-0" else "0"
            val rounded = BigDecimal(value).round(MathContext(G_PRECISION, RoundingMode.HALF_EVEN))
            val exponent = rounded.precision() - rounded.scale() - 1
            if (exponent < -4 || exponent >= G_PRECISION) {
                val mantissa = rounded.movePointLeft(exponent).stripTrailingZeros().toPlainString()
                val sign = if (exponent < 0) "-" else "+"
                return "${mantissa}e$sign${abs(exponent).toString().padStart(2, '0')}"
            }
            return rounded.stripTrailingZeros().toPlainString()
        }
    }
}
