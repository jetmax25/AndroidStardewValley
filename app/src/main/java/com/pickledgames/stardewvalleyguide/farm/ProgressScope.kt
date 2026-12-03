package com.pickledgames.stardewvalleyguide.farm

/**
 * Tracker domains whose raw values are persisted in `tracker_progress.domain`: never change one once shipped.
 *
 * The Community Center, Museum and fish domains are ASV-008's (iOS keeps those checklists in their own services, so
 * Android names them). `coopPlayer` is iOS `TrackerDomain.coopPlayer` (`CoopPlayers.swift`).
 */
object TrackerDomains {
    const val CC_STANDARD = "ccStandard"
    const val CC_REMIXED = "ccRemixed"
    const val JOJA = "joja"
    const val MUSEUM = "museum"
    const val FISH = "fish"

    /**
     * The co-op roster, as on iOS (`CoopRoster`, ASV-404): one row per stored player (entity id = player id, text =
     * the player record JSON, a completion flag = removed). The host is derived until renamed, then stored under
     * `host-<farmId>` and read first (`CoopRoster.players`); its progress rows still use `playerId = ""`.
     */
    const val COOP_PLAYER = "coopPlayer"

    /**
     * Friendship (ASV-161; iOS `TrackerProgress.swift` and `Friendship.swift` at `034ccf35`), all per-player:
     * hearts are an int under the Villagers id (null = not set); the spouse or roommate is text = the Villagers id
     * under `current`; talked-to today is a completion flag that "Next day" clears; gifts are text = comma-separated
     * absolute-day stamps; dating is text `on`.
     */
    const val FRIENDSHIP_HEARTS = "friendshipHearts"
    const val SPOUSE = "spouse"
    const val FRIENDSHIP_TALKED = "friendshipTalked"
    const val FRIENDSHIP_GIFTS = "friendshipGifts"
    const val FRIENDSHIP_DATING = "friendshipDating"

    /**
     * Heart events seen (ASV-162), per-player: entity id = the event id as a decimal string (`"133"`), a completion
     * flag. iOS keeps the host's in `SDFarm.villagerEventIds` and every other player's in tracker rows of this exact
     * domain (`FarmProgressColumn.villagerEventIds`, `ProgressScope.swift` at `034ccf35`); Android stores the host's
     * here too (`playerId = ""`).
     */
    const val VILLAGER_EVENT_IDS = "villagerEventIds"

    /**
     * Dishes cooked (ASV-207), per-player: entity id = the `Recipes.json` row's `legacyKey` as a decimal string (Fried
     * Egg `(O)194` → `"28"`), a completion flag. iOS's column name, kept byte for byte though it names dishes: the host's
     * dishes live in `SDFarm.eventIds` and every other player's in tracker rows of this exact domain
     * (`FarmProgressColumn.eventIds`, `ProgressScope.swift:20-24, 101-115`; `SDFarmProgressService.swift:97-111` at
     * `034ccf35`). Android stores the host's here too (`playerId = ""`).
     */
    const val COOKED_DISHES = "eventIds"
}

/**
 * Whose progress a domain is on a co-op farm: iOS `ProgressScope` at `034ccf35`
 * (`Packages/FarmStorage/Sources/FarmStorage/ProgressScope.swift`). Per-player when the game stores it on the player,
 * shared when it stores it on the world, a location or the team. Decided here, never stored.
 */
enum class ProgressScope {
    SHARED, PER_PLAYER;

    companion object {
        /** The host's `playerId`, and the only one a shared domain's rows use. */
        const val HOST = ""

        /** A domain missing from the table is shared (iOS: `.shared`). */
        fun of(domain: String): ProgressScope = TABLE[domain] ?: SHARED

        fun isClassified(domain: String): Boolean = domain in TABLE

        /** The `playerId` a row of [domain] is stored under when [playerId] is viewing. */
        fun storedPlayerId(domain: String, playerId: String): String =
                if (of(domain) == PER_PLAYER) playerId else HOST

        private val TABLE: Map<String, ProgressScope> = mapOf(
                // Per-player: stored on the Farmer (iOS table).
                "achievement" to PER_PLAYER,
                "bookRead" to PER_PLAYER,
                "crafting" to PER_PLAYER,
                "craftingLearned" to PER_PLAYER,
                "equipmentOwned" to PER_PLAYER,
                "eradication" to PER_PLAYER,
                "friendshipDating" to PER_PLAYER,
                "friendshipGifts" to PER_PLAYER,
                "friendshipHearts" to PER_PLAYER,
                "friendshipTalked" to PER_PLAYER,
                "journalScraps" to PER_PLAYER,
                "mastery" to PER_PLAYER,
                "professionToggles" to PER_PLAYER,
                "quest" to PER_PLAYER,
                "renovation" to PER_PLAYER,
                "secretNote" to PER_PLAYER,
                "secretNoteSolved" to PER_PLAYER,
                "shipped" to PER_PLAYER,
                "skillLevel" to PER_PLAYER,
                "spouse" to PER_PLAYER,
                "stardrop" to PER_PLAYER,
                "toolUpgrade" to PER_PLAYER,
                // iOS keeps fish caught in SDFarm.fishNames, a per-player column (FarmProgressColumn.fishNames).
                TrackerDomains.FISH to PER_PLAYER,
                // iOS keeps heart events seen in SDFarm.villagerEventIds, a per-player column
                // (FarmProgressColumn.villagerEventIds), and a farmhand's copy in tracker rows of this domain.
                TrackerDomains.VILLAGER_EVENT_IDS to PER_PLAYER,
                // iOS keeps dishes cooked in SDFarm.eventIds, a per-player column (FarmProgressColumn.eventIds), and a
                // farmhand's copy in tracker rows of this domain.
                TrackerDomains.COOKED_DISHES to PER_PLAYER,
                // Shared: stored on the world, a location or the team (iOS table).
                "activeSpecialOrder" to SHARED,
                "animalChores" to SHARED,
                "animalRoster" to SHARED,
                "animals" to SHARED,
                "building" to SHARED,
                "caveAreas" to SHARED,
                "ccRemix" to SHARED,
                TrackerDomains.CC_REMIXED to SHARED,
                "cropGrid" to SHARED,
                "fieldOffice" to SHARED,
                "fishPond" to SHARED,
                TrackerDomains.JOJA to SHARED,
                "machines" to SHARED,
                "mines" to SHARED,
                "parrotUnlocks" to SHARED,
                "plantings" to SHARED,
                "raccoonRequest" to SHARED,
                "skullLuck" to SHARED,
                "specialOrder" to SHARED,
                "volcano" to SHARED,
                "walnuts" to SHARED,
                // Android's own domains for iOS's Community Center and Museum services: both on the world.
                TrackerDomains.CC_STANDARD to SHARED,
                TrackerDomains.MUSEUM to SHARED,
                // Shared: app-only farm data (iOS gate G2).
                "buildingPlan" to SHARED,
                TrackerDomains.COOP_PLAYER to SHARED,
                "festivalBring" to SHARED,
                "goal" to SHARED,
                "minesPrep" to SHARED,
                "note" to SHARED,
                "saveImport" to SHARED,
                "skullCavern" to SHARED,
                "todo" to SHARED
        )
    }
}
