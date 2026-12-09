package com.pickledgames.stardewvalleyguide.saveimport

// The Community Center part of the import diff (ASV-483). iOS `FarmImportDiff.swift` at `034ccf35`:
// `remixedBundlesNote` (298-299), the route lines of `make` (361-363), `remixedEntry` (431-434), `communityCenterDiff`
// (436-469) and the slot signatures (525-560). `FarmImportDiff.make`'s `communityCenterDiff` holds the coverage gate
// and calls these.

/**
 * The words that start every remixed entry of the Community Center's `unmapped` list; the preview (ASV-479) tells a
 * remixed entry by this prefix. iOS `FarmImportDiff.remixedBundlesNote`, the same text.
 */
const val REMIXED_BUNDLES_NOTE: String = "Remixed bundles aren't imported yet"

/** "Remixed bundles aren't imported yet: <name>". iOS `remixedEntry`. */
internal fun remixedEntry(name: String): String = "$REMIXED_BUNDLES_NOTE: $name"

/**
 * The bundle work, for a save that has both `CommunityCenter` and `bundleData`. iOS `communityCenterDiff`.
 *
 * - Each save bundle is matched to a standard bundle by its slots ([slotKeys]); its done flags then map to that
 *   bundle's tracker keys. Save is truth over the matched bundles' keys only: a standard bundle the save does not
 *   hold is never un-done.
 * - A bundle no standard bundle matches, or whose definition did not parse (a `bundleData:` unmapped key), makes the
 *   save remixed: it writes nothing and is listed in the remix words. `remixedBundles` follows that, both ways.
 * - Unreadable `bundles:` progress entries are listed as they are.
 */
internal fun communityCenterImportDiff(
    current: CurrentFarmState,
    incoming: SaveSnapshot,
    mapping: SaveImportMapping,
): CategoryDiff {
    val done = mutableSetOf<String>()
    val reachable = mutableSetOf<String>()
    val unmapped = incoming.unmappedKeys.filter { it.startsWith("bundles:") }.toMutableSet()
    var remixed = false
    for (key in incoming.unmappedKeys) {
        if (!key.startsWith(UNPARSED_DEFINITION)) continue
        unmapped += remixedEntry(key.removePrefix(UNPARSED_DEFINITION))
        remixed = true
    }
    for (index in incoming.bundles.keys.sorted()) {
        val definition = incoming.bundles[index] ?: continue
        val keys = slotKeys(definition, mapping.bundles)
        if (keys == null) {
            unmapped += remixedEntry(definition.name.ifEmpty { definition.key })
            remixed = true
            continue
        }
        reachable += keys
        val flags = incoming.bundleProgress[index].orEmpty()
        keys.forEachIndexed { slot, key -> if (flags.getOrNull(slot) == true) done += key }
    }
    return CategoryDiff(
        toComplete = done - current.communityCenter.done,
        toUncomplete = current.communityCenter.done.intersect(reachable) - done,
        changed =
            if (remixed == current.remixedBundles) {
                emptyList()
            } else {
                listOf(FarmImportChange.RemixedBundles(current.remixedBundles, remixed))
            },
        unmapped = unmapped.sorted(),
    )
}

/**
 * This diff with the route change first, when the save's route ([toJoja], the host's `JojaMember` mail) is not the
 * farm's. iOS `make` 361-363 (`insert(…, at: 0)`): the route comes before the remixed change.
 */
internal fun CategoryDiff.withRoute(
    fromJoja: Boolean,
    toJoja: Boolean,
): CategoryDiff = if (fromJoja == toJoja) this else copy(changed = listOf(FarmImportChange.Route(fromJoja, toJoja)) + changed)

/**
 * The tracker key of each of the save bundle's slots, in the save's slot order; null when no standard bundle has the
 * same slots. Slots are paired by what they ask for, not by position (the app's order is not the game's); equal
 * slots pair in the app's order. iOS `slotKeys(for:in:)`.
 */
internal fun slotKeys(
    definition: SaveBundleDefinition,
    bundles: List<MappedBundle>,
): List<String>? {
    val wanted =
        definition.slots.map { slotSignature(it.itemId, it.quality, if (it.itemId == null) it.quantity else null) }
    val wantedCounts = wanted.groupingBy { it }.eachCount()
    for (bundle in bundles) {
        if (bundle.slots.size != wanted.size) continue
        val pool = bundle.slots.map { slotSignature(it.itemId, it.quality, it.gold) to it.key }.toMutableList()
        if (pool.groupingBy { it.first }.eachCount() != wantedCounts) continue
        return wanted.map { signature ->
            val at = pool.indexOfFirst { it.first == signature }
            if (at < 0) return null
            pool.removeAt(at).second
        }
    }
    return null
}

private const val UNPARSED_DEFINITION = "bundleData:"

/** What a slot asks for: an item at a quality, or gold. iOS `SlotSignature`. */
private data class SlotSignature(
    val itemId: String?,
    val quality: Int,
    val gold: Int?,
)

/**
 * A money slot is told by its gold alone: the save writes `-1 <gold> <gold>`, so its quality field is not a quality.
 * An item slot has no gold. iOS `SlotSignature.init`.
 */
private fun slotSignature(
    itemId: String?,
    quality: Int,
    gold: Int?,
): SlotSignature =
    SlotSignature(
        itemId = itemId,
        quality = if (itemId == null) 0 else quality,
        gold = if (itemId == null) gold else null,
    )
