package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.buildings.UpgradeKind
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farmcalc.BestUse
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.ProfitCalculator
import com.pickledgames.stardewvalleyguide.skills.ProfessionToggle
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.concurrent.atomic.AtomicReference

/** A product's value at one quality (iOS `AnimalProductValue`, `AnimalDetailViewModels.swift:83-104` at `034ccf35`). */
data class AnimalProductValue(
    val quality: CropQuality,
    /** Selling it raw (`ProfitCalculator.rawValue`, no Tiller); null when Items has no price at this quality. */
    val raw: Int?,
    /** The best machine use (`BestUse.rank`'s best non-raw entry), per input unit; null when no machine takes it. */
    val processed: Double?,
    /** "Mayonnaise", the last step's output. */
    val processedName: String?,
    /** "Mayonnaise Machine", the machines joined by " → ". */
    val machineName: String?,
    val processedDays: Double?,
) {
    /**
     * "Normal: raw 50g · Mayonnaise 190g (Mayonnaise Machine, 3 hours)". Value only: no gain over raw, so an item with
     * no raw price at a quality never overstates one (gate-227 note).
     */
    val text: String
        get() {
            val rawText = raw?.let(AnimalsText::raw) ?: AnimalsText.NO_RAW_PRICE
            val quality = AnimalsText.title(quality)
            if (processed == null || processedName == null || machineName == null || processedDays == null) {
                return "$quality: $rawText"
            }
            return "$quality: $rawText · $processedName ${AnimalsText.gold(processed)}" +
                " ($machineName, ${AnimalsText.days(processedDays)})"
        }
}

/** A product of an animal, with its values (iOS `AnimalProductRow`). */
data class AnimalProductRow(
    val itemId: String,
    val name: String,
    /** "Every day · Milk Pail". */
    val subtitle: String,
    val condition: String,
    /** Normal, silver, gold, iridium. */
    val values: List<AnimalProductValue>,
) {
    val id: String get() = itemId

    /** "Open Egg". */
    val openActionName: String get() = AnimalsText.open(name)
}

/** The page as last read (iOS `AnimalDetailViewModel`'s published values). */
data class AnimalDetailState(
    /** False until the current farm has been read once. */
    val isLoaded: Boolean = false,
    /** The farm and the viewed player the values were read for; null with no farm. */
    val farmId: Long? = null,
    val playerId: String? = null,
    /** The entry's display name ("Clucky", "White Chicken ×2"), kept once it is gone; else the type's name. */
    val title: String = "",
    /** The viewed player's Artisan (`professionToggles/artisan`). */
    val artisan: Boolean = false,
    val products: List<AnimalProductRow> = emptyList(),
    /**
     * The entry this page shows is gone (removed here or elsewhere, or another farm is current): the host leaves the
     * page. Not sticky: it reads false again if the current farm holds the entry again (a switch back).
     */
    val isRemoved: Boolean = false,
)

