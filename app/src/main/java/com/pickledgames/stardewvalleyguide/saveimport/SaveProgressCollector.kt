package com.pickledgames.stardewvalleyguide.saveimport

import java.util.EnumMap
import java.util.EnumSet

/**
 * Collects every player's progress sections and the world's during the header pass (iOS `SaveProgressCollector`,
 * `Packages/SaveImport/Sources/SaveImport/SaveProgressCollector.swift` at `034ccf35`; SVG-407, SVG-466).
 *
 * The player sections are read relative to a **player root** ([playerRoot]), so the same readers run on the host
 * (`SaveGame/player`) and on each farmhand: 1.6 `SaveGame/farmhands/Farmer`, and a pre-1.6 cabin's
 * `…/indoors/farmhand`. A farmhand has the same children as `<player>`. At most [SaveSnapshot.FARMHAND_LIMIT] farmhand
 * roots are read in full; a root past it keeps only its name ([Player.isCapped]), and only the first
 * [MAX_OVER_LIMIT_LISTED] of those are kept at all. World sections stay anchored at the root and are
 * read once: `SaveGame/bundleData`, `SaveGame/collectedNutTracker`, the `CommunityCenter` and `LibraryMuseum`
 * locations (told apart by their `type` attribute, compared by local name: `xsi:type` on PC, `p3:type` on mobile), and
 * `goldenWalnutsFound`, whose parent changed across versions, so the first element of that name at any depth outside
 * a farmhand is read. A `CommunityCenter` interior nested under a building never counts.
 *
 * A section the file lacks is a [SaveParseWarning.MissingSection] (in [Section] order, the first 15 only) and its
 * value stays empty; a section present but empty is no warning. A key or value the snapshot cannot use goes to
 * [SaveSnapshot.unmappedKeys] as `<field>:<raw>`. On a repeated key the last entry wins, as iOS's dictionaries.
 *
 * Numbers are read as Swift's `Int(text)` reads them ([swiftInt]: an optional sign and ASCII digits, 64-bit). The
 * snapshot's counts are Kotlin `Int`s, so a count past the `Int` range (a `uint` stat over 2^31) is clamped to it;
 * an id past it (a secret note, an achievement, a bundle index) is unmapped (iOS keeps the 64-bit value; ticket
 * Decisions).
 */
internal class SaveProgressCollector : SaveXmlEventSink {
    /** The order is the order of the missing-section warnings; the last four are read when present, never warned about. */
    enum class Section(val raw: String) {
        COMMUNITY_CENTER("CommunityCenter"),
        LIBRARY_MUSEUM("LibraryMuseum"),
        BUNDLE_DATA("bundleData"),
        MAIL_RECEIVED("mailReceived"),
        FISH_CAUGHT("fishCaught"),
        COOKING_RECIPES("cookingRecipes"),
        RECIPES_COOKED("recipesCooked"),
        CRAFTING_RECIPES("craftingRecipes"),
        BASIC_SHIPPED("basicShipped"),
        GOLDEN_WALNUTS_FOUND("goldenWalnutsFound"),
        COLLECTED_NUT_TRACKER("collectedNutTracker"),
        SECRET_NOTES_SEEN("secretNotesSeen"),
        FRIENDSHIP_DATA("friendshipData"),
        SPECIFIC_MONSTERS_KILLED("specificMonstersKilled"),
        ACHIEVEMENTS("achievements"),
        BUNDLES("bundles"),
        AREAS_COMPLETE("areasComplete"),
        MUSEUM_PIECES("museumPieces"),
        STAT_VALUES("Values"),
    }

    /**
     * What the snapshot reads of one `<item>`: iOS keeps every leaf's text by its path inside the item (`key/int`,
     * `value/ArrayOfInt/int`); Android keeps only the leaves a rule reads (ticket Decisions, review of #267), so a
     * crafted item with many distinct leaves costs no memory. Read in document order.
     */
    class Item {
        /** The first leaf under `key` (iOS `key(_:)`: the first path with the prefix `key/`). */
        var key: String? = null

        /** The first leaf that is `value` or under it (iOS `value(_:)` without a path). */
        var value: String? = null

        /** Every leaf at one of [VALUE_PATHS], by its path under `value` (iOS `item["value/<path>"]`). */
        val paths: MutableMap<String, MutableList<String>> = HashMap()
    }

