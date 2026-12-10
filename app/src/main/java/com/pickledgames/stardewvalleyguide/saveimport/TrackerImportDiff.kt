package com.pickledgames.stardewvalleyguide.saveimport

// The crafting, shipped, secret note, monster and mastery parts of the import diff (ASV-484). iOS
// `FarmImportDiff.swift` at `034ccf35`: `CraftingImportKey` (23-38), `SaveMonsterName` (40-74), the shipped, secret
// note and mastery lines of `make` (384-407), `journalScrapIndex` (414-416), `craftingDiff` (479-499) and
// `monstersDiff` (501-523). `FarmImportDiff.make`'s stubs hold the coverage gates and call these.

/**
 * The crafting category's keys. One recipe has two flags, learned and crafted, as the Crafting tracker stores them
 * (`craftingLearned` and `crafting`), so a key names the flag and the recipe id. iOS `CraftingImportKey`.
 */
object CraftingImportKey {
    const val LEARNED_PREFIX: String = "learned|"
    const val CRAFTED_PREFIX: String = "crafted|"

    fun learned(recipeId: String): String = LEARNED_PREFIX + recipeId

    fun crafted(recipeId: String): String = CRAFTED_PREFIX + recipeId

    /** A key's recipe id and flag. */
    data class Decoded(
        val recipeId: String,
        val crafted: Boolean,
    )

    /** The recipe id and whether the key is the crafted flag; null for any other key. */
    fun decode(key: String): Decoded? =
        when {
            key.startsWith(CRAFTED_PREFIX) -> Decoded(key.removePrefix(CRAFTED_PREFIX), crafted = true)
            key.startsWith(LEARNED_PREFIX) -> Decoded(key.removePrefix(LEARNED_PREFIX), crafted = false)
            else -> null
        }
}

/**
 * The save's monster names (`stats/specificMonstersKilled` keys, the monster's `Name`) in the app's slug space.
 * iOS `SaveMonsterName`.
 *
 * Rule: an alias when the game's name differs from the app's, else lowercase with every run of non-letters and
 * non-digits turned into one "-" ("Skeleton Mage" → `skeleton-mage`). Aliases, each from the game's data:
 * - "Dust Spirit" → `dust-sprite`: the game's name for the Dust Sprite (Data/MonsterSlayerQuests.json 1.6.15).
 * - "Fly" → `cave-fly`: the Cave Fly's name (Monsters/Fly.cs: `base("Fly", position)`).
 * - "Sludge" → `red-sludge`: GreenSlime.cs names the red and the purple slimes "Sludge" alike; both are in the Slimes
 *   goal, so a goal's sum is the same whichever of the two it is counted as.
 *
 * A name with no app monster (like "Shadow Guy") is not guessed: the diff lists it in `unmapped`.
 */
object SaveMonsterName {
    val aliases: Map<String, String> =
        mapOf(
            "Dust Spirit" to "dust-sprite",
            "Fly" to "cave-fly",
            "Sludge" to "red-sludge",
        )

    fun slug(name: String): String {
        aliases[name]?.let { return it }
        val slug = StringBuilder()
        var pendingDash = false
        name.lowercase().codePoints().forEach { point ->
            if (isLetterOrNumber(point)) {
                if (pendingDash && slug.isNotEmpty()) slug.append('-')
                pendingDash = false
                slug.appendCodePoint(point)
            } else {
                pendingDash = true
            }
        }
        return slug.toString()
    }

