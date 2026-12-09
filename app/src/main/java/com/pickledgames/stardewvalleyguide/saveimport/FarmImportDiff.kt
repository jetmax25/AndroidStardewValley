package com.pickledgames.stardewvalleyguide.saveimport

// What importing a save would change on a farm, as a pure diff. iOS `FarmImportDiff.swift`
// (`Packages/SaveImport/Sources/SaveImport/FarmImportDiff.swift` at `034ccf35`). Pure Kotlin: the app supplies the
// farm's state ([CurrentFarmState], ASV-493) and a mapping table ([SaveImportMapping], ASV-477), both as plain values.
// Keys are opaque strings here; the mapping decides them (Android's ASV-008 ids, sprint-6b README decision 5).

/**
 * The categories of an import; each is one selectable row in the preview. iOS `ImportCategory` (10-21), same order and
 * raw values. Walnuts and achievements are not categories: they are informational only ([FarmImportDiff.information]),
 * so nothing can select or apply them.
 */
enum class ImportCategory(val raw: String) {
    DATE("date"),
    FARM_TYPE("farmType"),
    COMMUNITY_CENTER("communityCenter"),
    MUSEUM("museum"),
    FISH("fish"),
    COOKING("cooking"),
    FRIENDSHIP("friendship"),
    CRAFTING("crafting"),
    SHIPPED("shipped"),
    SECRET_NOTES("secretNotes"),
    MONSTERS("monsters"),
    MASTERY("mastery"),
    ;

    companion object {
        /**
         * The categories the game stores on the player (`<player>` or a farmhand), so a farmhand has its own. Date,
         * farm type, the Community Center and the museum are the world's, shared, and only ever come from the host's
         * snapshot. iOS `ImportCategory.perPlayer`.
         */
        val perPlayer: Set<ImportCategory> =
            setOf(FISH, COOKING, FRIENDSHIP, CRAFTING, SHIPPED, SECRET_NOTES, MONSTERS, MASTERY)
    }
}

/** An in-game day: day 1…28 of a season of a year. iOS `SaveFarmDate`. */
data class SaveFarmDate(
    val day: Int,
    val season: SaveSeason,
    val year: Int,
)

/** One slot of a standard bundle, as the app's bundle table has it. iOS `MappedSlot`. */
data class MappedSlot(
    /** Qualified item id; null for a money slot. */
    val itemId: String?,
    /** The game's quality number: 0 any/normal, 1 silver, 2 gold, 4 iridium. */
    val quality: Int,
    /** A money slot's gold; null for an item slot. */
    val gold: Int?,
    /** The tracker key the slot's done flag maps to. */
    val key: String,
)

/** A standard bundle, as the app's bundle table has it. iOS `MappedBundle`. */
data class MappedBundle(
    val name: String,
    val slots: List<MappedSlot>,
)

/** The app-supplied table from save ids to the trackers' existing keys (ASV-477 builds it). iOS `SaveImportMapping`. */
data class SaveImportMapping(
    /** Qualified item id → fish key. */
    val fish: Map<String, String> = emptyMap(),
    /** Qualified item id → dish key. */
    val dishes: Map<String, String> = emptyMap(),
    /** Qualified item id → museum key (minerals and artifacts only). */
    val museum: Map<String, String> = emptyMap(),
    /** The save's villager name → villager id. */
    val villagers: Map<String, String> = emptyMap(),
    /** The standard bundles only. */
    val bundles: List<MappedBundle> = emptyList(),
    /**
     * Villager ids that room rather than marry (Krobus). The save reads a roommate as `Engaged` during the move-in
     * days, but a roommate is never dated, so the diff never asks to date one.
     */
    val roommates: Set<String> = emptySet(),
    /** The save's crafting recipe name → recipe id. Matched exactly, then ignoring case. */
    val craftingRecipes: Map<String, String> = emptyMap(),
    /** Qualified item id → shipping-collection key. */
    val shipping: Map<String, String> = emptyMap(),
    /** Secret Note number → note key. */
    val secretNotes: Map<Int, String> = emptyMap(),
    /** Every app monster slug → the eradication goal ids it counts toward (empty: in no goal). */
    val monsterGoals: Map<String, List<String>> = emptyMap(),
    /** The game's skill index (farming 0, fishing 1, foraging 2, mining 3, combat 4) → mastery key. */
    val masteries: Map<Int, String> = emptyMap(),
)

