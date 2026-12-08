package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-460: the Animals, Pets and AnimalBuildings tables, typed through `GuideData.typedTable`. Field names are the
// JSON's (`itemId`, `buildingId`, not iOS's `itemID`, `buildingID`); the types are iOS `GDAnimal`, `GDPet`,
// `GDAnimalBuilding` (`Packages/GuideData/Sources/GuideData/GDAnimals.swift` at `034ccf35`), the drop rules their
// `AnimalRow`, `PetRow`, `AnimalBuildingRow` `dto` (`PipelineRows.swift`) and the orders
// `PipelineGuideDataLoader.cachedAnimals`, `cachedPets`, `cachedAnimalBuildings`.

/** The building family an animal lives in (iOS `GDAnimal.Housing`), in iOS `allCases` order. */
enum class AnimalHousing(val raw: String) {
    COOP("coop"), BARN("barn");

    companion object {
        fun fromRaw(raw: String): AnimalHousing? = entries.firstOrNull { it.raw == raw }
    }
}

/** What a product is collected with (iOS `GDAnimal.Tool`). */
enum class AnimalTool(val raw: String) {
    /** Milk Pail. */
    PAIL("pail"),

    /** Shears. */
    SHEARS("shears"),

    /** Picked up off the floor or the ground. */
    NONE("none");

    companion object {
        fun fromRaw(raw: String): AnimalTool? = entries.firstOrNull { it.raw == raw }
    }
}

/** Something the animal produces (iOS `GDAnimal.Product`). */
data class AnimalProduct(
    val itemId: String,
    /** Days between producing days for an adult that eats. */
    val everyNDays: Int,
    /** When it comes, in the app's words. */
    val condition: String,
    val tool: AnimalTool,
)

/** A farm-animal type, one `Data/FarmAnimals` key (iOS `GDAnimal`). */
data class AnimalRow(
    /** The game's key slugged (`white-chicken`); stable, persisted by the roster. */
    val id: String,
    /** The type's name, e.g. "White Chicken". */
    val name: String,
    val housing: AnimalHousing,
    /** The minimum building, an [AnimalBuildingRow.id]. */
    val buildingId: String,
    /** Marnie's price; null for an animal she does not sell (Void and Golden Chicken, Dinosaur, Ostrich). */
    val purchasePrice: Int?,
    val obtainText: String,
    /** The usual product first, then the one a happy, friendly animal sometimes gives instead. */
    val products: List<AnimalProduct>,
    /** 0 for an animal born grown (Dinosaur). */
    val daysToMature: Int,
    /** Ids of the colour types of one species (the three chickens, the two cows), itself included; else empty. */
    val variants: List<String>,
    /** The wiki Animals page's table order, from 1. */
    val inGameOrder: Int,
)

/** One adoptable look, as Marnie's Ranch lists it (iOS `GDPet.Breed`). */
data class PetBreed(
    /** The wiki's picture name, e.g. "Cat 1", "Iridium Turtle". */
    val name: String,
    /** Marnie's license price. */
    val adoptionPrice: Int,
)

/** A pet type: Cat, Dog, Turtle (iOS `GDPet`). */
data class PetRow(
    /** The game's pet id slugged (`cat`); stable, persisted by the roster. */
    val id: String,
    /** The game's pet id, e.g. "Cat". */
    val kind: String,
    val breeds: List<PetBreed>,
    val obtainText: String,
    /** Marnie's adoption table order, from 1. */
    val inGameOrder: Int,
)

/** A building animals live in, only what animals need (iOS `GDAnimalBuilding`). */
data class AnimalBuildingRow(
    /** e.g. `coop`, `bigCoop`, `deluxeBarn`. */
    val id: String,
    val name: String,
    val housing: AnimalHousing,
    val capacity: Int,
    /** The building this one is upgraded from; null for Coop and Barn. */
    val upgradesFromId: String?,
)

