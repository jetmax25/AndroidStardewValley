package com.pickledgames.stardewvalleyguide.saveimport

import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.checklists.fishing.Fish
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.search.providers.craftingRecipeRows
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesDomains
import com.pickledgames.stardewvalleyguide.secretnotes.secretNoteRows
import com.pickledgames.stardewvalleyguide.skills.SkillsDomains
import com.pickledgames.stardewvalleyguide.skills.SkillsTables
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.MarriageKind
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import java.util.Collections
import java.util.WeakHashMap

// The app side of the save-import diff (ASV-477): the mapping table (save id → the tracker's persisted key) and the
// empty farm, built from the bundled tables. iOS `SaveImportMapping+Pipeline.swift` at `034ccf35` (`SaveImportKeys`
// 24-55, `mapping(loader:)` 63-112, `masteryIndex` 114, `emptyFarm` 118-157, the conversions 232-314). Reading the
// farm (iOS `currentState` / `playerState`, 161-230) is ASV-493's; every write is ASV-478's and ASV-485's.
//
// Keys are **Android's** persisted ids (sprint-6b README decision 5), not iOS's diff strings: each is exactly the entity
// id the category's screen stores, so the applier writes the rows the screens read. One line per category:
// - fish: the `Fish.json` id, `(O)128` ([Fish.of] `id`; `FishingModel.toggle` stores it in [TrackerDomains.FISH]);
// - cooking: the `Recipes.json` `legacyKey` as a decimal string ([Dish.entityId]; `CookingModel.toggle`,
//   [TrackerDomains.COOKED_DISHES]);
// - museum: the `Museum.json` row id, `artifact:amphibian-fossil`, minerals and artifacts only ([MuseumModel.toggle],
//   [TrackerDomains.MUSEUM]);
// - Community Center: [CommunityCenterSlots.recordKeys] of a standard bundle (`<bundleId>.<itemId ?: name>`, `#n` for a
//   repeat; `CommunityCenterSlots.toggle`, [TrackerDomains.CC_STANDARD]);
// - crafting: [CraftingImportKey.learned] / [CraftingImportKey.crafted] of the `CraftingRecipes.json` id (the recipe id
//   is the entity id of [CraftingProgress.CRAFTING_LEARNED] / [CraftingProgress.CRAFTING]);
// - shipped: the `ShippingCollection.json` id (`ShippedProgress.toggle`, [PerfectionTrackers.SHIPPED]);
// - secret notes: the `SecretNotes.json` id, `note-<n>` (`SecretNotesProgress.toggleFound`,
//   [SecretNotesDomains.SECRET_NOTE]);
// - mastery: the `Mastery.json` id = the skill id (`SkillsProgress.toggleMastery`, [SkillsDomains.MASTERY]);
// - monsters: the `EradicationGoals.json` id, kills as an int (`EradicationProgress.setKills`, its `DOMAIN`), never a
//   `claimed.` row;
// - friendship: the `Villagers.json` id (`FriendshipProgress.setHearts` / `setDating`); the spouse is one row, entity
//   [FriendshipProgress.SPOUSE_ENTRY_ID] with the villager id as text ([SaveImportKeys.spouse]).

/**
 * Where an import's keys are stored: the domain of each one-flag category, and the spouse row. iOS `SaveImportKeys`
 * (24-55) names iOS's own diff strings; Android's keys are the screens' entity ids, so this names their domains instead.
 */