    /** The sections read for one owner (the world, or one player). */
    class Sections {
        val seen: MutableSet<Section> = EnumSet.noneOf(Section::class.java)
        val list: MutableMap<Section, MutableList<String>> = EnumMap(Section::class.java)
        val items: MutableMap<Section, MutableList<Item>> = EnumMap(Section::class.java)
    }

    /** One player root and what was read under it. */
    class Player(
        val isHost: Boolean,
        /** Past the farmhand limit: only its name and id are read. Never true for the host. */
        val isCapped: Boolean,
    ) {
        /** Null on a capped farmhand (Android only): a flood of farmhand roots allocates no section storage. */
        val sections: Sections? = if (isCapped) null else Sections()
        var name: String? = null
        var uniqueMultiplayerId: String? = null
    }

    private val world = Sections()
    private var host: Player? = null

    /**
     * The farmhand roots kept, in document order: the first [SaveSnapshot.FARMHAND_LIMIT] in full, then at most
     * [MAX_OVER_LIMIT_LISTED] capped ones. Roots past that are read over and not kept.
     */
    private val farmhands = ArrayList<Player>()

    /** For tests: the farmhand roots kept, and how many of them hold section storage. */
    internal val keptFarmhandCount: Int get() = farmhands.size
    internal val farmhandSectionsCount: Int get() = farmhands.count { it.sections != null }

    /** The player root being read, and its stack depth. */
    private var player: Player? = null
    private var playerDepth = 0

    /** A direct `name` / `UniqueMultiplayerID` child of the player root being read. */
    private var playerField: String? = null

    private var locationType: String? = null

    /** The section being read, the stack depth of its element, and whose it is. */
    private var section: Section? = null
    private var sectionDepth = 0
    private var sectionOwner: Sections? = null
    private var readingWalnuts = false
    private val buffer = StringBuilder()
    private var lastStartedDepth = -1
    private var item = Item()
    private var walnuts: String? = null

    /** The entries kept so far ([keep]): at most [MAX_KEPT_ENTRIES]. */
    private var kept = 0

    /** For tests: the items, list entries and item leaves this read has kept. */
    internal val keptEntryCount: Int get() = kept

    override fun didStart(stack: List<String>, attributes: SaveXmlAttributes) {
        val depth = stack.size
        lastStartedDepth = depth
        buffer.setLength(0)
        val name = stack[depth - 1]
        if (walnuts == null && !readingWalnuts && player?.isHost != false && name == "goldenWalnutsFound") {
            readingWalnuts = true
        }

        if (section != null) {
            if (depth == sectionDepth + 1 && name == "item") item = Item()
            return
        }
        val current = player
        if (current != null) {
            if (depth == playerDepth + 1 && (name == "name" || name == "UniqueMultiplayerID")) playerField = name
            if (depth > playerDepth + 2) return
            val own = current.sections ?: return // a capped farmhand: nothing but its name and id
            val found = (if (depth == playerDepth + 1) PLAYER_SECTIONS[name] else null)
                ?: (if (depth == playerDepth + 2 && stack[playerDepth] == "stats") STATS_SECTIONS[name] else null)
                ?: return
            begin(found, depth, own)
            return
        }
        val isHost = playerRoot(stack)
        if (isHost != null) {
            val started = Player(isHost = isHost, isCapped = !isHost && farmhands.size >= SaveSnapshot.FARMHAND_LIMIT)
            if (isHost) {
                host = host ?: started
            } else if (farmhands.size < SaveSnapshot.FARMHAND_LIMIT + MAX_OVER_LIMIT_LISTED) {
                // Android only: iOS appends every farmhand root (SaveProgressCollector.swift:126).
                farmhands += started
            }
            player = started
            playerDepth = depth
            return
        }
        if (depth == 3 && stack[1] == "locations" && stack[2] == "GameLocation" && stack[0] == "SaveGame") {
            // The one attribute read: by local name, as iOS; SaveXmlAttributes bounds the names fetched per read.
            locationType = attributes.value("type")
            if (locationType == "CommunityCenter") world.seen += Section.COMMUNITY_CENTER
            if (locationType == "LibraryMuseum") world.seen += Section.LIBRARY_MUSEUM
            return
        }
        var found: Section? = null
        if (depth == 4 && stack[0] == "SaveGame" && stack[1] == "locations" && stack[2] == "GameLocation") {
            if (locationType == "CommunityCenter") found = COMMUNITY_CENTER_SECTIONS[name]
            if (locationType == "LibraryMuseum") found = MUSEUM_SECTIONS[name]
        } else if (depth == 2 && stack[0] == "SaveGame") {
            found = ROOT_SECTIONS[name]
        }
        if (found != null) begin(found, depth, world)
    }

