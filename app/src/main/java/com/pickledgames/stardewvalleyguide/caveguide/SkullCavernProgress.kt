package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.notes.IosJsonObject
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Buffer
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Farm [farmId]'s Skull Cavern planner memory in the tracker store (iOS `SkullCavernProgress`,
 * `Packages/CaveGuideFeature/Sources/CaveGuideFeature/SkullCavernProgress.swift:26-95` at `034ccf35`).
 *
 * Luck is split from the rest of the kit because the day advance clears completion flags only: luck is a flag in the
 * daily domain [CaveGuideDomains.SKULL_LUCK], so "luck today" resets each day, while the kit's counts are a text in the
 * non-daily domain [CaveGuideDomains.SKULL_CAVERN] and stay.
 *
 * Storage shapes (persisted; never change them):
 * - the kit without luck: text of id [LAST_KIT_ID] in `skullCavern`, a JSON object with integer keys `staircases`,
 *   `cherryBombs`, `bombs`, `megaBombs`, `foodServings`, keys sorted (Foundation's `.sortedKeys` bytes, LANES rule 10);
 *   absent or unreadable = the empty kit, a missing key = 0.
 * - luck: completion flag `luck.<LuckTier raw>` ([luckId]) in `skullLuck`, at most one set; no flag = neutral. Should
 *   several be set, the best tier wins.
 *
 * Both domains are shared ([ProgressScope]), so every row is the farm's (the host's) whoever is viewed. Writes still ask
 * [player] at write time ([ChecklistPlayer.forWrite], DECISIONS A20).
 *
 * Every write is several one-row writes (the kit text, then the five luck flags, as iOS's `lastKit` setter; [update] skips the
 * flags when the luck is unchanged) in **one** [FarmStore.inTransaction], so no reader and no killed process sees a half
 * write (iOS writes them synchronously on the main actor), and under the process-wide per-farm [lockFor], so [update]
 * decides from a read taken inside the lock. iOS sends the kit and the luck through its edit store, past the check-off
 * wrapper, so the luck flags are written by [FarmStore.setCompletedNow], which reports nothing ([FarmStore.writes]).
 */
