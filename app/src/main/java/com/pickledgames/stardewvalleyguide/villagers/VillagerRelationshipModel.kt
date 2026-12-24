package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * One villager's friendship cards as they stand: iOS `VillagerRelationshipModel`'s read properties. [marriage] is the
 * villager's row in `Marriage.json` (the 12 candidates and Krobus), null for anyone else, who has no selector.
 */
data class VillagerRelationshipState(
        val villagerId: String,
        val villagerName: String,
        val marriage: MarriageRow?,
        /** Stored hearts, clamped to [cap]; null when nothing is stored. */
        val hearts: Int?,
        /** 14 for the farm's spouse or roommate, else 10. */
        val cap: Int,
        /** The farm's spouse or roommate's Villagers id, or null. */
        val spouseId: String?
) {
    val isPartner: Boolean get() = spouseId == villagerId

    /** The farm's spouse or roommate now, when it is someone else. */
    val otherPartnerId: String? get() = spouseId?.takeIf { it != villagerId }

    /** The stepper's value: the hearts, or [VillagerRelationshipModel.NOT_SET]. */
    val stepperValue: Int get() = hearts ?: VillagerRelationshipModel.NOT_SET

    /** "Not set", then 0 to the cap. */
    val stepperRange: IntRange get() = VillagerRelationshipModel.NOT_SET..cap

    /** "Hearts: 4 of 10", or "Hearts: not set". */
    val heartsText: String get() = hearts?.let { tr("Hearts: %@ of %@", it, cap) } ?: tr("Hearts: not set")

    /** The stepper's screen-reader name and value. */
    val heartsName: String get() = tr("Hearts with %@", villagerName)
    val heartsValue: String get() = hearts?.let { tr("%@ of %@", it, cap) } ?: tr("not set")

    /** "spouse", or "roommate" for Krobus. */
    val partnerWord: String get() = if (marriage?.kind == MarriageKind.ROOMMATE) tr("roommate") else tr("spouse")

    /** The selector's words, which are also its screen-reader name: "Set as spouse" / "Clear spouse". */
    val partnerButtonTitle: String get() = if (isPartner) tr("Clear %@", partnerWord) else tr("Set as %@", partnerWord)

    /** The line over the selector. */
    val partnerStatus: String
        get() {
            if (isPartner) return tr("%@ is your %@.", villagerName, partnerWord)
            otherPartnerId?.let { return tr("%@ is your spouse or roommate now; setting %@ replaces them.", it, villagerName) }
            return tr("No spouse or roommate set on this farm.")
        }
}

/**
 * One villager's friendship on the farm and, for a marriage candidate or Krobus, the marriage facts: a port of iOS
 * `VillagerRelationshipModel` at `034ccf35` (`Packages/VillagersFeature/Sources/VillagersFeature/
 * VillagerRelationshipModel.swift`), the hearts and spouse-or-roommate cards of the villager detail (ASV-170). Reads
 * and writes [FriendshipProgress], the one home of hearts and the spouse or roommate. Every write is an edit (int or
 * text), never a check-off.
 *
 * [friendship] null (no farm store) reads as nothing stored and writes nothing.
 */
class VillagerRelationshipModel(
        val villagerId: String,
        val villagerName: String,
        val marriage: MarriageRow?,
        private val friendship: FriendshipProgress?
) {
    /** From one read of the farm's friendship ([FriendshipProgress.snapshot]: one Room observer for the cards). */
    val state: Flow<VillagerRelationshipState> = friendship?.let { progress ->
        progress.snapshot().map { snapshot ->
            VillagerRelationshipState(
                    villagerId, villagerName, marriage, snapshot.storedHearts(villagerId), snapshot.cap(villagerId),
                    snapshot.spouseId
            )
        }.distinctUntilChanged()
    } ?: flowOf(
            VillagerRelationshipState(villagerId, villagerName, marriage, null, FriendshipProgress.MAX_HEARTS, null)
    )

    /** The stepper: [NOT_SET] (or below) clears the value; anything else is stored, capped. */
    suspend fun setStepper(value: Int) {
        val progress = friendship ?: return
        progress.setHearts(if (value <= NOT_SET) null else value, villagerId)
    }

    /**
     * Sets this villager as the farm's one spouse or roommate (replacing anyone), or clears them, deciding from the
     * spouse slot of the player the write lands on as stored when it runs ([FriendshipProgress.togglePartner]). Writes
     * nothing for a villager with no marriage row, or with no store.
     */
    suspend fun togglePartner() {
        val progress = friendship ?: return
        if (marriage == null) return
        progress.togglePartner(villagerId)
    }

    companion object {
        /** The stepper's value for "not set": one below 0, so 0 hearts can be stored. */
        const val NOT_SET = -1
    }
}
