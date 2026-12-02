package com.pickledgames.stardewvalleyguide.monsters

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-301: the Monsters and EradicationGoals tables, typed through `GuideData.typedTable`. Field names are the JSON's
// (`itemId`, not iOS's `itemID`); the types and the drop rules are iOS `GDMonster`, `GDEradicationGoal`
// (`Packages/GuideData/Sources/GuideData/GDMonsters.swift:9-117` at `034ccf35`) and their `dto`
// (`PipelineRows.swift:676-765`). The search provider's own `search.providers.MonsterRow` is a different, search-only
// type (ASV-340).

/** iOS `GDMonster.Area`, in its `allCases` order (the order the screens group by). [raw] is `Monsters.json`'s `area`. */
enum class MonsterArea(val raw: String) {
    MINES("mines"),
    SKULL_CAVERN("skullCavern"),
    VOLCANO("volcano"),
    QUARRY_MINE("quarryMine"),
    BUG_LAIR("bugLair"),
    OTHER("other");

    companion object {
        fun fromRaw(raw: String): MonsterArea? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDMonster.Drop.Condition`: what a conditional drop depends on. */
enum class MonsterDropCondition(val raw: String) {
    /** Only while a quest is active (Ectoplasm during "A Curious Substance"). */
    QUEST("quest"),

    /** Only in [MonsterDrop.season]. */
    SEASON("season"),

    /** One of the drops sharing [MonsterDrop.exclusiveGroup], depending on the farm. */
    EXCLUSIVE_GROUP("exclusiveGroup"),

    /** Anything else; [MonsterDrop.conditionNote] says what. */
    OTHER("other");

    companion object {
        fun fromRaw(raw: String): MonsterDropCondition? = entries.firstOrNull { it.raw == raw }
    }
}

/** Where a monster appears (iOS `GDMonster.Location`): Mines locations carry a floor band, other areas none. */
data class MonsterLocation(
    val area: MonsterArea,
    val floorMin: Int?,
    val floorMax: Int?,
    /** Met only in Dangerous mode. */
    val dangerousOnly: Boolean,
)

/** iOS `GDMonster.Drop`. */
data class MonsterDrop(
    val itemId: String,
    /** The wiki's stated chance; null where it gives none. */
    val chancePercent: Double?,
    /** Null for an unconditional drop. */
    val condition: MonsterDropCondition? = null,
    /** The condition in the app's words ("Only in winter"); set exactly when [condition] is. */
    val conditionNote: String? = null,
    /** Set when [condition] is [MonsterDropCondition.SEASON]. */
    val season: Season? = null,
    /** Set when [condition] is [MonsterDropCondition.EXCLUSIVE_GROUP]. */
    val exclusiveGroup: String? = null,
)

/** One monster from the wiki's Monsters list (iOS `GDMonster`). A Dangerous variant is the same monster. */
data class MonsterRow(
    /** A stable slug of the name (`"rock-crab"`). */
    val id: String,
    val name: String,
    val inGameOrder: Int,
    val hp: Int,
    val damage: Int,
    val xp: Int,
    val description: String,
    /** The [EradicationGoalRow.id] this monster counts toward, if any. */
    val eradicationGroupId: String?,
    val locations: List<MonsterLocation>,
    val drops: List<MonsterDrop>,
)

/** iOS `GDEradicationGoal.Reward`. */
sealed interface EradicationReward {
    data class Item(val itemId: String, val quantity: Int) : EradicationReward

    /** A reward that is not an item, such as Marlon's phone number. */
    data class Text(val text: String) : EradicationReward
}

/** An Adventurer's Guild monster eradication goal (iOS `GDEradicationGoal`). */
data class EradicationGoalRow(
    /** Persisted by [EradicationProgress] (`"slimes"`). */
    val id: String,
    val name: String,
    val inGameOrder: Int,
    val memberMonsterIds: List<String>,
    val killTarget: Int,
    val reward: EradicationReward,
)

/** The monster tables in iOS `PipelineGuideDataLoader` order (`:607-611` at `034ccf35`): both by `inGameOrder`. */
class MonstersTables(private val guideData: GuideData) {

    /** iOS `monsters()`: a row with an unknown area, drop condition or drop season is dropped. */
    suspend fun monsters(): List<MonsterRow> =
        guideData.typedTable(MONSTERS, MonsterJson::class.java).rows
            .mapNotNull(MonsterJson::toRow).sortedBy { it.inGameOrder }

    /** iOS `eradicationGoals()`: a reward with neither an item nor a text drops the row. */
    suspend fun eradicationGoals(): List<EradicationGoalRow> =
        guideData.typedTable(ERADICATION_GOALS, EradicationGoalJson::class.java).rows
            .mapNotNull(EradicationGoalJson::toRow).sortedBy { it.inGameOrder }

    /** `Monsters.json` as parsed: area, condition and season stay strings so an unknown one drops the row. */
    internal data class MonsterJson(
        val id: String,
        val name: String,
        val inGameOrder: Int,
        val hp: Int,
        val damage: Int,
        val xp: Int,
        val locations: List<LocationJson>,
        val drops: List<DropJson>,
        val eradicationGroupId: String?,
        val description: String,
    ) {
        data class LocationJson(val area: String, val floorMin: Int?, val floorMax: Int?, val dangerousOnly: Boolean)

        /** The four condition keys are absent on an unconditional drop (iOS SVG-494), so they parse as null. */
        data class DropJson(
            val itemId: String,
            val chancePercent: Double?,
            val condition: String?,
            val conditionNote: String?,
            val season: String?,
            val exclusiveGroup: String?,
        ) {
            fun toDrop(): MonsterDrop? {
                val known = condition?.let { MonsterDropCondition.fromRaw(it) ?: return null }
                val dropSeason = season?.let { raw -> Season.entries.firstOrNull { it.raw == raw } ?: return null }
                return MonsterDrop(itemId, chancePercent, known, conditionNote, dropSeason, exclusiveGroup)
            }
        }

        fun toRow(): MonsterRow? {
            val places = locations.map { place ->
                MonsterLocation(
                    MonsterArea.fromRaw(place.area) ?: return null, place.floorMin, place.floorMax, place.dangerousOnly,
                )
            }
            val decodedDrops = drops.map { it.toDrop() ?: return null }
            return MonsterRow(
                id, name, inGameOrder, hp, damage, xp, description, eradicationGroupId, places, decodedDrops,
            )
        }
    }

    /** `EradicationGoals.json` as parsed. */
    internal data class EradicationGoalJson(
        val id: String,
        val name: String,
        val inGameOrder: Int,
        val memberMonsterIds: List<String>,
        val killTarget: Int,
        val reward: RewardJson,
    ) {
        data class RewardJson(val itemId: String?, val quantity: Int?, val text: String?)

        fun toRow(): EradicationGoalRow? {
            val prize = when {
                reward.itemId != null -> EradicationReward.Item(reward.itemId, reward.quantity ?: 1)
                reward.text != null -> EradicationReward.Text(reward.text)
                else -> return null
            }
            return EradicationGoalRow(id, name, inGameOrder, memberMonsterIds, killTarget, prize)
        }
    }

    companion object {
        const val MONSTERS = "Monsters"
        const val ERADICATION_GOALS = "EradicationGoals"
    }
}