class SkullCavernProgress(
    private val store: FarmStore,
    private val farmId: Long,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
) {
    /** The last kit the player planned, with today's luck (iOS `lastKit`), now and after every change. */
    fun observe(): Flow<RunKit> = store
        .progressByDomain(farmId, listOf(CaveGuideDomains.SKULL_CAVERN, CaveGuideDomains.SKULL_LUCK), ProgressScope.HOST)
        .map { byDomain ->
            kit(
                byDomain[CaveGuideDomains.SKULL_CAVERN]?.get(LAST_KIT_ID)?.textValue,
                luck(byDomain[CaveGuideDomains.SKULL_LUCK].orEmpty()),
            )
        }
        .distinctUntilChanged()

    /** An edit (iOS writes it past the check-off wrapper): the kit's counts as text, then its luck. */
    suspend fun setLastKit(kit: RunKit) = lockFor(farmId).withLock {
        val writePlayer = player.forWrite(farmId)
        store.inTransaction { write(kit, writePlayer) }
    }

    /** An edit (iOS writes it past the check-off wrapper): today's luck only (iOS `luckToday`'s setter). */
    suspend fun setLuck(tier: LuckTier) = lockFor(farmId).withLock {
        val writePlayer = player.forWrite(farmId)
        store.inTransaction { writeLuck(tier, writePlayer) }
    }

    /**
     * An edit (iOS writes it past the check-off wrapper): [transform] of the kit stored now. A read-modify-write: it
     * runs under the per-farm [lockFor] and reads the kit fresh inside it, never a kit a screen drew, so two quick taps
     * (or two screens) each change what the other wrote. Returns [transform]'s kit.
     *
     * When [transform] leaves the luck as read, only the kit's text is written: the luck rows are not rewritten, so a
     * "Next day" ([FarmStore.advanceDay], which takes no lock of ours) clearing the luck between this read and the
     * write is never undone by yesterday's luck coming back.
     */
    suspend fun update(transform: (RunKit) -> RunKit): RunKit = lockFor(farmId).withLock {
        val writePlayer = player.forWrite(farmId)
        val stored = kit(
            store.slots(farmId, CaveGuideDomains.SKULL_CAVERN, LAST_KIT_ID, writePlayer).textValue,
            luck(store.rows(farmId, CaveGuideDomains.SKULL_LUCK, writePlayer)),
        )
        val next = transform(stored)
        store.inTransaction {
            store.setTextNow(farmId, CaveGuideDomains.SKULL_CAVERN, LAST_KIT_ID, encode(next), writePlayer)
            if (next.luck != stored.luck) writeLuck(next.luck, writePlayer)
        }
        next
    }

    /** An edit (iOS writes it past the check-off wrapper): forgets the kit and today's luck (iOS `clear`). */
    suspend fun clear() = lockFor(farmId).withLock {
        val writePlayer = player.forWrite(farmId)
        store.inTransaction {
            store.setTextNow(farmId, CaveGuideDomains.SKULL_CAVERN, LAST_KIT_ID, null, writePlayer)
            writeLuck(LuckTier.NEUTRAL, writePlayer)
        }
    }

    /** iOS `lastKit`'s setter: the text first, then the luck. Callers hold [lockFor] and an open transaction. */
    private fun write(kit: RunKit, writePlayer: String) {
        store.setTextNow(farmId, CaveGuideDomains.SKULL_CAVERN, LAST_KIT_ID, encode(kit), writePlayer)
        writeLuck(kit.luck, writePlayer)
    }

    /**
     * iOS `luckToday`'s setter: every other tier's flag (and neutral's) cleared, then [tier]'s set unless neutral.
     * Callers hold [lockFor] and an open transaction.
     */
    private fun writeLuck(tier: LuckTier, writePlayer: String) {
        for (each in LuckTier.entries) {
            if (each != tier || each == LuckTier.NEUTRAL) {
                // An edit (iOS `editTracker`, `SkullCavernViewModel.swift:152`).
                store.setCompletedNow(farmId, CaveGuideDomains.SKULL_LUCK, luckId(each), false, writePlayer)
            }
        }
        // An edit, as above (iOS `SkullCavernViewModel.swift:152`).
        if (tier != LuckTier.NEUTRAL) {
            store.setCompletedNow(farmId, CaveGuideDomains.SKULL_LUCK, luckId(tier), true, writePlayer)
        }
    }

    companion object {
        /** The kit's text id in `skullCavern`. Persisted: never change it. */
        const val LAST_KIT_ID = "skull.lastKit"

        /** The prefix of a luck flag's id in `skullLuck`. Persisted: never change it. */
        const val LUCK_PREFIX = "luck."

        /** One lock per farm for the life of the process: both domains are shared, so not per player. */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock every write of farm [farmId]'s kit and luck runs under (ASV-590 adds it to the teardown check). */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /** Tier [tier]'s flag id, `luck.<raw>`. */
        fun luckId(tier: LuckTier): String = "$LUCK_PREFIX${tier.raw}"

        /** Today's luck from the `skullLuck` rows: the best tier whose flag is set; neutral when none is. */
        fun luck(rows: Map<String, TrackerSlots>): LuckTier =
            LuckTier.entries.firstOrNull { rows[luckId(it)]?.completed == true } ?: LuckTier.NEUTRAL

        /** The kit [text] holds, with [luck]: absent or unreadable is the empty kit, a missing (or null) key is 0. */
        fun kit(text: String?, luck: LuckTier): RunKit {
            val empty = RunKit(luck = luck)
            val counts = text?.let(::decodeCounts) ?: return empty
            return empty.copy(
                staircases = counts["staircases"] ?: 0,
                cherryBombs = counts["cherryBombs"] ?: 0,
                bombs = counts["bombs"] ?: 0,
                megaBombs = counts["megaBombs"] ?: 0,
                foodServings = counts["foodServings"] ?: 0,
            )
        }

        /** The kit's counts as iOS's `JSONEncoder` with `.sortedKeys` writes them; luck is not in the text. */
        fun encode(kit: RunKit): String = IosJsonObject.write(
            listOf(
                "staircases" to kit.staircases.toString(),
                "cherryBombs" to kit.cherryBombs.toString(),
                "bombs" to kit.bombs.toString(),
                "megaBombs" to kit.megaBombs.toString(),
                "foodServings" to kit.foodServings.toString(),
            ),
        )

        private val KEYS = setOf("staircases", "cherryBombs", "bombs", "megaBombs", "foodServings")

        /**
         * [text] as iOS's `JSONDecoder` reads `StoredKit` (five `Int?` keys): one JSON object; each known key an integer
         * that fits 64 bits or null; unknown keys ignored. Null for anything else (the whole kit unreadable).
         */
        private fun decodeCounts(text: String): Map<String, Long>? = try {
            JsonReader.of(Buffer().writeUtf8(text)).use { reader ->
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) return null
                val counts = HashMap<String, Long>()
                reader.beginObject()
                while (reader.hasNext()) {
                    val name = reader.nextName()
                    when {
                        name !in KEYS -> reader.skipValue()
                        reader.peek() == JsonReader.Token.NULL -> {
                            reader.nextNull<Unit>()
                            counts.remove(name)
                        }
                        reader.peek() == JsonReader.Token.NUMBER -> counts[name] = reader.nextLong()
                        else -> return null
                    }
                }
                reader.endObject()
                counts.takeIf { reader.peek() == JsonReader.Token.END_DOCUMENT }
            }
        } catch (_: IOException) {
            null
        } catch (_: JsonDataException) {
            null
        }
    }
}
