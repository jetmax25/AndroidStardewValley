package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The add or edit form (ASV-466): iOS `AnimalEditorModel` (`AnimalDetailViewModels.swift:16-78` at `034ccf35`): the
 * type (when adding), an optional name, and how many when unnamed. Saving writes the roster through ASV-465's
 * [AnimalRosterStore] (an edit, under its farm lock). The model does not leave the form: the screen goes back in the
 * tap's turn through `rememberToggleThenGoBack` (`ui/animals/AnimalEditorScreen.kt`, DECISIONS A12); [onDone] is kept
 * for the model's tests only (iOS `onDone`).
 *
 * iOS decision (SVG-230): an entry's type is fixed once added (remove it and add another); a named entry is one animal
 * ([RosterEntry]'s rule: a blank name keeps the count, a name makes it 1).
 *
 * Built with [load], which reads the entry being edited on the current farm once, as iOS's `init`. [save] writes on
 * the farm current **when it runs**: the entry is updated when that farm still holds it, else a new entry is added
 * (iOS `save`).
 */
class AnimalEditorModel private constructor(
    private val store: FarmStore,
    /** Farm animals in the wiki's order, then pets. */
    val choices: List<TypeChoice>,
    /** The entry being edited; null when adding. */
    val entryId: String?,
    selection: TypeChoice,
    name: String,
    count: Int,
) {
    /** A type the form offers (iOS `TypeChoice`). */
    data class TypeChoice(val kind: RosterEntry.Kind, val id: String, val name: String)

    private val roster = AnimalRosterStore(store)

    /** The type; fixed when editing (the screen shows it, the save keeps the stored one). */
    val selection = MutableStateFlow(selection)

    /** The name field's text, as typed (the entry trims it). */
    val name = MutableStateFlow(name)

    private val countState = MutableStateFlow(count)

    /**
     * How many; asked only while the name is blank ([asksCount]). It opens with the stored count as it is (iOS `init`
     * does not clamp it); only [setCount] changes it, always into [COUNT_RANGE].
     */
    val count: StateFlow<Int> = countState.asStateFlow()

    /**
     * Claimed by the first [save] before it reads or writes anything: the form is done, so a second tap (or a second
     * concurrent call) writes nothing. Released only when that save writes nothing (no farm current) or fails or is
     * cancelled before it finishes, so a retry can save; never after a save that finished.
     */
    private val saving = AtomicBoolean(false)

    /** Called after the save (iOS `onDone`); only the model's tests set it. */
    var onDone: (() -> Unit)? = null

    val isEditing: Boolean get() = entryId != null

    /** "Add animal" or "Edit animal". */
    val title: String get() = if (isEditing) AnimalsText.EDIT_ANIMAL else AnimalsText.ADD_ANIMAL

    /** "Add" or "Save". */
    val saveTitle: String get() = if (isEditing) AnimalsText.SAVE_EDIT else AnimalsText.SAVE_ADD

    /** "How many" is asked only for an unnamed group. */
    val asksCount: Boolean get() = name.value.isBlank()

    val canSave: Boolean get() = selection.value.id.isNotEmpty()

    /** The stepper's value, kept in [COUNT_RANGE] (iOS `Stepper(in: 1...99)`). */
    fun setCount(value: Int) {
        countState.value = value.coerceIn(COUNT_RANGE)
    }

    /**
     * Writes the form (iOS `save`): an edit of the stored entry (its name and count; its type and place stay) when
     * editing an entry the current farm still holds, else a new entry of [selection]. Nothing without a type or a farm.
     * Then [onDone]. Once a save has started, every later or concurrent call writes nothing and does not call [onDone]
     * (iOS's form pops on the first save; a double tap on Android must not add two entries); a save that fails or is
     * cancelled before it finishes releases the form, so a retry saves.
     */
    suspend fun save() {
        if (!canSave) return
        if (!saving.compareAndSet(false, true)) return
        try {
            val farmId = store.currentFarm().first()?.id
            if (farmId == null) {
                saving.set(false)
                return
            }
            val existing = entryId?.let { roster.entry(farmId, it) }
            val updated = existing != null && roster.update(farmId, existing.renamed(name.value, count.value))
            if (!updated) {
                val choice = selection.value
                roster.add(farmId, RosterEntry(RosterEntry.newId(), choice.kind, choice.id, name.value, count.value))
            }
        } catch (failure: Throwable) {
            // A failed or cancelled save leaves the form open: release the claim so a retry can save, then rethrow.
            saving.set(false)
            throw failure
        }
        onDone?.invoke()
    }

    companion object {
        /** The stepper's range (iOS `AnimalsViews.swift`, `in: 1...99`). */
        val COUNT_RANGE: IntRange = 1..99

        /** Farm animals in the wiki's order, then pets in Marnie's (iOS `init`). */
        fun choices(book: AnimalsBook): List<TypeChoice> =
            book.animals.sortedBy { it.inGameOrder }.map { TypeChoice(RosterEntry.Kind.ANIMAL, it.id, it.name) } +
                book.pets.sortedBy { it.inGameOrder }.map { TypeChoice(RosterEntry.Kind.PET, it.id, it.kind) }

        /**
         * The form for a new entry ([entryId] null) or for entry [entryId] as the current farm stores it now: its type
         * (the choice, else one named by its raw id), name and count. An entry that is gone opens as a new one.
         */
        suspend fun load(store: FarmStore, book: AnimalsBook, entryId: String?): AnimalEditorModel {
            val choices = choices(book)
            val existing = entryId?.let { id ->
                store.currentFarm().first()?.id?.let { farmId -> AnimalRosterStore(store).entry(farmId, id) }
            }
            return if (existing != null) {
                val selection = choices.firstOrNull { it.kind == existing.kind && it.id == existing.typeId }
                    ?: TypeChoice(existing.kind, existing.typeId, existing.typeId)
                AnimalEditorModel(store, choices, entryId, selection, existing.name.orEmpty(), existing.count)
            } else {
                val selection = choices.firstOrNull() ?: TypeChoice(RosterEntry.Kind.ANIMAL, "", "")
                AnimalEditorModel(store, choices, entryId, selection, "", 1)
            }
        }
    }
}
