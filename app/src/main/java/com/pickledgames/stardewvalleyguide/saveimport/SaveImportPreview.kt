package com.pickledgames.stardewvalleyguide.saveimport

// The import preview's words and the "Where are my saves?" help text. iOS `SaveImportPreview.swift` and
// `SaveImportHelp.swift` (`Packages/SaveImportFeature/Sources/SaveImportFeature/` at `034ccf35`), and the three
// category-row words of `SaveImportViews.swift` (`showTitle`, `hideTitle`, "Removed: …"). Pure Kotlin, no `Context`:
// the strings are iOS's English, verbatim, with the English plural variations of iOS's String Catalog
// (`scripts/add_plural_variations.rb`). Other languages are sprint 9's (D9). The co-op player rows (`players`,
// `player`, `skippedWarnings`, `playersSummary`, `PLAYERS_TITLE`) are ASV-487's.

/**
 * What the preview shows, as text: the save's header, one row per category the import would change, the parser's
 * warnings, and the save's entries the app does not track. Pure, so every word is testable. iOS `SaveImportPreview`
 * (6-76). [players] is last (iOS has it after `facts`) so the positional constructor is unchanged.
 */
data class SaveImportPreview(
    /** Farmer, Farm, Date ("Summer 17, Year 3"), Farm type, Game version; in that order. */
    val facts: List<String>,
    /** One row per category with something to write, in [ImportCategory] order. */
    val categories: List<Category>,
    /** Informational rows (walnuts, achievements), after the categories: never a toggle, never applied. */
    val information: List<Information>,
    val warnings: List<String>,
    /** The save's entries the app has nothing for, by name, first occurrence kept: never an error. */
    val notTracked: List<String>,
    /**
     * A co-op save's players: the host, then each imported farmhand in save order (ASV-487). Empty for a save with no
     * imported farmhand, so a single-player preview is as before. iOS `players`.
     */
    val players: List<Player> = emptyList(),
) {
    /** One category row. iOS `SaveImportPreview.Category`. */
    data class Category(
        val id: ImportCategory,
        /** The toggle's words, like "Museum: +2 donated, 1 removed". */
        val title: String,
        /** What would be checked or set, by name. */
        val added: List<String>,
        /** What would be un-checked or cleared, by name (shown with "Removed:"). */
        val removed: List<String>,
    ) {
        val itemCount: Int get() = added.size + removed.size
    }

    /** One row of a co-op save's player list. iOS `SaveImportPreview.Player` (26-34). */
    data class Player(
        /** [HOST_ID], or the farmhand's `UniqueMultiplayerID` (the test tag's last part). */
        val id: String,
        /** "Ben: new player, 5 changes". */
        val title: String,
        /** A farmhand that writes something has a switch; the host and a removed or up-to-date player do not. */
        val isToggleable: Boolean,
    )

    /** A row the preview shows but never applies. [id] is `walnuts` or `achievements`. iOS `Information`. */
    data class Information(
        val id: String,
        val text: String,
    )

    companion object {
        const val NOT_TRACKED_TITLE: String = "Not tracked by the app yet"

        /** The Players card's title. iOS `playersTitle` (47). */
        const val PLAYERS_TITLE: String = "Players"

        /** The host row's [Player.id]. iOS `"host"` (69). */
        const val HOST_ID: String = "host"
        const val NOT_TRACKED_NOTE: String =
            "These are in your save, but the app has no checklist entry for them yet. Nothing is wrong with your save."

        /**
         * The preview of [diff] (the save against [farm]) for [snapshot]. [itemName] names a save item id through the
         * app's tables (null when it has none). [farmhands] are the save's farmhands diffed against the farm's co-op
         * players (ASV-487): with none, [players] is empty. iOS `init(snapshot:diff:farm:farmhands:itemName:)` (53-76);
         * `farmhands` comes last here so the earlier positional calls are unchanged.
         */
        fun make(
            snapshot: SaveSnapshot,
            diff: FarmImportDiff,
            farm: CurrentFarmState,
            itemName: (String) -> String?,
            farmhands: List<FarmhandImport> = emptyList(),
        ): SaveImportPreview {
            val header = snapshot.header
            return SaveImportPreview(
                facts =
                    listOf(
                        "Farmer: ${header.farmerName}",
                        "Farm: ${header.farmName}",
                        "Date: ${date(SaveFarmDate(day = header.day, season = header.season, year = header.year))}",
                        "Farm type: ${farmType(header.farmType)}",
                        "Game version: ${header.gameVersion}",
                    ),
                categories =
                    ImportCategory.entries.mapNotNull { category ->
                        val part = diff[category]
                        if (part.isEmpty) null else category(category, part, farm)
                    },
                information = diff.information.map(::information),
                warnings = (header.warnings + snapshot.warnings).map(::warning) + skippedWarnings(snapshot.skippedFarmhands),
                notTracked =
                    ImportCategory.entries
                        .flatMap { diff[it].unmapped }
                        .map { displayName(it, itemName) }
                        .distinct(),
                // iOS 69-70: the host first, no switch, only when there are farmhands.
                players =
                    if (farmhands.isEmpty()) {
                        emptyList()
                    } else {
                        listOf(Player(HOST_ID, "${header.farmerName}: host", isToggleable = false)) + farmhands.map(::player)
                    },
            )
        }

        // Players (ASV-487)

        /**
         * A farmhand's row: "<name>: new player, N changes" with a switch; an existing player "<name>[ (<app name> in
         * the app)]: N changes" with a switch only when it writes, else "…: already up to date" and no switch; a
         * removed one "<name>: removed from this farm, so not imported", no switch. N counts every category's
         * `toComplete`, `toUncomplete` and `changed`. iOS `player(_:)` (230-250).
         */
        fun player(farmhand: FarmhandImport): Player {
            val changes =
                ImportCategory.entries.sumOf { category ->
                    val part = farmhand.diff[category]
                    part.toComplete.size + part.toUncomplete.size + part.changed.size
                }
            val counted = plural(changes, "change", "changes")
            val id = farmhand.uniqueMultiplayerId
            return when (val status = farmhand.status) {
                FarmhandImport.Status.New -> Player(id, "${farmhand.name}: new player, $counted", isToggleable = true)
                is FarmhandImport.Status.Existing -> {
                    val who = if (status.name == farmhand.name || status.name.isEmpty()) "" else " (${status.name} in the app)"
                    val title =
                        if (farmhand.writes) "${farmhand.name}$who: $counted" else "${farmhand.name}$who: already up to date"
                    Player(id, title, isToggleable = farmhand.writes)
                }
                FarmhandImport.Status.Removed ->
                    Player(id, "${farmhand.name}: removed from this farm, so not imported", isToggleable = false)
            }
        }

        /**
         * The farmhand slots left out that need saying, as warnings: one line per slot with no id or a repeated id, then
         * one "Only the first 64 …" line when any slot is over the limit (never a count: the list of over-limit slots
         * is capped, ASV-482). A blank cabin is no one, so it is never mentioned. iOS `skippedWarnings` (252-265).
         */
        fun skippedWarnings(skipped: List<SaveSkippedFarmhand>): List<String> {
            val lines =
                skipped.mapNotNull { slot ->
                    when (slot.reason) {
                        SaveSkippedFarmhand.Reason.BLANK_CABIN, SaveSkippedFarmhand.Reason.OVER_LIMIT -> null
                        SaveSkippedFarmhand.Reason.NO_UNIQUE_MULTIPLAYER_ID ->
                            "The farmhand ${slot.name} has no player id in this save, so they aren't imported."
                        SaveSkippedFarmhand.Reason.DUPLICATE_ID ->
                            "The farmhand ${slot.name} has the same player id as another player, so they're read once."
                    }
                }
            val overLimit = skipped.any { it.reason == SaveSkippedFarmhand.Reason.OVER_LIMIT }
            return if (overLimit) lines + "Only the first ${SaveSnapshot.FARMHAND_LIMIT} farmhands in this save are imported." else lines
        }

        /**
         * The applied line an apply or a new farm adds for its farmhands, "Players: 2 new, 1 updated" (an existing
         * player counts as updated); empty without farmhands. iOS `playersSummary` (267-276).
         */
        fun playersSummary(farmhands: List<FarmhandImport>): List<String> {
            if (farmhands.isEmpty()) return emptyList()
            val new = farmhands.count { it.status == FarmhandImport.Status.New }
            val updated = farmhands.size - new
            val parts =
                buildList {
                    if (new > 0) add("$new new")
                    if (updated > 0) add("$updated updated")
                }
            return listOf("Players: ${parts.joinToString(", ")}")
        }

        // Categories

        /** iOS `title(_:)` (80-95). */
        fun title(category: ImportCategory): String =
            when (category) {
                ImportCategory.DATE -> "Date"
                ImportCategory.FARM_TYPE -> "Farm type"
                ImportCategory.COMMUNITY_CENTER -> "Community Center"
                ImportCategory.MUSEUM -> "Museum"
                ImportCategory.FISH -> "Fish"
                ImportCategory.COOKING -> "Cooking"
                ImportCategory.FRIENDSHIP -> "Friendship"
                ImportCategory.CRAFTING -> "Crafting"
                ImportCategory.SHIPPED -> "Shipped"
                ImportCategory.SECRET_NOTES -> "Secret notes"
                ImportCategory.MONSTERS -> "Monster goals"
                ImportCategory.MASTERY -> "Mastery"
            }

        /** Gate G1's words, verbatim. iOS `information(_:)` (98-105). */
        fun information(row: ImportInformation): Information =
            when (row) {
                is ImportInformation.Walnuts ->
                    Information(id = "walnuts", text = "Golden walnuts found: ${row.found} — not tracked per location yet")
                is ImportInformation.Achievements ->
                    Information(id = "achievements", text = "Achievements: ${row.count} — not mapped yet")
            }

        /** The row's "Show N changes (Museum)" button; "1 change" is the catalog's English plural. iOS `showTitle`. */
        fun showTitle(category: Category): String =
            "Show ${plural(category.itemCount, "change", "changes")} (${title(category.id)})"

        /** iOS `SaveImportCategoryView.hideTitle`. */
        fun hideTitle(category: Category): String = "Hide changes (${title(category.id)})"

        /** One un-check under an expanded row. iOS `SaveImportCategoryView` ("Removed: \(name)"). */
        fun removedLine(name: String): String = "Removed: $name"

        /** iOS `category(_:_:farm:)` (107-206). */
        private fun category(
            category: ImportCategory,
            part: CategoryDiff,
            farm: CurrentFarmState,
        ): Category {
            fun names(
                keys: Set<String>,
                state: CategoryState,
            ): List<String> = keys.map { state.known[it] ?: it }.sorted()

            fun counts(addedWords: (Int) -> String): MutableList<String> {
                val words = mutableListOf<String>()
                if (part.toComplete.isNotEmpty()) words += addedWords(part.toComplete.size)
                if (part.toUncomplete.isNotEmpty()) words += "${part.toUncomplete.size} removed"
                return words
            }
            var words = mutableListOf<String>()
            var added = mutableListOf<String>()
            var removed = mutableListOf<String>()
            when (category) {
                ImportCategory.DATE, ImportCategory.FARM_TYPE ->
                    for (change in part.changed) {
                        if (change is FarmImportChange.Date) words += "${date(change.from)} → ${date(change.to)}"
                        if (change is FarmImportChange.FarmType) words += "${farmType(change.from)} → ${farmType(change.to)}"
                    }
                ImportCategory.MUSEUM, ImportCategory.FISH, ImportCategory.COOKING, ImportCategory.COMMUNITY_CENTER -> {
                    val (state, addedWords) =
                        when (category) {
                            ImportCategory.MUSEUM -> farm.museum to { n: Int -> "+$n donated" }
                            ImportCategory.FISH -> farm.fish to { n: Int -> "+$n caught" }
                            ImportCategory.COOKING -> farm.cooking to { n: Int -> "+$n cooked" }
                            else -> farm.communityCenter to { n: Int -> "+${plural(n, "bundle item", "bundle items")}" }
                        }
                    words = counts(addedWords)
                    added = names(part.toComplete, state).toMutableList()
                    removed = names(part.toUncomplete, state).toMutableList()
                    for (change in part.changed) {
                        if (change is FarmImportChange.Route) {
                            words += if (change.toJoja) "route: Joja" else "route: Community Center"
                        }
                        if (change is FarmImportChange.RemixedBundles) {
                            words += if (change.to) "remixed bundles on" else "remixed bundles off"
                        }
                    }
                }
                ImportCategory.FRIENDSHIP -> {
                    val people = farm.friendship.known

                    fun name(id: String): String = people[id] ?: id
                    var hearts = 0
                    for (change in part.changed) {
                        when (change) {
                            is FarmImportChange.Spouse -> {
                                val to = change.to
                                if (to != null) {
                                    words += "spouse: ${name(to)}"
                                    added += "Spouse: ${name(to)}"
                                } else {
                                    words += "spouse cleared"
                                    removed += "Spouse: ${change.from?.let(::name) ?: ""}"
                                }
                            }
                            is FarmImportChange.Hearts -> {
                                hearts += 1
                                val to = change.to
                                if (to != null) {
                                    added += "${name(change.villagerId)}: ${plural(to, "heart", "hearts")}"
                                } else {
                                    removed += "${name(change.villagerId)}: hearts"
                                }
                            }
                            else -> Unit
                        }
                    }
                    if (hearts > 0) words += plural(hearts, "villager's hearts changed", "villagers' hearts changed")
                    if (part.toComplete.isNotEmpty()) words += "+${part.toComplete.size} dating"
                    if (part.toUncomplete.isNotEmpty()) words += "${part.toUncomplete.size} no longer dating"
                    added += part.toComplete.map { "Dating: ${name(it)}" }.sorted()
                    removed += part.toUncomplete.map { "Dating: ${name(it)}" }.sorted()
                }
                ImportCategory.CRAFTING -> {
                    val learned = part.toComplete.count { it.startsWith(CraftingImportKey.LEARNED_PREFIX) }
                    val crafted = part.toComplete.size - learned
                    if (learned > 0) words += "+$learned learned"
                    if (crafted > 0) words += "+$crafted crafted"
                    if (part.toUncomplete.isNotEmpty()) words += "${part.toUncomplete.size} removed"
                    added = names(part.toComplete, farm.crafting).toMutableList()
                    removed = names(part.toUncomplete, farm.crafting).toMutableList()
                }
                ImportCategory.SHIPPED, ImportCategory.SECRET_NOTES, ImportCategory.MASTERY -> {
                    val (state, addedWords) =
                        when (category) {
                            ImportCategory.SHIPPED -> farm.shipped to { n: Int -> "+$n shipped" }
                            ImportCategory.SECRET_NOTES -> farm.secretNotes to { n: Int -> "+$n found" }
                            else -> farm.mastery to { n: Int -> "+$n claimed" }
                        }
                    words = counts(addedWords)
                    added = names(part.toComplete, state).toMutableList()
                    removed = names(part.toUncomplete, state).toMutableList()
                }
                ImportCategory.MONSTERS -> {
                    fun goal(id: String): String = farm.monsters.known[id] ?: id
                    var goals = 0
                    for (change in part.changed) {
                        if (change !is FarmImportChange.Kills) continue
                        goals += 1
                        if (change.to > 0) {
                            added += "${goal(change.goalId)}: ${plural(change.to, "kill", "kills")}"
                        } else {
                            removed += "${goal(change.goalId)}: kills"
                        }
                    }
                    if (goals > 0) words += plural(goals, "goal's kills changed", "goals' kills changed")
                }
            }
            return Category(
                id = category,
                title = "${title(category)}: ${words.joinToString(", ")}",
                added = added,
                removed = removed,
            )
        }

        // Words

        /** "Summer 17, Year 3". iOS `date(_:)` (210-212). */
        fun date(date: SaveFarmDate): String =
            "${date.season.raw.replaceFirstChar { it.uppercaseChar() }} ${date.day}, Year ${date.year}"

        /** iOS `farmType(_:)` (214-226). */
        fun farmType(type: SaveFarmType?): String =
            when (type) {
                SaveFarmType.STANDARD -> "Standard"
                SaveFarmType.RIVERLAND -> "Riverland"
                SaveFarmType.FOREST -> "Forest"
                SaveFarmType.HILL_TOP -> "Hill-top"
                SaveFarmType.WILDERNESS -> "Wilderness"
                SaveFarmType.FOUR_CORNERS -> "Four Corners"
                SaveFarmType.BEACH -> "Beach"
                SaveFarmType.MEADOWLANDS -> "Meadowlands"
                null -> "Not one the app knows"
            }

        /** iOS `warning(_:)` (278-287). */
        fun warning(warning: SaveParseWarning): String =
            when (warning) {
                is SaveParseWarning.UnrecognisedFarmType ->
                    "This save's farm type (${warning.raw}) isn't one the app knows, so your farm type is left as it is."
                is SaveParseWarning.SaveGameInfoMismatch ->
                    "The SaveGameInfo file names ${warning.saveGameInfoName} but the farm file names " +
                        "${warning.farmFileName}; the farm file is used."
                is SaveParseWarning.MissingSection ->
                    "${sectionName(warning.section)} isn't in this save, so the app leaves it as it is."
            }

        /** iOS `sectionName(_:)` (289-306): an unknown section reads as it is. */
        private fun sectionName(section: String): String =
            when (section) {
                "CommunityCenter", "bundleData", "bundles" -> "Community Center bundles"
                "LibraryMuseum", "museumPieces" -> "Museum donations"
                "fishCaught" -> "Fish caught"
                "recipesCooked" -> "Dishes cooked"
                "friendshipData" -> "Friendship"
                "mailReceived" -> "Joja membership"
                "cookingRecipes" -> "Cooking recipes"
                "craftingRecipes" -> "Crafting recipes"
                "basicShipped" -> "Items shipped"
                "goldenWalnutsFound", "collectedNutTracker" -> "Golden walnuts"
                "secretNotesSeen" -> "Secret notes"
                "specificMonstersKilled" -> "Monster kills"
                "achievements" -> "Achievements"
                else -> section
            }

        /**
         * An unmapped entry by name. iOS `displayName(unmapped:itemName:)` (312-325): a remixed bundle's entry
         * ([REMIXED_BUNDLES_NOTE]) as it is, first; a save item id through [itemName], else its id spelled out
         * (`(O)RiverJelly` → "River Jelly", `(O)126` → "Item 126"); a snapshot key `<field>:<raw>` by its raw part; a
         * villager name or "Secret Note #7" as it is.
         */
        fun displayName(
            unmapped: String,
            itemName: (String) -> String?,
        ): String {
            if (unmapped.startsWith(REMIXED_BUNDLES_NOTE)) return unmapped
            itemName(unmapped)?.let { return it }
            var raw = unmapped
            val colon = raw.indexOf(':')
            if (!raw.startsWith("(") && colon >= 0) {
                raw = raw.substring(colon + 1)
                itemName(raw)?.let { return it }
            }
            val close = raw.indexOf(')')
            if (raw.startsWith("(") && close >= 0) raw = raw.substring(close + 1)
            if (raw.isNotEmpty() && raw.codePoints().allMatch(::isNumber)) return "Item $raw"
            return spelledOut(raw)
        }

        /**
         * "MossSoup" → "Moss Soup", "StrangeDoll1" → "Strange Doll 1"; a name with spaces stays as it is. iOS
         * `spelledOut` (328-341), by code point where Swift walks characters (the game's ids are ASCII).
         */
        fun spelledOut(id: String): String {
            if (id.contains(" ")) return id
            val result = StringBuilder()
            var previous: Int? = null
            for (character in id.codePoints().toArray()) {
                val before = previous
                if (before != null &&
                    (
                        (Character.isUpperCase(character) && Character.isLowerCase(before)) ||
                            (isNumber(character) && Character.isLetter(before))
                    )
                ) {
                    result.append(' ')
                }
                result.appendCodePoint(character)
                previous = character
            }
            return result.toString()
        }

        /** Swift `Character.isNumber`, by code point: any number category (Nd, Nl, No). */
        private fun isNumber(codePoint: Int): Boolean =
            when (Character.getType(codePoint).toByte()) {
                Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
                else -> false
            }

        /** English plurals as iOS's String Catalog has them: the singular only for exactly 1. */
        private fun plural(
            count: Int,
            one: String,
            other: String,
        ): String = "$count ${if (count == 1) one else other}"
    }
}

