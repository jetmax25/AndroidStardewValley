package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** One villager's tracker page as it stands: iOS `FriendshipEditorModel`'s read properties. */
data class FriendshipEditorState(
        /** Stored hearts, clamped to [cap]; null when nothing is stored. */
        val hearts: Int?,
        val cap: Int,
        val isDating: Boolean,
        /** Whether the page offers the dating toggle: dateable (`marriageable`) and not the farm's partner. */
        val offersDating: Boolean,
        val villagerName: String
) {
    /** The stepper's value: the hearts, or [FriendshipEditorModel.NOT_SET]. */
    val stepperValue: Int get() = hearts ?: FriendshipEditorModel.NOT_SET

    /** "Not set", then 0 to the cap. */
    val stepperRange: IntRange get() = FriendshipEditorModel.NOT_SET..cap

    /** "Hearts with Abigail": the stepper's one screen-reader name. */
    val heartsName: String get() = tr("Hearts with %@", villagerName)

    /** "6 of 10", "not set". */
    val heartsValue: String get() = hearts?.let { tr("%@ of %@", it, cap) } ?: tr("not set")

    /** The card's words: "6 of 10 hearts", "Hearts not set". */
    val heartsText: String get() = hearts?.let { tr("%@ of %@ hearts", it, cap) } ?: FriendshipText.HEARTS_NOT_SET
}

/**
 * A villager's page on the friendship tracker: the hearts stepper, the dating toggle and a "Gifts" row to the
 * villager's detail, where gifts are logged. A port of iOS `FriendshipEditorModel` at `034ccf35`
 * (`Packages/FriendshipFeature/Sources/FriendshipFeature/FriendshipEditorModel.swift`). Both controls are edits
 * ([FriendshipProgress.setHearts] = an int, [FriendshipProgress.setDating] = text), never a check-off. One step under 0
 * is "not set", which clears the value.
 *
 * [showVillager] opens a villager's detail by Villagers id; the screen (ASV-176) wires it. Null offers no "Gifts" row.
 */
class FriendshipEditorModel(
        val villager: VillagerRow,
        private val friendship: FriendshipProgress,
        private val showVillager: ((String) -> Unit)? = null
) {
    val villagerId: String get() = villager.id

    /** The farm this page reads and writes (with [villagerId], the key of the page's write lock, ASV-533). */
    val farmId: Long get() = friendship.farmId
    val villagerName: String get() = villager.name

    /**
     * The page as the store has it now, from one read of the farm's friendship ([FriendshipProgress.snapshot], one
     * Room observer for the page). iOS works out [FriendshipEditorState.offersDating] once when the page opens; here it
     * follows the spouse slot, so a page left open stops offering dating once the villager becomes the partner.
     */
    val state: Flow<FriendshipEditorState> = friendship.snapshot().map { snapshot ->
        val id = villager.id
        FriendshipEditorState(
                snapshot.storedHearts(id), snapshot.cap(id), id in snapshot.dating, offersDating(snapshot.spouseId == id),
                villager.name
        )
    }.distinctUntilChanged()

    /** The stepper: [NOT_SET] (or below) clears the value; anything else is stored, capped. An edit. */
    suspend fun setStepper(value: Int) {
        friendship.setHearts(if (value <= NOT_SET) null else value, villager.id)
    }

    /**
     * The dating toggle: an edit (text). Writes nothing (returns false) when the page does not offer it to the player
     * the write lands on, as stored when it runs.
     */
    suspend fun setDating(dating: Boolean): Boolean = friendship.setDating(dating, villager.id) { offersDating(it) }

    /** Whether the page offers "Gifts" (the host opens villager details). */
    val offersGifts: Boolean get() = showVillager != null

    /** The "Gifts" row's target: this villager's detail, by Villagers id. */
    val giftsTargetId: String get() = villager.id

    /** The "Gifts" row: opens [giftsTargetId]'s detail through the host. */
    fun openGifts() {
        showVillager?.invoke(giftsTargetId)
    }

    private fun offersDating(isPartner: Boolean): Boolean = villager.marriageable && !isPartner

    companion object {
        /** The stepper's value for "not set". */
        const val NOT_SET = -1
        val DATING_TITLE: String get() = tr("Dating")
        val GIFTS_TITLE: String get() = tr("Gifts")
    }
}