/** One check-off category of the farm: every key it can hold (with its display name) and the keys done. */
data class CategoryState(
    val known: Map<String, String> = emptyMap(),
    val done: Set<String> = emptySet(),
)

/** The farm's eradication goals: every goal id (with its display name) and its stored kills (absent = 0). */
data class KillsState(
    val known: Map<String, String> = emptyMap(),
    val kills: Map<String, Int> = emptyMap(),
)

/** The farm's friendship: hearts by villager id (absent = not stored), the spouse or roommate, and who is dated. */
data class FriendshipState(
    /** Villager id → display name. */
    val known: Map<String, String> = emptyMap(),
    val hearts: Map<String, Int> = emptyMap(),
    val spouse: String? = null,
    val dating: Set<String> = emptySet(),
)

/** The farm as the import sees it, in the trackers' key space (ASV-493 builds it). iOS `CurrentFarmState` (206-248). */
data class CurrentFarmState(
    val date: SaveFarmDate,
    val farmType: SaveFarmType?,
    val isJojaMember: Boolean = false,
    val remixedBundles: Boolean = false,
    val communityCenter: CategoryState = CategoryState(),
    val museum: CategoryState = CategoryState(),
    val fish: CategoryState = CategoryState(),
    val cooking: CategoryState = CategoryState(),
    val friendship: FriendshipState = FriendshipState(),
    /** Learned and crafted flags per recipe ([CraftingImportKey]). */
    val crafting: CategoryState = CategoryState(),
    /** Shipping-collection keys. */
    val shipped: CategoryState = CategoryState(),
    /** Secret Note keys found. */
    val secretNotes: CategoryState = CategoryState(),
    val monsters: KillsState = KillsState(),
    /** Mastery keys claimed. */
    val mastery: CategoryState = CategoryState(),
) {
    /**
     * The farm after [diff] is applied to the selected [categories], without storage: the pure model of the applier
     * (ASV-478), so that diffing the result against the same save again is empty. iOS `applying(_:categories:)`.
     */
    fun applying(
        diff: FarmImportDiff,
        categories: Set<ImportCategory> = ImportCategory.entries.toSet(),
    ): CurrentFarmState {
        var farm = this
        for (category in ImportCategory.entries) {
            if (category !in categories) continue
            val part = diff.categories[category] ?: continue
            farm =
                when (category) {
                    ImportCategory.DATE, ImportCategory.FARM_TYPE, ImportCategory.MONSTERS -> farm // `changed`, below
                    ImportCategory.COMMUNITY_CENTER -> farm.copy(communityCenter = farm.communityCenter.applied(part))
                    ImportCategory.MUSEUM -> farm.copy(museum = farm.museum.applied(part))
                    ImportCategory.FISH -> farm.copy(fish = farm.fish.applied(part))
                    ImportCategory.COOKING -> farm.copy(cooking = farm.cooking.applied(part))
                    ImportCategory.FRIENDSHIP ->
                        farm.copy(
                            friendship =
                                farm.friendship.copy(
                                    dating = farm.friendship.dating + part.toComplete - part.toUncomplete,
                                ),
                        )
                    ImportCategory.CRAFTING -> farm.copy(crafting = farm.crafting.applied(part))
                    ImportCategory.SHIPPED -> farm.copy(shipped = farm.shipped.applied(part))
                    ImportCategory.SECRET_NOTES -> farm.copy(secretNotes = farm.secretNotes.applied(part))
                    ImportCategory.MASTERY -> farm.copy(mastery = farm.mastery.applied(part))
                }
            for (change in part.changed) farm = farm.changedBy(change)
        }
        return farm
    }

    private fun changedBy(change: FarmImportChange): CurrentFarmState =
        when (change) {
            is FarmImportChange.Date -> copy(date = change.to)
            is FarmImportChange.FarmType -> copy(farmType = change.to)
            is FarmImportChange.Route -> copy(isJojaMember = change.toJoja)
            is FarmImportChange.RemixedBundles -> copy(remixedBundles = change.to)
            is FarmImportChange.Hearts -> {
                // Swift's `hearts[id] = nil` removes the entry.
                val hearts = friendship.hearts.toMutableMap()
                if (change.to == null) hearts.remove(change.villagerId) else hearts[change.villagerId] = change.to
                copy(friendship = friendship.copy(hearts = hearts))
            }
            is FarmImportChange.Spouse -> copy(friendship = friendship.copy(spouse = change.to))
            is FarmImportChange.Kills -> copy(monsters = monsters.copy(kills = monsters.kills + (change.goalId to change.to)))
        }

    private fun CategoryState.applied(diff: CategoryDiff): CategoryState =
        copy(done = done + diff.toComplete - diff.toUncomplete)
}