object SaveImportKeys {
    /**
     * The `tracker_progress` domain a category's keys are completion flags of; null for a category that is not one
     * flag per key (date, farm type, friendship, crafting's two flags, monsters' kill counts).
     */
    fun flagDomain(category: ImportCategory): String? =
        when (category) {
            ImportCategory.COMMUNITY_CENTER -> TrackerDomains.CC_STANDARD
            ImportCategory.MUSEUM -> TrackerDomains.MUSEUM
            ImportCategory.FISH -> TrackerDomains.FISH
            ImportCategory.COOKING -> TrackerDomains.COOKED_DISHES
            ImportCategory.SHIPPED -> PerfectionTrackers.SHIPPED
            ImportCategory.SECRET_NOTES -> SecretNotesDomains.SECRET_NOTE
            ImportCategory.MASTERY -> SkillsDomains.MASTERY
            ImportCategory.DATE, ImportCategory.FARM_TYPE, ImportCategory.FRIENDSHIP, ImportCategory.CRAFTING,
            ImportCategory.MONSTERS,
            -> null
        }

    /** The domain a crafting key's flag lives in: [CraftingProgress.CRAFTING] or [CraftingProgress.CRAFTING_LEARNED]. */
    fun craftingDomain(key: CraftingImportKey.Decoded): String =
        if (key.crafted) CraftingProgress.CRAFTING else CraftingProgress.CRAFTING_LEARNED

    /** The domain of a goal's kill count ([FarmImportChange.Kills]): an int under the goal id. */
    const val KILLS_DOMAIN: String = EradicationProgress.DOMAIN

    /** A cooking key: the dish's `legacyKey` as a decimal string, as [Dish.entityId]. iOS `SaveImportKeys.dish`. */
    fun dish(legacyKey: Int): String = legacyKey.toString()

    /** The `legacyKey` of a cooking key; null for any other text. iOS `SaveImportKeys.dishID`. */
    fun dishLegacyKey(key: String): Int? = SwiftText.int(key)

    /** One `tracker_progress` text row. */
    data class TextRow(
        val domain: String,
        val entityId: String,
        val text: String?,
    )

    /**
     * The spouse or roommate as the farm stores it: the one row [TrackerDomains.SPOUSE] /
     * [FriendshipProgress.SPOUSE_ENTRY_ID] (`current`) with the villager id as text (null text: no spouse). Never one
     * row per villager.
     */
    fun spouse(villagerId: String?): TextRow =
        TextRow(TrackerDomains.SPOUSE, FriendshipProgress.SPOUSE_ENTRY_ID, villagerId)

    /** A dated villager: the text [FriendshipProgress.DATING_ON_VALUE] under the villager id; not dated: no text. */
    fun dating(villagerId: String, dating: Boolean): TextRow =
        TextRow(TrackerDomains.FRIENDSHIP_DATING, villagerId, if (dating) FriendshipProgress.DATING_ON_VALUE else null)

    /** The words before a recipe's name in the empty farm's crafting names ("Learned: Chest"). */
    const val LEARNED_NAME_PREFIX: String = "Learned: "

    /** The words before a recipe's name in the empty farm's crafting names ("Crafted: Chest"). */
    const val CRAFTED_NAME_PREFIX: String = "Crafted: "
}

/**
 * The mapping table and the empty farm, from [GuideData] only: never the farm, never a write. Both are cached per
 * [GuideData] instance and its [GuideData.packGeneration]: a pack change rebuilds them (iOS `dropContentSnapshots`,
 * `AppShellCoordinator.swift:1808-1816`, drops its save-import caches, `:1431-1444`).
 */
object SaveImportMappingBuilder {
    /**
     * The game's skill index → the mastery id (= the skill id). The save stores a claimed perk as the stat
     * `mastery_<index>`; the index is Farmer.cs's skill constant (farmingSkill 0, fishingSkill 1, foragingSkill 2,
     * miningSkill 3, combatSkill 4). iOS `masteryIndex` (114).
     */
    val masteryIndex: Map<Int, String> = mapOf(0 to "farming", 1 to "fishing", 2 to "foraging", 3 to "mining", 4 to "combat")

    private class Cached<T>(
        val generation: Int,
        val value: T,
    )

    private val mappings: MutableMap<GuideData, Cached<SaveImportMapping>> = Collections.synchronizedMap(WeakHashMap())
    private val emptyFarms: MutableMap<GuideData, Cached<CurrentFarmState>> = Collections.synchronizedMap(WeakHashMap())

