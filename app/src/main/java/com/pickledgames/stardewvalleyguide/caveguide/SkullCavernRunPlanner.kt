package com.pickledgames.stardewvalleyguide.caveguide

import java.math.BigInteger

// ASV-572: the Skull Cavern run planner (iOS `SkullCavernRunPlanner.swift` at `034ccf35`). Pure: the kit and the data
// tables in, an estimate out. Persistence of the kit lives in [SkullCavernProgress]. Counts and every sum are `Long`,
// as Swift's 64-bit `Int`, so the saturation points are iOS's.

/**
 * What the player takes into the Skull Cavern (iOS `RunKit`). Counts below zero are read as zero.
 *
 * Counts have **no ceiling** (iOS SVG-495); instead the planner's arithmetic saturates. Every sum and product in
 * [SkullCavernRunPlanner.estimate] (Σ weight × count, staircases + explosive floors, the food ceiling) stops at
 * `Long.MAX_VALUE` rather than overflowing, and [SkullCavernRunPlanner.verdict] compares in 128 bits, so it stays exact
 * for any `Long`.
 */
data class RunKit(
    val luck: LuckTier = LuckTier.NEUTRAL,
    val staircases: Long = 0,
    val cherryBombs: Long = 0,
    val bombs: Long = 0,
    val megaBombs: Long = 0,
    val foodServings: Long = 0,
) {
    companion object {
        /** Nothing packed, neutral luck (iOS `RunKit.empty`). */
        val EMPTY = RunKit()
    }
}

/** How a planned run compares with one of Mr. Qi's Skull Cavern floor targets (iOS `QiVerdict`). */
enum class QiVerdict(val raw: String) {
    /** The estimate reaches the target. */
    ON_TRACK("onTrack"),

    /** The estimate reaches at least 80% of the target. */
    STRETCH("stretch"),

    /** The estimate falls below 80% of the target. */
    SHORT("short"),
}

/** One Qi target with the planned run's verdict (iOS `QiTargetVerdict`). */
data class QiTargetVerdict(val target: QiFloorTarget, val verdict: QiVerdict)

/**
 * The planner's output (iOS `RunEstimate`). **An estimate, not game data**: the screen labels it "Estimate" and shows
 * [breakdown], the arithmetic behind it.
 */
data class RunEstimate(
    /** One floor per staircase. */
    val staircaseFloors: Long,
    /** `floor(Σ weight × count ÷ cherryEquivalentsPerFloor[luck])`. */
    val explosiveFloors: Long,
    /** `staircaseFloors + explosiveFloors`, saturating. */
    val estimatedFloor: Long,
    /** Σ weight × count over the kit's explosives, in cherry-bomb equivalents. */
    val cherryEquivalents: Long,
    /** Servings the food heuristic asks for: `ceil(estimatedFloor / 10)`. */
    val recommendedFoodServings: Long,
    /** The kit carries fewer servings than [recommendedFoodServings]. */
    val foodWarning: Boolean,
    /** One verdict per Qi target in the Skull Cavern, in the table's order. */
    val qiVerdicts: List<QiTargetVerdict>,
    /** The arithmetic, one line per step, in iOS's words (the screen model rewrites them, ASV-573). */
    val breakdown: List<String>,
)

/**
 * Estimates how deep a Skull Cavern run can go from the kit (iOS `SkullCavernRunPlanner`), using [constants] (an app
 * heuristic flagged `isAppEstimate`) and Qi's targets.
 *
 * The food warning is **an app heuristic** too, not game data: about one serving per ten floors, so it fires when
 * `foodServings < ceil(estimatedFloor / 10)`. The screen must say so.
 */