/**
 * An animal or pet type's page (ASV-466): iOS `AnimalDetailViewModel` (`AnimalDetailViewModels.swift:125-251` at
 * `034ccf35`), opened from a roster entry (with "Edit" and "Remove animal") or from search (the type alone). Built
 * through [of], which gives no model for a type the tables do not hold (iOS `init?`).
 *
 * - "Lives in: <building>" ([buildingTitle]) names the animal's minimum building; [buildingRef] is its Buildings row
 *   (`building:<AnimalRow.buildingId>`), which [openBuilding] hands to `showBuilding` when the host gives one (then
 *   [buildingIsLink]), else the row is plain text. A pet has neither.
 * - Facts ([factsText]): "Born grown" / "Grown in N days", then "Marnie sells it for Ng".
 * - Products: each product's four quality lines ([AnimalProductValue]): raw from `ProfitCalculator.rawValue` with no
 *   Tiller (Tiller never raises an animal product), processed from `BestUse.rank`'s best non-raw entry with the viewed
 *   player's Artisan. Rancher, Coopmaster and Shepherd are never applied (6b README decision 8); the page says
 *   [AnimalsText.RANCHER_NOTE].
 * - Artisan ([flipArtisan]) is one raw text write, never a check-off: on each tap a [SkillsProgress] is built for the
 *   player viewed **when the write runs** ([ChecklistPlayer.forWrite]) on the farm current then, and flips through
 *   [SkillsProgress.flipToggle] (ASV-497: under the farm's and player's lock, from the stored value). Never the player
 *   the page drew, never one captured when the model was built (DECISIONS A20).
 * - [remove] removes the entry through [AnimalRosterStore] (an edit). The model does not leave the page: the screen goes
 *   back in the tap's turn through `rememberToggleThenGoBack` (`ui/animals/AnimalPageScreen.kt`, DECISIONS A12);
 *   [onRemoved] is kept for the model's tests only (iOS `onRemoved`).
 *
 * Reads key on [ChecklistPlayer.keys] (the current farm, then that farm's viewed player, each `distinctUntilChanged`;
 * A14, A20, LANES rule 3): the roster (shared) per farm, Artisan (`professionToggles` is per player) per farm and player.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnimalDetailModel private constructor(
    val kind: RosterEntry.Kind,
    /** Null for a pet. */
    val animal: AnimalRow?,
    /** Null for a farm animal. */
    val pet: PetRow?,
    /** The roster entry this page shows; null for a type opened from search. */
    val entryId: String?,
    private val book: AnimalsBook,
    private val catalog: FarmCalcCatalog,
    private val store: FarmStore,
    private val player: ChecklistPlayer,
    scope: CoroutineScope,
    private val openItem: (String) -> Unit,
    private val showBuilding: ((UpgradeRef) -> Unit)?,
) {
    private val roster = AnimalRosterStore(store)
    private val removedHere = MutableStateFlow(false)

    /** The last title resolved: the type's name until the entry is read, then its display name, kept once it is gone. */
    private val lastTitle = AtomicReference(if (entryId == null) typeNameOf(animal, pet) else "")

    /** The host's edit form for [entryId] (iOS `openEditor`). */
    var openEditor: (() -> Unit)? = null

    /** Called after [remove] (iOS `onRemoved`); only the model's tests set it. */
    var onRemoved: (() -> Unit)? = null

    /** "White Chicken", "Cat". */
    val typeName: String get() = typeNameOf(animal, pet)

    val obtainText: String get() = animal?.obtainText ?: pet?.obtainText.orEmpty()

    /** "Lives in: Coop" (the minimum building); null for a pet. */
    val buildingTitle: String? get() = animal?.let { AnimalsText.livesIn(book.buildingName(it.buildingId)) }

    /** The building's Buildings row (`building:bigCoop`); null for a pet. */
    val buildingRef: UpgradeRef? get() = animal?.let { UpgradeRef(UpgradeKind.BUILDING, it.buildingId) }

    /** The building row opens the building only when the host can show one. */
    val buildingIsLink: Boolean get() = animal != null && showBuilding != null

    /** "Grown in 4 days · Marnie sells it for 8000g", "Born grown"; null for a pet. */
    val factsText: String?
        get() {
            val animal = animal ?: return null
            val parts = buildList {
                add(if (animal.daysToMature == 0) AnimalsText.BORN_GROWN else AnimalsText.grownIn(animal.daysToMature))
                animal.purchasePrice?.let { add(AnimalsText.marnieSells(it)) }
            }
            return parts.joinToString(" · ")
        }

    val state: StateFlow<AnimalDetailState> =
        player.keys(store).flatMapLatest { key ->
            if (key == null) {
                removedHere.map { removed ->
                    AnimalDetailState(
                        isLoaded = true,
                        title = lastTitle.get(),
                        products = products(artisan = false),
                        isRemoved = removed || entryId != null,
                    )
                }
            } else {
                combine(artisan(key), title(key.farmId), removedHere) { artisan, (title, gone), removed ->
                    AnimalDetailState(
                        isLoaded = true,
                        farmId = key.farmId,
                        playerId = key.playerId,
                        title = title,
                        artisan = artisan,
                        products = products(artisan),
                        isRemoved = removed || gone,
                    )
                }
            }
        }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, AnimalDetailState())

    /** The product rows with [artisan] (iOS `reload()`'s `products`); empty for a pet. */
    fun products(artisan: Boolean): List<AnimalProductRow> = animal?.products.orEmpty().map { productRow(it, artisan) }

    /** One product's row (iOS `productRow`): raw with no Tiller, the best non-raw use with [artisan]. */
    fun productRow(product: AnimalProduct, artisan: Boolean): AnimalProductRow {
        val item = catalog.items[product.itemId]
        val values = CropQuality.entries.map { quality ->
            val raw = item?.let { ProfitCalculator.rawValue(it, quality, tiller = false, catalog = catalog) }
            val best = BestUse.rank(product.itemId, quality, artisan, tiller = false, catalog = catalog)
                .firstOrNull { !it.isRaw }?.best
            val machine = best?.machine
            AnimalProductValue(
                quality = quality,
                raw = raw,
                processed = best?.value,
                processedName = machine?.steps?.lastOrNull()?.let { book.itemName(it.outputItemId) },
                machineName = machine?.steps?.joinToString(" → ") { book.itemName(it.machineItemId) },
                processedDays = best?.days,
            )
        }
        val subtitle = listOfNotNull(AnimalsText.every(product.everyNDays), AnimalsText.tool(product.tool))
            .joinToString(" · ")
        return AnimalProductRow(product.itemId, book.itemName(product.itemId), subtitle, product.condition, values)
    }

    /** The building row: the host's Buildings page for [buildingRef], when it has one (iOS `openBuilding`). */
    fun openBuilding() {
        val ref = buildingRef ?: return
        showBuilding?.invoke(ref)
    }

    /** A product row: its item's page (iOS `open`). */
    fun open(product: AnimalProductRow) {
        openItem(product.itemId)
    }

    /**
     * The Artisan switch's tap (iOS `setArtisan`, the farm's one setting per player, R13): flips the stored
     * `professionToggles/artisan` text of the player viewed **now** on the farm current now, through a [SkillsProgress]
     * built for them on this tap ([SkillsProgress.flipToggle]). An edit, never a check-off. Returns whether Artisan is
     * now on, or null with no farm.
     */
    suspend fun flipArtisan(): Boolean? {
        val farmId = store.currentFarm().first()?.id ?: return null
        val playerId = player.forWrite(farmId)
        return SkillsProgress(store, farmId, professions = emptyList(), playerId = playerId)
            .flipToggle(ProfessionToggle.ARTISAN)
    }

    fun edit() {
        openEditor?.invoke()
    }

    /**
     * Removes the roster entry from the current farm (an edit), then calls [onRemoved] (iOS `remove`); the page goes back
     * through the screen's `rememberToggleThenGoBack`, not here.
     */
    suspend fun remove() {
        val entryId = entryId ?: return
        val farmId = store.currentFarm().first()?.id ?: return
        roster.remove(farmId, entryId)
        removedHere.value = true
        onRemoved?.invoke()
    }

    /** The viewed player's Artisan on the key's farm, now and after every change. */
    private fun artisan(key: ChecklistPlayer.Key): Flow<Boolean> =
        SkillsProgress(store, key.farmId, professions = emptyList(), playerId = key.playerId).chosenIds()
            .map { ProfessionToggle.ARTISAN.raw in it }
            .distinctUntilChanged()

    /**
     * The page's title on farm [farmId] and whether its entry is gone: the entry's display name while the farm holds it;
     * once it is gone (removed, or another farm is current) the last name resolved stays, as iOS's `reload()` sets only
     * `isRemoved` (`AnimalDetailViewModels.swift:187-199`). Without an entry, the type's name.
     */
    private fun title(farmId: Long): Flow<Pair<String, Boolean>> {
        val entryId = entryId ?: return flowOf(typeName to false)
        return roster.entries(farmId)
            .map { entries ->
                val name = entries.firstOrNull { it.id == entryId }?.let { book.resolve(it)?.displayName }
                if (name != null) lastTitle.set(name)
                lastTitle.get() to (name == null)
            }
            .distinctUntilChanged()
    }

    companion object {
        private fun typeNameOf(animal: AnimalRow?, pet: PetRow?): String = animal?.name ?: pet?.kind.orEmpty()

        /**
         * The page of [kind] [typeId] (from search, [entryId] null) or of roster entry [entryId]; null for a type the
         * tables do not hold (iOS `init?`). [showBuilding] is the host's Buildings page, null when it has none.
         */
        fun of(
            kind: RosterEntry.Kind,
            typeId: String,
            entryId: String?,
            book: AnimalsBook,
            catalog: FarmCalcCatalog,
            store: FarmStore,
            player: ChecklistPlayer,
            scope: CoroutineScope,
            openItem: (String) -> Unit = {},
            showBuilding: ((UpgradeRef) -> Unit)? = null,
        ): AnimalDetailModel? {
            val animal = if (kind == RosterEntry.Kind.ANIMAL) book.animal(typeId) ?: return null else null
            val pet = if (kind == RosterEntry.Kind.PET) book.pet(typeId) ?: return null else null
            return AnimalDetailModel(
                kind, animal, pet, entryId, book, catalog, store, player, scope, openItem, showBuilding,
            )
        }

        /**
         * The page of roster entry [entryId] as the current farm stores it now (its kind and type), as [of]; null when
         * the farm has no such entry or its type is gone.
         */
        suspend fun ofEntry(
            entryId: String,
            book: AnimalsBook,
            catalog: FarmCalcCatalog,
            store: FarmStore,
            player: ChecklistPlayer,
            scope: CoroutineScope,
            openItem: (String) -> Unit = {},
            showBuilding: ((UpgradeRef) -> Unit)? = null,
        ): AnimalDetailModel? {
            val farmId = store.currentFarm().first()?.id ?: return null
            val entry = AnimalRosterStore(store).entry(farmId, entryId) ?: return null
            return of(entry.kind, entry.typeId, entryId, book, catalog, store, player, scope, openItem, showBuilding)
        }
    }
}
