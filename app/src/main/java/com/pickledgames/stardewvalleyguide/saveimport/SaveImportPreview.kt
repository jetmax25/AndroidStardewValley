package com.pickledgames.stardewvalleyguide.saveimport

import com.pickledgames.stardewvalleyguide.l10n.L10n
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.l10n.trn
import com.pickledgames.stardewvalleyguide.l10n.trnc

// The import preview's words and the "Where are my saves?" help text. iOS `SaveImportPreview.swift` and
// `SaveImportHelp.swift` (`Packages/SaveImportFeature/Sources/SaveImportFeature/` at `034ccf35`), and the three
// category-row words of `SaveImportViews.swift` (`showTitle`, `hideTitle`, "Removed: …"). Pure Kotlin, no `Context`:
// the English is iOS's, verbatim, with the English plural variations of iOS's String Catalog
// (`scripts/add_plural_variations.rb`), and each is the key it is translated by (ASV-667). The co-op player rows (`players`,
// `player`, `skippedWarnings`, `playersSummary`, `PLAYERS_TITLE`) are ASV-487's.

/**
 * What a [SaveImportPreview] is made from. A preview is words in one language, so the model keeps this and never the
 * preview: [preview] is made again when the language changes.
 */
class SaveImportPreviewSource(
    private val snapshot: SaveSnapshot,
    private val diff: FarmImportDiff,
    private val farm: CurrentFarmState,
    private val itemName: (String) -> String?,
    private val farmhands: List<FarmhandImport> = emptyList(),
) {
    private data class Drawn(val language: String, val pseudo: Boolean, val preview: SaveImportPreview)

    @Volatile private var drawn: Drawn? = null

    /** The preview in the installed language. */
    val preview: SaveImportPreview
        get() {
            val language = L10n.language
            val pseudo = L10n.pseudo
            drawn?.let { if (it.language == language && it.pseudo == pseudo) return it.preview }
            val made = SaveImportPreview.make(snapshot, diff, farm, itemName, farmhands)
            drawn = Drawn(language, pseudo, made)
            return made
        }
}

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
        val NOT_TRACKED_TITLE: String get() = tr("Not tracked by the app yet")

        /** The Players card's title. iOS `playersTitle` (47). */
        val PLAYERS_TITLE: String get() = tr("Players")

        /** The host row's [Player.id]. iOS `"host"` (69). */
        const val HOST_ID: String = "host"
        val NOT_TRACKED_NOTE: String
            get() = tr(
                "These are in your save, but the app has no checklist entry for them yet. Nothing is wrong with your save.",
            )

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
                        tr("Farmer: %@", header.farmerName),
                        tr("Farm: %@", header.farmName),
                        tr("Date: %@", date(SaveFarmDate(day = header.day, season = header.season, year = header.year))),
                        tr("Farm type: %@", farmType(header.farmType)),
                        tr("Game version: %@", header.gameVersion),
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
                        listOf(Player(HOST_ID, tr("%@: host", header.farmerName), isToggleable = false)) + farmhands.map(::player)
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
            val counted = trn(changes, "%lld change", "%lld changes")
            val id = farmhand.uniqueMultiplayerId
            return when (val status = farmhand.status) {
                FarmhandImport.Status.New -> Player(id, tr("%@: new player, %@", farmhand.name, counted), isToggleable = true)
                is FarmhandImport.Status.Existing -> {
                    val who =
                        if (status.name == farmhand.name || status.name.isEmpty()) "" else tr(" (%@ in the app)", status.name)
                    val title =
                        if (farmhand.writes) {
                            tr("%@%@: %@", farmhand.name, who, counted)
                        } else {
                            tr("%@%@: already up to date", farmhand.name, who)
                        }
                    Player(id, title, isToggleable = farmhand.writes)
                }
                FarmhandImport.Status.Removed ->
                    Player(id, tr("%@: removed from this farm, so not imported", farmhand.name), isToggleable = false)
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
                            tr("The farmhand %@ has no player id in this save, so they aren't imported.", slot.name)
                        SaveSkippedFarmhand.Reason.DUPLICATE_ID ->
                            tr("The farmhand %@ has the same player id as another player, so they're read once.", slot.name)
                    }
                }
            val overLimit = skipped.any { it.reason == SaveSkippedFarmhand.Reason.OVER_LIMIT }
            return if (overLimit) {
                lines + tr("Only the first %lld farmhands in this save are imported.", SaveSnapshot.FARMHAND_LIMIT)
            } else {
                lines
            }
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
                    if (new > 0) add(tr("%lld new", new))
                    if (updated > 0) add(tr("%lld updated", updated))
                }
            return listOf(tr("Players: %@", parts.joinToString(", ")))
        }

        // Categories

        /** iOS `title(_:)` (80-95). */
        fun title(category: ImportCategory): String =
            when (category) {
                ImportCategory.DATE -> tr("Date")
                ImportCategory.FARM_TYPE -> tr("Farm type")
                ImportCategory.COMMUNITY_CENTER -> tr("Community Center")
                ImportCategory.MUSEUM -> tr("Museum")
                ImportCategory.FISH -> tr("Fish")
                ImportCategory.COOKING -> tr("Cooking")
                ImportCategory.FRIENDSHIP -> tr("Friendship")
                ImportCategory.CRAFTING -> tr("Crafting")
                ImportCategory.SHIPPED -> trc("SaveImportFeature", "Shipped")
                ImportCategory.SECRET_NOTES -> tr("Secret notes")
                ImportCategory.MONSTERS -> tr("Monster goals")
                ImportCategory.MASTERY -> tr("Mastery")
            }

        /** Gate G1's words, verbatim. iOS `information(_:)` (98-105). */
        fun information(row: ImportInformation): Information =
            when (row) {
                is ImportInformation.Walnuts ->
                    Information(id = "walnuts", text = tr("Golden walnuts found: %lld — not tracked per location yet", row.found))
                is ImportInformation.Achievements ->
                    Information(id = "achievements", text = tr("Achievements: %lld — not mapped yet", row.count))
            }

        /** The row's "Show N changes (Museum)" button; "1 change" is the catalog's English plural. iOS `showTitle`. */
        fun showTitle(category: Category): String =
            trn(category.itemCount, "Show %lld change (%@)", "Show %lld changes (%@)", category.itemCount, title(category.id))

        /** iOS `SaveImportCategoryView.hideTitle`. */
        fun hideTitle(category: Category): String = tr("Hide changes (%@)", title(category.id))

        /** One un-check under an expanded row. iOS `SaveImportCategoryView` ("Removed: \(name)"). */
        fun removedLine(name: String): String = tr("Removed: %@", name)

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
                if (part.toUncomplete.isNotEmpty()) words += tr("%lld removed", part.toUncomplete.size)
                return words
            }
            var words = mutableListOf<String>()
            var added = mutableListOf<String>()
            var removed = mutableListOf<String>()
            when (category) {
                ImportCategory.DATE, ImportCategory.FARM_TYPE ->
                    for (change in part.changed) {
                        if (change is FarmImportChange.Date) words += tr("%@ → %@", date(change.from), date(change.to))
                        if (change is FarmImportChange.FarmType) words += tr("%@ → %@", farmType(change.from), farmType(change.to))
                    }
                ImportCategory.MUSEUM, ImportCategory.FISH, ImportCategory.COOKING, ImportCategory.COMMUNITY_CENTER -> {
                    val (state, addedWords) =
                        when (category) {
                            ImportCategory.MUSEUM -> farm.museum to { n: Int -> tr("+%lld donated", n) }
                            ImportCategory.FISH -> farm.fish to { n: Int -> tr("+%lld caught", n) }
                            ImportCategory.COOKING -> farm.cooking to { n: Int -> tr("+%lld cooked", n) }
                            else -> farm.communityCenter to { n: Int -> trn(n, "+%lld bundle item", "+%lld bundle items") }
                        }
                    words = counts(addedWords)
                    added = names(part.toComplete, state).toMutableList()
                    removed = names(part.toUncomplete, state).toMutableList()
                    for (change in part.changed) {
                        if (change is FarmImportChange.Route) {
                            words += if (change.toJoja) tr("route: Joja") else tr("route: Community Center")
                        }
                        if (change is FarmImportChange.RemixedBundles) {
                            words += if (change.to) tr("remixed bundles on") else tr("remixed bundles off")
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
                                    words += tr("spouse: %@", name(to))
                                    added += tr("Spouse: %@", name(to))
                                } else {
                                    words += tr("spouse cleared")
                                    removed += tr("Spouse: %@", change.from?.let(::name) ?: "")
                                }
                            }
                            is FarmImportChange.Hearts -> {
                                hearts += 1
                                val to = change.to
                                if (to != null) {
                                    added += trnc(
                                        "SaveImportFeature", to, "%@: %lld heart", "%@: %lld hearts",
                                        name(change.villagerId), to,
                                    )
                                } else {
                                    removed += tr("%@: hearts", name(change.villagerId))
                                }
                            }
                            else -> Unit
                        }
                    }
                    if (hearts > 0) words += trn(hearts, "%lld villager's hearts changed", "%lld villagers' hearts changed")
                    if (part.toComplete.isNotEmpty()) words += tr("+%lld dating", part.toComplete.size)
                    if (part.toUncomplete.isNotEmpty()) words += tr("%lld no longer dating", part.toUncomplete.size)
                    added += part.toComplete.map { tr("Dating: %@", name(it)) }.sorted()
                    removed += part.toUncomplete.map { tr("Dating: %@", name(it)) }.sorted()
                }
                ImportCategory.CRAFTING -> {
                    val learned = part.toComplete.count { it.startsWith(CraftingImportKey.LEARNED_PREFIX) }
                    val crafted = part.toComplete.size - learned
                    if (learned > 0) words += tr("+%lld learned", learned)
                    if (crafted > 0) words += tr("+%lld crafted", crafted)
                    if (part.toUncomplete.isNotEmpty()) words += tr("%lld removed", part.toUncomplete.size)
                    added = recipeNames(part.toComplete, farm.crafting).toMutableList()
                    removed = recipeNames(part.toUncomplete, farm.crafting).toMutableList()
                }
                ImportCategory.SHIPPED, ImportCategory.SECRET_NOTES, ImportCategory.MASTERY -> {
                    val (state, addedWords) =
                        when (category) {
                            ImportCategory.SHIPPED -> farm.shipped to { n: Int -> tr("+%lld shipped", n) }
                            ImportCategory.SECRET_NOTES -> farm.secretNotes to { n: Int -> tr("+%lld found", n) }
                            else -> farm.mastery to { n: Int -> tr("+%lld claimed", n) }
                        }
                    words = counts(addedWords)
                    added = names(part.toComplete, state).map(::noteName).toMutableList()
                    removed = names(part.toUncomplete, state).map(::noteName).toMutableList()
                }
                ImportCategory.MONSTERS -> {
                    fun goal(id: String): String = farm.monsters.known[id] ?: id
                    var goals = 0
                    for (change in part.changed) {
                        if (change !is FarmImportChange.Kills) continue
                        goals += 1
                        if (change.to > 0) {
                            added += trn(change.to, "%@: %lld kill", "%@: %lld kills", goal(change.goalId), change.to)
                        } else {
                            removed += tr("%@: kills", goal(change.goalId))
                        }
                    }
                    if (goals > 0) words += trn(goals, "%lld goal's kills changed", "%lld goals' kills changed")
                }
            }
            return Category(
                id = category,
                title = trc("SaveImportFeature", "%@: %@", title(category), words.joinToString(", ")),
                added = added,
                removed = removed,
            )
        }

        /** A Secret Note's English name ("Secret Note #7") translated; any other name as it is. */
        private fun noteName(name: String): String =
            if (name.startsWith(SECRET_NOTE_UNMAPPED_PREFIX)) {
                tr("Secret Note #%@", name.removePrefix(SECRET_NOTE_UNMAPPED_PREFIX))
            } else {
                name
            }

        /**
         * Crafting's names, translated here: the empty farm's "Learned: Chest" and "Crafted: Chest" are written in
         * English (`SaveImportKeys`), iOS's keys (`SaveImportMapping+Pipeline.swift:138-139`).
         */
        private fun recipeNames(
            keys: Set<String>,
            state: CategoryState,
        ): List<String> =
            keys.map { key ->
                val name = state.known[key] ?: key
                when {
                    name.startsWith(SaveImportKeys.LEARNED_NAME_PREFIX) ->
                        tr("Learned: %@", name.removePrefix(SaveImportKeys.LEARNED_NAME_PREFIX))
                    name.startsWith(SaveImportKeys.CRAFTED_NAME_PREFIX) ->
                        tr("Crafted: %@", name.removePrefix(SaveImportKeys.CRAFTED_NAME_PREFIX))
                    else -> name
                }
            }.sorted()

        // Words

        /** "Summer 17, Year 3". iOS `date(_:)` (210-212). */
        fun date(date: SaveFarmDate): String =
            tr("%@ %lld, Year %lld", date.season.raw.replaceFirstChar { it.uppercaseChar() }, date.day, date.year)

        /** iOS `farmType(_:)` (214-226). */
        fun farmType(type: SaveFarmType?): String =
            when (type) {
                SaveFarmType.STANDARD -> tr("Standard")
                SaveFarmType.RIVERLAND -> tr("Riverland")
                SaveFarmType.FOREST -> tr("Forest")
                SaveFarmType.HILL_TOP -> tr("Hill-top")
                SaveFarmType.WILDERNESS -> tr("Wilderness")
                SaveFarmType.FOUR_CORNERS -> tr("Four Corners")
                SaveFarmType.BEACH -> tr("Beach")
                SaveFarmType.MEADOWLANDS -> tr("Meadowlands")
                null -> tr("Not one the app knows")
            }

        /** iOS `warning(_:)` (278-287). */
        fun warning(warning: SaveParseWarning): String =
            when (warning) {
                is SaveParseWarning.UnrecognisedFarmType ->
                    tr("This save's farm type (%@) isn't one the app knows, so your farm type is left as it is.", warning.raw)
                is SaveParseWarning.SaveGameInfoMismatch ->
                    tr(
                        "The SaveGameInfo file names %@ but the farm file names %@; the farm file is used.",
                        warning.saveGameInfoName,
                        warning.farmFileName,
                    )
                is SaveParseWarning.MissingSection ->
                    tr("%@ isn't in this save, so the app leaves it as it is.", sectionName(warning.section))
            }

        /** iOS `sectionName(_:)` (289-306): an unknown section reads as it is. */
        private fun sectionName(section: String): String =
            when (section) {
                "CommunityCenter", "bundleData", "bundles" -> tr("Community Center bundles")
                "LibraryMuseum", "museumPieces" -> tr("Museum donations")
                "fishCaught" -> tr("Fish caught")
                "recipesCooked" -> tr("Dishes cooked")
                "friendshipData" -> tr("Friendship")
                "mailReceived" -> tr("Joja membership")
                "cookingRecipes" -> tr("Cooking recipes")
                "craftingRecipes" -> tr("Crafting recipes")
                "basicShipped" -> tr("Items shipped")
                "goldenWalnutsFound", "collectedNutTracker" -> tr("Golden walnuts")
                "secretNotesSeen" -> tr("Secret notes")
                "specificMonstersKilled" -> tr("Monster kills")
                "achievements" -> tr("Achievements")
                else -> section
            }

        /**
         * An unmapped entry by name. iOS `displayName(unmapped:itemName:)` (312-325): a remixed bundle's entry
         * ([REMIXED_BUNDLES_NOTE]) as it is, first; a save item id through [itemName], else its id spelled out
         * (`(O)RiverJelly` → "River Jelly", `(O)126` → "Item 126"); a snapshot key `<field>:<raw>` by its raw part; a
         * villager name as it is. The remixed note and "Secret Note #7" are matched by their English and translated here.
         */
        fun displayName(
            unmapped: String,
            itemName: (String) -> String?,
        ): String {
            if (unmapped.startsWith(REMIXED_BUNDLES_NOTE)) {
                val note = tr("Remixed bundles aren't imported yet")
                val bundle = unmapped.removePrefix("$REMIXED_BUNDLES_NOTE: ")
                return if (bundle == unmapped) {
                    note + unmapped.removePrefix(REMIXED_BUNDLES_NOTE)
                } else {
                    trc("SaveImportFeature", "%@: %@", note, bundle)
                }
            }
            itemName(unmapped)?.let { return it }
            if (unmapped.startsWith(SECRET_NOTE_UNMAPPED_PREFIX)) {
                return tr("Secret Note #%@", unmapped.removePrefix(SECRET_NOTE_UNMAPPED_PREFIX))
            }
            var raw = unmapped
            val colon = raw.indexOf(':')
            if (!raw.startsWith("(") && colon >= 0) {
                raw = raw.substring(colon + 1)
                itemName(raw)?.let { return it }
            }
            val close = raw.indexOf(')')
            if (raw.startsWith("(") && close >= 0) raw = raw.substring(close + 1)
            if (raw.isNotEmpty() && raw.codePoints().allMatch(::isNumber)) return tr("Item %@", raw)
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
    }
}

