package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.l10n.tr

// ASV-580: the island's per-farm progress rules, iOS `Packages/IslandFeature/Sources/IslandFeature/IslandProgress.swift`
// at `034ccf35`. The rules take plain id sets, not the store or the island source, so Perfection (ASV-589) counts
// walnuts from the host's `walnuts` rows with no island screen (sprint-6b's rule for counts: Room flows, never a
// feature model).

/**
 * The island's tracker domains (iOS `TrackerDomain` extension). Raw values persisted: never change them. `journalScraps`
 * is per player, the other three shared (`farm/ProgressScope.kt`, as iOS `ProgressScope.swift`).
 */
object IslandDomains {
    /** One completion flag per [IslandWalnut.id]: the source is found. */
    const val WALNUTS = "walnuts"

    /** One completion flag per [ParrotUnlock.id]: the unlock is bought. */
    const val PARROT_UNLOCKS = "parrotUnlocks"

    /** One completion flag per Field Office slot, id `<collectionId>.<itemId>` ([FieldOfficeProgress.slotId]): donated. */
    const val FIELD_OFFICE = "fieldOffice"

    /** One completion flag per [JournalScrap.id]: the scrap is found. Per player. */
    const val JOURNAL_SCRAPS = "journalScraps"

    /** The four, in iOS's declaration order: what the island source reads in one query. */
    val ALL: List<String> = listOf(WALNUTS, PARROT_UNLOCKS, FIELD_OFFICE, JOURNAL_SCRAPS)
}

/**
 * The Field Office's donations (iOS `FieldOfficeProgress`), over the farm's donated slot ids ([IslandDomains.FIELD_OFFICE]
 * completed ids). One box per table slot: a slot asking for 2 is one box, its quantity drawn beside it.
 */
object FieldOfficeProgress {
    /** The slot's tracker id: `<collectionId>.<itemId>`. Persisted: never change the format. */
    fun slotId(collection: FieldOfficeCollection, slot: FieldOfficeSlot): String = "${collection.id}.${slot.itemId}"

    /** How many of the collection's slots are donated. */
    fun donated(collection: FieldOfficeCollection, donatedIds: Set<String>): Int =
        collection.slots.count { slotId(collection, it) in donatedIds }

    /** The reward is earned only when every slot is donated (a collection with no slots never is). */
    fun isEarned(collection: FieldOfficeCollection, donatedIds: Set<String>): Boolean =
        collection.slots.isNotEmpty() && collection.slots.all { slotId(collection, it) in donatedIds }

    /** Σ `walnutReward` of the earned collections. */
    fun earnedWalnuts(collections: List<FieldOfficeCollection>, donatedIds: Set<String>): Int =
        collections.filter { isEarned(it, donatedIds) }.sumOf { it.walnutReward }
}

/**
 * The walnut counter (iOS `IslandCounter`): what the farm found, spent and has left.
 *
 * - [found] = Σ `count` of the walnut sources marked found.
 * - [spent] = Σ `walnutCost` of the parrot unlocks marked bought.
 * - [available] = `found − spent`, not clamped at 0 (iOS SVG-202): ticks that disagree show as a negative number.
 * - [total] = Σ `count` of every source (the table's 130).
 * - Qi's Walnut Room opens at 100 found: [qiFraction] = `min(found, 100) / 100`.
 */
data class IslandCounter(val found: Int, val spent: Int, val total: Int) {
    val available: Int get() = found - spent
    val qiUnlocked: Boolean get() = found >= QI_ROOM_TARGET
    val qiFraction: Double get() = minOf(found, QI_ROOM_TARGET).toDouble() / QI_ROOM_TARGET

    /** "Found 12 of 130 walnuts". */
    val foundText: String get() = tr("Found %@ of %@ walnuts", found, total)

    /** "Spent 11 · Available 1". */
    val balanceText: String get() = tr("Spent %@ · Available %@", spent, available)

    /** "Qi's Walnut Room: 99 / 100", or "Qi's Walnut Room: Unlocked" from 100. */
    val qiText: String
        get() = if (qiUnlocked) {
            tr("Qi's Walnut Room: Unlocked")
        } else {
            tr("Qi's Walnut Room: %@ / %@", found, QI_ROOM_TARGET)
        }

    companion object {
        const val QI_ROOM_TARGET = 100

        /**
         * iOS `init(walnuts:unlocks:store:)` over id sets: [foundIds] the farm's completed [IslandDomains.WALNUTS] ids,
         * [boughtIds] its completed [IslandDomains.PARROT_UNLOCKS] ids.
         */
        fun of(
            walnuts: List<IslandWalnut>,
            unlocks: List<ParrotUnlock>,
            foundIds: Set<String>,
            boughtIds: Set<String>,
        ): IslandCounter = IslandCounter(
            found = walnuts.filter { it.id in foundIds }.sumOf { it.count },
            spent = unlocks.filter { it.id in boughtIds }.sumOf { it.walnutCost },
            total = walnuts.sumOf { it.count },
        )
    }
}