    private fun begin(found: Section, depth: Int, owner: Sections) {
        section = found
        sectionDepth = depth
        sectionOwner = owner
        owner.seen += found
    }

    override fun characters(text: String) {
        if (section != null || readingWalnuts || playerField != null) buffer.append(text)
    }

    override fun didEnd(stack: List<String>) {
        val depth = stack.size
        val isLeaf = depth == lastStartedDepth
        lastStartedDepth = -1
        if (readingWalnuts && stack[depth - 1] == "goldenWalnutsFound") {
            readingWalnuts = false
            walnuts = buffer.toString().trim()
            world.seen += Section.GOLDEN_WALNUTS_FOUND
        }
        val field = playerField
        val current = player
        if (field != null && current != null && depth == playerDepth + 1) {
            val text = buffer.toString().trim()
            if (field == "name") {
                current.name = current.name ?: text
            } else {
                current.uniqueMultiplayerId = current.uniqueMultiplayerId ?: text
            }
            playerField = null
        }
        if (current != null && section == null && depth == playerDepth) {
            player = null
            return
        }
        if (depth == 3 && section == null && player == null && stack[1] == "locations" && stack[2] == "GameLocation") {
            locationType = null
        }
        val reading = section ?: return
        val owner = sectionOwner ?: return
        if (depth == sectionDepth) {
            section = null
            sectionOwner = null
            return
        }
        // Android only (review of #267): the text is read only at a leaf (the buffer then holds that leaf's text
        // alone), an item leaf only within MAX_ITEM_LEAF_DEPTH, and kept only when a rule reads it (recordItemLeaf);
        // no path is joined. With SaveXmlReader.MAX_NAME_LENGTH, each element costs a bounded amount of work.
        if (depth == sectionDepth + 1) {
            if (stack[depth - 1] == "item") {
                keep()
                owner.items.getOrPut(reading) { mutableListOf() }.add(item)
            } else if (isLeaf) {
                keep()
                owner.list.getOrPut(reading) { mutableListOf() }.add(buffer.toString().trim())
            }
        } else if (isLeaf && depth - sectionDepth <= MAX_ITEM_LEAF_DEPTH && stack[sectionDepth] == "item") {
            recordItemLeaf(stack, depth)
        }
    }

    /** Keeps an item leaf a rule reads: the first under `key`, the first at or under `value`, and [VALUE_PATHS]. */
    private fun recordItemLeaf(stack: List<String>, depth: Int) {
        val parts = depth - sectionDepth - 1 // 1…3 names below `item`
        val first = stack[sectionDepth + 1]
        if (first == "key") {
            if (parts >= 2 && item.key == null) item.key = buffer.toString().trim()
            return
        }
        if (first != "value") return
        if (item.value == null) item.value = buffer.toString().trim()
        val path = when (parts) {
            2 -> VALUE_PATHS[stack[sectionDepth + 2]]
            3 -> (VALUE_PATHS[stack[sectionDepth + 2]] as? Map<*, *>)?.get(stack[sectionDepth + 3])
            else -> null
        }
        if (path is String) {
            keep()
            item.paths.getOrPut(path) { mutableListOf() }.add(buffer.toString().trim())
        }
    }

    /** Counts one more kept entry; past [MAX_KEPT_ENTRIES], the read is [SaveParseError.TooLarge]. */
    private fun keep() {
        if (++kept > MAX_KEPT_ENTRIES) throw SaveParseError.TooLarge
    }

    // Snapshot