/** A value the import would change. iOS `FarmImportChange`. */
sealed class FarmImportChange {
    data class Date(val from: SaveFarmDate, val to: SaveFarmDate) : FarmImportChange()

    data class FarmType(val from: SaveFarmType?, val to: SaveFarmType) : FarmImportChange()

    /** The Community Center vs Joja route. */
    data class Route(val fromJoja: Boolean, val toJoja: Boolean) : FarmImportChange()

    data class RemixedBundles(val from: Boolean, val to: Boolean) : FarmImportChange()

    /** [to] null clears the stored hearts (the villager is not in the save's friendship data). */
    data class Hearts(val villagerId: String, val from: Int?, val to: Int?) : FarmImportChange()

    data class Spouse(val from: String?, val to: String?) : FarmImportChange()

    /** An eradication goal's kills (absent = 0). */
    data class Kills(val goalId: String, val from: Int, val to: Int) : FarmImportChange()
}

/** What the preview shows about the save but never applies: counts only. iOS `ImportInformation`. */
sealed class ImportInformation {
    data class Walnuts(val found: Int) : ImportInformation()

    data class Achievements(val count: Int) : ImportInformation()
}

/** One category's part of the diff. iOS `CategoryDiff`. */
data class CategoryDiff(
    val toComplete: Set<String> = emptySet(),
    val toUncomplete: Set<String> = emptySet(),
    /** For friendship, the spouse change (if any) comes first, then hearts by villager id. */
    val changed: List<FarmImportChange> = emptyList(),
    /** Save ids the app has no entity for (sorted): raw ids, or the snapshot's `<section>:<raw>` keys. */
    val unmapped: List<String> = emptyList(),
) {
    /** Nothing to write. [unmapped] does not count: it reports what the app cannot hold, on every import. */
    val isEmpty: Boolean get() = toComplete.isEmpty() && toUncomplete.isEmpty() && changed.isEmpty()
}

/**
 * What importing a save would change. Save is truth: for each category the save covers, its state replaces the farm's.
 * A category the save does not cover (its section is missing) has no entry and is never touched.
 */
