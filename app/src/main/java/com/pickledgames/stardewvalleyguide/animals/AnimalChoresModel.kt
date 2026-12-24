package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.withLock

/** Today's chores' words (iOS `AnimalChoresViewModel.swift:48-98` at `034ccf35`). English until S9 (D9). */
object AnimalChoresText {
    val PLACEHOLDER: String get() = tr("Search chores")
    val ROSTER_TITLE: String get() = tr("My animals")
    val MARK_ALL_PETTED: String get() = tr("Mark all petted")
    val KEPT_INSIDE: String get() = tr("Animals kept inside")
    val NONE_YET: String get() = tr("No animals yet. Add them under My animals.")

    /** "All chores done today", "1 chore left today", "3 chores left today" (the catalog's plural variation). */
    fun left(count: Int): String = when (count) {
        0 -> tr("All chores done today")
        else -> trn(count, "1 chore left today", "%lld chores left today")
    }

    /** "1 animal", "3 animals" under "My animals" (iOS `AnimalsText.animalCount`). */
    fun animalCount(count: Int): String = trn(count, "%lld animal", "%lld animals")

    fun pet(name: String) = tr("Pet %@", name)
    fun feed(name: String) = tr("Feed %@", name)
    fun collect(item: String, name: String) = tr("Collect %@ from %@", item, name)
}

/** One of today's chores, as drawn (iOS `AnimalChoreRow`). */
data class AnimalChoreRow(
    /** The chore's id in [AnimalsDomains.ANIMAL_CHORES]. */
    val id: String,
    val entryId: String,
    val kind: Kind,
    /** "Pet Clucky", "Feed White Chicken ×2", "Collect Egg from Clucky". */
    val title: String,
    /** The entry's type when the title names the entry ("White Chicken"), else null. */
    val subtitle: String?,
    val isChecked: Boolean,
) {
    enum class Kind { PET, FEED, COLLECT }
}

/** A section of chores: one building, or Pets (iOS `AnimalChoreSection`). */
data class AnimalChoreSection(val id: String, val title: String, val rows: List<AnimalChoreRow>)

/** One snapshot of today's chores (iOS `AnimalChoresViewModel` after `reload()`). */
data class AnimalChoresState(
    /** False until the current farm has been read once: the list draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    val farmId: Long? = null,
    val sections: List<AnimalChoreSection> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** The farm has no (drawable) animal or pet: the message row [AnimalChoresText.NONE_YET], not an empty state. */
    val hasNone: Boolean = false,
    /** Every unchecked chore of today, whatever the search or hide-completed. */
    val choresLeft: Int = 0,
    val leftText: String = AnimalChoresText.left(0),
    /** "3 animals" under "My animals". */
    val rosterSubtitle: String = AnimalChoresText.animalCount(0),
    val keptInside: Boolean = false,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    val rows: List<AnimalChoreRow> get() = sections.flatMap { it.rows }
    val shownTitles: List<String> get() = rows.map { it.title }
}