    /**
     * The host's snapshot (world sections included), with every farmhand's on [SaveSnapshot.farmhands] and the
     * farmhand slots left out on [SaveSnapshot.skippedFarmhands] (iOS `snapshot(header:)`, 209-245).
     */
    fun snapshot(header: SaveHeader): SaveSnapshot {
        val imported = ArrayList<SaveFarmhand>()
        val skipped = ArrayList<SaveSkippedFarmhand>()
        val ids = hashSetOf(header.uniqueMultiplayerId)
        for (farmhand in farmhands) {
            val name = farmhand.name.orEmpty()
            val id = farmhand.uniqueMultiplayerId.orEmpty()
            val own = farmhand.sections
            val reason = when {
                own == null -> SaveSkippedFarmhand.Reason.OVER_LIMIT
                name.isEmpty() -> SaveSkippedFarmhand.Reason.BLANK_CABIN
                id.isEmpty() -> SaveSkippedFarmhand.Reason.NO_UNIQUE_MULTIPLAYER_ID
                id in ids -> SaveSkippedFarmhand.Reason.DUPLICATE_ID
                else -> null
            }
            if (own == null || reason != null) {
                skipped += SaveSkippedFarmhand(name, reason ?: SaveSkippedFarmhand.Reason.OVER_LIMIT)
                continue
            }
            ids += id
            val ownHeader = header.copy(farmerName = name, uniqueMultiplayerId = id, warnings = emptyList())
            imported += SaveFarmhand(name, id, build(ownHeader, listOf(own), walnuts = null, WARNED_PLAYER_SECTIONS))
        }
        return build(header, listOf(world, host?.sections ?: Sections()), walnuts, WARNED_SECTIONS)
            .copy(farmhands = imported, skippedFarmhands = skipped)
    }