    /**
     * The mapping table, cached for [guideData]'s current [GuideData.packGeneration]. The generation is read before the
     * build, so a build that races a pack change is stored under the old generation and the next call rebuilds.
     */
    suspend fun mapping(guideData: GuideData): SaveImportMapping = cached(mappings, guideData) { buildMapping(it) }

    /** The empty farm, cached as [mapping]. */
    suspend fun emptyFarm(guideData: GuideData): CurrentFarmState = cached(emptyFarms, guideData) { buildEmptyFarm(it) }

    private suspend fun <T> cached(
        cache: MutableMap<GuideData, Cached<T>>,
        guideData: GuideData,
        build: suspend (GuideData) -> T,
    ): T {
        val generation = guideData.packGeneration.value
        cache[guideData]?.takeIf { it.generation == generation }?.let { return it.value }
        val value = build(guideData)
        cache[guideData] = Cached(generation, value)
        return value
    }

    /**
     * The mapping table. iOS `mapping(loader:)` (63-112): fish, dishes, minerals and artifacts by qualified item id (the
     * first row of an id wins); villagers by name (the merged table, packs included), and the roommates (the marriage
     * table's kind); the standard bundles only, each slot with its item id, the game's quality number and, for a Vault
     * money slot, its gold (a slot the table writes without an item id, like "Parsnip High Quality", is resolved by its
     * name with the quality words removed); crafting by recipe name; shipping by item id; Secret Notes by number (below
     * [JOURNAL_SCRAP_INDEX]); every monster with the goals it counts toward (empty: none); masteries by skill index.
     */
    suspend fun buildMapping(guideData: GuideData): SaveImportMapping {
        val fish = mutableMapOf<String, String>()
        for (row in guideData.fish().rows) fish.putIfAbsent(row.itemId, Fish.of(row, isCompleted = false).id)
        val dishes = mutableMapOf<String, String>()
        for (row in CookingModel.dishRows(guideData)) dishes.putIfAbsent(row.id, Dish.of(row, isCompleted = false).entityId)
        val museum = mutableMapOf<String, String>()
        for (row in guideData.museum().rows) {
            val itemId = row.itemId
            if (itemId == null || !MuseumModel.countsAsDonation(row)) continue
            museum.putIfAbsent(itemId, row.id)
        }
        val villagers = mutableMapOf<String, String>()
        for (row in guideData.villagers().rows) villagers[row.name] = row.id
        val graph = guideData.itemGraph()
        val bundles =
            standardBundles(guideData).map { bundle ->
                val keys = CommunityCenterSlots.recordKeys(bundle)
                MappedBundle(
                    name = bundle.name,
                    slots =
                        bundle.items.mapIndexed { index, item ->
                            val gold = if (item.itemId == null) goldAmount(item.name) else null
                            MappedSlot(
                                itemId = item.itemId ?: if (gold == null) resolvedItemId(item.name) { graph.itemNamed(it)?.id } else null,
                                quality = quality(item.minQuality),
                                gold = gold,
                                key = keys[index],
                            )
                        },
                )
            }
        val roommates =
            VillagerTables(guideData).marriages().filter { it.kind == MarriageKind.ROOMMATE }.map { it.villagerId }.toSet()
        val crafting = mutableMapOf<String, String>()
        for (recipe in guideData.craftingRecipeRows()) crafting.putIfAbsent(recipe.name, recipe.id)
        val shipping = mutableMapOf<String, String>()
        for (row in PerfectionTables(guideData).shippingCollection()) shipping.putIfAbsent(row.itemId, row.id)
        val notes = mutableMapOf<Int, String>()
        for (note in guideData.secretNoteRows()) if (note.number < JOURNAL_SCRAP_INDEX) notes.putIfAbsent(note.number, note.id)
        val monsters = MonstersTables(guideData)
        val monsterGoals = linkedMapOf<String, MutableList<String>>()
        for (monster in monsters.monsters()) monsterGoals[monster.id] = mutableListOf()
        for (goal in monsters.eradicationGoals()) {
            for (member in goal.memberMonsterIds) monsterGoals.getOrPut(member) { mutableListOf() } += goal.id
        }
        val masteryIds = SkillsTables(guideData).masteries().map { it.id }.toSet()
        return SaveImportMapping(
            fish = fish,
            dishes = dishes,
            museum = museum,
            villagers = villagers,
            bundles = bundles,
            roommates = roommates,
            craftingRecipes = crafting,
            shipping = shipping,
            secretNotes = notes,
            monsterGoals = monsterGoals.mapValues { it.value.toList() },
            masteries = masteryIndex.filterValues { it in masteryIds },
        )
    }

