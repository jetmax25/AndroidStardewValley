package com.pickledgames.stardewvalleyguide.villagers

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf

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
    val heartsText: String get() = hearts?.let { "Hearts: $it of $cap" } ?: "Hearts: not set"

    /** The stepper's screen-reader name and value. */
    val heartsName: String get() = "Hearts with $villagerName"
    val heartsValue: String get() = hearts?.let { "$it of $cap" } ?: "not set"

    /** "spouse", or "roommate" for Krobus. */
    val partnerWord: String get() = if (marriage?.kind == MarriageKind.ROOMMATE) "roommate" else "spouse"

    /** The selector's words, which are also its screen-reader name: "Set as spouse" / "Clear spouse". */
    val partnerButtonTitle: String get() = if (isPartner) "Clear $partnerWord" else "Set as $partnerWord"

    /** The line over the selector. */
    val partnerStatus: String
        get() {
            if (isPartner) return "$villagerName is your $partnerWord."
            otherPartnerId?.let { return "$it is your spouse or roommate now; setting $villagerName replaces them." }
            return "No spouse or roommate set on this farm."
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
    /** Called after every write this model makes (the detail retitles "Events (n)"). */
    var onChange: (() -> Unit)? = null

    val state: Flow<VillagerRelationshipState> = friendship?.let { progress ->
        combine(progress.storedHearts(villagerId), progress.cap(villagerId), progress.spouseId()) { hearts, cap, spouse ->
            VillagerRelationshipState(villagerId, villagerName, marriage, hearts, cap, spouse)
        }.distinctUntilChanged()
    } ?: flowOf(
            VillagerRelationshipState(villagerId, villagerName, marriage, null, FriendshipProgress.MAX_HEARTS, null)
    )

    /** The stepper: [NOT_SET] (or below) clears the value; anything else is stored, capped. */
    suspend fun setStepper(value: Int) {
        val progress = friendship ?: return
        progress.setHearts(if (value <= NOT_SET) null else value, villagerId)
        onChange?.invoke()
    }

    /**
     * Sets this villager as the farm's one spouse or roommate (replacing anyone), or clears them. Writes nothing for a
     * villager with no marriage row, or with no store.
     */
    suspend fun togglePartner() {
        val progress = friendship ?: return
        if (marriage == null) return
        val isPartner = progress.spouseId().first() == villagerId
        progress.setSpouse(if (isPartner) null else villagerId)
        onChange?.invoke()
    }

    companion object {
        /** The stepper's value for "not set": one below 0, so 0 hearts can be stored. */
        const val NOT_SET = -1
    }
}