    /**
     * Swift's `Character.isLetter || isNumber` (iOS `FarmImportDiff.swift:64` at `034ccf35`): Unicode's `Alphabetic`
     * property ([Character.isAlphabetic]: the letters, Nl and `Other_Alphabetic`) or a number category (Nd, Nl, No).
     * Swift's `isNumber` is `Numeric_Type` != None, which adds only letters and private-use code points to N*.
     *
     * Compared over every code point on JDK 21 (Unicode 15.0) against Swift 6.4 (ASV-549): `Character.isLetter` (the
     * port before ASV-549) missed 1,493 code points Swift counts and the JVM defines (the `Other_Alphabetic` marks
     * and symbols, e.g. U+0345, U+05B0…U+05BD, U+0610…U+061A, the circled letters U+24B6…U+24E9); none the other way.
     * [Character.isAlphabetic] misses 68: U+0363…U+036F and U+1DD3…U+1DE6 (combining Latin small letters, made
     * `Other_Alphabetic` after Unicode 15), and 35 private-use code points in U+F882…U+F8D6 that Apple's data gives a
     * numeric type; none the other way. A code point unassigned in Unicode 15 (9,713 that Swift's newer data counts)
     * is no letter here. Swift also reads by grapheme, so a mark after a letter stays in that letter's `Character`
     * whatever its own property; this reads by code point. Every monster and goal name of the tables slugs to its id
     * either way (`FarmImportDiffTest.everyMonsterNameSlugsAsOnIos`).
     */
    private fun isLetterOrNumber(point: Int): Boolean =
        Character.isAlphabetic(point) ||
            when (Character.getType(point).toByte()) {
                Character.DECIMAL_DIGIT_NUMBER, Character.LETTER_NUMBER, Character.OTHER_NUMBER -> true
                else -> false
            }
}

/**
 * The first `secretNotesSeen` number that is a Ginger Island Journal Scrap, not a Secret Note (decompiled
 * GameLocation.cs:348 `JOURNAL_INDEX = 1000`). iOS `FarmImportDiff.journalScrapIndex`.
 */
internal const val JOURNAL_SCRAP_INDEX = 1000

/**
 * The words before the number of a Secret Note the mapping lacks, in the secret notes' `unmapped` list ("Secret Note
 * #30"); the preview (ASV-479) shows the entry as it is. iOS `String(localized: "Secret Note #\(n)")`, the same text.
 */
const val SECRET_NOTE_UNMAPPED_PREFIX: String = "Secret Note #"

/** "Secret Note #<number>". */
internal fun secretNoteEntry(number: Int): String = "$SECRET_NOTE_UNMAPPED_PREFIX$number"

/**
 * Crafting, for a save with `craftingRecipes`. iOS `craftingDiff`. A recipe the save knows → learned; crafted count
 * > 0 → crafted too. Names match the mapping exactly, then ignoring case (the save writes "Oil Of Garlic"; on a clash
 * the first mapping name in sorted order wins). Save is truth over both flags of every mapped recipe. `unmapped`:
 * names the mapping lacks and the snapshot's `craftingRecipes:` keys.
 */
internal fun craftingImportDiff(
    state: CategoryState,
    incoming: SaveSnapshot,
    mapping: SaveImportMapping,
): CategoryDiff {
    val folded = mutableMapOf<String, String>()
    for ((name, id) in mapping.craftingRecipes.entries.sortedBy { it.key }) folded.putIfAbsent(name.lowercase(), id)
    val done = mutableSetOf<String>()
    val unmapped = incoming.unmappedKeys.filter { it.startsWith("craftingRecipes:") }.toMutableList()
    for ((name, count) in incoming.craftingKnown) {
        val id = mapping.craftingRecipes[name] ?: folded[name.lowercase()]
        if (id == null) {
            unmapped += name
            continue
        }
        done += CraftingImportKey.learned(id)
        if (count > 0) done += CraftingImportKey.crafted(id)
    }
    val reachable =
        mapping.craftingRecipes.values.flatMap { listOf(CraftingImportKey.learned(it), CraftingImportKey.crafted(it)) }.toSet()
    return FarmImportDiff.flagDiff(state, done, reachable, unmapped)
}

/**
 * Shipped, for a save with `basicShipped`. iOS `make` 384-389. Ids shipped at least once → the collection key; an
 * item that is not a collection row (Wood) is skipped, never unmapped, since only the collection's items count.
 * `unmapped`: the snapshot's `basicShipped:` keys only.
 */
internal fun shippedImportDiff(
    state: CategoryState,
    incoming: SaveSnapshot,
    mapping: SaveImportMapping,
): CategoryDiff {
    val ids = incoming.shipped.filterValues { it > 0 }.keys
    return FarmImportDiff.flagDiff(
        state = state,
        done = ids.mapNotNull { mapping.shipping[it] }.toSet(),
        reachable = mapping.shipping.values.toSet(),
        unmapped = incoming.unmappedKeys.filter { it.startsWith("basicShipped:") },
    )
}