    /**
     * A farm with nothing done, on Spring 1 of year 1 ([FarmContext.NEW_FARM_DEFAULT]), with every key the categories
     * can hold and its display name. iOS `emptyFarm(loader:)` (118-157). Lost books are never known.
     */
    suspend fun buildEmptyFarm(guideData: GuideData): CurrentFarmState {
        val fish = linkedMapOf<String, String>()
        for (row in guideData.fish().rows) fish[Fish.of(row, isCompleted = false).id] = row.name
        val cooking = linkedMapOf<String, String>()
        for (row in CookingModel.dishRows(guideData)) cooking[Dish.of(row, isCompleted = false).entityId] = row.name
        val museum = linkedMapOf<String, String>()
        for (row in guideData.museum().rows) if (MuseumModel.countsAsDonation(row)) museum[row.id] = row.name
        val center = linkedMapOf<String, String>()
        for (bundle in standardBundles(guideData)) {
            CommunityCenterSlots.recordKeys(bundle).forEachIndexed { index, key ->
                center[key] = "${bundle.items[index].name} (${bundle.name})"
            }
        }
        val villagers = linkedMapOf<String, String>()
        for (row in guideData.villagers().rows) villagers[row.id] = row.name
        val crafting = linkedMapOf<String, String>()
        for (recipe in guideData.craftingRecipeRows()) {
            crafting[CraftingImportKey.learned(recipe.id)] = SaveImportKeys.LEARNED_NAME_PREFIX + recipe.name
            crafting[CraftingImportKey.crafted(recipe.id)] = SaveImportKeys.CRAFTED_NAME_PREFIX + recipe.name
        }
        val shipped = linkedMapOf<String, String>()
        for (row in PerfectionTables(guideData).shippingCollection()) shipped[row.id] = row.name
        val notes = linkedMapOf<String, String>()
        // English, built from the number: this farm is cached across languages, and the preview translates the name.
        for (note in guideData.secretNoteRows()) {
            if (note.number < JOURNAL_SCRAP_INDEX) notes[note.id] = secretNoteEntry(note.number)
        }
        val goals = linkedMapOf<String, String>()
        for (goal in MonstersTables(guideData).eradicationGoals()) goals[goal.id] = goal.name
        val mastery = linkedMapOf<String, String>()
        for (row in SkillsTables(guideData).masteries()) mastery[row.id] = row.name
        val context = FarmContext.NEW_FARM_DEFAULT
        return CurrentFarmState(
            date = date(context),
            farmType = saveFarmType(context.farmType),
            communityCenter = CategoryState(known = center),
            museum = CategoryState(known = museum),
            fish = CategoryState(known = fish),
            cooking = CategoryState(known = cooking),
            friendship = FriendshipState(known = villagers),
            crafting = CategoryState(known = crafting),
            shipped = CategoryState(known = shipped),
            secretNotes = CategoryState(known = notes),
            monsters = KillsState(known = goals),
            mastery = CategoryState(known = mastery),
        )
    }

