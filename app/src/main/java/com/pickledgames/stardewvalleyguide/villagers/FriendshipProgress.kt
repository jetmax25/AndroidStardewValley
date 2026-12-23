package com.pickledgames.stardewvalleyguide.villagers

import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * The farm's friendship hearts, its spouse or roommate, and talked-to, gifts and dating: a port of iOS
 * `FriendshipProgress` at `034ccf35` (`Packages/FarmStorage/Sources/FarmStorage/Friendship.swift`) over [FarmStore],
 * for farm [farmId] as [playerId] sees it (every friendship domain is per-player, so a co-op farmhand reads and writes
 * their own rows; the host's are `""`). Reads are [Flow]s; writes suspend.
 *
 * - Hearts: [TrackerDomains.FRIENDSHIP_HEARTS], int under the Villagers id. `null` is "not stored", which is not 0.
 * - Spouse: [TrackerDomains.SPOUSE], text = the Villagers id under [SPOUSE_ENTRY_ID]. One slot, so setting a second
 *   villager replaces the first. Krobus, the roommate, is stored the same way.
 * - The cap is 14 for the spouse or roommate and 10 for anyone else. Hearts are clamped on write and on read; a stored
 *   value above the cap (the spouse changed after 14 hearts were set) is kept and read as the cap, so marrying back
 *   restores it.
 * - Talked to today: a completion flag (the only check-off here), cleared by "Next day". Gifts: comma-separated
 *   absolute-day stamps. Dating: text [DATING_ON_VALUE]. Hearts, spouse, gifts and dating are edits (int or text).
 *
 * Co-op (ASV-411): reads are [playerId]'s rows (a screen keys its source on the viewed player). A write lands on the
 * player [writePlayer] names **when the write runs** (a co-op screen passes `CoopPlayers.viewedPlayerId(farmId)`, iOS
 * `farmhandID()` at write time, `SDTrackerProgressService.swift:174-193, 233-250`), and every read a write decides from
 * is that player's, read fresh inside it. There is no default write player (ASV-534, DECISIONS A20): every writer
 * passes the write-time lookup, and a caller that only reads takes [readOnly], whose writes throw.
 *
 * The spouse writes and the writes that decide from the spouse ([setSpouse], [togglePartner], [setHearts], [setDating])
 * and [HeartEventProgress.toggleIf]'s spouse-only gate run under [lockFor] (farm, write player), process-wide, each
 * deciding from a read made inside it: iOS makes each read and its write in one main-actor turn
 * (`VillagerRelationshipModel.swift:96-101`), so a partner change on one screen never lands between another screen's
 * read and write (ASV-533).
 */
class FriendshipProgress(
        private val store: FarmStore,
        /** The farm this reads and writes ([lockFor]'s first key). */
        val farmId: Long,
        private val playerId: String = ProgressScope.HOST,
        /** The player a write lands on, asked at each write (never a player captured when this was built). */
        private val writePlayer: suspend () -> String
) {

    /**
     * Every friendship domain of the farm as [playerId] sees it, in one store query (one Room observer, ASV-411's
     * 10.2.8): what a screen's whole state is derived from.
     */
    fun snapshot(): Flow<FriendshipSnapshot> = FriendshipSnapshot.observe(store, farmId, playerId)

    /** The Villagers id of the farm's spouse or roommate, or null. */
    fun spouseId(): Flow<String?> = text(TrackerDomains.SPOUSE, SPOUSE_ENTRY_ID)

    /** Makes [villagerId] the farm's one spouse or roommate; null clears it. Under [lockFor]. */
    suspend fun setSpouse(villagerId: String?) {
        val player = writePlayer()
        lockFor(farmId, player).withLock {
            store.setText(farmId, TrackerDomains.SPOUSE, SPOUSE_ENTRY_ID, villagerId, player)
        }
    }

    /**
     * Makes [villagerId] the spouse or roommate of the player a write lands on, or clears them when they already are
     * (the spouse read for that player now, never from what a screen drew). Returns whether they are the partner after.
     * The read and the write run under [lockFor], so two toggles from "no partner" end with no partner, as iOS's two
     * main-actor toggles do.
     */
    suspend fun togglePartner(villagerId: String): Boolean {
        val player = writePlayer()
        return lockFor(farmId, player).withLock {
            val isPartner = currentSpouseId(player) == villagerId
            store.setText(farmId, TrackerDomains.SPOUSE, SPOUSE_ENTRY_ID, if (isPartner) null else villagerId, player)
            !isPartner
        }
    }

    fun isPartner(villagerId: String): Flow<Boolean> = spouseId().map { it == villagerId }.distinctUntilChanged()

    /** 14 for the spouse or roommate, else 10. */
    fun cap(villagerId: String): Flow<Int> = isPartner(villagerId).map(::capFor).distinctUntilChanged()

    /** The stored hearts, clamped to 0…[cap]; null when nothing is stored. */
    fun storedHearts(villagerId: String): Flow<Int?> =
            combine(value(TrackerDomains.FRIENDSHIP_HEARTS, villagerId), cap(villagerId)) { hearts, cap ->
                hearts?.coerceIn(0, cap)
            }.distinctUntilChanged()

    /**
     * Stores [hearts] clamped to 0…[cap] (iOS clamps on write, `Friendship.swift:55-57`); null clears the value. The
     * cap's spouse read and the write run under [lockFor].
     */
    suspend fun setHearts(hearts: Int?, villagerId: String) {
        val player = writePlayer()
        lockFor(farmId, player).withLock {
            val cap = capFor(currentSpouseId(player) == villagerId)
            store.setValue(farmId, TrackerDomains.FRIENDSHIP_HEARTS, villagerId, hearts?.coerceIn(0, cap), player)
        }
    }

    fun isDating(villagerId: String): Flow<Boolean> =
            text(TrackerDomains.FRIENDSHIP_DATING, villagerId).map { it == DATING_ON_VALUE }.distinctUntilChanged()

    /**
     * An edit (text), never a check-off. Writes only when [allow] passes for whether [villagerId] is the partner of the
     * player the write lands on, read now; returns whether it wrote. The read, the check and the write run under
     * [lockFor].
     */
    suspend fun setDating(dating: Boolean, villagerId: String, allow: (isPartner: Boolean) -> Boolean = { true }): Boolean {
        val player = writePlayer()
        return lockFor(farmId, player).withLock {
            if (!allow(currentSpouseId(player) == villagerId)) return@withLock false
            store.setText(farmId, TrackerDomains.FRIENDSHIP_DATING, villagerId, if (dating) DATING_ON_VALUE else null, player)
            true
        }
    }

    fun talkedToday(villagerId: String): Flow<Boolean> =
            store.progress(farmId, TrackerDomains.FRIENDSHIP_TALKED, playerId)
                    .map { it[villagerId]?.completed == true }.distinctUntilChanged()

    /** The talked-to box: the one friendship write that is a check-off (a completion flag). */
    suspend fun setTalked(talked: Boolean, villagerId: String) =
            store.setCompleted(farmId, TrackerDomains.FRIENDSHIP_TALKED, villagerId, talked, writePlayer())

    /** Flips the talked-to box of the player a write lands on, the read and the write in one transaction. A check-off. */
    suspend fun toggleTalked(villagerId: String) =
            store.toggleCompleted(farmId, TrackerDomains.FRIENDSHIP_TALKED, villagerId, writePlayer())

    fun giftStamps(villagerId: String): Flow<List<Int>> =
            text(TrackerDomains.FRIENDSHIP_GIFTS, villagerId).map(FriendshipRules::stamps).distinctUntilChanged()

    fun giftedToday(villagerId: String, today: Int): Flow<Boolean> =
            giftStamps(villagerId).map { FriendshipRules.giftedToday(it, today) }.distinctUntilChanged()

    fun giftsThisWeek(villagerId: String, today: Int): Flow<Int> =
            giftStamps(villagerId).map { FriendshipRules.giftsThisWeek(it, today) }.distinctUntilChanged()

    fun canGiftToday(villager: VillagerRow, today: Int): Flow<Boolean> =
            combine(giftStamps(villager.id), isPartner(villager.id)) { stamps, partner ->
                canGift(villager, stamps, partner, today)
            }.distinctUntilChanged()

    /**
     * The one call every "gave gift" action uses. Refuses (returns false, writes nothing) when [canGiftToday] is
     * false; otherwise one text write adds today's stamp and drops stamps from earlier weeks. Never a check-off, but a
     * gift logged opens the ad quiet period ([FarmStore.noteCheckOff]; iOS `AppShellCoordinator.logGiftTapped`).
     */
    suspend fun logGift(villager: VillagerRow, today: Int): Boolean = giftLock.withLock {
        val player = writePlayer()
        val stamps = FriendshipRules.stamps(currentText(TrackerDomains.FRIENDSHIP_GIFTS, villager.id, player))
        if (!canGift(villager, stamps, currentSpouseId(player) == villager.id, today)) return@withLock false
        val week = FriendshipRules.giftWeek(today)
        val kept = stamps.filter { FriendshipRules.giftWeek(it) >= week }
        store.setText(farmId, TrackerDomains.FRIENDSHIP_GIFTS, villager.id, FriendshipRules.text(kept + today), player)
        store.noteCheckOff()
        true
    }

    fun status(villagerId: String, marriage: MarriageRow?): Flow<FriendshipStatus> =
            combine(isPartner(villagerId), isDating(villagerId)) { partner, dating ->
                FriendshipRules.status(partner, marriage?.kind, dating)
            }.distinctUntilChanged()

    /** [FriendshipRules.meterFull] for this farm's status; dateable = the villager's `marriageable`. */
    fun meterFull(villager: VillagerRow, marriage: MarriageRow?): Flow<Int> =
            status(villager.id, marriage).map { FriendshipRules.meterFull(villager.marriageable, it) }.distinctUntilChanged()

    /**
     * "Loses points tonight" for this farm. A villager who is away ([FriendshipRules.isAvailable] false: Kent in
     * Year 1, Leo before Ginger Island) never warns: the farmer cannot talk to them.
     */
    fun decayWarning(villager: VillagerRow, marriage: MarriageRow?, today: Int, gingerIslandUnlocked: Boolean): Flow<Boolean> =
            combine(storedHearts(villager.id), talkedToday(villager.id), status(villager.id, marriage)) { hearts, talked, status ->
                FriendshipRules.isAvailable(villager.id, today, gingerIslandUnlocked) &&
                        FriendshipRules.decayWarning(
                                hearts, talked, status, FriendshipRules.meterFull(villager.marriageable, status)
                        )
            }.distinctUntilChanged()

    private fun canGift(villager: VillagerRow, stamps: List<Int>, isPartner: Boolean, today: Int): Boolean =
            FriendshipRules.canGiftToday(
                    stamps, today, isBirthday = FriendshipRules.isBirthday(villager.birthday, today), isPartner = isPartner
            )

    private fun capFor(isPartner: Boolean): Int = if (isPartner) MAX_PARTNER_HEARTS else MAX_HEARTS

    private suspend fun currentSpouseId(player: String): String? = currentText(TrackerDomains.SPOUSE, SPOUSE_ENTRY_ID, player)

    private suspend fun currentText(domain: String, entityId: String, player: String): String? =
            store.slots(farmId, domain, entityId, player).textValue

    private fun text(domain: String, entityId: String): Flow<String?> =
            store.progress(farmId, domain, playerId).map { it[entityId]?.textValue }.distinctUntilChanged()

    private fun value(domain: String, entityId: String): Flow<Int?> =
            store.progress(farmId, domain, playerId).map { it[entityId]?.intValue }.distinctUntilChanged()

    companion object {
        /** The one id [TrackerDomains.SPOUSE] is stored under. Persisted: never change it. */
        const val SPOUSE_ENTRY_ID = "current"

        /** Hearts with anyone who is not the farm's spouse or roommate. */
        const val MAX_HEARTS = 10

        /** Hearts with the farm's spouse or roommate. */
        const val MAX_PARTNER_HEARTS = 14

        /** The text stored for a villager the farmer is dating. Persisted: never change it. */
        const val DATING_ON_VALUE = "on"

        /**
         * iOS runs `logGift` on the main actor; this keeps its read-check-write from interleaving. It is not [lockFor]:
         * a gift and a partner change made at once ([togglePartner]) keep no real-time order between them, but every
         * interleaving equals the gift first (it reads the spouse once, before the change lands), so nothing is lost
         * (sprint-7a gate review).
         */
        @VisibleForTesting
        internal val giftLock = Mutex()

        /**
         * One lock per farm and player, kept for as long as the process runs (one small entry per farm and player), as
         * `SkillsProgress.lockFor`: on the companion, so every [FriendshipProgress] and [HeartEventProgress] of a farm
         * and player share it, and keyed, so writes on other farms or players never wait on it. Never taken inside
         * [giftLock] or the other way round. A caller that also holds a screen's own lock (the villager page's
         * `FriendshipEditorEdits.editLockFor`) takes that one first, never this one first, so the two never deadlock.
         */
        private val locks = ConcurrentHashMap<Pair<Long, String>, Mutex>()

        /**
         * The lock every spouse read-and-write of farm [farmId] for [playerId] (the player the write lands on) runs
         * under: [setSpouse], [togglePartner], [setHearts], [setDating] and [HeartEventProgress.toggleIf].
         */
        internal fun lockFor(farmId: Long, playerId: String): Mutex = locks.computeIfAbsent(farmId to playerId) { Mutex() }

        /**
         * Farm [farmId]'s friendship as [playerId] sees it, for a caller that never writes (ASV-534): every write
         * throws [IllegalStateException] before it touches the store, so a write through it fails loudly instead of
         * landing on a player captured when it was built (DECISIONS A20).
         */
        fun readOnly(store: FarmStore, farmId: Long, playerId: String = ProgressScope.HOST): FriendshipProgress =
                FriendshipProgress(store, farmId, playerId) { readOnlyWrite("FriendshipProgress", farmId, playerId) }

        internal fun readOnlyWrite(owner: String, farmId: Long, playerId: String): Nothing =
                throw IllegalStateException("read-only $owner(farm $farmId, player \"$playerId\"): a writer passes its write player")
    }
}
