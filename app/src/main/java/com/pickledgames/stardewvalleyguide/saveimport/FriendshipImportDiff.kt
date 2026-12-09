package com.pickledgames.stardewvalleyguide.saveimport

// The friendship part of the import diff (ASV-483). iOS `friendshipDiff` (`FarmImportDiff.swift` 562-596 at
// `034ccf35`). `FarmImportDiff.make`'s `friendshipDiff` holds the coverage gate (`friendshipData`) and calls this.

/** The most hearts a villager who is not the spouse or roommate holds. iOS `friendshipDiff` 586. */
private const val MAX_HEARTS_UNMARRIED = 10

/**
 * Save is truth over the villagers the mapping knows.
 *
 * - Spouse: the first villager (by save name) the save has `Married` or as a `Roommate`; none clears the farm's.
 * - Hearts: the save's, capped at 14 for the spouse and 10 for anyone else. A mapped villager the farm has hearts for
 *   who is not in the save is cleared, as a visible change (`to` null).
 * - Dating (`toComplete` / `toUncomplete`): `Dating` or `Engaged`, never a roommate (`mapping.roommates`).
 * - `changed` holds the spouse change first, then hearts by villager id.
 * - `unmapped`: save names the mapping lacks, and the snapshot's unreadable `friendshipData:` entries.
 */
internal fun friendshipImportDiff(
    current: FriendshipState,
    incoming: SaveSnapshot,
    mapping: SaveImportMapping,
): CategoryDiff {
    val reachable = mapping.villagers.values.toSet()
    val unmapped = incoming.unmappedKeys.filter { it.startsWith("friendshipData:") }.toMutableList()
    val entries = mutableListOf<Pair<String, SaveFriendship>>()
    for (name in incoming.friendship.keys.sorted()) {
        val friendship = incoming.friendship[name] ?: continue
        val id = mapping.villagers[name]
        if (id == null) unmapped += name else entries += id to friendship
    }
    val spouse =
        entries.firstOrNull { (_, friendship) ->
            friendship.status == SaveFriendshipStatus.Married || friendship.status == SaveFriendshipStatus.Roommate
        }?.first
    val dating =
        entries
            .filter { (id, friendship) ->
                val courting =
                    friendship.status == SaveFriendshipStatus.Dating || friendship.status == SaveFriendshipStatus.Engaged
                courting && id !in mapping.roommates
            }.map { it.first }
            .toSet()

    val changed = mutableListOf<FarmImportChange>()
    if (spouse != current.spouse) changed += FarmImportChange.Spouse(current.spouse, spouse)
    val hearts = mutableMapOf<String, Int>()
    for ((id, friendship) in entries) {
        val cap = if (id == spouse) SaveFriendship.MAX_HEARTS else MAX_HEARTS_UNMARRIED
        hearts[id] = minOf(friendship.hearts, cap)
    }
    val ids = hearts.keys + current.hearts.keys.filter { it in reachable }
    for (id in ids.sorted()) {
        if (current.hearts[id] != hearts[id]) changed += FarmImportChange.Hearts(id, current.hearts[id], hearts[id])
    }
    return CategoryDiff(
        toComplete = dating - current.dating,
        toUncomplete = current.dating.intersect(reachable) - dating,
        changed = changed,
        unmapped = unmapped.sorted(),
    )
}