    /** The standard bundles in table order (iOS `bundles().filter(\.isStandard)`); remixed ones are never mapped. */
    private suspend fun standardBundles(guideData: GuideData): List<BundleRow> =
        guideData.bundles().rows.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }

    // Conversions. iOS 232-279.

    /** The farm's day as a save date. iOS `date(_:)`. */
    fun date(context: FarmContext): SaveFarmDate = SaveFarmDate(context.day, saveSeason(context.season), context.year)

    fun saveSeason(season: Season): SaveSeason =
        when (season) {
            Season.SPRING -> SaveSeason.SPRING
            Season.SUMMER -> SaveSeason.SUMMER
            Season.FALL -> SaveSeason.FALL
            Season.WINTER -> SaveSeason.WINTER
        }

    /** iOS `gdSeason(_:)`. */
    fun season(season: SaveSeason): Season =
        when (season) {
            SaveSeason.SPRING -> Season.SPRING
            SaveSeason.SUMMER -> Season.SUMMER
            SaveSeason.FALL -> Season.FALL
            SaveSeason.WINTER -> Season.WINTER
        }

    fun saveFarmType(type: FarmType): SaveFarmType =
        when (type) {
            FarmType.Standard -> SaveFarmType.STANDARD
            FarmType.Riverland -> SaveFarmType.RIVERLAND
            FarmType.Forest -> SaveFarmType.FOREST
            FarmType.Hilltop -> SaveFarmType.HILL_TOP
            FarmType.Wilderness -> SaveFarmType.WILDERNESS
            FarmType.FourCorners -> SaveFarmType.FOUR_CORNERS
            FarmType.Beach -> SaveFarmType.BEACH
            FarmType.Meadowlands -> SaveFarmType.MEADOWLANDS
        }

    /** iOS `gdFarmType(_:)`. */
    fun farmType(type: SaveFarmType): FarmType =
        when (type) {
            SaveFarmType.STANDARD -> FarmType.Standard
            SaveFarmType.RIVERLAND -> FarmType.Riverland
            SaveFarmType.FOREST -> FarmType.Forest
            SaveFarmType.HILL_TOP -> FarmType.Hilltop
            SaveFarmType.WILDERNESS -> FarmType.Wilderness
            SaveFarmType.FOUR_CORNERS -> FarmType.FourCorners
            SaveFarmType.BEACH -> FarmType.Beach
            SaveFarmType.MEADOWLANDS -> FarmType.Meadowlands
        }

    /**
     * The game's quality number of a bundle row's `minQuality`: none or common 0, silver 1, gold 2, iridium 4. iOS
     * `quality(_:)` (281-289). A word `Bundles.json` does not use counts as 0.
     */
    fun quality(minQuality: String?): Int =
        when (minQuality) {
            "silver" -> 1
            "gold" -> 2
            "iridium" -> 4
            else -> 0
        }

    /** The gold of a money slot named like "2,500g"; null for any other name. iOS `goldAmount` (291-296). */
    fun goldAmount(name: String): Int? {
        if (!name.endsWith("g")) return null
        return SwiftText.int(name.dropLast(1).replace(",", ""))
    }

    private val QUALITY_IN_PARENS = Regex("""\s*\([^)]*Quality\)$""")
    private val QUALITY_WORDS = Regex("""\s+(High|Silver|Gold|Iridium) Quality$""")

    /**
     * "Parsnip High Quality", "Wine Silver Quality", "Void Salmon (Gold or iridium Quality)" → the item id of "Parsnip",
     * "Wine", "Void Salmon" by [itemNamed]; null when the stripped name is not an item. iOS `resolvedItemID` (298-306).
     */
    fun resolvedItemId(
        name: String,
        itemNamed: (String) -> String?,
    ): String? {
        val base =
            QUALITY_IN_PARENS.find(name)?.let { name.removeRange(it.range) }
                ?: QUALITY_WORDS.find(name)?.let { name.removeRange(it.range) }
                ?: name
        return itemNamed(base)
    }
}