    companion object {
        /**
         * The deepest item leaf recorded, in elements below the section: `item` plus a three-part path inside it. Every
         * path the snapshot reads fits (`item/value/Friendship/Points`, `item/value/ArrayOfInt/int`,
         * `item/value/ArrayOfBoolean/boolean`, `item/key/Vector2/X`). Android only, not iOS: a leaf nested deeper is
         * not read, so a key or value buried past it (`item/key/a/b/string`) counts for nothing (iOS would read it).
         * Since [recordItemLeaf] joins no path and keeps only the leaves a rule reads, the cap is a semantic guard,
         * not what keeps a read linear. It, the leaf-only text and [recordItemLeaf] hold under every player root, a
         * farmhand's too.
         */
        internal const val MAX_ITEM_LEAF_DEPTH = 4

        /**
         * The most farmhand roots past [SaveSnapshot.FARMHAND_LIMIT] kept and listed as
         * [SaveSkippedFarmhand.Reason.OVER_LIMIT]. Android only (ticket ASV-482 Decisions): iOS keeps every root
         * (`SaveProgressCollector.swift:126`), so a file of `<Farmer/>` elements costs it memory per element. iOS's
         * preview only asks whether any slot is over the limit (`SaveImportPreview.swift:261`), so the count past
         * this is never shown. 256 is four times the limit; the game's own player limit is 8.
         */
        internal const val MAX_OVER_LIMIT_LISTED = 256

        /**
         * The share of [MAX_KEPT_ENTRIES] for each player root read in full: about 5.5 times a late-game player's
         * 1,800 kept entries (review of #306).
         */
        internal const val MAX_KEPT_ENTRIES_PER_PLAYER = 10_000

        /**
         * The most entries one read keeps: every `item` of a section (`owner.items`), every leaf of a list section
         * (`owner.list`), and every [VALUE_PATHS] leaf of an item (`Item.paths`), counted together over the world and
         * every player; one more is [SaveParseError.TooLarge]. Android only, not iOS (ASV-548, BACKLOG 14.1.1): each
         * entry is a few dozen bytes of text in the save but a hundred or more of heap, so a crafted file of tiny
         * entries under [SaveXmlReader.MAX_FARM_BYTES] could still exhaust Android's heap.
         *
         * Measured (ASV-548): `pc16.farm.xml` and `mobile16.farm.xml` keep 96 entries each, the 10 MB fixture
         * (`SaveFixtures.tenMegabyteFarm`, pc16 plus filler locations) the same 96, and `coop16` (a host and two
         * farmhands) 101. A late-game player keeps about 1,800 (review of #306: mail, recipes, shipped items, stats,
         * friendships, monsters). So the ceiling is [MAX_KEPT_ENTRIES_PER_PLAYER] for each of the host and the
         * [SaveSnapshot.FARMHAND_LIMIT] farmhands read in full (the world's sections share it): a full 65-player save
         * of late-game players still reads, as iOS reads it (D1).
         *
         * Heap at the ceiling (review of #306, JVM, by the shape of the kept entries): empty `<a/>` list leaves, a
         * 2.6 MB file, 30 MB (about 46 bytes an entry); `<string>` leaves, 17.4 MB, 41 MB; empty `<item/>`s, 4.6 MB,
         * 51 MB; items with a key and a value, 37.5 MB, 113 MB (about 174 bytes an entry). So a read at the ceiling
         * can hold 30 to 113 MB: on a small heap (128 to 192 MB) it may still run out, and the model's
         * `OutOfMemoryError` catch, shown as [SaveParseError.TooLarge], is the backstop there.
         */
        internal const val MAX_KEPT_ENTRIES = MAX_KEPT_ENTRIES_PER_PLAYER * (SaveSnapshot.FARMHAND_LIMIT + 1)

        /**
         * The leaf paths under an item's `value` a rule reads beyond the first: a name maps to the path itself (`string`)
         * or to its child names (`ArrayOfInt` → `int` → `ArrayOfInt/int`).
         */
        private val VALUE_PATHS: Map<String, Any> = mapOf(
            "string" to "string",
            "ArrayOfInt" to mapOf("int" to "ArrayOfInt/int"),
            "ArrayOfBoolean" to mapOf("boolean" to "ArrayOfBoolean/boolean"),
            "Friendship" to mapOf(
                "Points" to "Friendship/Points",
                "Status" to "Friendship/Status",
                "RoommateMarriage" to "Friendship/RoommateMarriage",
            ),
        )

        /** Player sections by name, directly under the player root; [STATS_SECTIONS] are under its `stats`. */
        private val PLAYER_SECTIONS: Map<String, Section> = mapOf(
            "mailReceived" to Section.MAIL_RECEIVED,
            "fishCaught" to Section.FISH_CAUGHT,
            "cookingRecipes" to Section.COOKING_RECIPES,
            "recipesCooked" to Section.RECIPES_COOKED,
            "craftingRecipes" to Section.CRAFTING_RECIPES,
            "basicShipped" to Section.BASIC_SHIPPED,
            "secretNotesSeen" to Section.SECRET_NOTES_SEEN,
            "friendshipData" to Section.FRIENDSHIP_DATA,
            "achievements" to Section.ACHIEVEMENTS,
        )
        private val STATS_SECTIONS: Map<String, Section> = mapOf(
            "specificMonstersKilled" to Section.SPECIFIC_MONSTERS_KILLED,
            "Values" to Section.STAT_VALUES,
        )

        /** World sections directly under `SaveGame`, by name. */
        private val ROOT_SECTIONS: Map<String, Section> = mapOf(
            "bundleData" to Section.BUNDLE_DATA,
            "collectedNutTracker" to Section.COLLECTED_NUT_TRACKER,
        )
        private val COMMUNITY_CENTER_SECTIONS = mapOf("bundles" to Section.BUNDLES, "areasComplete" to Section.AREAS_COMPLETE)
        private val MUSEUM_SECTIONS = mapOf("museumPieces" to Section.MUSEUM_PIECES)

        /** The sections whose absence is a [SaveParseWarning.MissingSection], in warning order. */
        internal val WARNED_SECTIONS: List<Section> = Section.entries.take(15)

        /** The warned sections a player (not the world) holds: a farmhand's snapshot warns about these only. */
        private val WARNED_PLAYER_SECTIONS: List<Section> =
            WARNED_SECTIONS.filter { it in PLAYER_SECTIONS.values || it in STATS_SECTIONS.values }

        /**
         * true = the host's root (`SaveGame/player`), false = a farmhand's (1.6 `SaveGame/farmhands/Farmer`; before 1.6
         * its cabin's `farmhand`, `SaveGame/locations/…/indoors/farmhand`, e.g.
         * `Farm/buildings/Building/indoors[Cabin]/farmhand`), null = not a player root. iOS `playerRoot` (148-157).
         * Element names only, at fixed indexes: no path is joined and no attribute is read, so the check costs the
         * same at any depth.
         */
        internal fun playerRoot(stack: List<String>): Boolean? {
            val size = stack.size
            if (size < 2 || stack[0] != "SaveGame") return null
            if (size == 2 && stack[1] == "player") return true
            if (size == 3 && stack[1] == "farmhands" && stack[2] == "Farmer") return false
            if (size >= 4 && stack[1] == "locations" && stack[size - 1] == "farmhand" && stack[size - 2] == "indoors") {
                return false
            }
            return null
        }

        private val SWIFT_INT = Regex("[+-]?[0-9]+")

        /** Swift's `Int(text)`: an optional sign and ASCII digits, in the 64-bit range; anything else is null. */
        internal fun swiftInt(text: String): Long? = if (SWIFT_INT.matches(text)) text.toLongOrNull() else null

        /** A count: [swiftInt] clamped to Kotlin's `Int` range (Swift's `Int` is 64-bit). */
        private fun count(text: String?): Int? =
            text?.let(::swiftInt)?.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())?.toInt()

