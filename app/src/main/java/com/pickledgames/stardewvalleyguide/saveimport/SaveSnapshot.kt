package com.pickledgames.stardewvalleyguide.saveimport

/**
 * Everything an import reads from a farm file: the [header] plus the host player's progress, and each farmhand's own
 * progress on [farmhands]. iOS `SaveSnapshot` (`Packages/SaveImport/Sources/SaveImport/SaveSnapshot.swift` at
 * `034ccf35`). Plain data: the collector (ASV-488) fills it, farmhands are ASV-482's.
 *
 * A section the file lacks gives an empty value and a [SaveParseWarning.MissingSection] warning; a section present but
 * empty gives an empty value and no warning. Item ids are qualified ([SaveItemId.normalise]). Every field but [header]
 * defaults to empty, as iOS `init(header:)`.
 */
data class SaveSnapshot(
    val header: SaveHeader,
    /**
     * Community Center `bundles`: bundle index → per-slot done flags (flag i = slot i; the save's 3-per-slot array is
     * trimmed to the slot count when the bundle's definition parses).
     */
    val bundleProgress: Map<Int, List<Boolean>> = emptyMap(),
    /** `bundleData` as written: `Room/index` → slash-separated definition. */
    val bundleDefinitions: Map<String, String> = emptyMap(),
    /** [bundleDefinitions] parsed, by bundle index (entries that do not parse are left out and listed in [unmappedKeys]). */
    val bundles: Map<Int, SaveBundleDefinition> = emptyMap(),
    /** Community Center `areasComplete`, in the save's room order. */
    val completedRooms: List<Boolean> = emptyList(),
    /** The host's `mailReceived` holds `JojaMember`. */
    val isJojaMember: Boolean = false,
    val museumDonations: Set<String> = emptySet(),
    val fishCaught: Map<String, Int> = emptyMap(),
    /** Cooking recipes the host knows, by recipe name. */
    val cookingKnown: Set<String> = emptySet(),
    /** Dishes cooked: item id → times. */
    val cooked: Map<String, Int> = emptyMap(),
    /** Crafting recipes the host knows: recipe name → times crafted. */
    val craftingKnown: Map<String, Int> = emptyMap(),
    val shipped: Map<String, Int> = emptyMap(),
    val goldenWalnutsFound: Int = 0,
    val walnutsCollected: Set<String> = emptySet(),
    val secretNotesSeen: Set<Int> = emptySet(),
    /** Villager name → friendship (`Married` with `RoommateMarriage` true reads as [SaveFriendshipStatus.Roommate]). */
    val friendship: Map<String, SaveFriendship> = emptyMap(),
    val monsterKills: Map<String, Int> = emptyMap(),
    val achievements: Set<Int> = emptySet(),
    /** Null on a 1.5 save (no mastery); 0 on a 1.6 save that has not earned any. */
    val masteryExp: Int? = null,
    /** Mastery perks claimed, 0…4 (`mastery_<n>` stat set and non-zero). */
    val masteryClaimed: Set<Int> = emptySet(),
    /**
     * Keys the snapshot could not use, as `<field>:<raw>` (e.g. `basicShipped:-5`): an id [SaveItemId.normalise]
     * rejects, a value that is not a number, a bundle definition that does not parse. The field is the save element it
     * came from; sorted, no repeats.
     */
    val unmappedKeys: List<String> = emptyList(),
    /** Progress warnings (header warnings stay on [header]). */
    val warnings: List<SaveParseWarning> = emptyList(),
    /**
     * The save's farmhands that are imported, in save order (at most [FARMHAND_LIMIT]). Empty on a farmhand's own
     * snapshot and on a single-player save.
     */
    val farmhands: List<SaveFarmhand> = emptyList(),
    /** Farmhand slots that are not imported, and why (an empty cabin, no id, a repeated id, over the cap). */
    val skippedFarmhands: List<SaveSkippedFarmhand> = emptyList(),
) {
    /** Indexes of bundles whose done flags reach their definition's required count. */
    val completedBundles: Set<Int>
        get() =
            bundleProgress
                .filter { (index, flags) -> bundles[index]?.isComplete(flags) == true }
                .keys

    companion object {
        /**
         * The most farmhands one read imports (a fixed bound). iOS `SaveSnapshot.farmhandLimit`, which forwards to
         * `SaveProgressCollector.farmhandLimit` (64); the collector here (ASV-488, ASV-482) reads this one.
         * 64 matches `CoopRoster.ROW_LIMIT` (`farm/CoopRoster.kt`).
         */
        const val FARMHAND_LIMIT = 64
    }
}

/**
 * One farmhand of a co-op save (1.6 `SaveGame/farmhands/Farmer`, or a pre-1.6 cabin's `farmhand`), read by the same
 * readers as the host. iOS `SaveFarmhand`. [snapshot] holds the farmhand's own (per-player) sections only: its header
 * is the save's with this farmhand's name and id and no warnings (the header's warnings stay on the host's;
 * iOS `SaveProgressCollector.swift:232-235`), its world fields (bundles, museum, walnuts) are empty because the
 * world is shared and read once on the host's snapshot, and its warnings name missing player sections only.
 */
data class SaveFarmhand(
    val name: String,
    /** The farmhand's `UniqueMultiplayerID`: how a re-import finds the same co-op player. */
    val uniqueMultiplayerId: String,
    val snapshot: SaveSnapshot,
)

/** A farmhand slot the import leaves out. iOS `SaveSkippedFarmhand`. */
data class SaveSkippedFarmhand(
    val name: String,
    val reason: Reason,
) {
    enum class Reason {
        /** A cabin no one has joined yet: its farmhand has no name. */
        BLANK_CABIN,

        /** No `UniqueMultiplayerID`, so a re-import could not find the same player. */
        NO_UNIQUE_MULTIPLAYER_ID,

        /** The id of the host or of an earlier farmhand: read once. */
        DUPLICATE_ID,

        /** Past [SaveSnapshot.FARMHAND_LIMIT]. */
        OVER_LIMIT,
    }
}
