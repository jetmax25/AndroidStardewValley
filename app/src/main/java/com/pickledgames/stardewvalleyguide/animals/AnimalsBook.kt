package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import java.text.Collator
import java.util.Locale

/**
 * The roster as the Animals screens read it: iOS `AnimalsBook` (`AnimalsText.swift:68-129` at `034ccf35`) with the
 * lookups of `AnimalsFeatureDependencies` (`AnimalsFeature.swift:73-91`). Each entry is resolved against ASV-460's
 * tables with its type, display name and section; the chores and the roster group and sort alike through it.
 *
 * An entry whose type the content no longer has is not drawn; its record stays in the store.
 */
class AnimalsBook(
    /** [AnimalTables.animals], in-game order. */
    val animals: List<AnimalRow>,
    /** [AnimalTables.pets]. */
    val pets: List<PetRow>,
    /** [AnimalTables.animalBuildings]: the section order. */
    val buildings: List<AnimalBuildingRow>,
    private val itemNames: (String) -> String? = { null },
) {
    /** One entry as drawn. */
    data class Resolved(
        val entry: RosterEntry,
        /** Null for a pet. */
        val animal: AnimalRow?,
        val pet: PetRow?,
        /** The type's name: "White Chicken", "Cat". */
        val typeName: String,
        /** "Clucky", "White Chicken ×2", "White Chicken". */
        val displayName: String,
        /** The section: the animal's minimum building, or [PETS_SECTION_ID]. */
        val sectionId: String,
        val sectionTitle: String,
        /** Where the section and the entry sit in-game. */
        val sectionOrder: Int,
        val typeOrder: Int,
        val addedOrder: Int,
    )

    fun animal(id: String): AnimalRow? = animals.firstOrNull { it.id == id }
    fun pet(id: String): PetRow? = pets.firstOrNull { it.id == id }
    fun building(id: String): AnimalBuildingRow? = buildings.firstOrNull { it.id == id }

    /** The building's name, else its raw id: no invented name. */
    fun buildingName(id: String): String = building(id)?.name ?: id

    /** The item's name in the item graph, else its raw id. */
    fun itemName(id: String): String = itemNames(id) ?: id

    /** The entry's type name ("White Chicken", "Cat"); null when the content no longer has it. */
    fun typeName(entry: RosterEntry): String? = when (entry.kind) {
        RosterEntry.Kind.ANIMAL -> animal(entry.typeId)?.name
        RosterEntry.Kind.PET -> pet(entry.typeId)?.kind
    }

    /**
     * Every entry whose type the content still has, in-game (building, type, then the order added) or A–Z (by display
     * name, case ignored in the device language, then the order added) within each section; sections in building
     * order, Pets last (iOS `resolved(entries:alphabetical:)`).
     */
    fun resolved(entries: List<RosterEntry>, alphabetical: Boolean): List<Resolved> {
        val items = entries.mapIndexedNotNull { index, entry -> resolve(entry, index) }
        val collator = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.SECONDARY }
        val order = if (alphabetical) {
            compareBy<Resolved> { it.sectionOrder }
                .then { a, b -> collator.compare(a.displayName, b.displayName) }
                .thenBy { it.addedOrder }
        } else {
            compareBy<Resolved>({ it.sectionOrder }, { it.typeOrder }, { it.addedOrder })
        }
        return items.sortedWith(order)
    }

    /** [entry] with its type, names and section; null when its type is gone (iOS `resolve(_:addedOrder:)`). */
    fun resolve(entry: RosterEntry, addedOrder: Int = 0): Resolved? {
        fun display(type: String) = entry.name ?: if (entry.count > 1) "$type ×${entry.count}" else type
        return when (entry.kind) {
            RosterEntry.Kind.ANIMAL -> {
                val animal = animal(entry.typeId) ?: return null
                val index = buildings.indexOfFirst { it.id == animal.buildingId }.takeIf { it >= 0 } ?: buildings.size
                Resolved(
                    entry, animal, null, typeName = animal.name, displayName = display(animal.name),
                    sectionId = animal.buildingId, sectionTitle = buildingName(animal.buildingId),
                    sectionOrder = index, typeOrder = animal.inGameOrder, addedOrder = addedOrder,
                )
            }
            RosterEntry.Kind.PET -> {
                val pet = pet(entry.typeId) ?: return null
                Resolved(
                    entry, null, pet, typeName = pet.kind, displayName = display(pet.kind),
                    sectionId = PETS_SECTION_ID, sectionTitle = PETS_SECTION_TITLE,
                    sectionOrder = buildings.size + 1, typeOrder = pet.inGameOrder, addedOrder = addedOrder,
                )
            }
        }
    }

    companion object {
        const val PETS_SECTION_ID = "pets"
        val PETS_SECTION_TITLE: String get() = tr("Pets")

        /** The bundled tables and the item graph's names (iOS AppShell hands the same to the feature). */
        suspend fun load(guideData: GuideData): AnimalsBook {
            val tables = AnimalTables(guideData)
            val graph = guideData.itemGraph()
            return AnimalsBook(tables.animals(), tables.pets(), tables.animalBuildings()) { graph.item(it)?.name }
        }
    }
}