        /** An id: [swiftInt] inside Kotlin's `Int` range, else null. */
        private fun id(text: String): Int? =
            swiftInt(text)?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

        /**
         * One player's snapshot from [owners]' sections (their sections never overlap). [warned] = the sections whose
         * absence is a missing-section warning.
         */
        private fun build(
            header: SaveHeader,
            owners: List<Sections>,
            walnuts: String?,
            warned: List<Section>,
        ): SaveSnapshot {
            val list = EnumMap<Section, MutableList<String>>(Section::class.java)
            val items = EnumMap<Section, MutableList<Item>>(Section::class.java)
            val seen = EnumSet.noneOf(Section::class.java)
            for (owner in owners) {
                owner.list.forEach { (section, values) -> list.getOrPut(section) { mutableListOf() }.addAll(values) }
                owner.items.forEach { (section, values) -> items.getOrPut(section) { mutableListOf() }.addAll(values) }
                seen += owner.seen
            }
            val unmapped = HashSet<String>()

            /** Records [raw] as `<field>:<raw>`, the field being the section it came from. */
            fun unmap(section: Section, raw: String) {
                unmapped += "${section.raw}:$raw"
            }

            fun key(item: Item): String? = item.key

            fun value(item: Item, path: String? = null): String? =
                if (path != null) item.paths[path]?.firstOrNull() else item.value

            fun entries(section: Section): List<Item> = items[section].orEmpty()

            /** Item id → count (`fishCaught`, `recipesCooked`, `basicShipped`). */
            fun idCounts(section: Section, valuePath: String? = null): Map<String, Int> {
                val result = LinkedHashMap<String, Int>()
                for (entry in entries(section)) {
                    val raw = key(entry) ?: continue
                    val id = SaveItemId.normalise(raw)
                    val count = count(value(entry, valuePath))
                    if (id == null || count == null) {
                        unmap(section, raw)
                        continue
                    }
                    result[id] = count
                }
                return result
            }

            /** Name → count (`craftingRecipes`, `specificMonstersKilled`, stat `Values`). */
            fun nameCounts(section: Section): Map<String, Int> {
                val result = LinkedHashMap<String, Int>()
                for (entry in entries(section)) {
                    val name = key(entry) ?: continue
                    val count = count(value(entry))
                    if (count == null) {
                        unmap(section, name)
                        continue
                    }
                    result[name] = count
                }
                return result
            }

            fun ints(section: Section): Set<Int> =
                list[section].orEmpty().mapNotNullTo(LinkedHashSet()) { text ->
                    id(text) ?: run {
                        unmap(section, text)
                        null
                    }
                }

            val bundleDefinitions = LinkedHashMap<String, String>()
            val bundles = LinkedHashMap<Int, SaveBundleDefinition>()
            for (entry in entries(Section.BUNDLE_DATA)) {
                val raw = key(entry) ?: continue
                val definition = value(entry, "string") ?: continue
                bundleDefinitions[raw] = definition
                val parsed = SaveBundleDefinition.parse(raw, definition)
                if (parsed != null) bundles[parsed.index] = parsed else unmap(Section.BUNDLE_DATA, raw)
            }
            // Real saves size each flag array at 3 per slot (NetWorldState.SetBundleData) and a donation sets
            // flag[slot] (Bundle.cs), so the array is trimmed to the slot count when the definition parses: flag i =
            // slot i (iOS gate G4). The definitions are parsed first, so the trim sees them.
            val bundleProgress = LinkedHashMap<Int, List<Boolean>>()
            for (entry in entries(Section.BUNDLES)) {
                val raw = key(entry) ?: continue
                val index = id(raw)
                if (index == null) {
                    unmap(Section.BUNDLES, raw)
                    continue
                }
                var flags = entry.paths["ArrayOfBoolean/boolean"].orEmpty().map { it == "true" }
                val slots = bundles[index]?.slots?.size
                if (slots != null && flags.size > slots) flags = flags.take(slots)
                bundleProgress[index] = flags
            }
            val museumDonations = LinkedHashSet<String>()
            for (entry in entries(Section.MUSEUM_PIECES)) {
                val raw = value(entry) ?: continue
                val id = SaveItemId.normalise(raw)
                if (id != null) museumDonations += id else unmap(Section.MUSEUM_PIECES, raw)
            }
            var goldenWalnutsFound = 0
            if (walnuts != null) {
                val parsed = count(walnuts)
                if (parsed != null) goldenWalnutsFound = parsed else unmap(Section.GOLDEN_WALNUTS_FOUND, walnuts)
            }
            val friendship = LinkedHashMap<String, SaveFriendship>()
            for (entry in entries(Section.FRIENDSHIP_DATA)) {
                val name = key(entry) ?: continue
                val points = count(value(entry, "Friendship/Points"))
                if (points == null) {
                    unmap(Section.FRIENDSHIP_DATA, name)
                    continue
                }
                // Krobus is saved as Married plus RoommateMarriage true (Friendship.cs; iOS gate G5).
                var status = SaveFriendshipStatus.fromRaw(value(entry, "Friendship/Status") ?: "Friendly")
                if (status == SaveFriendshipStatus.Married && value(entry, "Friendship/RoommateMarriage") == "true") {
                    status = SaveFriendshipStatus.Roommate
                }
                friendship[name] = SaveFriendship(points = points, status = status)
            }

            val fishCaught = idCounts(Section.FISH_CAUGHT, valuePath = "ArrayOfInt/int")
            val cooked = idCounts(Section.RECIPES_COOKED)
            val craftingKnown = nameCounts(Section.CRAFTING_RECIPES)
            val shipped = idCounts(Section.BASIC_SHIPPED)
            val secretNotesSeen = ints(Section.SECRET_NOTES_SEEN)
            val monsterKills = nameCounts(Section.SPECIFIC_MONSTERS_KILLED)
            val achievements = ints(Section.ACHIEVEMENTS)
            val stats = nameCounts(Section.STAT_VALUES)
            val is15 = header.gameVersion == "1.5" || header.gameVersion.startsWith("1.5.")

            return SaveSnapshot(
                header = header,
                bundleProgress = bundleProgress,
                bundleDefinitions = bundleDefinitions,
                bundles = bundles,
                completedRooms = list[Section.AREAS_COMPLETE].orEmpty().map { it == "true" },
                isJojaMember = "JojaMember" in list[Section.MAIL_RECEIVED].orEmpty(),
                museumDonations = museumDonations,
                fishCaught = fishCaught,
                cookingKnown = entries(Section.COOKING_RECIPES).mapNotNullTo(LinkedHashSet()) { key(it) },
                cooked = cooked,
                craftingKnown = craftingKnown,
                shipped = shipped,
                goldenWalnutsFound = goldenWalnutsFound,
                walnutsCollected = list[Section.COLLECTED_NUT_TRACKER].orEmpty().toSet(),
                secretNotesSeen = secretNotesSeen,
                friendship = friendship,
                monsterKills = monsterKills,
                achievements = achievements,
                masteryExp = if (is15) null else stats["MasteryExp"] ?: 0,
                masteryClaimed = (0..4).filterTo(LinkedHashSet()) { (stats["mastery_$it"] ?: 0) != 0 },
                unmappedKeys = unmapped.sorted(),
                warnings = warned.filter { it !in seen }.map { SaveParseWarning.MissingSection(it.raw) },
            )
        }
    }
}