/**
 * Secret notes, for a save with `secretNotesSeen`. iOS `make` 390-397. By number; numbers from
 * [JOURNAL_SCRAP_INDEX] are Journal Scraps and skipped. `unmapped`: "Secret Note #<n>" ([secretNoteEntry]) for a
 * number the mapping lacks, and the snapshot's `secretNotesSeen:` keys.
 */
internal fun secretNotesImportDiff(
    state: CategoryState,
    incoming: SaveSnapshot,
    mapping: SaveImportMapping,
): CategoryDiff {
    val notes = incoming.secretNotesSeen.filter { it < JOURNAL_SCRAP_INDEX }
    val unmapped = notes.filter { mapping.secretNotes[it] == null }.map(::secretNoteEntry).toMutableList()
    unmapped += incoming.unmappedKeys.filter { it.startsWith("secretNotesSeen:") }
    return FarmImportDiff.flagDiff(
        state = state,
        done = notes.mapNotNull { mapping.secretNotes[it] }.toSet(),
        reachable = mapping.secretNotes.values.toSet(),
        unmapped = unmapped,
    )
}

/**
 * Monster goals, for a save with `specificMonstersKilled`. iOS `monstersDiff`. A goal's kills = the sum of the save's
 * kills over its member monsters, by [SaveMonsterName.slug], capped at [Int.MAX_VALUE] (iOS clamps an overflow to
 * `Int.max`). Every goal the farm knows or stores, and every goal the save counts toward, is set (absent = 0), as a
 * [FarmImportChange.Kills] in goal order. A known monster in no goal is skipped; a name with no app monster is listed
 * in `unmapped`, with the snapshot's `specificMonstersKilled:` keys.
 */
internal fun monstersImportDiff(
    current: KillsState,
    incoming: SaveSnapshot,
    mapping: SaveImportMapping,
): CategoryDiff {
    val kills = mutableMapOf<String, Int>()
    val unmapped = incoming.unmappedKeys.filter { it.startsWith("specificMonstersKilled:") }.toMutableList()
    for ((name, count) in incoming.monsterKills) {
        if (count <= 0) continue
        val goals = mapping.monsterGoals[SaveMonsterName.slug(name)]
        if (goals == null) {
            unmapped += name
            continue
        }
        for (goal in goals) kills[goal] = cappedSum(kills[goal] ?: 0, count)
    }
    val goals = current.known.keys + current.kills.keys + kills.keys
    val changed = mutableListOf<FarmImportChange>()
    for (goal in goals.sorted()) {
        val from = current.kills[goal] ?: 0
        val to = kills[goal] ?: 0
        if (from != to) changed += FarmImportChange.Kills(goal, from, to)
    }
    return CategoryDiff(changed = changed, unmapped = unmapped.toSet().sorted())
}

/** [a] + [b], or [Int.MAX_VALUE] when the sum overflows (both are positive here). iOS `addingReportingOverflow`. */
internal fun cappedSum(
    a: Int,
    b: Int,
): Int =
    try {
        Math.addExact(a, b)
    } catch (overflow: ArithmeticException) {
        Int.MAX_VALUE
    }

/**
 * Mastery, for a 1.6 save (`masteryExp` not null). iOS `make` 401-407. Claimed perks by the game's skill index →
 * `mapping.masteries`; an index the mapping lacks is listed as `mastery_<index>`. `masteryExp` itself is never
 * imported.
 */
internal fun masteryImportDiff(
    state: CategoryState,
    incoming: SaveSnapshot,
    mapping: SaveImportMapping,
): CategoryDiff {
    val claimed = incoming.masteryClaimed
    return FarmImportDiff.flagDiff(
        state = state,
        done = claimed.mapNotNull { mapping.masteries[it] }.toSet(),
        reachable = mapping.masteries.values.toSet(),
        unmapped = claimed.filter { mapping.masteries[it] == null }.map { "mastery_$it" },
    )
}
