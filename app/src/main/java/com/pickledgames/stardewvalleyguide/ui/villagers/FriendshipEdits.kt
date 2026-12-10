package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartsStepper
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorModel
import com.pickledgames.stardewvalleyguide.villagers.FriendshipEditorState
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/*
 * The Friendship screens' writes (ASV-176), kept in order. iOS writes on the main thread as each tap lands, so two
 * quick taps always act one after the other on what the first one wrote. Here a store write suspends (Room), so two
 * taps that land before the store answers would both act on the old value; these helpers put the taps back in order.
 */

/**
 * The villager page's hearts stepper and dating switch over [model], drawn from what the taps asked for and written in
 * order on [scope] (each write a [launchEdit], so leaving the page cannot cancel it).
 *
 * - Nothing acts until the store's value for this farm and villager has arrived ([onStore]): a tap before that
 *   would step from a value that is not the farm's (a farm switched under the page: 0 written over 8). The screen
 *   keeps one of these per model, so a farm switch starts a new one that has not loaded.
 * - Each tap steps from the value the last tap asked for ([hearts], [dating]), not from the store's, which a write
 *   still running has not changed yet: two quick taps on + are two steps, as iOS's stepper.
 * - The writes run one at a time in tap order (a FIFO [Mutex]), so the store ends on the last tap's value. The lock is
 *   process-wide, one per farm and villager ([editLockFor]), so a villager page open on two tabs (two of these,
 *   DECISIONS A18) orders its writes as one (ASV-533). It is keyed by farm, not player: the write player is resolved
 *   inside the write, after the lock is taken (A20), and a coarser key is never lossy.
 * - This lock is always taken outside [FriendshipProgress.lockFor] (each write takes that one inside, through
 *   [FriendshipProgress.setHearts] and [FriendshipProgress.setDating]), never the other way round, so the two never
 *   deadlock.
 * - While a write is running the store's answers do not move the drawn value back (an answer from before the write
 *   would undo the tap on screen); the next answer once none is running is drawn again (an edit made elsewhere). A
 *   write finishing does not by itself redraw from the last answer, which may be from before it: the drawn value is
 *   then the one it wrote, which is what the store now holds.
 */
@Stable
internal class FriendshipEditorEdits(
    private val model: FriendshipEditorModel,
    private val scope: CoroutineScope,
) {
    private val lock = editLockFor(model.farmId, model.villagerId)
    private var heartsWrites = 0
    private var datingWrites = 0

    /** The store's last answer; null until the first arrives. */
    var stored: FriendshipEditorState? by mutableStateOf(null)
        private set

    /** The hearts the card shows: the last tap's while a write runs, else the store's. */
    var hearts: Int? by mutableStateOf(null)
        private set

    /** The switch's state: the last tap's while a write runs, else the store's. */
    var dating: Boolean by mutableStateOf(false)
        private set

    /** What the page draws: the store's answer with the taps' hearts and dating; null until it has loaded. */
    val shown: FriendshipEditorState? get() = stored?.copy(hearts = hearts, isDating = dating)

    /** The store answered with [state]. */
    fun onStore(state: FriendshipEditorState) {
        stored = state
        if (heartsWrites == 0) hearts = state.hearts
        if (datingWrites == 0) dating = state.isDating
    }

    /**
     * One step of [delta] on the stepper's scale ("not set" is [StardewHeartsStepper.NOT_SET], then 0 to the cap),
     * from the last tap's value. False, writing nothing, before the store has loaded or when the step changes nothing
     * (at either end of the range).
     */
    fun stepHearts(delta: Int): Boolean {
        val state = stored ?: return false
        val value = (StardewHeartsStepper.value(hearts) + delta).coerceIn(StardewHeartsStepper.NOT_SET, state.cap)
        val next = StardewHeartsStepper.hearts(value, state.cap)
        if (next == hearts) return false
        hearts = next
        heartsWrites++
        scope.launchEdit {
            try {
                lock.withLock { model.setStepper(next ?: FriendshipEditorModel.NOT_SET) }
            } finally {
                heartsWrites--
            }
        }
        return true
    }

    /** Flips the dating switch from the last tap's state. False, writing nothing, before the store has loaded. */
    fun toggleDating(): Boolean {
        if (stored?.offersDating != true) return false
        val next = !dating
        dating = next
        datingWrites++
        scope.launchEdit {
            try {
                lock.withLock { model.setDating(next) }
            } finally {
                datingWrites--
            }
        }
        return true
    }

    companion object {
        /**
         * One lock per farm and villager, kept for as long as the process runs (one small entry per pair). Internal
         * for the test teardown's held-lock check, which walks its entries by farm id (ASV-534).
         */
        @VisibleForTesting
        internal val editLocks = ConcurrentHashMap<Pair<Long, String>, Mutex>()

        /** The lock every villager page's hearts and dating writes on farm [farmId] for [villagerId] run under, FIFO. */
        internal fun editLockFor(farmId: Long, villagerId: String): Mutex =
            editLocks.computeIfAbsent(farmId to villagerId) { Mutex() }
    }
}