/**
 * Today's chores, the Animals root (ASV-465): iOS `AnimalChoresViewModel` (`AnimalChoresViewModel.swift:30-248` at
 * `034ccf35`) over [AnimalRosterStore] and [AnimalsBook].
 *
 * - For each roster entry: *Pet*; *Feed* when grazing is impossible (the farm's season is Winter, or "Animals kept
 *   inside" is on); *Collect* its usual product (`products[0]`) on the days it is due: never collected, `today − last
 *   ≥ everyNDays`, or the date moved before the last collection. No Collect for an `UNSOURCED` id, nor for an
 *   outdoor-only product ([OUTDOOR_ONLY_PRODUCTS]) while Feed shows. A chore ticked today stays drawn, ticked.
 * - `Patterns/List`: saved list [LIST_ID], search over the title and the type's name; in-game or A–Z
 *   ([AnimalsBook.resolved]); sections per building, Pets last. The count ignores search and hide-completed.
 * - [toggle] and [markAllPetted] are check-offs; [setKeptInside] is an edit (text). The two check-offs run under the
 *   farm's animals lock ([AnimalRosterStore.lockFor]) and decide from the rows read fresh inside it, never from the
 *   row a screen drew; `today` is the farm's own [FarmDate.absoluteDay] read there too. The farm is the current one
 *   **when the write runs**.
 *
 * One source per farm id (A14, LANES rule 3): the domains are read per `currentFarm().map { it?.id }`, the date and
 * season from the same farm's rows filtered on that id. The domains are shared, so the model takes no player.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnimalChoresModel(
    private val store: FarmStore,
    private val book: AnimalsBook,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    val search = MutableStateFlow("")

    /** Sort and show-completed, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(LIST_ID, displayOptions)

    /** The host's way to My animals (iOS `openRoster`). */
    var openRoster: (() -> Unit)? = null

    private val farm: SharedFlow<StoredFarm?> = store.currentFarm().shareIn(scope, SharingStarted.Eagerly, replay = 1)

    val state: StateFlow<AnimalChoresState> =
        combine(snapshots(), menu.options, search) { snapshot, options, text ->
            if (snapshot == null) AnimalChoresState(isLoaded = true, hasNone = true, options = options, search = text)
            else state(snapshot, options, text)
        }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, AnimalChoresState())

    /**
     * A chore's box (iOS `toggle`): a check-off, ticking or unticking as the flag stored **now** says. Collect also
     * records today as the last-collected day on a tick, and on an untick clears it only when it holds today. Nothing
     * is written when [choreId] is not one of today's chores. Returns the new flag, or null when nothing was written.
     */
    suspend fun toggle(choreId: String): Boolean? {
        val farmId = store.currentFarm().first()?.id ?: return null
        return AnimalRosterStore.lockFor(farmId).withLock {
            val fresh = fresh(farmId) ?: return@withLock null
            val row = fresh.allRows().firstOrNull { it.id == choreId } ?: return@withLock null
            val done = fresh.chores[choreId]?.completed != true
            if (row.kind == AnimalChoreRow.Kind.COLLECT) {
                val itemId = choreId.removePrefix(AnimalChore.Collect("").id(row.entryId))
                val key = AnimalsKeys.lastCollected(row.entryId, itemId)
                val today = fresh.today.toString()
                if (done) {
                    store.setText(farmId, AnimalsDomains.ANIMALS, key, today)
                } else if (fresh.texts[key]?.textValue == today) {
                    store.setText(farmId, AnimalsDomains.ANIMALS, key, null)
                }
            }
            // A check-off.
            store.setCompleted(farmId, AnimalsDomains.ANIMAL_CHORES, choreId, done)
            done
        }
    }

    /** "Mark all petted" (iOS `markAllPetted`): ticks every unchecked Pet chore of today, read fresh. Returns how many. */
    suspend fun markAllPetted(): Int {
        val farmId = store.currentFarm().first()?.id ?: return 0
        return AnimalRosterStore.lockFor(farmId).withLock {
            val fresh = fresh(farmId) ?: return@withLock 0
            val unpetted = fresh.allRows().filter { it.kind == AnimalChoreRow.Kind.PET && !it.isChecked }
            // Check-offs, one per chore (iOS `markAllPetted` writes each through the wrapped tracker).
            unpetted.forEach { store.setCompleted(farmId, AnimalsDomains.ANIMAL_CHORES, it.id, true) }
            unpetted.size
        }
    }

    /** "Animals kept inside" (iOS `setKeptInside`): an edit (text `on`, or cleared), never a check-off. */
    suspend fun setKeptInside(on: Boolean) {
        val farmId = store.currentFarm().first()?.id ?: return
        store.setText(farmId, AnimalsDomains.ANIMALS, AnimalsKeys.KEPT_INSIDE, if (on) AnimalsKeys.ON else null)
    }

    /** "My animals" (iOS `openMyAnimals`). */
    fun openMyAnimals() {
        openRoster?.invoke()
    }

    /** The empty state's way out: show the done chores, or clear the search. Never a completion write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
            ListEmptyState.NoMatches -> search.value = ""
        }
    }

    /** The three domains and the farm's context, all read now (a new query each, never a screen's emission). */
    private suspend fun fresh(farmId: Long): Snapshot? {
        val context = store.farms().first().firstOrNull { it.id == farmId }?.context ?: return null
        val roster = store.progress(farmId, AnimalsDomains.ANIMAL_ROSTER).first()
        val texts = store.progress(farmId, AnimalsDomains.ANIMALS).first()
        // Last, so the flag a toggle decides from is the latest read before its writes.
        val chores = store.progress(farmId, AnimalsDomains.ANIMAL_CHORES).first()
        return Snapshot(farmId, context, roster, chores, texts)
    }

    /** One farm's rows and context. */
    private inner class Snapshot(
        val farmId: Long,
        context: FarmContext,
        roster: Map<String, TrackerSlots>,
        val chores: Map<String, TrackerSlots>,
        val texts: Map<String, TrackerSlots>,
    ) {
        val entries: List<RosterEntry> = AnimalRosterStore.entries(roster)
        val today: Int = FarmDate.of(context).absoluteDay
        val keptInside: Boolean = texts[AnimalsKeys.KEPT_INSIDE]?.textValue == AnimalsKeys.ON
        val needsFeeding: Boolean = context.clamped().season == Season.WINTER || keptInside

        fun chores(item: AnimalsBook.Resolved): List<AnimalChoreRow> =
            AnimalChoresModel.chores(item, today, needsFeeding, book, isChecked = { chores[it]?.completed == true }) { entryId, itemId ->
                texts[AnimalsKeys.lastCollected(entryId, itemId)]?.textValue?.toIntOrNull()
            }

        /** Today's chores, ignoring the search and hide-completed (iOS `allRowsUnfiltered`). */
        fun allRows(): List<AnimalChoreRow> = book.resolved(entries, alphabetical = false).flatMap(::chores)
    }

    private fun snapshots(): Flow<Snapshot?> = farm.map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) return@flatMapLatest flowOf(null)
        val context = farm.filter { it?.id == id }.map { it!!.context }.distinctUntilChanged()
        val domains = listOf(AnimalsDomains.ANIMAL_ROSTER, AnimalsDomains.ANIMAL_CHORES, AnimalsDomains.ANIMALS)
        combine(store.progressByDomain(id, domains), context) { rows, ctx ->
            Snapshot(
                id, ctx, rows.getValue(AnimalsDomains.ANIMAL_ROSTER), rows.getValue(AnimalsDomains.ANIMAL_CHORES),
                rows.getValue(AnimalsDomains.ANIMALS),
            )
        }
    }

    /** The list as [snapshot], [options] and [searchText] leave it (iOS `reload()`). */
    private fun state(snapshot: Snapshot, options: ListDisplayOptions, searchText: String): AnimalChoresState {
        val query = StardewListSearch(searchText)
        val resolved = book.resolved(snapshot.entries, alphabetical = options.sort == ListSort.ALPHABETICAL)
        val all = resolved.map { it to snapshot.chores(it) }
        val left = all.sumOf { (_, rows) -> rows.count { !it.isChecked } }

        fun shown(showCompleted: Boolean): List<AnimalChoreSection> {
            val result = ArrayList<AnimalChoreSection>()
            for ((item, rows) in all) {
                val kept = rows.filter { row ->
                    (showCompleted || !row.isChecked) &&
                        (!query.isActive || query.matches(row.title) || query.matches(item.typeName))
                }
                if (kept.isEmpty()) continue
                val last = result.lastOrNull()
                if (last != null && last.id == item.sectionId) result[result.size - 1] = last.copy(rows = last.rows + kept)
                else result += AnimalChoreSection(item.sectionId, item.sectionTitle, kept)
            }
            return result
        }

        val sections = shown(options.showCompleted)
        val hasNone = resolved.isEmpty()
        val empty = if (sections.isEmpty() && !hasNone) {
            ListEmptyState.resolve(
                hidingCompleted = !options.showCompleted,
                matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                filtersActive = query.isActive,
            )
        } else {
            null
        }
        return AnimalChoresState(
            isLoaded = true, farmId = snapshot.farmId, sections = sections, emptyState = empty, hasNone = hasNone,
            choresLeft = left, leftText = AnimalChoresText.left(left),
            rosterSubtitle = AnimalChoresText.animalCount(resolved.sumOf { it.entry.count }),
            keptInside = snapshot.keptInside, options = options, search = searchText,
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R12). */
        const val LIST_ID = "animals.chores"

        /**
         * Products made only while the animal is outdoors, so no Collect while it cannot graze: Truffle (iOS
         * `outdoorOnlyProducts`). Rain is not modelled, as iOS.
         */
        val OUTDOOR_ONLY_PRODUCTS: Set<String> = setOf("(O)430")

        /**
         * [item]'s chores on [today] (an absolute day), in order Pet, Feed, Collect (iOS `chores(for:today:)`).
         * [isChecked] reads a chore's flag, [lastCollected] a product's last-collected day.
         */
        fun chores(
            item: AnimalsBook.Resolved,
            today: Int,
            needsFeeding: Boolean,
            book: AnimalsBook,
            isChecked: (String) -> Boolean,
            lastCollected: (entryId: String, itemId: String) -> Int?,
        ): List<AnimalChoreRow> {
            val entryId = item.entry.id
            val subtitle = if (item.entry.name != null) item.typeName else null
            fun row(chore: AnimalChore, kind: AnimalChoreRow.Kind, title: String): AnimalChoreRow {
                val id = chore.id(entryId)
                return AnimalChoreRow(id, entryId, kind, title, subtitle, isChecked(id))
            }
            val rows = mutableListOf(row(AnimalChore.Pet, AnimalChoreRow.Kind.PET, AnimalChoresText.pet(item.displayName)))
            val animal = item.animal ?: return rows
            if (needsFeeding) rows += row(AnimalChore.Feed, AnimalChoreRow.Kind.FEED, AnimalChoresText.feed(item.displayName))
            val product = animal.products.firstOrNull()
            if (product != null && AnimalsKeys.isPersistable(product.itemId) &&
                !(needsFeeding && product.itemId in OUTDOOR_ONLY_PRODUCTS)
            ) {
                val collect = row(
                    AnimalChore.Collect(product.itemId), AnimalChoreRow.Kind.COLLECT,
                    AnimalChoresText.collect(book.itemName(product.itemId), item.displayName),
                )
                if (collect.isChecked || isDue(lastCollected(entryId, product.itemId), product.everyNDays, today)) {
                    rows += collect
                }
            }
            return rows
        }

        /** Gate G3: never collected is due; else due when `today − last ≥ everyNDays`, or `today` is before `last`. */
        fun isDue(last: Int?, everyNDays: Int, today: Int): Boolean {
            if (last == null) return true
            val since = today - last
            return since >= everyNDays || since < 0
        }
    }
}
