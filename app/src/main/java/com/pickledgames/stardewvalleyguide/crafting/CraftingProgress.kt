package com.pickledgames.stardewvalleyguide.crafting

import androidx.annotation.VisibleForTesting
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.CraftingIngredient
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONException

/**
 * One farm's crafting progress as one player sees it, read in one go: the crafted recipe ids, the learned recipe ids
 * and the chosen "I have the materials" chip ids.
 */
data class CraftingSnapshot(
    val crafted: Set<String> = emptySet(),
    val learned: Set<String> = emptySet(),
    val materials: Set<String> = emptySet(),
)

/**
 * "Crafted", "Learned" and the chosen materials on farm [farmId] as [playerId] sees them: iOS `CraftingProgress`
 * (`Packages/CraftingFeature/Sources/CraftingFeature/CraftingProgress.swift:5-83` at `034ccf35`), over [FarmStore].
 *
 * Stored as `tracker_progress` rows (both domains per-player, [ProgressScope]):
 * - [CRAFTING]: the completion flag per recipe id (the output's qualified item id, `(BC)10`). Perfection reads the
 *   completed ids of this domain, so nothing but "crafted" is ever a completion flag here.
 * - [CRAFTING_LEARNED]: the completion flag per recipe id.
 * - [CRAFTING] / [MATERIALS_ID]: the text slot, a JSON array of [IngredientChip] ids, sorted; no text when none.
 *
 * Same `(UNSOURCED)` deviation as iOS: the recipes and chips whose ids are still `(UNSOURCED)…` are stored under
 * those ids.
 *
 * On a co-op screen (ASV-412) [playerId] is the viewed player the reads show, and every write goes through [forWrite],
 * which asks [writer] for the player viewed when the write runs.
 */