data class FarmImportDiff(
    val categories: Map<ImportCategory, CategoryDiff> = emptyMap(),
    /** Informational rows: never a category, never applied, never counted by [isEmpty]. */
    val information: List<ImportInformation> = emptyList(),
) {
    /** The category's diff; an empty one when the save does not cover it. */
    operator fun get(category: ImportCategory): CategoryDiff = categories[category] ?: CategoryDiff()

    /** No category has anything to write ([CategoryDiff.unmapped] aside). */
    val isEmpty: Boolean get() = categories.values.all { it.isEmpty }

    companion object {
        /**
         * The diff between the farm and the save. iOS `FarmImportDiff.make` (340-412).
         *
         * - Date always (the header is required); farm type unless the save's is unrecognised.
         * - Museum (`LibraryMuseum`), fish (`fishCaught`), cooking (`recipesCooked`): ids through the mapping; only
         *   keys some save id maps to can be un-done.
         * - The Community Center and friendship (ASV-483), crafting, shipped, secret notes, monsters and mastery
         *   (ASV-484): one function each, which decides whether the save covers the category (null: no entry) and
         *   calls its file (`CommunityCenterImportDiff.kt`, `FriendshipImportDiff.kt`, `TrackerImportDiff.kt`).
         * - Information (never applied): golden walnuts found (needs `goldenWalnutsFound`) and achievements (needs
         *   `achievements`).
         */
        fun make(
            current: CurrentFarmState,
            incoming: SaveSnapshot,
            mapping: SaveImportMapping,
        ): FarmImportDiff {
            val missing = incoming.warnings.filterIsInstance<SaveParseWarning.MissingSection>().map { it.section }.toSet()
            val categories = linkedMapOf<ImportCategory, CategoryDiff>()

            val header = incoming.header
            val date = SaveFarmDate(header.day, header.season, header.year)
            categories[ImportCategory.DATE] =
                CategoryDiff(changed = if (date == current.date) emptyList() else listOf(FarmImportChange.Date(current.date, date)))
            header.farmType?.let { farmType ->
                categories[ImportCategory.FARM_TYPE] =
                    CategoryDiff(
                        changed =
                            if (farmType == current.farmType) {
                                emptyList()
                            } else {
                                listOf(FarmImportChange.FarmType(current.farmType, farmType))
                            },
                    )
            }

            communityCenterDiff(current, incoming, mapping, missing)?.let { categories[ImportCategory.COMMUNITY_CENTER] = it }
            if ("LibraryMuseum" !in missing) {
                categories[ImportCategory.MUSEUM] =
                    itemDiff(current.museum, incoming.museumDonations, mapping.museum, "museumPieces", incoming)
            }
            if ("fishCaught" !in missing) {
                categories[ImportCategory.FISH] =
                    itemDiff(current.fish, incoming.fishCaught.countedKeys(), mapping.fish, "fishCaught", incoming)
            }
            if ("recipesCooked" !in missing) {
                categories[ImportCategory.COOKING] =
                    itemDiff(current.cooking, incoming.cooked.countedKeys(), mapping.dishes, "recipesCooked", incoming)
            }
            friendshipDiff(current, incoming, mapping, missing)?.let { categories[ImportCategory.FRIENDSHIP] = it }
            craftingDiff(current, incoming, mapping, missing)?.let { categories[ImportCategory.CRAFTING] = it }
            shippedDiff(current, incoming, mapping, missing)?.let { categories[ImportCategory.SHIPPED] = it }
            secretNotesDiff(current, incoming, mapping, missing)?.let { categories[ImportCategory.SECRET_NOTES] = it }
            monstersDiff(current, incoming, mapping, missing)?.let { categories[ImportCategory.MONSTERS] = it }
            masteryDiff(current, incoming, mapping)?.let { categories[ImportCategory.MASTERY] = it }

            val information = mutableListOf<ImportInformation>()
            if ("goldenWalnutsFound" !in missing) information += ImportInformation.Walnuts(incoming.goldenWalnutsFound)
            if ("achievements" !in missing) information += ImportInformation.Achievements(incoming.achievements.size)
            return FarmImportDiff(categories, information)
        }

        private fun Map<String, Int>.countedKeys(): Set<String> = filterValues { it > 0 }.keys

        /** Save is truth over the keys some save id can map to. iOS `itemDiff` (420-429). */
        private fun itemDiff(
            state: CategoryState,
            ids: Set<String>,
            table: Map<String, String>,
            unmappedSection: String,
            incoming: SaveSnapshot,
        ): CategoryDiff {
            val done = ids.mapNotNull { table[it] }.toSet()
            val reachable = table.values.toSet()
            val unmapped = ids.filter { table[it] == null }.toMutableSet()
            unmapped += incoming.unmappedKeys.filter { it.startsWith("$unmappedSection:") }
            return CategoryDiff(
                toComplete = done - state.done,
                toUncomplete = state.done.intersect(reachable) - done,
                unmapped = unmapped.sorted(),
            )
        }

        /**
         * Save is truth over the keys some save id can map to ([reachable]). iOS `flagDiff` (472-477), internal so
         * the tracker diffs (`TrackerImportDiff.kt`) call it.
         */
        internal fun flagDiff(
            state: CategoryState,
            done: Set<String>,
            reachable: Set<String>,
            unmapped: List<String>,
        ): CategoryDiff =
            CategoryDiff(
                toComplete = done - state.done,
                toUncomplete = state.done.intersect(reachable) - done,
                unmapped = unmapped.toSet().sorted(),
            )

        // The sub-diffs. Each decides, as iOS `make` does, whether the save covers its category (null: no entry,
        // never touched), and calls its file: the Community Center and friendship (ASV-483), crafting, shipped, secret
        // notes, monsters and mastery (ASV-484, `TrackerImportDiff.kt`).

        /**
         * iOS `make` 356-365. Covered when `CommunityCenter` and `bundleData` are present (the bundle work,
         * [communityCenterImportDiff]), or `mailReceived` is (the route, first in `changed`: [withRoute]). With the
         * mail alone the diff carries the route change only.
         */
        private fun communityCenterDiff(
            current: CurrentFarmState,
            incoming: SaveSnapshot,
            mapping: SaveImportMapping,
            missing: Set<String>,
        ): CategoryDiff? {
            val ccCovered = "CommunityCenter" !in missing && "bundleData" !in missing
            val mailCovered = "mailReceived" !in missing
            if (!ccCovered && !mailCovered) return null
            val diff = if (ccCovered) communityCenterImportDiff(current, incoming, mapping) else CategoryDiff()
            return if (mailCovered) diff.withRoute(current.isJojaMember, incoming.isJojaMember) else diff
        }

        /** iOS `make` 378-380. Covered when `friendshipData` is present ([friendshipImportDiff]). */
        private fun friendshipDiff(
            current: CurrentFarmState,
            incoming: SaveSnapshot,
            mapping: SaveImportMapping,
            missing: Set<String>,
        ): CategoryDiff? =
            if ("friendshipData" in missing) null else friendshipImportDiff(current.friendship, incoming, mapping)

        /** iOS `make` 381-383. Covered when `craftingRecipes` is present ([craftingImportDiff]). */
        private fun craftingDiff(
            current: CurrentFarmState,
            incoming: SaveSnapshot,
            mapping: SaveImportMapping,
            missing: Set<String>,
        ): CategoryDiff? =
            if ("craftingRecipes" in missing) null else craftingImportDiff(current.crafting, incoming, mapping)

        /** iOS `make` 384-389. Covered when `basicShipped` is present ([shippedImportDiff]). */
        private fun shippedDiff(
            current: CurrentFarmState,
            incoming: SaveSnapshot,
            mapping: SaveImportMapping,
            missing: Set<String>,
        ): CategoryDiff? = if ("basicShipped" in missing) null else shippedImportDiff(current.shipped, incoming, mapping)

        /** iOS `make` 390-397. Covered when `secretNotesSeen` is present ([secretNotesImportDiff]). */
        private fun secretNotesDiff(
            current: CurrentFarmState,
            incoming: SaveSnapshot,
            mapping: SaveImportMapping,
            missing: Set<String>,
        ): CategoryDiff? =
            if ("secretNotesSeen" in missing) null else secretNotesImportDiff(current.secretNotes, incoming, mapping)

        /** iOS `make` 398-400. Covered when `specificMonstersKilled` is present ([monstersImportDiff]). */
        private fun monstersDiff(
            current: CurrentFarmState,
            incoming: SaveSnapshot,
            mapping: SaveImportMapping,
            missing: Set<String>,
        ): CategoryDiff? =
            if ("specificMonstersKilled" in missing) null else monstersImportDiff(current.monsters, incoming, mapping)

        /** iOS `make` 401-407. Covered on a 1.6 save only (`masteryExp` not null; [masteryImportDiff]). */
        private fun masteryDiff(
            current: CurrentFarmState,
            incoming: SaveSnapshot,
            mapping: SaveImportMapping,
        ): CategoryDiff? = if (incoming.masteryExp == null) null else masteryImportDiff(current.mastery, incoming, mapping)
    }
}