/**
 * "Where are my saves?": where each platform keeps its saves (Stardew Valley Wiki, "Saves"), and the consoles' limit.
 * iOS `SaveImportHelp` (`SaveImportHelp.swift`, 1-39), verbatim (the iPhone words included; alpha fence, no copy edits).
 */
object SaveImportHelp {
    const val TITLE: String = "Where are my saves?"

    data class Location(
        val platform: String,
        val path: String,
    )

    const val INTRO: String =
        "Each save is a folder named like Farmer_123456789. Copy it to your iPhone (for example with AirDrop or " +
            "iCloud Drive), then choose that folder here."

    val locations: List<Location> =
        listOf(
            Location(platform = "Windows", path = "%appdata%\\StardewValley\\Saves"),
            Location(platform = "Mac", path = "~/.config/StardewValley/Saves"),
            Location(
                platform = "Android",
                path =
                    "Android/data/com.chucklefish.stardewvalley/files/Saves (on Android 11 and later you may need a " +
                        "computer to reach this folder)",
            ),
            Location(platform = "iPhone and iPad", path = "Files → On My iPhone → Stardew Valley"),
        )

    const val CONSOLES: String =
        "Switch, PlayStation and Xbox saves can't be exported without third-party tools, so they aren't supported."

    /** One line per location, as the sheet reads them. */
    val lines: List<String> get() = locations.map { "${it.platform}: ${it.path}" }
}