/**
 * "Where are my saves?": where each platform keeps its saves (Stardew Valley Wiki, "Saves"), and the consoles' limit.
 * iOS `SaveImportHelp` (`SaveImportHelp.swift`, 1-39), verbatim in English (the iPhone words included: ASV-673 changes
 * them). The other languages say the Android words (`i18n/android/saveimport.json`).
 */
object SaveImportHelp {
    val TITLE: String get() = tr("Where are my saves?")

    data class Location(
        val platform: String,
        val path: String,
    )

    val INTRO: String
        get() = tr(
            "Each save is a folder named like Farmer_123456789. Copy it to your iPhone (for example with AirDrop or iCloud Drive), then choose that folder here.",
        )

    val locations: List<Location>
        get() = listOf(
            Location(platform = "Windows", path = "%appdata%\\StardewValley\\Saves"),
            Location(platform = "Mac", path = "~/.config/StardewValley/Saves"),
            Location(
                platform = "Android",
                path = tr(
                    "Android/data/com.chucklefish.stardewvalley/files/Saves (on Android 11 and later you may need a computer to reach this folder)",
                ),
            ),
            Location(platform = tr("iPhone and iPad"), path = tr("Files → On My iPhone → Stardew Valley")),
        )

    val CONSOLES: String
        get() = tr("Switch, PlayStation and Xbox saves can't be exported without third-party tools, so they aren't supported.")

    /** One line per location, as the sheet reads them. */
    val lines: List<String> get() = locations.map { "${it.platform}: ${it.path}" }
}