class CraftingProgress(
    private val store: FarmStore,
    val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
    /** Who a write lands on, asked at write time ([forWrite]); null writes as [playerId]. */
    private val writer: ChecklistPlayer? = null,
) {
    /**
     * This farm's progress as the player viewed **now** holds it ([ChecklistPlayer.forWrite], iOS `farmhandID()` at
     * write time): what a toggle reads and writes, never the player a screen drew. This one with no [writer].
     */
    suspend fun forWrite(): CraftingProgress = writer?.let { CraftingProgress(store, farmId, it.forWrite(farmId)) } ?: this

    /** Every crafted and learned flag and the chosen chips, re-emitted on every write to either domain. */
    fun snapshot(): Flow<CraftingSnapshot> =
        combine(
            store.progress(farmId, CRAFTING, playerId),
            store.progress(farmId, CRAFTING_LEARNED, playerId),
        ) { crafting, learned ->
            CraftingSnapshot(
                crafted = crafting.filterValues { it.completed }.keys,
                learned = learned.filterValues { it.completed }.keys,
                materials = decodeMaterials(crafting[MATERIALS_ID]?.textValue),
            )
        }.distinctUntilChanged()

    suspend fun isCrafted(recipeId: String): Boolean = store.slots(farmId, CRAFTING, recipeId, playerId).completed

    /** A check-off. */
    suspend fun setCrafted(recipeId: String, crafted: Boolean) =
        store.setCompleted(farmId, CRAFTING, recipeId, crafted, playerId)

    /** Flips [recipeId]'s Crafted flag as the store holds it now; returns the new state. */
    suspend fun toggleCrafted(recipeId: String): Boolean = lock.withLock {
        val crafted = !isCrafted(recipeId)
        setCrafted(recipeId, crafted)
        crafted
    }

    suspend fun isLearned(recipeId: String): Boolean = store.slots(farmId, CRAFTING_LEARNED, recipeId, playerId).completed

    /** A check-off. */
    suspend fun setLearned(recipeId: String, learned: Boolean) =
        store.setCompleted(farmId, CRAFTING_LEARNED, recipeId, learned, playerId)

    /** Flips [recipeId]'s Learned flag as the store holds it now; returns the new state. */
    suspend fun toggleLearned(recipeId: String): Boolean = lock.withLock {
        val learned = !isLearned(recipeId)
        setLearned(recipeId, learned)
        learned
    }

    /** The chosen chip ids; empty when none, or when the stored text is not a JSON array of strings. */
    suspend fun materials(): Set<String> =
        decodeMaterials(store.slots(farmId, CRAFTING, MATERIALS_ID, playerId).textValue)

    /** Saves the chips as a sorted JSON array, or clears the text when [ids] is empty: an edit, never a completion. */
    suspend fun setMaterials(ids: Set<String>) =
        store.setText(farmId, CRAFTING, MATERIALS_ID, encodeMaterials(ids), playerId)

    /**
     * Chooses [chipId], or drops it when chosen, as the store holds the chips now (an edit, never a completion); returns
     * whether it is chosen afterwards. Locked like the flag toggles, so two quick taps on two chips never lose one.
     * iOS `MaterialsPickerViewModel.toggle`.
     */
    suspend fun toggleMaterial(chipId: String): Boolean = lock.withLock {
        val chosen = materials().toMutableSet()
        val isChosen = if (chipId in chosen) {
            chosen.remove(chipId)
            false
        } else {
            chosen.add(chipId)
            true
        }
        setMaterials(chosen)
        isChosen
    }

    companion object {
        /** The recipes a farm has crafted. Persisted: never change it. iOS `TrackerDomain.crafting`. */
        const val CRAFTING: String = "crafting"

        /** The recipes a farm has learned. Persisted: never change it. iOS `TrackerDomain.craftingLearned`. */
        const val CRAFTING_LEARNED: String = "craftingLearned"

        /** The [CRAFTING] text id holding the chosen chips. Persisted: never change it. iOS `materialsID`. */
        const val MATERIALS_ID: String = "materials"

        /** iOS toggles on the main actor; this keeps a read-then-write from interleaving. Internal for `RoomTestDb`'s teardown lock check (ASV-525). */
        @VisibleForTesting
        internal val lock = Mutex()

        /**
         * The current farm's progress as [player] views it ([ChecklistPlayer.keys]: re-made on a farm switch or a player
         * switch, never on a day change), writing through [forWrite]; null with no farm.
         */
        fun forCurrentFarm(store: FarmStore, player: ChecklistPlayer): Flow<CraftingProgress?> =
            player.keys(store).map { key -> key?.let { CraftingProgress(store, it.farmId, it.playerId, player) } }

        /**
         * "Crafted X / Y": X = crafted recipes that count for Perfection, Y = the recipes that count
         * (`countsForPerfection`). iOS `craftedCount(of:)`.
         */
        fun craftedCount(recipes: List<CraftingRecipeRow>, crafted: Set<String>): Pair<Int, Int> {
            val counting = recipes.filter { it.countsForPerfection }
            return counting.count { it.id in crafted } to counting.size
        }

        /** [ids] as the stored text: a JSON array, sorted; null (no text) when empty. iOS `setMaterials`. */
        fun encodeMaterials(ids: Set<String>): String? =
            if (ids.isEmpty()) null else JSONArray(ids.sorted()).toString()

        /** The chip ids [text] holds; empty for no text, or text that is not a JSON array of strings. iOS `materials()`. */
        fun decodeMaterials(text: String?): Set<String> {
            if (text == null || !text.trimStart().startsWith("[")) return emptySet()
            val array = try {
                JSONArray(text)
            } catch (_: JSONException) {
                return emptySet()
            }
            return buildSet {
                for (index in 0 until array.length()) add(array.opt(index) as? String ?: return emptySet())
            }
        }
    }
}

/**
 * One "I have the materials" chip: an ingredient item, or a category a recipe takes ("Any Fish"). iOS `IngredientChip`
 * (`CraftingFeature.swift:66-84`). The picker that titles every chip is ASV-245's.
 */
data class IngredientChip(
    /** What [CraftingProgress.MATERIALS_ID] stores: the item's qualified id, or `category:<Name>`. */
    val id: String,
    /** "Wood", "Any Fish". */
    val title: String,
    /** The item; null for a category. */
    val itemId: String?,
) {
    companion object {
        const val CATEGORY_PREFIX: String = "category:"

        /**
         * The chip [ingredient] needs: its item id, else `category:<Name>`. A category is its own chip, so a
         * particular fish does not stand in for "Any Fish".
         */
        fun id(ingredient: CraftingIngredient): String = ingredient.itemId ?: (CATEGORY_PREFIX + (ingredient.category ?: ""))
    }
}