class SkullCavernRunPlanner(
    val constants: SkullCavernPlannerConstants,
    qiTargets: List<QiFloorTarget>,
) {
    /** Qi's targets in the Skull Cavern only (rows with `cave == SKULL_CAVERN`), in the table's order. */
    val qiTargets: List<QiFloorTarget> = qiTargets.filter { it.cave == QiFloorTarget.Cave.SKULL_CAVERN }

    fun estimate(kit: RunKit): RunEstimate {
        val staircases = maxOf(kit.staircases, 0)
        val counts = listOf(
            Triple(SkullCavernPlannerConstants.Explosive.CHERRY_BOMB, maxOf(kit.cherryBombs, 0), "cherry bombs"),
            Triple(SkullCavernPlannerConstants.Explosive.BOMB, maxOf(kit.bombs, 0), "bombs"),
            Triple(SkullCavernPlannerConstants.Explosive.MEGA_BOMB, maxOf(kit.megaBombs, 0), "mega bombs"),
        )
        val equivalents = counts.fold(0L) { sum, (explosive, count, _) ->
            saturatingAdd(sum, saturatingMultiply(weight(explosive), count))
        }
        // A missing or zero divisor (the validator forbids both) yields no explosive floors rather than a crash.
        val perFloor = (constants.cherryEquivalentsPerFloor[kit.luck] ?: 0).toLong()
        val explosiveFloors = if (perFloor > 0) equivalents / perFloor else 0L
        val estimated = saturatingAdd(staircases, explosiveFloors)
        val servings = recommendedServings(estimated)
        val verdicts = qiTargets.map { QiTargetVerdict(it, verdict(estimated, it.targetFloor.toLong())) }

        val explosiveTerms = counts.map { (explosive, count, name) -> "$count $name × ${weight(explosive)}" }
        val food = maxOf(kit.foodServings, 0)
        val breakdown = listOf(
            "Staircases: $staircases → $staircases floors",
            "Explosives: ${explosiveTerms.joinToString(" + ")} = $equivalents cherry-bomb equivalents",
            "$equivalents ÷ $perFloor per floor on ${kit.luck.raw} luck → $explosiveFloors floors (rounded down)",
            "Estimate: $staircases + $explosiveFloors = floor $estimated",
            "Food (app heuristic, 1 serving per $FLOORS_PER_SERVING floors): $servings recommended, $food packed",
        )
        return RunEstimate(
            staircaseFloors = staircases, explosiveFloors = explosiveFloors, estimatedFloor = estimated,
            cherryEquivalents = equivalents, recommendedFoodServings = servings, foodWarning = food < servings,
            qiVerdicts = verdicts, breakdown = breakdown,
        )
    }

    /** A missing weight counts as zero. */
    private fun weight(explosive: SkullCavernPlannerConstants.Explosive): Long =
        (constants.explosiveWeights[explosive] ?: 0).toLong()

    companion object {
        /** Floors per serving in the food heuristic. */
        const val FLOORS_PER_SERVING = 10L

        private val FIVE = BigInteger.valueOf(5)
        private val FOUR = BigInteger.valueOf(4)

        /** `ceil(floor / 10)`; 0 for floor 0. Written as quotient + remainder so `Long.MAX_VALUE` does not overflow. */
        internal fun recommendedServings(floor: Long): Long {
            if (floor <= 0) return 0
            return floor / FLOORS_PER_SERVING + (if (floor % FLOORS_PER_SERVING == 0L) 0 else 1)
        }

        /**
         * [QiVerdict.ON_TRACK] at or above [target], [QiVerdict.STRETCH] at or above 80% of it (exact integer
         * arithmetic), else [QiVerdict.SHORT]. The 80% test compares `estimate × 5` with `target × 4` in [BigInteger]
         * (iOS `Int128`), so neither product can overflow for any `Long`.
         */
        fun verdict(estimate: Long, target: Long): QiVerdict {
            if (estimate >= target) return QiVerdict.ON_TRACK
            if (BigInteger.valueOf(estimate).multiply(FIVE) >= BigInteger.valueOf(target).multiply(FOUR)) {
                return QiVerdict.STRETCH
            }
            return QiVerdict.SHORT
        }

        /** `a + b`, stopping at `Long.MAX_VALUE` / `Long.MIN_VALUE` instead of overflowing. */
        internal fun saturatingAdd(a: Long, b: Long): Long {
            val sum = a + b
            // Overflow iff both operands share a sign the sum does not.
            val overflow = ((a xor sum) and (b xor sum)) < 0
            return if (overflow) (if (b > 0) Long.MAX_VALUE else Long.MIN_VALUE) else sum
        }

        /** `a × b`, stopping at `Long.MAX_VALUE` / `Long.MIN_VALUE` instead of overflowing. */
        internal fun saturatingMultiply(a: Long, b: Long): Long = try {
            Math.multiplyExact(a, b)
        } catch (_: ArithmeticException) {
            if ((a < 0) == (b < 0)) Long.MAX_VALUE else Long.MIN_VALUE
        }
    }
}