/**
 * The animal tables in iOS `PipelineGuideDataLoader` order. Built with a plain constructor, as
 * `farmcalc.MachineRecipesTable` and `SkillsTables`; the instance keeps each sorted list after its first read (iOS
 * `lazy var cachedAnimals`, `cachedPets`, `cachedAnimalBuildings`).
 *
 * Vanilla-only: content packs merge only Villagers, GiftTastes and Items (iOS `ContentPacks`), so the kept lists cannot
 * go stale when the farm's packs change. Product item names still come from `itemGraph()`, never from here.
 */
class AnimalTables(private val guideData: GuideData) {

    @Volatile
    private var animals: List<AnimalRow>? = null

    @Volatile
    private var pets: List<PetRow>? = null

    @Volatile
    private var animalBuildings: List<AnimalBuildingRow>? = null

    /*
     * Each list is built once and kept. A file that cannot be read or decoded throws (the Android [GuideData]
     * convention), where iOS reads no rows; a failure is not kept, so the next call retries. Two first readers at
     * once may both build; the lists are equal and the last write is kept.
     */

    /** iOS `animals()`: a row with an unknown housing, or a product with an unknown tool, drops; by `inGameOrder`. */
    suspend fun animals(): List<AnimalRow> =
        animals ?: guideData.typedTable(ANIMALS, AnimalJson::class.java).rows
            .mapNotNull(AnimalJson::toRow)
            .sortedBy { it.inGameOrder }
            .also { animals = it }

    /** iOS `pets()`: every row, in Marnie's adoption order (`inGameOrder`). */
    suspend fun pets(): List<PetRow> =
        pets ?: guideData.typedTable(PETS, PetRow::class.java).rows
            .sortedBy { it.inGameOrder }
            .also { pets = it }

    /**
     * iOS `animalBuildings()`: a row with an unknown housing is dropped; the coop family, then the barn family, each
     * by capacity (Coop, Big Coop, Deluxe Coop, Barn, Big Barn, Deluxe Barn), not the file's order.
     */
    suspend fun animalBuildings(): List<AnimalBuildingRow> =
        animalBuildings ?: guideData.typedTable(ANIMAL_BUILDINGS, AnimalBuildingJson::class.java).rows
            .mapNotNull(AnimalBuildingJson::toRow)
            .sortedWith(compareBy<AnimalBuildingRow>({ it.housing.ordinal }, { it.capacity }))
            .also { animalBuildings = it }

    /** `Animals.json` as parsed (iOS `AnimalRow`): the enums stay strings so an unknown one drops the row. */
    internal data class AnimalJson(
        val id: String,
        val name: String,
        val housing: String,
        val buildingId: String,
        val purchasePrice: Int?,
        val obtainText: String,
        val products: List<ProductJson>,
        val daysToMature: Int,
        val variants: List<String>,
        val inGameOrder: Int,
    ) {
        data class ProductJson(val itemId: String, val everyNDays: Int, val condition: String, val tool: String)

        /** iOS `AnimalRow.dto`; null drops the row. */
        fun toRow(): AnimalRow? {
            val housing = AnimalHousing.fromRaw(housing) ?: return null
            val mapped = products.map { product ->
                val tool = AnimalTool.fromRaw(product.tool) ?: return null
                AnimalProduct(product.itemId, product.everyNDays, product.condition, tool)
            }
            return AnimalRow(
                id = id,
                name = name,
                housing = housing,
                buildingId = buildingId,
                purchasePrice = purchasePrice,
                obtainText = obtainText,
                products = mapped,
                daysToMature = daysToMature,
                variants = variants,
                inGameOrder = inGameOrder,
            )
        }
    }

    /** `AnimalBuildings.json` as parsed (iOS `AnimalBuildingRow`). */
    internal data class AnimalBuildingJson(
        val id: String,
        val name: String,
        val housing: String,
        val capacity: Int,
        val upgradesFromId: String?,
    ) {
        /** iOS `AnimalBuildingRow.dto`; null drops the row. */
        fun toRow(): AnimalBuildingRow? =
            AnimalHousing.fromRaw(housing)?.let { AnimalBuildingRow(id, name, it, capacity, upgradesFromId) }
    }

    companion object {
        const val ANIMALS = "Animals"
        const val PETS = "Pets"
        const val ANIMAL_BUILDINGS = "AnimalBuildings"
    }
}
